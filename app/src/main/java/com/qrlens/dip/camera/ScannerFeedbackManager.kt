package com.qrlens.dip.camera

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.qrlens.dip.settings.HapticIntensityOption
import com.qrlens.dip.settings.HapticPatternOption

class ScannerFeedbackManager(private val context: Context) {

    fun triggerFeedback(
        vibrate: Boolean,
        beep: Boolean,
        hapticIntensity: HapticIntensityOption = HapticIntensityOption.MEDIUM,
        hapticPattern: HapticPatternOption = HapticPatternOption.SINGLE_TAP
    ) {
        if (vibrate && hapticIntensity != HapticIntensityOption.OFF) {
            runCatching { vibrateSuccess(hapticIntensity, hapticPattern) }
        }
        if (beep) {
            runCatching { playBeep() }
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateSuccess(
        intensity: HapticIntensityOption,
        pattern: HapticPatternOption
    ) {
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator == null || !vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val amp = if (vibrator.hasAmplitudeControl()) {
                intensity.amplitude.coerceIn(1, 255)
            } else {
                VibrationEffect.DEFAULT_AMPLITUDE
            }
            val effect = when (pattern) {
                HapticPatternOption.SINGLE_TAP ->
                    VibrationEffect.createOneShot(intensity.durationMs, amp)
                HapticPatternOption.DOUBLE_PULSE -> {
                    val pulse = (intensity.durationMs * 0.65f).toLong().coerceAtLeast(20L)
                    if (vibrator.hasAmplitudeControl()) {
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, pulse, 55L, pulse),
                            intArrayOf(0, amp, 0, amp),
                            -1
                        )
                    } else {
                        VibrationEffect.createWaveform(longArrayOf(0L, pulse, 55L, pulse), -1)
                    }
                }
                HapticPatternOption.CRISP_TICK -> {
                    val tickAmp = if (vibrator.hasAmplitudeControl()) (amp + 40).coerceAtMost(255) else amp
                    VibrationEffect.createOneShot(18L, tickAmp)
                }
            }
            vibrator.vibrate(effect)
        } else {
            vibrator.vibrate(intensity.durationMs)
        }
    }

    private fun playBeep() {
        val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 80)
        tone.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
        Thread {
            try {
                Thread.sleep(220)
            } catch (_: InterruptedException) {
            } finally {
                runCatching { tone.release() }
            }
        }.start()
    }
}
