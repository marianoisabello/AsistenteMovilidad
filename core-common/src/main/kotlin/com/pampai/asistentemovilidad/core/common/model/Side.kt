package com.pampai.asistentemovilidad.core.common.model

/**
 * Posición aproximada de un obstáculo respecto al centro del encuadre,
 * usada para elegir el tono direccional / lado del anuncio por voz.
 */
enum class Side {
    LEFT,
    CENTER,
    RIGHT;

    companion object {
        /** [centerX] normalizado 0..1 dentro del frame analizado. */
        fun fromNormalizedCenterX(centerX: Float): Side = when {
            centerX < 0.4f -> LEFT
            centerX > 0.6f -> RIGHT
            else -> CENTER
        }
    }
}
