package com.pampai.asistentemovilidad.core.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.pampai.asistentemovilidad.core.common.model.DetectedObstacle
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import org.tensorflow.lite.Interpreter

/**
 * Sprint 2 de Seleccion_Algoritmos_ML_App_Movil.docx: YOLO26-N afinado en vez
 * de EfficientDet-Lite0. Acá todavía es el YOLO26-N "de fábrica" (COCO, sin
 * reentrenar con fotos de obstáculos reales) exportado a TFLite INT8 desde
 * Ultralytics — mejora velocidad/arquitectura respecto al Sprint 1, pero la
 * precisión en obstáculos de vereda específicos sigue limitada a las 80
 * clases de COCO hasta que se haga el fine-tuning que describe el documento.
 *
 * El export INT8 de LiteRT-Torch desactiva la cabeza NMS-free del modelo
 * ("disabling end2end branch"), así que acá se hace letterbox, decode y NMS
 * a mano con el `Interpreter` crudo de TFLite en vez del wrapper de alto
 * nivel de MediaPipe Tasks (que espera metadata que este export no trae).
 */
class YoloObstacleClassifier(context: Context) : ObstacleClassifier {

    private val interpreter: Interpreter = Interpreter(
        loadModelFile(context),
        Interpreter.Options().apply { setNumThreads(4) },
    )

    override fun classify(frame: Bitmap): List<DetectedObstacle> {
        val letterboxed = letterbox(frame)
        val input = toChwBuffer(letterboxed.bitmap)
        val output = ByteBuffer
            .allocateDirect(NUM_ATTRIBUTES * NUM_ANCHORS * 4)
            .order(ByteOrder.nativeOrder())

        interpreter.run(input, output)
        output.rewind()
        val raw = FloatArray(NUM_ATTRIBUTES * NUM_ANCHORS)
        output.asFloatBuffer().get(raw)

        return decode(raw, frame.width, frame.height, letterboxed)
    }

    override fun close() = interpreter.close()

    private fun decode(
        raw: FloatArray,
        origWidth: Int,
        origHeight: Int,
        letterboxed: Letterbox,
    ): List<DetectedObstacle> {
        val candidates = ArrayList<Candidate>()
        for (anchor in 0 until NUM_ANCHORS) {
            var bestScore = 0f
            var bestClass = -1
            for (cls in 0 until NUM_CLASSES) {
                val score = raw[(4 + cls) * NUM_ANCHORS + anchor]
                if (score > bestScore) {
                    bestScore = score
                    bestClass = cls
                }
            }
            if (bestScore < SCORE_THRESHOLD || bestClass < 0) continue

            val cx = raw[0 * NUM_ANCHORS + anchor] * INPUT_SIZE
            val cy = raw[1 * NUM_ANCHORS + anchor] * INPUT_SIZE
            val w = raw[2 * NUM_ANCHORS + anchor] * INPUT_SIZE
            val h = raw[3 * NUM_ANCHORS + anchor] * INPUT_SIZE

            // Deshace el letterbox para volver a coordenadas del frame original.
            val left = (cx - w / 2f - letterboxed.padX) / letterboxed.scale
            val top = (cy - h / 2f - letterboxed.padY) / letterboxed.scale
            val right = (cx + w / 2f - letterboxed.padX) / letterboxed.scale
            val bottom = (cy + h / 2f - letterboxed.padY) / letterboxed.scale

            candidates += Candidate(bestClass, bestScore, left, top, right, bottom)
        }

        return nonMaxSuppress(candidates)
            .take(MAX_RESULTS)
            .map { c ->
                DetectedObstacle(
                    label = CocoLabels.nameFor(c.classId),
                    confidence = c.score,
                    boxLeft = (c.left / origWidth).coerceIn(0f, 1f),
                    boxTop = (c.top / origHeight).coerceIn(0f, 1f),
                    boxRight = (c.right / origWidth).coerceIn(0f, 1f),
                    boxBottom = (c.bottom / origHeight).coerceIn(0f, 1f),
                )
            }
    }

    private fun nonMaxSuppress(candidates: List<Candidate>): List<Candidate> {
        val pending = candidates.sortedByDescending { it.score }.toMutableList()
        val kept = ArrayList<Candidate>()
        while (pending.isNotEmpty()) {
            val best = pending.removeAt(0)
            kept += best
            pending.removeAll { it.classId == best.classId && iou(best, it) > IOU_THRESHOLD }
        }
        return kept
    }

    private fun iou(a: Candidate, b: Candidate): Float {
        val interLeft = max(a.left, b.left)
        val interTop = max(a.top, b.top)
        val interRight = min(a.right, b.right)
        val interBottom = min(a.bottom, b.bottom)
        val interArea = max(0f, interRight - interLeft) * max(0f, interBottom - interTop)
        val areaA = max(0f, a.right - a.left) * max(0f, a.bottom - a.top)
        val areaB = max(0f, b.right - b.left) * max(0f, b.bottom - b.top)
        val union = areaA + areaB - interArea
        return if (union <= 0f) 0f else interArea / union
    }

    /** Redimensiona preservando el aspect ratio y rellena a 320×320, como espera YOLO. */
    private fun letterbox(src: Bitmap): Letterbox {
        val scale = min(INPUT_SIZE.toFloat() / src.width, INPUT_SIZE.toFloat() / src.height)
        val newW = (src.width * scale).roundToInt().coerceAtLeast(1)
        val newH = (src.height * scale).roundToInt().coerceAtLeast(1)
        val resized = Bitmap.createScaledBitmap(src, newW, newH, true)

        val padded = Bitmap.createBitmap(INPUT_SIZE, INPUT_SIZE, Bitmap.Config.ARGB_8888)
        val padX = (INPUT_SIZE - newW) / 2f
        val padY = (INPUT_SIZE - newH) / 2f
        Canvas(padded).apply {
            drawColor(Color.rgb(114, 114, 114))
            drawBitmap(resized, padX, padY, null)
        }
        return Letterbox(padded, scale, padX, padY)
    }

    /** NCHW float32 0..1: primero todo el plano R, después G, después B. */
    private fun toChwBuffer(bitmap: Bitmap): ByteBuffer {
        val buffer = ByteBuffer
            .allocateDirect(3 * INPUT_SIZE * INPUT_SIZE * 4)
            .order(ByteOrder.nativeOrder())
        val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
        bitmap.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)

        for (p in pixels) buffer.putFloat(((p shr 16) and 0xFF) / 255f) // R
        for (p in pixels) buffer.putFloat(((p shr 8) and 0xFF) / 255f) // G
        for (p in pixels) buffer.putFloat((p and 0xFF) / 255f) // B
        buffer.rewind()
        return buffer
    }

    private fun loadModelFile(context: Context): MappedByteBuffer {
        val assetFd = context.assets.openFd(MODEL_ASSET_PATH)
        FileInputStream(assetFd.fileDescriptor).use { input ->
            return input.channel.map(
                FileChannel.MapMode.READ_ONLY,
                assetFd.startOffset,
                assetFd.declaredLength,
            )
        }
    }

    private data class Letterbox(val bitmap: Bitmap, val scale: Float, val padX: Float, val padY: Float)

    private data class Candidate(
        val classId: Int,
        val score: Float,
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
    )

    private companion object {
        const val MODEL_ASSET_PATH = "models/yolo26n_int8.tflite"
        const val INPUT_SIZE = 320
        const val NUM_ANCHORS = 2100
        const val NUM_CLASSES = 80
        const val NUM_ATTRIBUTES = 4 + NUM_CLASSES
        const val SCORE_THRESHOLD = 0.35f
        const val IOU_THRESHOLD = 0.45f
        const val MAX_RESULTS = 5
    }
}
