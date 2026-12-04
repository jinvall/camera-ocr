package com.example

import com.example.model.OcrLayoutMode
import com.example.model.RecognizedBlockInfo
import com.example.model.RecognizedLineInfo
import com.example.model.TextRect
import com.example.ocr.TextLayoutFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class TextLayoutFormatterTest {

  private val sampleBlocks =
    listOf(
      RecognizedBlockInfo(
        text = "Second paragraph",
        boundingBox = TextRect(10, 140, 200, 180),
        lines =
          listOf(
            RecognizedLineInfo("Second paragraph", TextRect(10, 140, 200, 160)),
            RecognizedLineInfo("continues here.", TextRect(10, 162, 180, 180)),
          ),
      ),
      RecognizedBlockInfo(
        text = "First title",
        boundingBox = TextRect(10, 20, 200, 50),
        lines = listOf(RecognizedLineInfo("First title", TextRect(10, 20, 200, 50))),
      ),
    )

  @Test
  fun `auto document sorts top to bottom and keeps paragraph breaks`() {
    val formatted = TextLayoutFormatter.format(sampleBlocks, OcrLayoutMode.AUTO_DOCUMENT)
    assertEquals("First title\n\nSecond paragraph\ncontinues here.", formatted)
  }

  @Test
  fun `single column joins lines with single newlines in vertical order`() {
    val formatted = TextLayoutFormatter.format(sampleBlocks, OcrLayoutMode.SINGLE_COLUMN)
    assertEquals("First title\nSecond paragraph\ncontinues here.", formatted)
  }

  @Test
  fun `multi region labels distinct regions`() {
    val formatted = TextLayoutFormatter.format(sampleBlocks, OcrLayoutMode.DENSE_MULTI_REGION)
    assertEquals(
      "[Region 1]\nFirst title\n\n[Region 2]\nSecond paragraph\ncontinues here.",
      formatted,
    )
  }
}
