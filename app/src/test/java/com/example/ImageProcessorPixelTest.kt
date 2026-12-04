package com.example

import com.example.model.PreprocessingOptions
import com.example.processing.ImageProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageProcessorPixelTest {

  private fun argb(r: Int, g: Int, b: Int): Int =
    (0xFF shl 24) or ((r and 0xFF) shl 16) or ((g and 0xFF) shl 8) or (b and 0xFF)

  @Test
  fun `grayscale conversion produces equal RGB channels`() {
    val width = 10
    val height = 10
    val pixels = IntArray(width * height) { argb(200, 100, 40) }

    ImageProcessor().processPixels(
      pixels,
      width,
      height,
      PreprocessingOptions(
        grayscale = true,
        adaptiveThreshold = false,
        contrast = 1.0f,
        denoise = false,
        sharpen = false,
      ),
    )

    val c = pixels[0]
    val r = (c ushr 16) and 0xFF
    val g = (c ushr 8) and 0xFF
    val b = c and 0xFF
    assertEquals(r, g)
    assertEquals(g, b)
  }

  @Test
  fun `adaptive threshold binarizes dark ink inside light paper region`() {
    val width = 48
    val height = 48
    val pixels = IntArray(width * height) { argb(242, 238, 225) }
    for (y in 16..30) {
      for (x in 16..30) {
        pixels[y * width + x] = argb(28, 32, 45)
      }
    }

    ImageProcessor().processPixels(
      pixels,
      width,
      height,
      PreprocessingOptions(
        grayscale = true,
        adaptiveThreshold = true,
        contrast = 1.3f,
        denoise = false,
        sharpen = false,
      ),
    )

    val paperChannel = (pixels[2 * width + 2] ushr 16) and 0xFF
    val inkChannel = (pixels[23 * width + 23] ushr 16) and 0xFF
    assertEquals(255, paperChannel)
    assertEquals(0, inkChannel)
  }

  @Test
  fun `denoise reduces isolated single-pixel spike`() {
    val width = 9
    val height = 9
    val pixels = IntArray(width * height) { argb(200, 200, 200) }
    pixels[4 * width + 4] = argb(20, 20, 20)

    ImageProcessor().processPixels(
      pixels,
      width,
      height,
      PreprocessingOptions(
        grayscale = true,
        adaptiveThreshold = false,
        contrast = 1.0f,
        denoise = true,
        sharpen = false,
      ),
    )

    val smoothedCenter = (pixels[4 * width + 4] ushr 16) and 0xFF
    assertTrue(smoothedCenter > 150)
  }
}
