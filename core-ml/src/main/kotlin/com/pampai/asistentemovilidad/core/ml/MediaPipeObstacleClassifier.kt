package com.pampai.asistentemovilidad.core.ml

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.objectdetector.ObjectDetector
import com.pampai.asistentemovilidad.core.common.model.DetectedObstacle

/**
 * Implementación "Sprint 1" recomendada en Seleccion_Algoritmos_ML_App_Movil.docx:
 * MediaPipe Object Detector con EfficientDet-Lite0, sin entrenamiento propio,
 * para validar el pipeline completo con la cámara del teléfono como bastón simulado.
 * El modelo viaja embebido en assets/models — no requiere internet ni descarga.
 */
class MediaPipeObstacleClassifier(context: Context) : ObstacleClassifier {

    private val detector: ObjectDetector = ObjectDetector.createFromOptions(
        context,
        ObjectDetector.ObjectDetectorOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL_ASSET_PATH).build())
            .setRunningMode(RunningMode.IMAGE)
            .setMaxResults(MAX_RESULTS)
            .setScoreThreshold(SCORE_THRESHOLD)
            .build(),
    )

    override fun classify(frame: Bitmap): List<DetectedObstacle> {
        val result = detector.detect(BitmapImageBuilder(frame).build())
        val width = frame.width.toFloat()
        val height = frame.height.toFloat()

        return result.detections().mapNotNull { detection ->
            val category = detection.categories().firstOrNull() ?: return@mapNotNull null
            val box = detection.boundingBox()
            DetectedObstacle(
                label = category.categoryName() ?: "obstáculo",
                confidence = category.score(),
                boxLeft = (box.left / width).coerceIn(0f, 1f),
                boxTop = (box.top / height).coerceIn(0f, 1f),
                boxRight = (box.right / width).coerceIn(0f, 1f),
                boxBottom = (box.bottom / height).coerceIn(0f, 1f),
            )
        }.sortedByDescending { it.confidence }
    }

    override fun close() = detector.close()

    private companion object {
        const val MODEL_ASSET_PATH = "models/efficientdet_lite0.tflite"
        const val MAX_RESULTS = 5
        const val SCORE_THRESHOLD = 0.5f
    }
}
