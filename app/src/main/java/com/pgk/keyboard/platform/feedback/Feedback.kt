package com.pgk.keyboard.platform.feedback

import android.content.Context
import android.media.AudioManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.HapticFeedbackConstants
import android.view.View
import com.pgk.keyboard.keyboard.keys.KeyCode
import com.pgk.keyboard.settings.data.Prefs

class Feedback(context: Context) {
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    @Suppress("DEPRECATION")
    private val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator

    fun key(view: View, code: KeyCode, prefs: Prefs) {
        if (prefs.vibrate) {
            // Strength 0 means "system default" and respects the system haptic setting.
            if (prefs.vibrationStrength > 0 && vibrator.hasAmplitudeControl()) {
                val amplitude = (prefs.vibrationStrength * 255 / 100).coerceIn(1, 255)
                vibrator.vibrate(VibrationEffect.createOneShot(14L, amplitude))
            } else {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
        }
        if (prefs.sound) {
            val effect = when (code) {
                KeyCode.BACKSPACE -> AudioManager.FX_KEYPRESS_DELETE
                KeyCode.SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR
                KeyCode.ENTER -> AudioManager.FX_KEYPRESS_RETURN
                else -> AudioManager.FX_KEYPRESS_STANDARD
            }
            audio.playSoundEffect(effect, prefs.soundVolume / 100f)
        }
    }
}
