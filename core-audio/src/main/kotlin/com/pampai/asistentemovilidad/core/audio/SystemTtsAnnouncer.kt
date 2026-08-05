package com.pampai.asistentemovilidad.core.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class SystemTtsAnnouncer(context: Context) : AlertAnnouncer {

    private var ready = false

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        if (status == TextToSpeech.SUCCESS) {
            onEngineReady()
        }
    }

    private fun onEngineReady() {
        // Si es_AR no está instalado, cae a es_ES y luego al default del dispositivo.
        val result = tts.setLanguage(Locale("es", "AR"))
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale("es", "ES"))
        }
        ready = true
    }

    override fun announce(text: String) {
        if (!ready) return
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, ALERT_UTTERANCE_ID)
    }

    override fun shutdown() {
        tts.stop()
        tts.shutdown()
    }

    private companion object {
        const val ALERT_UTTERANCE_ID = "obstacle_alert"
    }
}
