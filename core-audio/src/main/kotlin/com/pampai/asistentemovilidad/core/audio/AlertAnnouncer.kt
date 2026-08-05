package com.pampai.asistentemovilidad.core.audio

/**
 * Convierte una decisión del pipeline en voz. Hoy usa el TTS del sistema
 * (fallback documentado en Stack_Tecnologico.docx); a futuro puede
 * reemplazarse por Piper TTS sin tocar a quien lo consume.
 */
interface AlertAnnouncer {
    /** Anuncia [text], interrumpiendo cualquier locución anterior: una alerta de seguridad tiene prioridad absoluta. */
    fun announce(text: String)

    fun shutdown()
}
