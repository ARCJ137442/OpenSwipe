package com.openswipe.feedback

import android.content.Context
import android.media.AudioManager
import android.os.VibrationEffect
import android.os.Vibrator

class ActionFeedback(context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    @Suppress("DEPRECATION")
    private val vibrator = context.getSystemService(Vibrator::class.java)

    fun onExecuted(soundEnabled: Boolean, vibrationMs: Int) {
        if (soundEnabled) runCatching { audio?.playSoundEffect(AudioManager.FX_KEY_CLICK) }
        val motor = vibrator ?: return
        if (vibrationMs > 0 && motor.hasVibrator()) {
            val pulse = VibrationEffect.createOneShot(vibrationMs.toLong(), VibrationEffect.DEFAULT_AMPLITUDE)
            runCatching { motor.vibrate(pulse) }
        }
    }
}
