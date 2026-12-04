package com.example.ui

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.CameraLensOption
import com.example.model.CameraStatus
import com.example.model.OcrResultData
import com.example.model.OcrStatus
import com.example.model.PreprocessingOptions
import com.example.model.PreprocessingPreset
import com.example.ocr.MlKitOcrEngine
import com.example.ocr.OcrEngine
import com.example.processing.ImageProcessor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CameraOcrUiState(
  val hasCameraPermission: Boolean = false,
  val permissionDeniedPermanently: Boolean = false,
  val availableCameras: List<CameraLensOption> = emptyList(),
  val selectedCameraIndex: Int = 0,
  val flashEnabled: Boolean = false,
  val hasFlashUnit: Boolean = false,
  val cameraStatus: CameraStatus = CameraStatus.PermissionRequired,
  val ocrStatus: OcrStatus = OcrStatus.Idle,
  val capturedOriginalBitmap: Bitmap? = null,
  val processedBitmap: Bitmap? = null,
  val showProcessedPreview: Boolean = true,
  val preprocessingOptions: PreprocessingOptions = PreprocessingOptions(),
  val activePreset: PreprocessingPreset? = PreprocessingPreset.DOCUMENT_CRISP,
  val extractedText: String = "",
  val lastResultMeta: OcrResultData? = null,
  val isPreprocessingSheetOpen: Boolean = false,
) {
  val selectedCamera: CameraLensOption?
    get() = availableCameras.getOrNull(selectedCameraIndex)

  val isCapturedMode: Boolean
    get() = capturedOriginalBitmap != null

  val isBusy: Boolean
    get() =
      ocrStatus is OcrStatus.Capturing ||
        ocrStatus is OcrStatus.Preprocessing ||
        ocrStatus is OcrStatus.Recognizing
}

class CameraOcrViewModel(
  private val ocrEngine: OcrEngine = MlKitOcrEngine(),
  private val imageProcessor: ImageProcessor = ImageProcessor(),
  private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

  private val _uiState = MutableStateFlow(CameraOcrUiState())
  val uiState: StateFlow<CameraOcrUiState> = _uiState.asStateFlow()

  private var processingJob: Job? = null

  fun onPermissionResult(granted: Boolean, canRequestAgain: Boolean) {
    _uiState.update { state ->
      if (granted) {
        state.copy(
          hasCameraPermission = true,
          permissionDeniedPermanently = false,
          cameraStatus =
            if (state.availableCameras.isEmpty()) CameraStatus.Initializing
            else state.cameraStatus,
        )
      } else {
        state.copy(
          hasCameraPermission = false,
          permissionDeniedPermanently = !canRequestAgain,
          cameraStatus = CameraStatus.PermissionDenied,
        )
      }
    }
  }

  fun onAvailableCamerasDetected(cameras: List<CameraLensOption>) {
    _uiState.update { state ->
      val nextIndex =
        if (cameras.isEmpty()) 0 else state.selectedCameraIndex.coerceIn(0, cameras.lastIndex)
      val nextStatus =
        when {
          !state.hasCameraPermission -> state.cameraStatus
          cameras.isEmpty() -> CameraStatus.NoCameraAvailable
          else -> CameraStatus.Initializing
        }
      state.copy(
        availableCameras = cameras,
        selectedCameraIndex = nextIndex,
        cameraStatus = nextStatus,
      )
    }
  }

  fun onCameraBound(hasFlashUnit: Boolean, lensLabel: String) {
    _uiState.update { state ->
      state.copy(
        hasFlashUnit = hasFlashUnit,
        flashEnabled = if (hasFlashUnit) state.flashEnabled else false,
        cameraStatus =
          CameraStatus.Ready(
            activeLensLabel = lensLabel,
            availableCameraCount = state.availableCameras.size.coerceAtLeast(1),
          ),
      )
    }
  }

  fun onCameraBindError(message: String) {
    _uiState.update { state ->
      state.copy(
        cameraStatus = CameraStatus.Error(message),
      )
    }
  }

  fun switchCamera() {
    _uiState.update { state ->
      if (state.availableCameras.size <= 1) return@update state
      val nextIndex = (state.selectedCameraIndex + 1) % state.availableCameras.size
      state.copy(
        selectedCameraIndex = nextIndex,
        flashEnabled = false,
        cameraStatus = CameraStatus.Initializing,
      )
    }
  }

  fun toggleFlash() {
    _uiState.update { state ->
      if (!state.hasFlashUnit) return@update state
      state.copy(flashEnabled = !state.flashEnabled)
    }
  }

  fun onCaptureStarted() {
    _uiState.update { it.copy(ocrStatus = OcrStatus.Capturing) }
  }

  fun onCaptureFailed(message: String) {
    _uiState.update {
      it.copy(ocrStatus = OcrStatus.Error("Capture failed: $message"))
    }
  }

  fun onFrameCaptured(bitmap: Bitmap) {
    processingJob?.cancel()

    _uiState.update { state ->
      state.copy(
        capturedOriginalBitmap = bitmap,
        processedBitmap = null,
        preprocessingOptions = state.preprocessingOptions.copy(rotationSteps = 0),
        ocrStatus = OcrStatus.Preprocessing,
        extractedText = "",
        lastResultMeta = null,
      )
    }

    processingJob =
      viewModelScope.launch {
        try {
          val options = _uiState.value.preprocessingOptions
          val processed = withContext(computeDispatcher) { imageProcessor.process(bitmap, options) }
          _uiState.update { state ->
            state.copy(
              processedBitmap = processed.bitmap,
              ocrStatus = OcrStatus.Idle,
            )
          }
          if (options.autoOcrOnCapture) {
            runOcrInternal(processed.bitmap, options)
          }
        } catch (e: Exception) {
          _uiState.update {
            it.copy(ocrStatus = OcrStatus.Error(e.message ?: "Image preprocessing failed"))
          }
        }
      }
  }

  fun runOcr() {
    val state = _uiState.value
    val original = state.capturedOriginalBitmap ?: return
    processingJob?.cancel()
    processingJob =
      viewModelScope.launch {
        try {
          val options = _uiState.value.preprocessingOptions
          val targetBitmap =
            _uiState.value.processedBitmap
              ?: run {
                _uiState.update { it.copy(ocrStatus = OcrStatus.Preprocessing) }
                val result =
                  withContext(computeDispatcher) { imageProcessor.process(original, options) }
                _uiState.update { it.copy(processedBitmap = result.bitmap) }
                result.bitmap
              }
          runOcrInternal(targetBitmap, options)
        } catch (e: Exception) {
          _uiState.update {
            it.copy(ocrStatus = OcrStatus.Error(e.message ?: "OCR recognition failed"))
          }
        }
      }
  }

  private suspend fun runOcrInternal(bitmap: Bitmap, options: PreprocessingOptions) {
    _uiState.update { it.copy(ocrStatus = OcrStatus.Recognizing) }
    val ocrResult =
      withContext(computeDispatcher) { ocrEngine.recognize(bitmap, options.layoutMode) }
    _uiState.update { state ->
      if (ocrResult.text.isBlank()) {
        state.copy(
          extractedText = "",
          lastResultMeta = ocrResult,
          ocrStatus = OcrStatus.Empty,
        )
      } else {
        state.copy(
          extractedText = ocrResult.text,
          lastResultMeta = ocrResult,
          ocrStatus =
            OcrStatus.Success(
              lineCount = ocrResult.lineCount,
              blockCount = ocrResult.blockCount,
              durationMs = ocrResult.processingTimeMs,
            ),
        )
      }
    }
  }

  fun retake() {
    processingJob?.cancel()
    _uiState.update { state ->
      state.copy(
        capturedOriginalBitmap = null,
        processedBitmap = null,
        ocrStatus = OcrStatus.Idle,
      )
    }
  }

  fun rotateCaptured90() {
    val current = _uiState.value
    val nextSteps = (current.preprocessingOptions.rotationSteps + 1) % 4
    val nextOptions = current.preprocessingOptions.copy(rotationSteps = nextSteps)
    _uiState.update { it.copy(preprocessingOptions = nextOptions) }
    reprocessCapturedFrameIfPresent(nextOptions)
  }

  fun applyPreset(preset: PreprocessingPreset) {
    val current = _uiState.value.preprocessingOptions
    val nextOptions =
      PreprocessingOptions.fromPreset(
        preset = preset,
        currentRotationSteps = current.rotationSteps,
        currentLayoutMode = current.layoutMode,
        autoOcrOnCapture = current.autoOcrOnCapture,
      )
    _uiState.update {
      it.copy(
        preprocessingOptions = nextOptions,
        activePreset = preset,
      )
    }
    reprocessCapturedFrameIfPresent(nextOptions)
  }

  fun updatePreprocessingOptions(transform: (PreprocessingOptions) -> PreprocessingOptions) {
    val nextOptions = transform(_uiState.value.preprocessingOptions)
    _uiState.update {
      it.copy(
        preprocessingOptions = nextOptions,
        activePreset = null,
      )
    }
    reprocessCapturedFrameIfPresent(nextOptions)
  }

  private fun reprocessCapturedFrameIfPresent(options: PreprocessingOptions) {
    val original = _uiState.value.capturedOriginalBitmap ?: return
    processingJob?.cancel()
    _uiState.update { it.copy(ocrStatus = OcrStatus.Preprocessing) }

    processingJob =
      viewModelScope.launch {
        try {
          val result = withContext(computeDispatcher) { imageProcessor.process(original, options) }
          _uiState.update { state ->
            state.copy(
              processedBitmap = result.bitmap,
              ocrStatus = OcrStatus.Idle,
            )
          }
        } catch (e: Exception) {
          _uiState.update {
            it.copy(ocrStatus = OcrStatus.Error(e.message ?: "Preprocessing update failed"))
          }
        }
      }
  }

  fun setShowProcessedPreview(showProcessed: Boolean) {
    _uiState.update { it.copy(showProcessedPreview = showProcessed) }
  }

  fun updateExtractedText(text: String) {
    _uiState.update { it.copy(extractedText = text) }
  }

  fun clearExtractedText() {
    _uiState.update {
      it.copy(
        extractedText = "",
        lastResultMeta = null,
        ocrStatus = OcrStatus.Idle,
      )
    }
  }

  fun setPreprocessingSheetOpen(open: Boolean) {
    _uiState.update { it.copy(isPreprocessingSheetOpen = open) }
  }

  override fun onCleared() {
    super.onCleared()
    processingJob?.cancel()
    ocrEngine.close()
  }
}
