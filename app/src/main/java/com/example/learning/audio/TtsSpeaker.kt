package com.example.learning.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import com.example.learning.data.Lang
import java.util.Locale

class TtsSpeaker(context: Context) {
    private var tts: TextToSpeech? = null
    @Volatile
    private var ready = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = (status == TextToSpeech.SUCCESS)
        }
    }

    fun speak(text: String, lang: Lang, slow: Boolean = false): Boolean {
        val engine = tts ?: return false
        if (!ready) return false
        val locale = Locale.SIMPLIFIED_CHINESE
        val avail = engine.isLanguageAvailable(locale)
        if (avail < TextToSpeech.LANG_AVAILABLE) {
            return false
        }
        engine.language = locale
        engine.setSpeechRate(if (slow) 0.72f else 0.96f)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "vocab_${System.currentTimeMillis()}")
        return true
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }
}
