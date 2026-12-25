package com.example.security

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock

/**
 * Listens to the device accelerometer while active and invokes [onFacedown] after the phone
 * is held steadily face-down for [HOLD_DURATION_MS]. Requires an initial non-facedown reading
 * so unlocking while lying down does not immediately re-lock.
 */
class FacedownLockDetector(
  context: Context,
  private val onFacedown: () -> Unit,
) : SensorEventListener {
  private val sensorManager = context.getSystemService(SensorManager::class.java)
  private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

  private var isRegistered = false
  private var armed = false
  private var facedownSinceMs = 0L
  private var triggered = false

  fun isAvailable(): Boolean = accelerometer != null

  fun start() {
    if (isRegistered || sensorManager == null || accelerometer == null) return
    armed = false
    facedownSinceMs = 0L
    triggered = false
    isRegistered =
      sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
  }

  fun stop() {
    if (!isRegistered) return
    sensorManager?.unregisterListener(this)
    isRegistered = false
    armed = false
    facedownSinceMs = 0L
  }

  override fun onSensorChanged(event: SensorEvent) {
    if (triggered || event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
    val z = event.values[2]

    // Wait until the phone is not already face-down before arming
    if (!armed) {
      if (z > ARM_Z_THRESHOLD) {
        armed = true
      }
      return
    }

    if (z < FACEDOWN_Z_THRESHOLD) {
      val now = SystemClock.elapsedRealtime()
      if (facedownSinceMs == 0L) {
        facedownSinceMs = now
      } else if (now - facedownSinceMs >= HOLD_DURATION_MS) {
        triggered = true
        stop()
        onFacedown()
      }
    } else {
      facedownSinceMs = 0L
    }
  }

  override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

  companion object {
    private const val ARM_Z_THRESHOLD = -2.0f
    private const val FACEDOWN_Z_THRESHOLD = -7.5f
    private const val HOLD_DURATION_MS = 350L
  }
}
