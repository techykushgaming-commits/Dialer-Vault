package com.example.security

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlin.math.sqrt

/**
 * Listens to the device accelerometer while the vault is unlocked and invokes [onShake]
 * after a deliberate quick shake (two acceleration spikes above [SHAKE_G_THRESHOLD]
 * within [SHAKE_WINDOW_MS]). Ignores gentle bumps and pauses when backgrounded.
 */
class ShakeToLockDetector(
  context: Context,
  private val onShake: () -> Unit,
) : SensorEventListener {
  private val sensorManager = context.getSystemService(SensorManager::class.java)
  private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

  private var isRegistered = false
  private var shakeCount = 0
  private var firstSpikeMs = 0L
  private var lastSpikeMs = 0L
  private var triggered = false

  fun isAvailable(): Boolean = accelerometer != null

  fun start() {
    if (isRegistered || sensorManager == null || accelerometer == null) return
    shakeCount = 0
    firstSpikeMs = 0L
    lastSpikeMs = 0L
    triggered = false
    isRegistered =
      sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
  }

  fun stop() {
    if (!isRegistered) return
    sensorManager?.unregisterListener(this)
    isRegistered = false
    shakeCount = 0
    firstSpikeMs = 0L
    lastSpikeMs = 0L
  }

  override fun onSensorChanged(event: SensorEvent) {
    if (triggered || event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
    val gx = event.values[0] / SensorManager.GRAVITY_EARTH
    val gy = event.values[1] / SensorManager.GRAVITY_EARTH
    val gz = event.values[2] / SensorManager.GRAVITY_EARTH
    val gForce = sqrt(gx * gx + gy * gy + gz * gz)
    if (gForce < SHAKE_G_THRESHOLD) return

    val now = SystemClock.elapsedRealtime()
    if (now - lastSpikeMs < SPIKE_DEBOUNCE_MS) return

    if (firstSpikeMs == 0L || now - firstSpikeMs > SHAKE_WINDOW_MS) {
      firstSpikeMs = now
      shakeCount = 1
    } else {
      shakeCount++
    }
    lastSpikeMs = now

    if (shakeCount >= REQUIRED_SPIKES) {
      triggered = true
      stop()
      onShake()
    }
  }

  override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

  companion object {
    private const val SHAKE_G_THRESHOLD = 2.25f
    private const val SPIKE_DEBOUNCE_MS = 120L
    private const val SHAKE_WINDOW_MS = 650L
    private const val REQUIRED_SPIKES = 2
  }
}
