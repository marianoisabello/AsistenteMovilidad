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
 * YOLO26-N (COCO, 80 clases) exportado a TFLite con Ultralytics.
 *
 * Modelo actual: `yolo26n_w8a32_480.tflite` — pesos INT8 + activaciones float32
 * ("dynamic range quantization", `quantize='w8a32'`) a 480×480. Reemplaza al export
 * INT8 completo a 320×320, que cuantizaba también la salida: los scores quedaban
 * topeados en 0.499 con solo ~16 valores posibles, así que el modelo no podía
 * distinguir una detección segura de una dudosa (ver context.md, "Precisión de
 * detección"). Medido sobre COCO128 con esta misma lógica de decode/NMS:
 * mAP50-95 0.35 → 0.46 y anuncios de clase equivocada 8 → 2 sobre 128 imágenes.
 *
 * El tamaño de entrada y la cantidad de anclas se leen del propio modelo, así que
 * cambiar el `.tflite` por otro export de YOLO (320/480/640, o un fine-tuning con
 * otras clases y la misma forma de salida) no requiere tocar constantes.
 *
 * El export desactiva la cabeza NMS-free del modelo, así que letterbox, decode y
 * NMS se hacen a mano con el `Interpreter` crudo de TFLite.
 */
class YoloObstacleClassifier(context: Context) : ObstacleClassifier {

    private val interpreter: Interpreter = Interpreter(
        loadModelFile(context),
        Interpreter.Options().apply { setNumThreads(4) },
    )

    // Entrada NCHW [1, 3, S, S] y salida [1, 4 + clases, anclas], leídas del modelo.
    private val inputSize: Int = interpreter.getInputTensor(0).shape()[2]
    private val numAttributes: Int = interpreter.getOutputTensor(0).shape()[1]
    private val numAnchors: Int = interpreter.getOutputTensor(0).shape()[2]
    private val numClasses: Int = numAttributes - 4

    // Buffers reutilizados entre frames: evita alocar ~3 MB por frame y la
    // presión de GC que eso mete en el camino crítico.
    private val inputBuffer: ByteBuffer = ByteBuffer
        .allocateDirect(3 * inputSize * inputSize * 4)
        .order(ByteOrder.nativeOrder())
    private val outputBuffer: ByteBuffer = ByteBuffer
        .allocateDirect(numAttributes * numAnchors * 4)
        .order(ByteOrder.nativeOrder())
    private val pixels = IntArray(inputSize * inputSize)
    private val raw = FloatArray(numAttributes * numAnchors)

    // La cámara puede entregar un último frame después de que el ViewModel cerró el
    // clasificador; sin este flag, `interpreter.run` sobre un intérprete cerrado crashea.
    private var closed = false

    @Synchronized
    override fun classify(frame: Bitmap): List<DetectedObstacle> {
        if (closed) return emptyList()
        val letterboxed = letterbox(frame)
        fillChwBuffer(letterboxed.bitmap)

        outputBuffer.rewind()
        interpreter.run(inputBuffer, outputBuffer)
        outputBuffer.rewind()
        outputBuffer.asFloatBuffer().get(raw)

        return decode(frame.width, frame.height, letterboxed)
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        interpreter.close()
    }

    private fun decode(origWidth: Int, origHeight: Int, letterboxed: Letterbox): List<DetectedObstacle> {
        val candidates = ArrayList<Candidate>()
        for (anchor in 0 until numAnchors) {
            var bestScore = 0f
            var bestClass = -1
            for (cls in 0 until numClasses) {
                val score = raw[(4 + cls) * numAnchors + anchor]
                if (score > bestScore) {
                    bestScore = score
                    bestClass = cls
                }
            }
            if (bestScore < SCORE_THRESHOLD || bestClass < 0) continue

            val cx = raw[0 * numAnchors + anchor] * inputSize
            val cy = raw[1 * numAnchors + anchor] * inputSize
            val w = raw[2 * numAnchors + anchor] * inputSize
            val h = raw[3 * numAnchors + anchor] * inputSize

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

    /** Redimensiona preservando el aspect ratio y rellena a S×S con gris 114, como espera YOLO. */
    private fun letterbox(src: Bitmap): Letterbox {
        val scale = min(inputSize.toFloat() / src.width, inputSize.toFloat() / src.height)
        val newW = (src.width * scale).roundToInt().coerceAtLeast(1)
        val newH = (src.height * scale).roundToInt().coerceAtLeast(1)
        val resized = Bitmap.createScaledBitmap(src, newW, newH, true)

        val padded = Bitmap.createBitmap(inputSize, inputSize, Bitmap.Config.ARGB_8888)
        val padX = (inputSize - newW) / 2f
        val padY = (inputSize - newH) / 2f
        Canvas(padded).apply {
            drawColor(Color.rgb(114, 114, 114))
            drawBitmap(resized, padX, padY, null)
        }
        return Letterbox(padded, scale, padX, padY)
    }

    /** NCHW float32 0..1: primero todo el plano R, después G, después B. */
    private fun fillChwBuffer(bitmap: Bitmap) {
        inputBuffer.rewind()
        bitmap.getPixels(pixels, 0, inputSize, 0, 0, inputSize, inputSize)
        for (p in pixels) inputBuffer.putFloat(((p shr 16) and 0xFF) / 255f) // R
        for (p in pixels) inputBuffer.putFloat(((p shr 8) and 0xFF) / 255f) // G
        for (p in pixels) inputBuffer.putFloat((p and 0xFF) / 255f) // B
        inputBuffer.rewind()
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
        const val MODEL_ASSET_PATH = "models/yolo26n_w8a32_480.tflite"

        // Elegido con el usuario (2027-01-01). Medido en COCO128 con la lógica de la app:
        // 0.5 → 2 anuncios falsos / 4% de obstáculos callados; 0.7 → 1 / 11%;
        // 0.9 → 0 / 68% (demasiados obstáculos reales sin anunciar). Ver context.md.
        const val SCORE_THRESHOLD = 0.7f
        const val IOU_THRESHOLD = 0.45f
        const val MAX_RESULTS = 5
    }
}
