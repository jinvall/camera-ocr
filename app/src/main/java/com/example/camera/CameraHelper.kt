package com.example.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageProxy
import com.example.model.CameraLensOption
import kotlin.math.max
import kotlin.math.roundToInt

object CameraHelper {

  fun detectAvailableCameras(context: Context): List<CameraLensOption> {
    val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return emptyList()
    return try {
      var backIndex = 0
      var frontIndex = 0
      var externalIndex = 0
      manager.cameraIdList.mapNotNull { id ->
        val characteristics = manager.getCameraCharacteristics(id)
        val facing = characteristics.get(CameraCharacteristics.LENS_FACING)
        when (facing) {
          CameraCharacteristics.LENS_FACING_BACK -> {
            backIndex += 1
            val suffix = if (backIndex > 1) " $backIndex" else ""
            CameraLensOption(
              id = id,
              label = "Back Camera$suffix",
              isFrontFacing = false,
            )
          }
          CameraCharacteristics.LENS_FACING_FRONT -> {
            frontIndex += 1
            val suffix = if (frontIndex > 1) " $frontIndex" else ""
            CameraLensOption(
              id = id,
              label = "Front Camera$suffix",
              isFrontFacing = true,
            )
          }
          CameraCharacteristics.LENS_FACING_EXTERNAL -> {
            externalIndex += 1
            CameraLensOption(
              id = id,
              label = "External Camera $externalIndex",
              isFrontFacing = false,
            )
          }
          else -> null
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun buildCameraSelector(option: CameraLensOption?): CameraSelector {
    if (option == null) return CameraSelector.DEFAULT_BACK_CAMERA
    return if (option.isFrontFacing) {
      CameraSelector.DEFAULT_FRONT_CAMERA
    } else {
      CameraSelector.DEFAULT_BACK_CAMERA
    }
  }

  fun imageProxyToUprightBitmap(imageProxy: ImageProxy, maxDimension: Int = 2048): Bitmap {
    val rawBitmap = imageProxy.toBitmap()
    val rotationDegrees = imageProxy.imageInfo.rotationDegrees

    val rotated =
      if (rotationDegrees != 0) {
        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true).also {
          if (it !== rawBitmap) rawBitmap.recycle()
        }
      } else {
        rawBitmap
      }

    val longest = max(rotated.width, rotated.height)
    if (longest <= maxDimension) {
      return rotated
    }

    val scale = maxDimension.toFloat() / longest.toFloat()
    val outW = (rotated.width * scale).roundToInt().coerceAtLeast(1)
    val outH = (rotated.height * scale).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(rotated, outW, outH, true).also {
      if (it !== rotated) rotated.recycle()
    }
  }
}
