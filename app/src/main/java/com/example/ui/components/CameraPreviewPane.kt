package com.example.ui.components

import android.graphics.Bitmap
import android.view.MotionEvent
import androidx.camera.core.Camera
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.camera.CameraHelper
import com.example.model.CameraLensOption
import com.example.model.CameraStatus
import com.example.ui.CameraOcrUiState
import java.util.concurrent.Executors

class CameraCaptureController {
  internal var imageCapture: ImageCapture? = null
  internal var camera: Camera? = null
  private val captureExecutor = Executors.newSingleThreadExecutor()

  fun captureFrame(
    onStarted: () -> Unit,
    onCaptured: (Bitmap) -> Unit,
    onError: (String) -> Unit,
  ) {
    val capture = imageCapture
    if (capture == null) {
      onError("Camera is not ready yet")
      return
    }
    onStarted()
    capture.takePicture(
      captureExecutor,
      object : ImageCapture.OnImageCapturedCallback() {
        override fun onCaptureSuccess(image: ImageProxy) {
          try {
            val upright = CameraHelper.imageProxyToUprightBitmap(image)
            onCaptured(upright)
          } catch (e: Exception) {
            onError(e.message ?: "Failed to decode captured frame")
          } finally {
            image.close()
          }
        }

        override fun onError(exception: ImageCaptureException) {
          onError(exception.message ?: "Image capture error")
        }
      },
    )
  }

  fun shutdown() {
    captureExecutor.shutdown()
  }
}

@Composable
fun CameraPreviewPane(
  uiState: CameraOcrUiState,
  captureController: CameraCaptureController,
  onRequestPermission: () -> Unit,
  onOpenSettings: () -> Unit,
  onRetryCamera: () -> Unit,
  onCameraBound: (hasFlash: Boolean, lensLabel: String) -> Unit,
  onCameraBindError: (String) -> Unit,
  onToggleProcessedPreview: (Boolean) -> Unit,
  onRotate90: () -> Unit,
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
    tonalElevation = 2.dp,
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      when {
        uiState.capturedOriginalBitmap != null -> {
          CapturedFrameViewer(
            originalBitmap = uiState.capturedOriginalBitmap,
            processedBitmap = uiState.processedBitmap,
            showProcessed = uiState.showProcessedPreview,
            onToggleProcessedPreview = onToggleProcessedPreview,
            onRotate90 = onRotate90,
          )
        }
        !uiState.hasCameraPermission -> {
          PermissionPromptCard(
            permanentlyDenied = uiState.permissionDeniedPermanently,
            onRequestPermission = onRequestPermission,
            onOpenSettings = onOpenSettings,
          )
        }
        uiState.cameraStatus is CameraStatus.NoCameraAvailable -> {
          NoCameraCard(
            title = stringResource(R.string.no_camera_title),
            body = stringResource(R.string.no_camera_body),
            onRetry = onRetryCamera,
          )
        }
        uiState.cameraStatus is CameraStatus.Error -> {
          NoCameraCard(
            title = stringResource(R.string.status_camera_unavailable),
            body = uiState.cameraStatus.message,
            onRetry = onRetryCamera,
          )
        }
        else -> {
          LiveCameraViewfinder(
            selectedCamera = uiState.selectedCamera,
            flashEnabled = uiState.flashEnabled,
            captureController = captureController,
            onCameraBound = onCameraBound,
            onCameraBindError = onCameraBindError,
          )
        }
      }

      AnimatedVisibility(
        visible = uiState.isBusy,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.Center),
      ) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
          tonalElevation = 6.dp,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
            Text(
              text = stringResource(R.string.status_ocr_preprocessing),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LiveCameraViewfinder(
  selectedCamera: CameraLensOption?,
  flashEnabled: Boolean,
  captureController: CameraCaptureController,
  onCameraBound: (hasFlash: Boolean, lensLabel: String) -> Unit,
  onCameraBindError: (String) -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val previewView = remember {
    PreviewView(context).apply {
      implementationMode = PreviewView.ImplementationMode.COMPATIBLE
      scaleType = PreviewView.ScaleType.FILL_CENTER
    }
  }
  var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }

  LaunchedEffect(captureController.camera, flashEnabled) {
    val cam = captureController.camera
    if (cam != null && cam.cameraInfo.hasFlashUnit()) {
      cam.cameraControl.enableTorch(flashEnabled)
    }
  }

  DisposableEffect(lifecycleOwner, selectedCamera) {
    val providerFuture = ProcessCameraProvider.getInstance(context)
    val mainExecutor = ContextCompat.getMainExecutor(context)
    var disposed = false

    providerFuture.addListener(
      {
        if (disposed) return@addListener
        try {
          val provider = providerFuture.get()
          cameraProvider = provider

          val selector = CameraHelper.buildCameraSelector(selectedCamera)
          if (!provider.hasCamera(selector)) {
            onCameraBindError("Selected camera lens is not available on this device.")
            return@addListener
          }

          val preview =
            Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
          val imageCapture =
            ImageCapture.Builder()
              .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
              .build()

          provider.unbindAll()
          val camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
          captureController.camera = camera
          captureController.imageCapture = imageCapture

          previewView.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_UP) {
              val factory = previewView.meteringPointFactory
              val point = factory.createPoint(event.x, event.y)
              val action = FocusMeteringAction.Builder(point).build()
              camera.cameraControl.startFocusAndMetering(action)
            }
            true
          }

          onCameraBound(
            camera.cameraInfo.hasFlashUnit(),
            selectedCamera?.label ?: "Back Camera",
          )
        } catch (e: Exception) {
          onCameraBindError(e.message ?: "Unable to start camera preview")
        }
      },
      mainExecutor,
    )

    onDispose {
      disposed = true
      captureController.camera = null
      captureController.imageCapture = null
      cameraProvider?.unbindAll()
    }
  }

  Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
    AndroidView(
      factory = { previewView },
      modifier = Modifier.fillMaxSize().testTag("live_camera_preview"),
    )

    ViewfinderReticleOverlay(
      accentColor = MaterialTheme.colorScheme.primary,
      modifier = Modifier.fillMaxSize().padding(28.dp),
    )

    Surface(
      modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
      shape = RoundedCornerShape(999.dp),
      color = Color.Black.copy(alpha = 0.56f),
    ) {
      Text(
        text = stringResource(R.string.label_live_preview),
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      )
    }
  }
}

@Composable
private fun ViewfinderReticleOverlay(
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val bracketLen = 28.dp.toPx()
    val stroke = 3.dp.toPx()
    val w = size.width
    val h = size.height

    // Top-left
    drawLine(accentColor, Offset(0f, 0f), Offset(bracketLen, 0f), stroke, StrokeCap.Round)
    drawLine(accentColor, Offset(0f, 0f), Offset(0f, bracketLen), stroke, StrokeCap.Round)
    // Top-right
    drawLine(accentColor, Offset(w, 0f), Offset(w - bracketLen, 0f), stroke, StrokeCap.Round)
    drawLine(accentColor, Offset(w, 0f), Offset(w, bracketLen), stroke, StrokeCap.Round)
    // Bottom-left
    drawLine(accentColor, Offset(0f, h), Offset(bracketLen, h), stroke, StrokeCap.Round)
    drawLine(accentColor, Offset(0f, h), Offset(0f, h - bracketLen), stroke, StrokeCap.Round)
    // Bottom-right
    drawLine(accentColor, Offset(w, h), Offset(w - bracketLen, h), stroke, StrokeCap.Round)
    drawLine(accentColor, Offset(w, h), Offset(w, h - bracketLen), stroke, StrokeCap.Round)
  }
}

@Composable
private fun CapturedFrameViewer(
  originalBitmap: Bitmap,
  processedBitmap: Bitmap?,
  showProcessed: Boolean,
  onToggleProcessedPreview: (Boolean) -> Unit,
  onRotate90: () -> Unit,
) {
  val displayBitmap =
    if (showProcessed && processedBitmap != null) processedBitmap else originalBitmap
  val imageBitmap = remember(displayBitmap) { displayBitmap.asImageBitmap() }

  Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)) {
    Image(
      bitmap = imageBitmap,
      contentDescription = stringResource(R.string.cd_captured_preview),
      contentScale = ContentScale.Fit,
      modifier = Modifier.fillMaxSize().padding(8.dp).testTag("captured_frame_image"),
    )

    Row(
      modifier = Modifier.align(Alignment.TopStart).fillMaxWidth().padding(12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = showProcessed,
          onClick = { onToggleProcessedPreview(true) },
          label = { Text(stringResource(R.string.view_processed)) },
          colors =
            FilterChipDefaults.filterChipColors(
              containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            ),
          modifier = Modifier.testTag("toggle_processed_chip"),
        )
        FilterChip(
          selected = !showProcessed,
          onClick = { onToggleProcessedPreview(false) },
          label = { Text(stringResource(R.string.view_original)) },
          colors =
            FilterChipDefaults.filterChipColors(
              containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            ),
          modifier = Modifier.testTag("toggle_original_chip"),
        )
      }

      Surface(
        onClick = onRotate90,
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        tonalElevation = 2.dp,
        modifier = Modifier.testTag("rotate_frame_button"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.RotateRight,
            contentDescription = stringResource(R.string.cd_rotate_image),
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = stringResource(R.string.action_rotate),
            style = MaterialTheme.typography.labelMedium,
          )
        }
      }
    }
  }
}

@Composable
private fun PermissionPromptCard(
  permanentlyDenied: Boolean,
  onRequestPermission: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxSize().padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_camera_hero_1796370342112),
      contentDescription = stringResource(R.string.cd_hero_illustration),
      contentScale = ContentScale.Crop,
      modifier =
        Modifier.widthIn(max = 260.dp)
          .height(170.dp)
          .clip(MaterialTheme.shapes.medium),
    )
    Spacer(modifier = Modifier.height(20.dp))
    Text(
      text = stringResource(R.string.permission_title),
      style = MaterialTheme.typography.titleLarge,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text =
        if (permanentlyDenied) stringResource(R.string.permission_denied_banner)
        else stringResource(R.string.permission_body),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.widthIn(max = 360.dp),
    )
    Spacer(modifier = Modifier.height(20.dp))
    if (permanentlyDenied) {
      Button(
        onClick = onOpenSettings,
        modifier = Modifier.testTag("open_settings_button"),
      ) {
        Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.size(8.dp))
        Text(stringResource(R.string.permission_settings_button))
      }
    } else {
      Button(
        onClick = onRequestPermission,
        modifier = Modifier.testTag("enable_camera_button"),
      ) {
        Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.size(8.dp))
        Text(stringResource(R.string.permission_grant_button))
      }
    }
  }
}

@Composable
private fun NoCameraCard(
  title: String,
  body: String,
  onRetry: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxSize().padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = MaterialTheme.colorScheme.errorContainer,
      modifier = Modifier.size(64.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Outlined.NoPhotography,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onErrorContainer,
          modifier = Modifier.size(32.dp),
        )
      }
    }
    Spacer(modifier = Modifier.height(16.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.titleLarge,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = body,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.widthIn(max = 360.dp),
    )
    Spacer(modifier = Modifier.height(20.dp))
    OutlinedButton(
      onClick = onRetry,
      modifier = Modifier.testTag("retry_camera_button"),
    ) {
      Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.size(8.dp))
      Text(stringResource(R.string.retry_camera_button))
    }
  }
}
