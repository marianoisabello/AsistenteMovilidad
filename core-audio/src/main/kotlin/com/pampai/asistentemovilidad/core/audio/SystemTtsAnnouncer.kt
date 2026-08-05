package com.pampai.asistentemovilidad.core.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class SystemTtsAnnouncer(context: Context) : AlertAnnouncer {

    private var ready = false
    private var pendingRate = 1.0f
    private var pendingText: String? = null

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
        tts.setSpeechRate(pendingRate)
        ready = true
        pendingText?.let { text ->
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, ALERT_UTTERANCE_ID)
            pendingText = null
        }
    }

    override fun announce(text: String) {
        // El motor tarda en bindear al arrancar; guardamos el último pedido en
        // vez de perderlo, para que el anuncio de "entré a esta pantalla" no
        // se pierda en silencio si llega antes de onEngineReady().
        if (!ready) {
            pendingText = text
            return
        }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, ALERT_UTTERANCE_ID)
    }

    override fun setSpeechRate(rate: Float) {
        pendingRate = rate
        tts.setSpeechRate(rate)
    }

    override fun shutdown() {
        tts.stop()
        tts.shutdown()
    }

    private companion object {
        const val ALERT_UTTERANCE_ID = "obstacle_alert"
    }
}
