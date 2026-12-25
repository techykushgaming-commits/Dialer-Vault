package com.example.security

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.display.DisplayManager
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.view.Display
import android.view.Surface
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.ArrayDeque
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class BreakInAlertRecord(
  val id: String,
  val timestampMs: Long,
  val source: String,
  val fileName: String,
  val attemptedPin: String?,
)

/**
 * Silent Camera2 front-camera capture & encrypted app-private storage for Break-in Alerts.
 * Photos are encrypted with AES-256 via [VaultCrypto] inside `filesDir/break_in_alerts/`
 * with a `.nomedia` marker — never written to the device gallery or shared storage.
 */
object BreakInAlertManager {
  private const val DIR_NAME = "break_in_alerts"
  private const val INDEX_FILE_NAME = "alerts.json"
  private const val MAX_PHOTO_DIMENSION = 1024
  private const val CAPTURE_TIMEOUT_MS = 8_000L
  private const val MAX_STORED_ALERTS = 100

  private val queueLock = Any()
  private val captureQueue = ArrayDeque<PendingCapture>()
  private var isProcessing = false

  private data class PendingCapture(
    val appContext: Context,
    val attemptedPin: String,
    val source: String,
    val onSaved: (() -> Unit)?,
  )

  private fun getAlertsDir(context: Context): File =
    File(context.applicationContext.filesDir, DIR_NAME).apply {
      if (!exists()) mkdirs()
      val noMedia = File(this, ".nomedia")
      if (!noMedia.exists()) {
        try {
          noMedia.createNewFile()
        } catch (_: Exception) {
          // Ignore
        }
      }
    }

  private fun getIndexFile(context: Context): File = File(getAlertsDir(context), INDEX_FILE_NAME)

  fun hasCameraPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
      PackageManager.PERMISSION_GRANTED

  fun getAlertCount(context: Context): Int = loadAlerts(context).size

  fun loadAlerts(context: Context): List<BreakInAlertRecord> {
    val appCtx = context.applicationContext
    VaultCrypto.attachPreferences(VaultPreferences(appCtx))
    val dir = getAlertsDir(appCtx)
    val indexFile = getIndexFile(appCtx)
    if (!indexFile.exists()) return emptyList()

    return try {
      val array = JSONArray(indexFile.readText(Charsets.UTF_8))
      buildList {
        for (i in 0 until array.length()) {
          val obj = array.optJSONObject(i) ?: continue
          val id = obj.optString("id").ifBlank { continue }
          val fileName = obj.optString("fileName").ifBlank { continue }
          val photoFile = File(dir, fileName)
          if (!photoFile.exists()) continue
          val ts = obj.optLong("timestampMs", 0L)
          val source = obj.optString("source", "Dialer")
          val encPin = obj.optString("attemptedPinEnc", "")
          val attemptedPin =
            if (encPin.isNotBlank()) VaultCrypto.decryptTextWithMasterKey(encPin) else null
          add(
            BreakInAlertRecord(
              id = id,
              timestampMs = ts,
              source = source,
              fileName = fileName,
              attemptedPin = attemptedPin,
            )
          )
        }
      }.sortedByDescending { it.timestampMs }
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun loadAlertBitmap(context: Context, record: BreakInAlertRecord): Bitmap? {
    val appCtx = context.applicationContext
    VaultCrypto.attachPreferences(VaultPreferences(appCtx))
    val file = File(getAlertsDir(appCtx), record.fileName)
    val bytes = VaultCrypto.decryptFileToBytes(file) ?: return null
    return try {
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
      null
    }
  }

  fun deleteAlert(context: Context, id: String) {
    val appCtx = context.applicationContext
    val dir = getAlertsDir(appCtx)
    val indexFile = getIndexFile(appCtx)
    if (!indexFile.exists()) return
    try {
      val array = JSONArray(indexFile.readText(Charsets.UTF_8))
      val kept = JSONArray()
      for (i in 0 until array.length()) {
        val obj = array.optJSONObject(i) ?: continue
        if (obj.optString("id") == id) {
          val fileName = obj.optString("fileName", "")
          if (fileName.isNotBlank()) File(dir, fileName).delete()
        } else {
          kept.put(obj)
        }
      }
      indexFile.writeText(kept.toString(), Charsets.UTF_8)
    } catch (_: Exception) {
      // Ignore
    }
  }

  fun clearAllAlerts(context: Context) {
    val appCtx = context.applicationContext
    val dir = getAlertsDir(appCtx)
    dir.listFiles()?.forEach { file ->
      if (file.name != ".nomedia") file.delete()
    }
  }

  /**
   * Queues a silent front-camera capture. Serialized so rapid repeated wrong PIN attempts
   * each capture their own photo without colliding on the camera hardware.
   */
  fun captureSilentPhoto(
    context: Context,
    attemptedPin: String,
    source: String = "Dialer",
    onSaved: (() -> Unit)? = null,
  ) {
    val appCtx = context.applicationContext
    val prefs = VaultPreferences(appCtx)
    if (!prefs.breakInAlertsEnabled || !hasCameraPermission(appCtx)) return
    VaultCrypto.attachPreferences(prefs)

    synchronized(queueLock) {
      captureQueue.addLast(PendingCapture(appCtx, attemptedPin, source, onSaved))
      if (!isProcessing) {
        isProcessing = true
        processNextLocked()
      }
    }
  }

  private fun processNextLocked() {
    val next = captureQueue.pollFirst()
    if (next == null) {
      isProcessing = false
      return
    }
    executeSingleCapture(next) {
      synchronized(queueLock) { processNextLocked() }
    }
  }

  @SuppressLint("MissingPermission")
  private fun executeSingleCapture(request: PendingCapture, onComplete: () -> Unit) {
    val ctx = request.appContext
    val cameraManager = ctx.getSystemService(CameraManager::class.java)
    if (cameraManager == null) {
      onComplete()
      return
    }

    val (cameraId, isFront, sensorOrientation, outputSize) =
      selectCameraAndSize(cameraManager) ?: run {
        onComplete()
        return
      }

    val thread = HandlerThread("BreakInCapture").apply { start() }
    val handler = Handler(thread.looper)

    var cameraDevice: CameraDevice? = null
    var captureSession: CameraCaptureSession? = null
    var imageReader: ImageReader? = null
    var finished = false

    val finish: () -> Unit = {
      if (!finished) {
        finished = true
        handler.removeCallbacksAndMessages(null)
        try {
          captureSession?.close()
        } catch (_: Exception) {
        }
        try {
          cameraDevice?.close()
        } catch (_: Exception) {
        }
        try {
          imageReader?.close()
        } catch (_: Exception) {
        }
        try {
          thread.quitSafely()
        } catch (_: Exception) {
        }
        onComplete()
      }
    }

    handler.postDelayed(finish, CAPTURE_TIMEOUT_MS)

    try {
      val reader = ImageReader.newInstance(outputSize.width, outputSize.height, ImageFormat.JPEG, 2)
      imageReader = reader
      var saved = false

      reader.setOnImageAvailableListener(
        { ir ->
          val image =
            try {
              ir.acquireLatestImage()
            } catch (_: Exception) {
              null
            } ?: return@setOnImageAvailableListener

          try {
            if (!saved) {
              saved = true
              val buffer = image.planes[0].buffer
              val rawBytes = ByteArray(buffer.remaining())
              buffer.get(rawBytes)
              val normalizedBytes = normalizeCapturedJpeg(ctx, rawBytes, sensorOrientation, isFront)
              saveEncryptedAlert(ctx, normalizedBytes, request.attemptedPin, request.source)
              request.onSaved?.invoke()
            }
          } catch (_: Exception) {
            // Silently ignore capture errors so the disguise stays intact
          } finally {
            image.close()
            finish()
          }
        },
        handler,
      )

      cameraManager.openCamera(
        cameraId,
        object : CameraDevice.StateCallback() {
          override fun onOpened(camera: CameraDevice) {
            if (finished) {
              camera.close()
              return
            }
            cameraDevice = camera
            try {
              val surfaces = listOf(reader.surface)
              @Suppress("DEPRECATION")
              camera.createCaptureSession(
                surfaces,
                object : CameraCaptureSession.StateCallback() {
                  override fun onConfigured(session: CameraCaptureSession) {
                    if (finished) {
                      session.close()
                      return
                    }
                    captureSession = session
                    try {
                      val captureBuilder =
                        camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                          addTarget(reader.surface)
                          set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                          set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                          set(
                            CaptureRequest.CONTROL_AF_MODE,
                            CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE,
                          )
                          set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
                        }
                      session.capture(captureBuilder.build(), null, handler)
                    } catch (_: Exception) {
                      finish()
                    }
                  }

                  override fun onConfigureFailed(session: CameraCaptureSession) {
                    finish()
                  }
                },
                handler,
              )
            } catch (_: Exception) {
              finish()
            }
          }

          override fun onDisconnected(camera: CameraDevice) {
            finish()
          }

          override fun onError(camera: CameraDevice, error: Int) {
            finish()
          }
        },
        handler,
      )
    } catch (_: Exception) {
      finish()
    }
  }

  private data class CameraTarget(
    val id: String,
    val isFront: Boolean,
    val sensorOrientation: Int,
    val size: android.util.Size,
  )

  private fun selectCameraAndSize(manager: CameraManager): CameraTarget? {
    return try {
      val ids = manager.cameraIdList
      if (ids.isEmpty()) return null

      var chosenId: String? = null
      var chosenIsFront = false
      var chosenChars: CameraCharacteristics? = null

      for (id in ids) {
        val chars = manager.getCameraCharacteristics(id)
        val facing = chars.get(CameraCharacteristics.LENS_FACING)
        if (facing == CameraCharacteristics.LENS_FACING_FRONT) {
          chosenId = id
          chosenIsFront = true
          chosenChars = chars
          break
        }
        if (chosenId == null) {
          chosenId = id
          chosenIsFront = false
          chosenChars = chars
        }
      }

      val id = chosenId ?: return null
      val chars = chosenChars ?: return null
      val sensorOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
      val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
      val jpegSizes = map?.getOutputSizes(ImageFormat.JPEG).orEmpty()
      val size =
        jpegSizes
          .filter { it.width in 320..1280 && it.height in 240..1280 }
          .maxByOrNull { it.width * it.height }
          ?: jpegSizes.minByOrNull { it.width * it.height }
          ?: android.util.Size(640, 480)

      CameraTarget(id, chosenIsFront, sensorOrientation, size)
    } catch (_: Exception) {
      null
    }
  }

  private fun normalizeCapturedJpeg(
    context: Context,
    rawBytes: ByteArray,
    sensorOrientation: Int,
    isFront: Boolean,
  ): ByteArray {
    val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return rawBytes
    val displayRotation =
      context
        .getSystemService(DisplayManager::class.java)
        ?.getDisplay(Display.DEFAULT_DISPLAY)
        ?.rotation ?: Surface.ROTATION_0
    val deviceDegrees =
      when (displayRotation) {
        Surface.ROTATION_90 -> 90
        Surface.ROTATION_180 -> 180
        Surface.ROTATION_270 -> 270
        else -> 0
      }

    val rotationDegrees =
      if (isFront) (sensorOrientation + deviceDegrees) % 360
      else (sensorOrientation - deviceDegrees + 360) % 360

    val matrix = Matrix()
    if (rotationDegrees != 0) {
      matrix.postRotate(rotationDegrees.toFloat())
    }
    if (isFront) {
      matrix.postScale(-1f, 1f)
    }

    val transformed =
      try {
        Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
      } catch (_: Exception) {
        decoded
      }

    val maxSide = maxOf(transformed.width, transformed.height)
    val scaled =
      if (maxSide > MAX_PHOTO_DIMENSION) {
        val ratio = MAX_PHOTO_DIMENSION.toFloat() / maxSide.toFloat()
        Bitmap.createScaledBitmap(
          transformed,
          (transformed.width * ratio).toInt().coerceAtLeast(1),
          (transformed.height * ratio).toInt().coerceAtLeast(1),
          true,
        )
      } else {
        transformed
      }

    val out = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)

    if (scaled !== transformed) scaled.recycle()
    if (transformed !== decoded) transformed.recycle()
    decoded.recycle()

    return out.toByteArray()
  }

  private fun saveEncryptedAlert(
    context: Context,
    jpegBytes: ByteArray,
    attemptedPin: String,
    source: String,
  ) {
    val dir = getAlertsDir(context)
    val id = UUID.randomUUID().toString()
    val fileName = "alert_$id.vlt"
    val encryptedFile = File(dir, fileName)
    VaultCrypto.encryptBytesToFile(jpegBytes, encryptedFile)

    val indexFile = getIndexFile(context)
    val existing =
      if (indexFile.exists()) {
        try {
          JSONArray(indexFile.readText(Charsets.UTF_8))
        } catch (_: Exception) {
          JSONArray()
        }
      } else {
        JSONArray()
      }

    val encryptedPin =
      try {
        if (attemptedPin.isNotBlank()) VaultCrypto.encryptTextWithMasterKey(attemptedPin) else ""
      } catch (_: Exception) {
        ""
      }

    val entry =
      JSONObject()
        .put("id", id)
        .put("timestampMs", System.currentTimeMillis())
        .put("source", source)
        .put("fileName", fileName)
        .put("attemptedPinEnc", encryptedPin)

    val updated = JSONArray()
    updated.put(entry)
    for (i in 0 until existing.length()) {
      if (updated.length() >= MAX_STORED_ALERTS) {
        val dropped = existing.optJSONObject(i)
        val droppedFile = dropped?.optString("fileName").orEmpty()
        if (droppedFile.isNotBlank()) File(dir, droppedFile).delete()
      } else {
        val obj = existing.optJSONObject(i) ?: continue
        updated.put(obj)
      }
    }
    indexFile.writeText(updated.toString(), Charsets.UTF_8)
  }
}
