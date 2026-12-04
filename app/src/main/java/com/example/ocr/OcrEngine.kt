package com.example.ocr

import android.graphics.Bitmap
import android.graphics.Rect
import com.example.model.OcrLayoutMode
import com.example.model.OcrResultData
import com.example.model.RecognizedBlockInfo
import com.example.model.RecognizedLineInfo
import com.example.model.TextRect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

interface OcrEngine {
  suspend fun recognize(bitmap: Bitmap, layoutMode: OcrLayoutMode): OcrResultData

  fun close() {}
}

class MlKitOcrEngine : OcrEngine {
  private val recognizer: TextRecognizer by lazy {
    TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
  }

  override suspend fun recognize(bitmap: Bitmap, layoutMode: OcrLayoutMode): OcrResultData {
    val startNs = System.nanoTime()
    val image = InputImage.fromBitmap(bitmap, 0)
    val visionText = awaitText(image)

    val blocks =
      visionText.textBlocks.map { block ->
        RecognizedBlockInfo(
          text = block.text,
          boundingBox = block.boundingBox?.toTextRect(),
          lines =
            block.lines.map { line ->
              RecognizedLineInfo(
                text = line.text,
                boundingBox = line.boundingBox?.toTextRect(),
              )
            },
        )
      }

    val formatted = TextLayoutFormatter.format(blocks, layoutMode)
    val lineCount =
      if (formatted.isBlank()) 0 else formatted.lines().count { it.isNotBlank() }
    val wordCount =
      if (formatted.isBlank()) 0
      else formatted.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
    val durationMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

    return OcrResultData(
      text = formatted,
      blockCount = blocks.size,
      lineCount = lineCount,
      wordCount = wordCount,
      processingTimeMs = durationMs,
      blocks = blocks,
    )
  }

  private suspend fun awaitText(image: InputImage): Text =
    suspendCancellableCoroutine { continuation ->
      recognizer
        .process(image)
        .addOnSuccessListener { result ->
          if (continuation.isActive) {
            continuation.resume(result)
          }
        }
        .addOnFailureListener { exception ->
          if (continuation.isActive) {
            continuation.resumeWithException(exception)
          }
        }
    }

  override fun close() {
    runCatching { recognizer.close() }
  }

  private fun Rect.toTextRect(): TextRect = TextRect(left, top, right, bottom)
}
