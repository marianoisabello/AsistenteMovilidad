package com.pampai.asistentemovilidad.core.ml

import android.graphics.Bitmap
import com.pampai.asistentemovilidad.core.common.model.DetectedObstacle

/**
 * Clasificador de obstáculos que corre en el teléfono (edge), sin depender
 * de internet, según el requisito de latencia de arquitectura.md (~150 ms).
 *
 * La implementación concreta puede cambiar (MediaPipe hoy, YOLO26-N a futuro
 * según Seleccion_Algoritmos_ML_App_Movil.docx) sin afectar a quien lo consume.
 */
interface ObstacleClassifier {
    /** Analiza un frame y devuelve los obstáculos detectados, más urgente primero. */
    fun classify(frame: Bitmap): List<DetectedObstacle>

    fun close()
}
