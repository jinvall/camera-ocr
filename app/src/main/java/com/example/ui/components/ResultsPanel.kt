package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.OcrStatus
import com.example.ui.CameraOcrUiState
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResultsPanel(
  uiState: CameraOcrUiState,
  onTextChange: (String) -> Unit,
  onCopyText: () -> Unit,
  onSaveTxt: () -> Unit,
  onRerunOcr: () -> Unit,
  onClearText: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier =
      modifier
        .clip(MaterialTheme.shapes.large)
        .border(
          width = 1.dp,
          color = MaterialTheme.colorScheme.outlineVariant,
          shape = MaterialTheme.shapes.large,
        ),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
  ) {
    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.TextFields,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = stringResource(R.string.label_extracted_text),
            style = MaterialTheme.typography.titleMedium,
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          val meta = uiState.lastResultMeta
          if (meta != null && uiState.extractedText.isNotBlank()) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
            ) {
              Text(
                text = "${meta.lineCount}L • ${meta.wordCount}W • ${meta.processingTimeMs}ms",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }

          if (uiState.extractedText.isNotEmpty()) {
            IconButton(
              onClick = onClearText,
              modifier = Modifier.size(36.dp).testTag("clear_text_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Clear,
                contentDescription = stringResource(R.string.action_clear_text),
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      if (uiState.ocrStatus is OcrStatus.Error) {
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.fillMaxWidth().testTag("ocr_error_banner"),
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.ErrorOutline,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = uiState.ocrStatus.message,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Spacer(modifier = Modifier.height(10.dp))

      Box(
        modifier = Modifier.weight(1f).fillMaxWidth(),
      ) {
        if (uiState.extractedText.isEmpty()) {
          EmptyResultsPlaceholder(
            isCaptured = uiState.isCapturedMode,
            isEmptyOcr = uiState.ocrStatus is OcrStatus.Empty,
            modifier = Modifier.align(Alignment.Center),
          )
        } else {
          val scrollState = rememberScrollState()
          BasicTextField(
            value = uiState.extractedText,
            onValueChange = onTextChange,
            textStyle =
              TextStyle(
                fontFamily = MonoFontFamily,
                fontSize = 14.sp,
                lineHeight = 22.sp,
                color = MaterialTheme.colorScheme.onSurface,
              ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier =
              Modifier.fillMaxSize()
                .verticalScroll(scrollState)
                .testTag("extracted_text_field"),
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Spacer(modifier = Modifier.height(10.dp))

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilledTonalButton(
          onClick = onCopyText,
          enabled = uiState.extractedText.isNotBlank(),
          modifier = Modifier.testTag("copy_text_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.ContentCopy,
            contentDescription = stringResource(R.string.cd_copy_text),
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.size(6.dp))
          Text(stringResource(R.string.action_copy))
        }

        Button(
          onClick = onSaveTxt,
          enabled = uiState.extractedText.isNotBlank(),
          modifier = Modifier.testTag("save_txt_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.SaveAlt,
            contentDescription = stringResource(R.string.cd_save_txt),
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.size(6.dp))
          Text(stringResource(R.string.action_save_txt))
        }

        if (uiState.isCapturedMode) {
          OutlinedButton(
            onClick = onRerunOcr,
            enabled = !uiState.isBusy,
            modifier = Modifier.testTag("rerun_ocr_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DocumentScanner,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(stringResource(R.string.action_rerun_ocr))
          }
        }
      }
    }
  }
}

@Composable
private fun EmptyResultsPlaceholder(
  isCaptured: Boolean,
  isEmptyOcr: Boolean,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.padding(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(
      imageVector = Icons.Outlined.DocumentScanner,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
      modifier = Modifier.size(36.dp),
    )
    Text(
      text =
        if (isEmptyOcr) stringResource(R.string.status_ocr_empty)
        else stringResource(R.string.results_empty_title),
      style = MaterialTheme.typography.titleSmall,
      textAlign = TextAlign.Center,
    )
    Text(
      text =
        if (isCaptured) stringResource(R.string.results_captured_hint)
        else stringResource(R.string.results_empty_hint),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}
