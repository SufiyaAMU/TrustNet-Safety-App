package com.safeguard.trustnet.utils

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Safe vibration helpers. Everything is a no-op when the device has no vibrator. */
object VibrationHelper {

    private fun vibrator(context: Context): Vibrator? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (e: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    fun pattern(context: Context, timings: LongArray) {
        val v = vibrator(context) ?: return
        try {
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(timings, -1))
            } else {
                v.vibrate(timings, -1)
            }
        } catch (e: Exception) {
            // vibration is only feedback - never let it break the SOS flow
        }
    }

    fun pulse(context: Context, millis: Long) {
        pattern(context, longArrayOf(0L, millis))
    }

    fun cancel(context: Context) {
        try {
            vibrator(context)?.cancel()
        } catch (e: Exception) {
            // ignore
        }
    }
}
