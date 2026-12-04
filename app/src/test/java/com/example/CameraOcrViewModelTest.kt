package com.example

import android.graphics.Bitmap
import com.example.model.CameraLensOption
import com.example.model.CameraStatus
import com.example.model.OcrLayoutMode
import com.example.model.OcrResultData
import com.example.model.OcrStatus
import com.example.model.PreprocessingPreset
import com.example.ocr.OcrEngine
import com.example.processing.ImageProcessor
import com.example.ui.CameraOcrViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class FakeOcrEngine(
  private val resultText: String = "INVOICE #402\nTotal: $48.50",
  private val failure: Throwable? = null,
) : OcrEngine {
  var lastLayoutMode: OcrLayoutMode? = null

  override suspend fun recognize(bitmap: Bitmap, layoutMode: OcrLayoutMode): OcrResultData {
    lastLayoutMode = layoutMode
    failure?.let { throw it }
    if (resultText.isBlank()) {
      return OcrResultData(
        text = "",
        blockCount = 0,
        lineCount = 0,
        wordCount = 0,
        processingTimeMs = 12L,
      )
    }
    return OcrResultData(
      text = resultText,
      blockCount = 1,
      lineCount = resultText.lines().size,
      wordCount = resultText.split(Regex("\\s+")).size,
      processingTimeMs = 18L,
    )
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CameraOcrViewModelTest {

  private val testDispatcher = StandardTestDispatcher()

  @Before
  fun setup() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun `missing camera sets NoCameraAvailable status when permission is granted`() = runTest {
    val vm =
      CameraOcrViewModel(
        ocrEngine = FakeOcrEngine(),
        imageProcessor = ImageProcessor(),
        computeDispatcher = testDispatcher,
      )
    vm.onPermissionResult(granted = true, canRequestAgain = true)
    vm.onAvailableCamerasDetected(emptyList())

    assertEquals(CameraStatus.NoCameraAvailable, vm.uiState.value.cameraStatus)
  }

  @Test
  fun `capture followed by runOcr extracts text and updates status`() = runTest {
    val fakeEngine = FakeOcrEngine()
    val vm =
      CameraOcrViewModel(
        ocrEngine = fakeEngine,
        imageProcessor = ImageProcessor(),
        computeDispatcher = testDispatcher,
      )
    val frame = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)

    vm.onFrameCaptured(frame)
    advanceUntilIdle()

    assertTrue(vm.uiState.value.isCapturedMode)
    assertNotNull(vm.uiState.value.processedBitmap)
    assertEquals(OcrStatus.Idle, vm.uiState.value.ocrStatus)

    vm.runOcr()
    advanceUntilIdle()

    assertEquals("INVOICE #402\nTotal: $48.50", vm.uiState.value.extractedText)
    assertTrue(vm.uiState.value.ocrStatus is OcrStatus.Success)
    assertEquals(OcrLayoutMode.AUTO_DOCUMENT, fakeEngine.lastLayoutMode)
  }

  @Test
  fun `retake clears captured frame and returns to camera mode`() = runTest {
    val vm =
      CameraOcrViewModel(
        ocrEngine = FakeOcrEngine(),
        imageProcessor = ImageProcessor(),
        computeDispatcher = testDispatcher,
      )
    val frame = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)

    vm.onFrameCaptured(frame)
    advanceUntilIdle()
    assertTrue(vm.uiState.value.isCapturedMode)

    vm.retake()
    assertFalse(vm.uiState.value.isCapturedMode)
    assertNull(vm.uiState.value.capturedOriginalBitmap)
    assertNull(vm.uiState.value.processedBitmap)
  }

  @Test
  fun `ocr failure surfaces explicit error status`() = runTest {
    val vm =
      CameraOcrViewModel(
        ocrEngine = FakeOcrEngine(failure = IllegalStateException("Recognizer unavailable")),
        imageProcessor = ImageProcessor(),
        computeDispatcher = testDispatcher,
      )
    val frame = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)

    vm.onFrameCaptured(frame)
    advanceUntilIdle()
    vm.runOcr()
    advanceUntilIdle()

    val status = vm.uiState.value.ocrStatus
    assertTrue(status is OcrStatus.Error)
    assertEquals("Recognizer unavailable", (status as OcrStatus.Error).message)
  }

  @Test
  fun `switching cameras cycles selected camera index`() {
    val vm =
      CameraOcrViewModel(
        ocrEngine = FakeOcrEngine(),
        imageProcessor = ImageProcessor(),
        computeDispatcher = testDispatcher,
      )
    vm.onPermissionResult(granted = true, canRequestAgain = true)
    vm.onAvailableCamerasDetected(
      listOf(
        CameraLensOption("0", "Back Camera", isFrontFacing = false),
        CameraLensOption("1", "Front Camera", isFrontFacing = true),
      )
    )
    assertEquals(0, vm.uiState.value.selectedCameraIndex)
    vm.switchCamera()
    assertEquals(1, vm.uiState.value.selectedCameraIndex)
  }

  @Test
  fun `applying preset updates preprocessing options`() {
    val vm =
      CameraOcrViewModel(
        ocrEngine = FakeOcrEngine(),
        imageProcessor = ImageProcessor(),
        computeDispatcher = testDispatcher,
      )
    vm.applyPreset(PreprocessingPreset.HIGH_CONTRAST_BW)
    assertTrue(vm.uiState.value.preprocessingOptions.adaptiveThreshold)
    assertTrue(vm.uiState.value.preprocessingOptions.denoise)
  }
}
