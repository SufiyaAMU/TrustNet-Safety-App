package com.safeguard.trustnet.utils

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

class ShakeDetector(
    context: Context,
    private val onShake: () -> Unit
) : SensorEventListener {

    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null

    private var shakeCount = 0
    private var lastShakeTime: Long = 0
    private var lastTriggerTime: Long = 0  // NEW: Last SOS trigger time

    companion object {
        private const val SHAKE_THRESHOLD = 15.0f
        private const val SHAKE_INTERVAL = 1000      // 1 second window for shakes
        private const val REQUIRED_SHAKES = 1      // only 1 shake needed
        private const val COOLDOWN_PERIOD = 10000    // NEW: 10 seconds cooldown (SOS dobara nahi trigger hoga)
    }

    init {
        sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }
    fun start() {
        accelerometer?.let {
            sensorManager?.registerListener(
                this,
                it,
                SensorManager.SENSOR_DELAY_NORMAL
            )
        }
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event?.let {
            val x = it.values[0]
            val y = it.values[1]
            val z = it.values[2]

            val acceleration = sqrt((x * x + y * y + z * z).toDouble()) - SensorManager.GRAVITY_EARTH

            if (acceleration > SHAKE_THRESHOLD) {
                val currentTime = System.currentTimeMillis()

                // NEW: Check cooldown period
                if (currentTime - lastTriggerTime < COOLDOWN_PERIOD) {
                    // SOS recently triggered, ignore shakes
                    return
                }

                if (currentTime - lastShakeTime < SHAKE_INTERVAL) {
                    shakeCount++

                    if (shakeCount >= REQUIRED_SHAKES) {
                        // Trigger SOS only once
                        onShake()

                        // Reset and set cooldown
                        shakeCount = 0
                        lastTriggerTime = currentTime  // Set cooldown start time
                    }
                } else {
                    shakeCount = 1
                }

                lastShakeTime = currentTime
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Not needed
    }

    // NEW: Manual reset function
    fun resetCooldown() {
        lastTriggerTime = 0
        shakeCount = 0
    }
}

