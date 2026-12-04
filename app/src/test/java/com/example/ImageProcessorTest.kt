package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.example.model.PreprocessingOptions
import com.example.processing.ImageProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ImageProcessorTest {

  private fun createSyntheticDocumentBitmap(width: Int = 120, height: Int = 80): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(Color.rgb(245, 238, 220)) // Warm paper background
    val paint =
      Paint().apply {
        color = Color.rgb(30, 40, 90) // Dark blue ink bar
        style = Paint.Style.FILL
      }
    canvas.drawRect(24f, 24f, 96f, 52f, paint)
    return bmp
  }

  @Test
  fun `grayscale conversion produces equal RGB channels`() {
    val processor = ImageProcessor()
    val source = createSyntheticDocumentBitmap()
    val result =
      processor.process(
        source,
        PreprocessingOptions(
          grayscale = true,
          adaptiveThreshold = false,
          contrast = 1.0f,
          sharpen = false,
          denoise = false,
        ),
      )

    val pixel = result.bitmap.getPixel(5, 5)
    val r = Color.red(pixel)
    val g = Color.green(pixel)
    val b = Color.blue(pixel)
    assertEquals(r, g)
    assertEquals(g, b)
  }

  @Test
  fun `adaptive threshold separates dark ink from light paper`() {
    val processor = ImageProcessor()
    val source = createSyntheticDocumentBitmap()
    val result =
      processor.process(
        source,
        PreprocessingOptions(
          grayscale = true,
          adaptiveThreshold = true,
          contrast = 1.3f,
          sharpen = false,
          denoise = false,
        ),
      )

    val paperPixel = result.bitmap.getPixel(5, 5)
    val inkPixel = result.bitmap.getPixel(50, 38)
    assertEquals(255, Color.red(paperPixel))
    assertEquals(0, Color.red(inkPixel))
  }

  @Test
  fun `rotation 90 degrees swaps width and height`() {
    val processor = ImageProcessor()
    val source = createSyntheticDocumentBitmap(width = 120, height = 80)
    val result =
      processor.process(
        source,
        PreprocessingOptions(
          rotationSteps = 1,
          grayscale = false,
          sharpen = false,
          contrast = 1.0f,
        ),
      )

    assertEquals(80, result.width)
    assertEquals(120, result.height)
  }

  @Test
  fun `upscale 2x doubles dimensions within working budget`() {
    val processor = ImageProcessor(maxWorkingDimension = 2048)
    val source = createSyntheticDocumentBitmap(width = 120, height = 80)
    val result =
      processor.process(
        source,
        PreprocessingOptions(
          upscaleFactor = 2.0f,
          grayscale = false,
          sharpen = false,
          contrast = 1.0f,
        ),
      )

    assertEquals(240, result.width)
    assertEquals(160, result.height)
    assertTrue(result.durationMs >= 1L)
  }
}
