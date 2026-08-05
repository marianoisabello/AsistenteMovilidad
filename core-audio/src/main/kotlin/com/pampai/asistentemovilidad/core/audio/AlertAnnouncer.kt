package com.pampai.asistentemovilidad.core.audio

/**
 * Convierte una decisión del pipeline en voz. Hoy usa el TTS del sistema
 * (fallback documentado en Stack_Tecnologico.docx); a futuro puede
 * reemplazarse por Piper TTS sin tocar a quien lo consume.
 */
interface AlertAnnouncer {
    /** Anuncia [text], interrumpiendo cualquier locución anterior: una alerta de seguridad tiene prioridad absoluta. */
    fun announce(text: String)

    /** [rate] 1.0 = velocidad normal, según la preferencia del usuario en Ajustes. */
    fun setSpeechRate(rate: Float)

    fun shutdown()
}
