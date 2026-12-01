package com.uom.vvdmc.ntsc.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

enum class HapticIntensity(val label: String, val durationMs: Long, val amplitude: Int) {
    OFF("Off", 0L, 0),
    LIGHT("Light", 15L, 60),
    MEDIUM("Medium", 30L, 150),
    STRONG("Strong", 55L, 255)
}

object AppHaptics {
    private const val PREFS_NAME = "haptic_settings_prefs"
    private const val KEY_INTENSITY = "haptic_intensity"

    fun getIntensity(context: Context): HapticIntensity {
        val name = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_INTENSITY, HapticIntensity.MEDIUM.name)
        return try {
            HapticIntensity.valueOf(name ?: HapticIntensity.MEDIUM.name)
        } catch (_: Exception) {
            HapticIntensity.MEDIUM
        }
    }

    fun setIntensity(context: Context, intensity: HapticIntensity) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_INTENSITY, intensity.name)
            .apply()
    }

    fun performHaptic(context: Context, intensityOverride: HapticIntensity? = null) {
        val intensity = intensityOverride ?: getIntensity(context)
        if (intensity == HapticIntensity.OFF) return

        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }

            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    if (vibrator.hasAmplitudeControl()) {
                        vibrator.vibrate(
                            VibrationEffect.createOneShot(intensity.durationMs, intensity.amplitude)
                        )
                    } else {
                        vibrator.vibrate(
                            VibrationEffect.createOneShot(intensity.durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                        )
                    }
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(intensity.durationMs)
                }
            }
        } catch (_: Exception) {
            // Ignore any hardware vibration exceptions
        }
    }
}
