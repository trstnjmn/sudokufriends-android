package de.sudokufriends.android.util

import android.media.AudioManager
import android.media.ToneGenerator

/** Kleine akustische Rückmeldung, ohne zusätzliche Assets oder Berechtigungen. */
object GameSound {
    private var generator: ToneGenerator? = null

    fun play(correct: Boolean) {
        try {
            if (generator == null) {
                generator = ToneGenerator(AudioManager.STREAM_MUSIC, 35)
            }
            val tone = if (correct) ToneGenerator.TONE_PROP_BEEP else ToneGenerator.TONE_PROP_NACK
            generator?.startTone(tone, 90)
        } catch (_: Exception) {
            // Auf Geräten ohne ToneGenerator einfach still bleiben.
        }
    }
}
