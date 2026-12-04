package com.example.model

enum class PreprocessingPreset(val label: String) {
  DOCUMENT_CRISP("Document Crisp"),
  ORIGINAL("Original"),
  HIGH_CONTRAST_BW("High Contrast B&W"),
  FINE_PRINT_2X("Fine Print 2x"),
}

enum class OcrLayoutMode(val label: String, val description: String) {
  AUTO_DOCUMENT("Auto Document", "Preserves paragraph spacing and reading order"),
  SINGLE_COLUMN("Single Column", "Strict top-to-bottom line order"),
  DENSE_MULTI_REGION("Multi-Region", "Separates distinct text regions for labels & receipts"),
}

data class PreprocessingOptions(
  val rotationSteps: Int = 0,
  val grayscale: Boolean = true,
  val adaptiveThreshold: Boolean = false,
  val contrast: Float = 1.25f,
  val denoise: Boolean = false,
  val sharpen: Boolean = true,
  val upscaleFactor: Float = 1.0f,
  val layoutMode: OcrLayoutMode = OcrLayoutMode.AUTO_DOCUMENT,
  val autoOcrOnCapture: Boolean = false,
) {
  companion object {
    fun fromPreset(
      preset: PreprocessingPreset,
      currentRotationSteps: Int = 0,
      currentLayoutMode: OcrLayoutMode = OcrLayoutMode.AUTO_DOCUMENT,
      autoOcrOnCapture: Boolean = false,
    ): PreprocessingOptions =
      when (preset) {
        PreprocessingPreset.DOCUMENT_CRISP ->
          PreprocessingOptions(
            rotationSteps = currentRotationSteps,
            grayscale = true,
            adaptiveThreshold = false,
            contrast = 1.3f,
            denoise = false,
            sharpen = true,
            upscaleFactor = 1.0f,
            layoutMode = currentLayoutMode,
            autoOcrOnCapture = autoOcrOnCapture,
          )
        PreprocessingPreset.ORIGINAL ->
          PreprocessingOptions(
            rotationSteps = currentRotationSteps,
            grayscale = false,
            adaptiveThreshold = false,
            contrast = 1.0f,
            denoise = false,
            sharpen = false,
            upscaleFactor = 1.0f,
            layoutMode = currentLayoutMode,
            autoOcrOnCapture = autoOcrOnCapture,
          )
        PreprocessingPreset.HIGH_CONTRAST_BW ->
          PreprocessingOptions(
            rotationSteps = currentRotationSteps,
            grayscale = true,
            adaptiveThreshold = true,
            contrast = 1.5f,
            denoise = true,
            sharpen = true,
            upscaleFactor = 1.0f,
            layoutMode = currentLayoutMode,
            autoOcrOnCapture = autoOcrOnCapture,
          )
        PreprocessingPreset.FINE_PRINT_2X ->
          PreprocessingOptions(
            rotationSteps = currentRotationSteps,
            grayscale = true,
            adaptiveThreshold = false,
            contrast = 1.4f,
            denoise = true,
            sharpen = true,
            upscaleFactor = 2.0f,
            layoutMode = currentLayoutMode,
            autoOcrOnCapture = autoOcrOnCapture,
          )
      }
  }
}

data class CameraLensOption(
  val id: String,
  val label: String,
  val isFrontFacing: Boolean,
)

data class TextRect(
  val left: Int,
  val top: Int,
  val right: Int,
  val bottom: Int,
)

data class RecognizedLineInfo(
  val text: String,
  val boundingBox: TextRect?,
)

data class RecognizedBlockInfo(
  val text: String,
  val boundingBox: TextRect?,
  val lines: List<RecognizedLineInfo>,
)

data class OcrResultData(
  val text: String,
  val blockCount: Int,
  val lineCount: Int,
  val wordCount: Int,
  val processingTimeMs: Long,
  val blocks: List<RecognizedBlockInfo> = emptyList(),
)

sealed interface CameraStatus {
  data object Initializing : CameraStatus

  data object PermissionRequired : CameraStatus

  data object PermissionDenied : CameraStatus

  data object NoCameraAvailable : CameraStatus

  data class Ready(val activeLensLabel: String, val availableCameraCount: Int) : CameraStatus

  data class Error(val message: String) : CameraStatus
}

sealed interface OcrStatus {
  data object Idle : OcrStatus

  data object Capturing : OcrStatus

  data object Preprocessing : OcrStatus

  data object Recognizing : OcrStatus

  data class Success(val lineCount: Int, val blockCount: Int, val durationMs: Long) : OcrStatus

  data object Empty : OcrStatus

  data class Error(val message: String) : OcrStatus
}
