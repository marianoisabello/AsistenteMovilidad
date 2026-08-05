package com.pampai.asistentemovilidad.core.data.settings

/** Respaldo de `config_usuario` (arquitectura.md §8.2): la app la lee en memoria al iniciar. */
data class UserSettings(
    val speechRate: Float = 1.0f,
    val verboseFeedback: Boolean = true,
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
)
