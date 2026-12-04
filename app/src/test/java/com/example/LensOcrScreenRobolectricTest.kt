package com.example

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.model.OcrLayoutMode
import com.example.model.OcrResultData
import com.example.ocr.OcrEngine
import com.example.processing.ImageProcessor
import com.example.ui.CameraOcrViewModel
import com.example.ui.LensOcrScreen
import com.example.ui.theme.LensOcrTheme
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LensOcrScreenRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `captured frame OCR extracts text and copies to clipboard`() {
    val fakeEngine =
      object : OcrEngine {
        override suspend fun recognize(bitmap: Bitmap, layoutMode: OcrLayoutMode): OcrResultData {
          return OcrResultData(
            text = "Printed Sample Text",
            blockCount = 1,
            lineCount = 1,
            wordCount = 3,
            processingTimeMs = 15L,
          )
        }
      }

    val viewModel =
      CameraOcrViewModel(
        ocrEngine = fakeEngine,
        imageProcessor = ImageProcessor(),
        computeDispatcher = Dispatchers.Main.immediate,
      )

    composeTestRule.setContent {
      LensOcrTheme {
        LensOcrScreen(viewModel = viewModel)
      }
    }
    composeTestRule.waitForIdle()

    // Simulate missing camera when permission is granted without hardware
    viewModel.onPermissionResult(granted = true, canRequestAgain = true)
    viewModel.onAvailableCamerasDetected(emptyList())
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("retry_camera_button").assertIsDisplayed()

    // Deliver a captured frame and run OCR via the UI button
    val testBitmap = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888)
    composeTestRule.runOnIdle { viewModel.onFrameCaptured(testBitmap) }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("ocr_button").assertIsEnabled().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("Printed Sample Text").assertIsDisplayed()
    composeTestRule.onNodeWithTag("copy_text_button").assertIsEnabled().performClick()
    composeTestRule.waitForIdle()

    val context = ApplicationProvider.getApplicationContext<Context>()
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    assertEquals("Printed Sample Text", clipboard.primaryClip?.getItemAt(0)?.text?.toString())
  }
}
