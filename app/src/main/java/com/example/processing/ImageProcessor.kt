package com.example.processing

import android.graphics.Bitmap
import android.graphics.Matrix
import com.example.model.PreprocessingOptions
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class ProcessedImageResult(
  val bitmap: Bitmap,
  val width: Int,
  val height: Int,
  val durationMs: Long,
)

class ImageProcessor(
  private val maxWorkingDimension: Int = 2048,
) {

  fun process(source: Bitmap, options: PreprocessingOptions): ProcessedImageResult {
    val startNs = System.nanoTime()

    val oriented = rotateIfNeeded(source, options.rotationSteps)
    val scaled = scaleForWorkingBudget(oriented, options.upscaleFactor)
    if (oriented !== source && oriented !== scaled) {
      oriented.recycle()
    }

    val width = scaled.width
    val height = scaled.height
    val count = width * height
    val pixels = IntArray(count)
    scaled.getPixels(pixels, 0, width, 0, 0, width, height)

    processPixels(pixels, width, height, options)

    val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    output.setPixels(pixels, 0, width, 0, 0, width, height)
    if (scaled !== source) {
      scaled.recycle()
    }

    val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
    return ProcessedImageResult(
      bitmap = output,
      width = width,
      height = height,
      durationMs = elapsedMs,
    )
  }

  internal fun processPixels(
    pixels: IntArray,
    width: Int,
    height: Int,
    options: PreprocessingOptions,
  ) {
    val count = width * height
    val useGrayscale = options.grayscale || options.adaptiveThreshold
    val contrast = options.contrast.coerceIn(0.8f, 2.5f)

    if (useGrayscale) {
      val gray = IntArray(count)
      for (i in 0 until count) {
        val c = pixels[i]
        val r = (c ushr 16) and 0xFF
        val g = (c ushr 8) and 0xFF
        val b = c and 0xFF
        val lum = (77 * r + 150 * g + 29 * b) shr 8
        val adjusted = (((lum - 128) * contrast) + 128f).roundToInt().coerceIn(0, 255)
        gray[i] = adjusted
      }

      var working = gray
      if (options.denoise) {
        working = boxDenoiseGray(working, width, height)
      }
      if (options.sharpen) {
        working = sharpenGray(working, width, height)
      }
      if (options.adaptiveThreshold) {
        working = adaptiveThresholdIntegral(working, width, height)
      }

      for (i in 0 until count) {
        val v = working[i]
        pixels[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
      }
    } else if (kotlin.math.abs(contrast - 1.0f) > 0.02f || options.denoise || options.sharpen) {
      val rArr = IntArray(count)
      val gArr = IntArray(count)
      val bArr = IntArray(count)
      for (i in 0 until count) {
        val c = pixels[i]
        rArr[i] = ((((c ushr 16) and 0xFF) - 128) * contrast + 128f).roundToInt().coerceIn(0, 255)
        gArr[i] = ((((c ushr 8) and 0xFF) - 128) * contrast + 128f).roundToInt().coerceIn(0, 255)
        bArr[i] = (((c and 0xFF) - 128) * contrast + 128f).roundToInt().coerceIn(0, 255)
      }
      var rOut = rArr
      var gOut = gArr
      var bOut = bArr
      if (options.denoise) {
        rOut = boxDenoiseGray(rOut, width, height)
        gOut = boxDenoiseGray(gOut, width, height)
        bOut = boxDenoiseGray(bOut, width, height)
      }
      if (options.sharpen) {
        rOut = sharpenGray(rOut, width, height)
        gOut = sharpenGray(gOut, width, height)
        bOut = sharpenGray(bOut, width, height)
      }
      for (i in 0 until count) {
        pixels[i] = (0xFF shl 24) or (rOut[i] shl 16) or (gOut[i] shl 8) or bOut[i]
      }
    }
  }

  private fun rotateIfNeeded(source: Bitmap, rotationSteps: Int): Bitmap {
    val normalized = ((rotationSteps % 4) + 4) % 4
    if (normalized == 0) return source
    val matrix = Matrix().apply { postRotate(normalized * 90f) }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
  }

  private fun scaleForWorkingBudget(source: Bitmap, upscaleFactor: Float): Bitmap {
    val targetScale = upscaleFactor.coerceIn(1.0f, 2.5f)
    val desiredW = (source.width * targetScale).roundToInt()
    val desiredH = (source.height * targetScale).roundToInt()
    val maxDesired = max(desiredW, desiredH)

    val finalScale =
      if (maxDesired > maxWorkingDimension) {
        maxWorkingDimension.toFloat() / max(source.width, source.height).toFloat()
      } else {
        targetScale
      }

    if (kotlin.math.abs(finalScale - 1.0f) < 0.02f) {
      return source
    }
    val outW = (source.width * finalScale).roundToInt().coerceAtLeast(1)
    val outH = (source.height * finalScale).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(source, outW, outH, true)
  }

  private fun boxDenoiseGray(input: IntArray, width: Int, height: Int): IntArray {
    if (width < 3 || height < 3) return input
    val out = input.copyOf()
    for (y in 1 until height - 1) {
      val rowOffset = y * width
      val prevRow = rowOffset - width
      val nextRow = rowOffset + width
      for (x in 1 until width - 1) {
        val sum =
          input[prevRow + x - 1] +
            input[prevRow + x] +
            input[prevRow + x + 1] +
            input[rowOffset + x - 1] +
            input[rowOffset + x] +
            input[rowOffset + x + 1] +
            input[nextRow + x - 1] +
            input[nextRow + x] +
            input[nextRow + x + 1]
        out[rowOffset + x] = sum / 9
      }
    }
    return out
  }

  private fun sharpenGray(input: IntArray, width: Int, height: Int): IntArray {
    if (width < 3 || height < 3) return input
    val out = input.copyOf()
    for (y in 1 until height - 1) {
      val rowOffset = y * width
      val prevRow = rowOffset - width
      val nextRow = rowOffset + width
      for (x in 1 until width - 1) {
        val center = input[rowOffset + x]
        val crisp =
          (5 * center) -
            input[prevRow + x] -
            input[nextRow + x] -
            input[rowOffset + x - 1] -
            input[rowOffset + x + 1]
        val blended = ((center * 45) + (crisp.coerceIn(0, 255) * 55)) / 100
        out[rowOffset + x] = blended.coerceIn(0, 255)
      }
    }
    return out
  }

  private fun adaptiveThresholdIntegral(input: IntArray, width: Int, height: Int): IntArray {
    val integral = LongArray(width * height)
    for (y in 0 until height) {
      var rowSum = 0L
      val rowOffset = y * width
      for (x in 0 until width) {
        rowSum += input[rowOffset + x].toLong()
        val above = if (y > 0) integral[rowOffset - width + x] else 0L
        integral[rowOffset + x] = above + rowSum
      }
    }

    val radius = max(8, min(width, height) / 16)
    val out = IntArray(width * height)

    for (y in 0 until height) {
      val y1 = max(0, y - radius)
      val y2 = min(height - 1, y + radius)
      val rowOffset = y * width
      for (x in 0 until width) {
        val x1 = max(0, x - radius)
        val x2 = min(width - 1, x + radius)
        val areaCount = (x2 - x1 + 1) * (y2 - y1 + 1)

        var sum = integral[y2 * width + x2]
        if (x1 > 0) sum -= integral[y2 * width + (x1 - 1)]
        if (y1 > 0) sum -= integral[(y1 - 1) * width + x2]
        if (x1 > 0 && y1 > 0) sum += integral[(y1 - 1) * width + (x1 - 1)]

        val localMean = sum.toFloat() / areaCount.toFloat()
        val pixel = input[rowOffset + x]
        out[rowOffset + x] =
          if (pixel <= 45 || pixel < (localMean * 0.88f) - 4f) 0 else 255
      }
    }
    return out
  }
}
