package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.OcrLayoutMode
import com.example.model.PreprocessingOptions
import com.example.model.PreprocessingPreset
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PreprocessingSheet(
  options: PreprocessingOptions,
  activePreset: PreprocessingPreset?,
  isCapturedMode: Boolean,
  onSelectPreset: (PreprocessingPreset) -> Unit,
  onUpdateOptions: ((PreprocessingOptions) -> PreprocessingOptions) -> Unit,
  onRunOcrNow: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = stringResource(R.string.sheet_preprocessing_title),
        style = MaterialTheme.typography.titleLarge,
      )

      Text(
        text = stringResource(R.string.preset_label),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        PreprocessingPreset.entries.forEach { preset ->
          FilterChip(
            selected = activePreset == preset,
            onClick = { onSelectPreset(preset) },
            label = { Text(preset.label) },
            modifier = Modifier.testTag("preset_${preset.name.lowercase()}"),
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      OptionToggleRow(
        label = stringResource(R.string.option_grayscale),
        checked = options.grayscale || options.adaptiveThreshold,
        onCheckedChange = { checked ->
          onUpdateOptions {
            it.copy(
              grayscale = checked,
              adaptiveThreshold = if (!checked) false else it.adaptiveThreshold,
            )
          }
        },
        tag = "switch_grayscale",
      )

      OptionToggleRow(
        label = stringResource(R.string.option_adaptive_threshold),
        checked = options.adaptiveThreshold,
        onCheckedChange = { checked ->
          onUpdateOptions {
            it.copy(
              adaptiveThreshold = checked,
              grayscale = if (checked) true else it.grayscale,
            )
          }
        },
        tag = "switch_adaptive_threshold",
      )

      OptionToggleRow(
        label = stringResource(R.string.option_denoise),
        checked = options.denoise,
        onCheckedChange = { checked -> onUpdateOptions { it.copy(denoise = checked) } },
        tag = "switch_denoise",
      )

      OptionToggleRow(
        label = stringResource(R.string.option_sharpen),
        checked = options.sharpen,
        onCheckedChange = { checked -> onUpdateOptions { it.copy(sharpen = checked) } },
        tag = "switch_sharpen",
      )

      Column {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = stringResource(R.string.option_contrast),
            style = MaterialTheme.typography.bodyLarge,
          )
          Text(
            text = "${((options.contrast * 100).roundToInt() / 100f)}x",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        Slider(
          value = options.contrast,
          onValueChange = { value -> onUpdateOptions { it.copy(contrast = value) } },
          valueRange = 1.0f..2.2f,
          modifier = Modifier.testTag("slider_contrast"),
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = stringResource(R.string.option_upscale),
          style = MaterialTheme.typography.bodyLarge,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(1.0f to "1.0x", 1.5f to "1.5x", 2.0f to "2.0x").forEach { (factor, label) ->
            FilterChip(
              selected = kotlin.math.abs(options.upscaleFactor - factor) < 0.05f,
              onClick = { onUpdateOptions { it.copy(upscaleFactor = factor) } },
              label = { Text(label) },
              modifier = Modifier.testTag("upscale_$label"),
            )
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = stringResource(R.string.option_layout_mode),
          style = MaterialTheme.typography.bodyLarge,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OcrLayoutMode.entries.forEach { mode ->
            FilterChip(
              selected = options.layoutMode == mode,
              onClick = { onUpdateOptions { it.copy(layoutMode = mode) } },
              label = { Text(mode.label) },
              modifier = Modifier.testTag("layout_${mode.name.lowercase()}"),
            )
          }
        }
        Text(
          text = options.layoutMode.description,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      OptionToggleRow(
        label = stringResource(R.string.option_auto_ocr),
        checked = options.autoOcrOnCapture,
        onCheckedChange = { checked -> onUpdateOptions { it.copy(autoOcrOnCapture = checked) } },
        tag = "switch_auto_ocr",
      )

      if (isCapturedMode) {
        Spacer(modifier = Modifier.height(4.dp))
        Button(
          onClick = {
            onDismiss()
            onRunOcrNow()
          },
          modifier = Modifier.fillMaxWidth().testTag("sheet_apply_rerun_ocr"),
        ) {
          Text(stringResource(R.string.action_rerun_ocr))
        }
      }
    }
  }
}

@Composable
private fun OptionToggleRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  tag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(text = label, style = MaterialTheme.typography.bodyLarge)
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(tag),
    )
  }
}
