package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.camera.CameraHelper
import com.example.model.CameraStatus
import com.example.model.OcrStatus
import com.example.ui.components.CameraCaptureController
import com.example.ui.components.CameraPreviewPane
import com.example.ui.components.PreprocessingSheet
import com.example.ui.components.ResultsPanel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LensOcrScreen(
  viewModel: CameraOcrViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val captureController = remember { CameraCaptureController() }

  DisposableEffect(Unit) {
    onDispose { captureController.shutdown() }
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      val activity = context as? Activity
      val canRequestAgain =
        if (activity != null) {
          ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
        } else {
          true
        }
      viewModel.onPermissionResult(granted = granted, canRequestAgain = canRequestAgain)
      if (granted) {
        viewModel.onAvailableCamerasDetected(CameraHelper.detectAvailableCameras(context))
      }
    }

  val saveTxtLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
      if (uri != null) {
        val textToSave = uiState.extractedText
        scope.launch {
          val ok =
            withContext(Dispatchers.IO) {
              runCatching {
                  context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(textToSave.toByteArray(Charsets.UTF_8))
                  } != null
                }
                .getOrDefault(false)
            }
          val msg =
            if (ok) {
              context.getString(R.string.snackbar_saved_fmt, "TXT document")
            } else {
              context.getString(R.string.snackbar_save_failed)
            }
          snackbarHostState.showSnackbar(msg)
        }
      }
    }

  LaunchedEffect(Unit) {
    val cameras = CameraHelper.detectAvailableCameras(context)
    viewModel.onAvailableCamerasDetected(cameras)

    val granted =
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED
    if (granted) {
      viewModel.onPermissionResult(granted = true, canRequestAgain = true)
    } else {
      permissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  val triggerCapture = {
    captureController.captureFrame(
      onStarted = { viewModel.onCaptureStarted() },
      onCaptured = { bitmap -> viewModel.onFrameCaptured(bitmap) },
      onError = { message -> viewModel.onCaptureFailed(message) },
    )
  }

  val copyExtractedText = {
    val text = uiState.extractedText
    if (text.isBlank()) {
      scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.snackbar_nothing_to_copy)) }
    } else {
      val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
      clipboard.setPrimaryClip(ClipData.newPlainText("LensOCR Extracted Text", text))
      scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.snackbar_copied)) }
    }
  }

  val saveExtractedTxt = {
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    saveTxtLauncher.launch("lensocr_$stamp.txt")
  }

  Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      TopAppBar(
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
          ),
        title = {
          Column {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.titleLarge,
            )
            Text(
              text = stringResource(R.string.tagline_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        },
        actions = {
          if (uiState.hasFlashUnit && !uiState.isCapturedMode) {
            IconButton(
              onClick = { viewModel.toggleFlash() },
              modifier = Modifier.testTag("flash_toggle_button"),
            ) {
              Icon(
                imageVector =
                  if (uiState.flashEnabled) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                contentDescription = stringResource(R.string.cd_toggle_flash),
                tint =
                  if (uiState.flashEnabled) MaterialTheme.colorScheme.tertiary
                  else MaterialTheme.colorScheme.onSurface,
              )
            }
          }

          if (uiState.availableCameras.size > 1 && !uiState.isCapturedMode) {
            IconButton(
              onClick = { viewModel.switchCamera() },
              modifier = Modifier.testTag("switch_camera_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Cameraswitch,
                contentDescription = stringResource(R.string.cd_switch_camera),
              )
            }
          }

          FilledTonalIconButton(
            onClick = { viewModel.setPreprocessingSheetOpen(true) },
            modifier = Modifier.padding(end = 8.dp).testTag("open_preprocessing_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Tune,
              contentDescription = stringResource(R.string.cd_preprocessing_settings),
            )
          }
        },
      )
    },
    bottomBar = {
      StatusFooterBar(
        cameraStatus = uiState.cameraStatus,
        ocrStatus = uiState.ocrStatus,
      )
    },
  ) { innerPadding ->
    BoxWithConstraints(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
      val isWideLayout = maxWidth >= 720.dp

      if (isWideLayout) {
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          CameraPreviewPane(
            uiState = uiState,
            captureController = captureController,
            onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onOpenSettings = { openAppSettings(context) },
            onRetryCamera = {
              viewModel.onAvailableCamerasDetected(CameraHelper.detectAvailableCameras(context))
            },
            onCameraBound = viewModel::onCameraBound,
            onCameraBindError = viewModel::onCameraBindError,
            onToggleProcessedPreview = viewModel::setShowProcessedPreview,
            onRotate90 = viewModel::rotateCaptured90,
            modifier = Modifier.weight(1.1f).fillMaxHeight(),
          )

          CenterControlRail(
            uiState = uiState,
            onCapture = triggerCapture,
            onRunOcr = viewModel::runOcr,
            onRetake = viewModel::retake,
            onOpenSettings = { viewModel.setPreprocessingSheetOpen(true) },
            modifier = Modifier.width(136.dp).fillMaxHeight(),
          )

          ResultsPanel(
            uiState = uiState,
            onTextChange = viewModel::updateExtractedText,
            onCopyText = { copyExtractedText() },
            onSaveTxt = { saveExtractedTxt() },
            onRerunOcr = viewModel::runOcr,
            onClearText = viewModel::clearExtractedText,
            modifier = Modifier.weight(1f).fillMaxHeight(),
          )
        }
      } else {
        Column(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          CameraPreviewPane(
            uiState = uiState,
            captureController = captureController,
            onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onOpenSettings = { openAppSettings(context) },
            onRetryCamera = {
              viewModel.onAvailableCamerasDetected(CameraHelper.detectAvailableCameras(context))
            },
            onCameraBound = viewModel::onCameraBound,
            onCameraBindError = viewModel::onCameraBindError,
            onToggleProcessedPreview = viewModel::setShowProcessedPreview,
            onRotate90 = viewModel::rotateCaptured90,
            modifier = Modifier.fillMaxWidth().weight(1.05f),
          )

          CompactActionStrip(
            uiState = uiState,
            onCapture = triggerCapture,
            onRunOcr = viewModel::runOcr,
            onRetake = viewModel::retake,
            onOpenSettings = { viewModel.setPreprocessingSheetOpen(true) },
          )

          ResultsPanel(
            uiState = uiState,
            onTextChange = viewModel::updateExtractedText,
            onCopyText = { copyExtractedText() },
            onSaveTxt = { saveExtractedTxt() },
            onRerunOcr = viewModel::runOcr,
            onClearText = viewModel::clearExtractedText,
            modifier = Modifier.fillMaxWidth().weight(0.95f),
          )
        }
      }
    }
  }

  if (uiState.isPreprocessingSheetOpen) {
    PreprocessingSheet(
      options = uiState.preprocessingOptions,
      activePreset = uiState.activePreset,
      isCapturedMode = uiState.isCapturedMode,
      onSelectPreset = viewModel::applyPreset,
      onUpdateOptions = viewModel::updatePreprocessingOptions,
      onRunOcrNow = viewModel::runOcr,
      onDismiss = { viewModel.setPreprocessingSheetOpen(false) },
    )
  }
}

@Composable
private fun CompactActionStrip(
  uiState: CameraOcrUiState,
  onCapture: () -> Unit,
  onRunOcr: () -> Unit,
  onRetake: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (!uiState.isCapturedMode) {
      Button(
        onClick = onCapture,
        enabled = uiState.cameraStatus is CameraStatus.Ready && !uiState.isBusy,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        modifier =
          Modifier.weight(1f)
            .semantics(mergeDescendants = true) {}
            .testTag("capture_button"),
      ) {
        Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.action_capture))
      }

      FilledTonalButton(
        onClick = onOpenSettings,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        modifier = Modifier.testTag("compact_tune_button"),
      ) {
        Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(stringResource(R.string.action_tune))
      }
    } else {
      Button(
        onClick = onRunOcr,
        enabled = !uiState.isBusy,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
          ),
        modifier =
          Modifier.weight(1.2f)
            .semantics(mergeDescendants = true) {}
            .testTag("ocr_button"),
      ) {
        Icon(
          Icons.Outlined.DocumentScanner,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.action_run_ocr))
      }

      OutlinedButton(
        onClick = onRetake,
        enabled = !uiState.isBusy,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        modifier =
          Modifier.weight(0.9f)
            .semantics(mergeDescendants = true) {}
            .testTag("retake_button"),
      ) {
        Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(stringResource(R.string.action_retake))
      }
    }
  }
}

@Composable
private fun CenterControlRail(
  uiState: CameraOcrUiState,
  onCapture: () -> Unit,
  onRunOcr: () -> Unit,
  onRetake: () -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(10.dp),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Button(
        onClick = onCapture,
        enabled =
          !uiState.isCapturedMode && uiState.cameraStatus is CameraStatus.Ready && !uiState.isBusy,
        modifier =
          Modifier.fillMaxWidth()
            .height(52.dp)
            .semantics(mergeDescendants = true) {}
            .testTag("capture_button"),
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(20.dp))
          Text(stringResource(R.string.action_capture), style = MaterialTheme.typography.labelMedium)
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Button(
        onClick = onRunOcr,
        enabled = uiState.isCapturedMode && !uiState.isBusy,
        modifier =
          Modifier.fillMaxWidth()
            .height(52.dp)
            .semantics(mergeDescendants = true) {}
            .testTag("ocr_button"),
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(
            Icons.Outlined.DocumentScanner,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Text(stringResource(R.string.action_run_ocr), style = MaterialTheme.typography.labelMedium)
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      OutlinedButton(
        onClick = onRetake,
        enabled = uiState.isCapturedMode && !uiState.isBusy,
        modifier =
          Modifier.fillMaxWidth()
            .height(48.dp)
            .semantics(mergeDescendants = true) {}
            .testTag("retake_button"),
      ) {
        Text(stringResource(R.string.action_retake))
      }

      Spacer(modifier = Modifier.height(12.dp))

      FilledTonalButton(
        onClick = onOpenSettings,
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("rail_tune_button"),
      ) {
        Text(stringResource(R.string.action_tune))
      }
    }
  }
}

@Composable
private fun StatusFooterBar(
  cameraStatus: CameraStatus,
  ocrStatus: OcrStatus,
) {
  val cameraLabel =
    when (cameraStatus) {
      is CameraStatus.Initializing -> stringResource(R.string.status_camera_initializing)
      is CameraStatus.PermissionRequired ->
        stringResource(R.string.status_camera_permission_needed)
      is CameraStatus.PermissionDenied -> stringResource(R.string.status_camera_permission_needed)
      is CameraStatus.NoCameraAvailable -> stringResource(R.string.status_camera_unavailable)
      is CameraStatus.Error -> stringResource(R.string.status_camera_unavailable)
      is CameraStatus.Ready ->
        stringResource(
          R.string.status_camera_ready_fmt,
          cameraStatus.activeLensLabel,
          cameraStatus.availableCameraCount,
        )
    }

  val cameraOk = cameraStatus is CameraStatus.Ready

  val ocrLabel =
    when (ocrStatus) {
      is OcrStatus.Idle -> stringResource(R.string.status_ocr_idle)
      is OcrStatus.Capturing -> stringResource(R.string.status_ocr_capturing)
      is OcrStatus.Preprocessing -> stringResource(R.string.status_ocr_preprocessing)
      is OcrStatus.Recognizing -> stringResource(R.string.status_ocr_recognizing)
      is OcrStatus.Success ->
        stringResource(R.string.status_ocr_done_fmt, ocrStatus.lineCount, ocrStatus.blockCount)
      is OcrStatus.Empty -> stringResource(R.string.status_ocr_empty)
      is OcrStatus.Error ->
        "${stringResource(R.string.status_ocr_error_prefix)}: ${ocrStatus.message}"
    }

  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
    tonalElevation = 2.dp,
    modifier = Modifier.fillMaxWidth().testTag("status_footer_bar"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Box(
          modifier =
            Modifier.size(8.dp)
              .clip(CircleShape)
              .background(
                if (cameraOk) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.error,
              ),
        )
        Text(
          text = cameraLabel,
          style = MaterialTheme.typography.labelSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.testTag("camera_status_text"),
        )
      }

      Spacer(modifier = Modifier.width(12.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (
          ocrStatus is OcrStatus.Capturing ||
            ocrStatus is OcrStatus.Preprocessing ||
            ocrStatus is OcrStatus.Recognizing
        ) {
          CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
        }
        Surface(
          shape = RoundedCornerShape(6.dp),
          color =
            when (ocrStatus) {
              is OcrStatus.Error -> MaterialTheme.colorScheme.errorContainer
              is OcrStatus.Success -> MaterialTheme.colorScheme.primaryContainer
              else -> MaterialTheme.colorScheme.surface
            },
        ) {
          Text(
            text = ocrLabel,
            style = MaterialTheme.typography.labelSmall,
            color =
              when (ocrStatus) {
                is OcrStatus.Error -> MaterialTheme.colorScheme.onErrorContainer
                is OcrStatus.Success -> MaterialTheme.colorScheme.onPrimaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
              },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
              Modifier.padding(horizontal = 8.dp, vertical = 3.dp).testTag("ocr_status_text"),
          )
        }
      }
    }
  }
}

private fun openAppSettings(context: Context) {
  val intent =
    Intent(
      Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
      Uri.fromParts("package", context.packageName, null),
    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
  context.startActivity(intent)
}
