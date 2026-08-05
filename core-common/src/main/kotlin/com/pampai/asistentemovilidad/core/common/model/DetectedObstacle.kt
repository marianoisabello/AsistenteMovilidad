package com.pampai.asistentemovilidad.core.common.model

/**
 * Resultado de una detección de obstáculo, normalizado para que cualquier
 * clasificador (edge, simulado o futuro modelo BLE) produzca la misma forma.
 *
 * [boxLeft]..[boxBottom] están normalizados 0..1 respecto al frame analizado,
 * igual que la salida de MediaPipe/TFLite — así el mismo dato sirve para
 * dibujar overlays y para calcular el [Side].
 */
data class DetectedObstacle(
    val label: String,
    val confidence: Float,
    val boxLeft: Float,
    val boxTop: Float,
    val boxRight: Float,
    val boxBottom: Float,
) {
    val side: Side
        get() = Side.fromNormalizedCenterX((boxLeft + boxRight) / 2f)
}
