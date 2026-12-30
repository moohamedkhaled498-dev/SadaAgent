package com.sada.agent.service

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import java.util.Locale

class SpeechController(context: Context) {
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val arLocale = Locale("ar", "EG")
                val result = tts?.setLanguage(arLocale)
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale("ar"))
                }
                tts?.setSpeechRate(1.02f)
                ttsReady = true
            }
        }
    }

    fun speak(text: String) {
        if (!ttsReady || text.isBlank()) return
        val params = Bundle()
        tts?.speak(text, TextToSpeech.QUEUE_ADD, params, "sada_${System.nanoTime()}")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ttsReady = false
    }
}
