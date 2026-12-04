package com.example.ocr

import com.example.model.OcrLayoutMode
import com.example.model.RecognizedBlockInfo
import com.example.model.RecognizedLineInfo

object TextLayoutFormatter {

  fun format(blocks: List<RecognizedBlockInfo>, layoutMode: OcrLayoutMode): String {
    if (blocks.isEmpty()) return ""

    return when (layoutMode) {
      OcrLayoutMode.AUTO_DOCUMENT -> formatAutoDocument(blocks)
      OcrLayoutMode.SINGLE_COLUMN -> formatSingleColumn(blocks)
      OcrLayoutMode.DENSE_MULTI_REGION -> formatMultiRegion(blocks)
    }
  }

  private fun formatAutoDocument(blocks: List<RecognizedBlockInfo>): String {
    val sortedBlocks =
      blocks.sortedWith(
        compareBy<RecognizedBlockInfo>(
          { (it.boundingBox?.top ?: Int.MAX_VALUE) / 24 },
          { it.boundingBox?.left ?: Int.MAX_VALUE },
        )
      )

    return sortedBlocks
      .mapNotNull { block ->
        val linesText =
          if (block.lines.isNotEmpty()) {
            block.lines
              .sortedBy { it.boundingBox?.top ?: Int.MAX_VALUE }
              .map { it.text.trim() }
              .filter { it.isNotEmpty() }
              .joinToString("\n")
          } else {
            block.text.trim()
          }
        linesText.takeIf { it.isNotEmpty() }
      }
      .joinToString("\n\n")
  }

  private fun formatSingleColumn(blocks: List<RecognizedBlockInfo>): String {
    val allLines = mutableListOf<RecognizedLineInfo>()
    blocks.forEach { block ->
      if (block.lines.isNotEmpty()) {
        allLines.addAll(block.lines)
      } else if (block.text.isNotBlank()) {
        allLines.add(RecognizedLineInfo(block.text, block.boundingBox))
      }
    }

    return allLines
      .sortedWith(
        compareBy<RecognizedLineInfo>(
          { it.boundingBox?.top ?: Int.MAX_VALUE },
          { it.boundingBox?.left ?: Int.MAX_VALUE },
        )
      )
      .map { it.text.trim() }
      .filter { it.isNotEmpty() }
      .joinToString("\n")
  }

  private fun formatMultiRegion(blocks: List<RecognizedBlockInfo>): String {
    val sortedBlocks =
      blocks.sortedWith(
        compareBy<RecognizedBlockInfo>(
          { (it.boundingBox?.top ?: Int.MAX_VALUE) / 16 },
          { it.boundingBox?.left ?: Int.MAX_VALUE },
        )
      )

    return sortedBlocks
      .mapIndexedNotNull { index, block ->
        val content =
          if (block.lines.isNotEmpty()) {
            block.lines
              .sortedWith(
                compareBy<RecognizedLineInfo>(
                  { it.boundingBox?.top ?: Int.MAX_VALUE },
                  { it.boundingBox?.left ?: Int.MAX_VALUE },
                )
              )
              .map { it.text.trim() }
              .filter { it.isNotEmpty() }
              .joinToString("\n")
          } else {
            block.text.trim()
          }
        if (content.isEmpty()) {
          null
        } else {
          "[Region ${index + 1}]\n$content"
        }
      }
      .joinToString("\n\n")
  }
}
