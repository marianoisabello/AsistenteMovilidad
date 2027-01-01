package com.pampai.asistentemovilidad.feature.navigation

import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pampai.asistentemovilidad.core.audio.AlertAnnouncer
import com.pampai.asistentemovilidad.core.common.model.DetectedObstacle
import com.pampai.asistentemovilidad.core.common.model.Side
import com.pampai.asistentemovilidad.core.data.AlertHistoryRepository
import com.pampai.asistentemovilidad.core.data.settings.UserPreferencesRepository
import com.pampai.asistentemovilidad.core.ml.ObstacleClassifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Camino crítico de la Figura 4 de arquitectura.md, simplificado para un solo
 * dispositivo: frame de cámara → clasificación → priorización mínima → voz.
 * El bastón (ToF/IMU) y la fusión de sensores quedan para una iteración futura.
 */
class ObstacleDetectionViewModel(
    private val classifier: ObstacleClassifier,
    private val announcer: AlertAnnouncer,
    private val alertHistory: AlertHistoryRepository,
    userPreferences: UserPreferencesRepository,
) : ViewModel() {

    private val _detections = MutableStateFlow<List<DetectedObstacle>>(emptyList())
    val detections: StateFlow<List<DetectedObstacle>> = _detections.asStateFlow()

    /** Latencia de inferencia (p50/p95 de los últimos frames), para el overlay de debug. */
    private val _latency = MutableStateFlow<LatencyStats?>(null)
    val latency: StateFlow<LatencyStats?> = _latency.asStateFlow()

    // Etiqueta top-1 de los últimos frames: solo se anuncia lo que se repite, para que
    // un falso positivo de un único frame no se diga en voz alta.
    private val recentTopLabels = ArrayDeque<String?>()
    private val latencyWindowMs = ArrayList<Float>(LATENCY_WINDOW)

    private var lastAnnouncedLabel: String? = null
    private var lastAnnouncedAtMs: Long = 0L
    private var verboseFeedback = true

    init {
        viewModelScope.launch {
            userPreferences.settings.collect { settings ->
                announcer.setSpeechRate(settings.speechRate)
                verboseFeedback = settings.verboseFeedback
            }
        }
    }

    /** Se llama desde el analizador de CameraX, en un hilo de fondo. */
    fun onFrameAnalyzed(frame: Bitmap) {
        val startNs = SystemClock.elapsedRealtimeNanos()
        val results = classifier.classify(frame)
        recordLatency((SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000f)

        _detections.value = results

        val top = results.firstOrNull()
        recentTopLabels.addLast(top?.label)
        if (recentTopLabels.size > CONFIRM_WINDOW_FRAMES) recentTopLabels.removeFirst()
        if (top != null && recentTopLabels.count { it == top.label } >= CONFIRM_MIN_FRAMES) {
            maybeAnnounce(top)
        }
    }

    private fun recordLatency(ms: Float) {
        latencyWindowMs += ms
        if (latencyWindowMs.size < LATENCY_WINDOW) return
        val sorted = latencyWindowMs.sorted()
        val stats = LatencyStats(
            p50Ms = sorted[sorted.size / 2].toInt(),
            p95Ms = sorted[(sorted.size * 95) / 100].toInt(),
        )
        latencyWindowMs.clear()
        _latency.value = stats
        Log.d(TAG, "Inferencia: p50=${stats.p50Ms} ms, p95=${stats.p95Ms} ms (presupuesto total 150 ms)")
    }

    private fun maybeAnnounce(obstacle: DetectedObstacle) {
        val now = SystemClock.elapsedRealtime()
        val changedObstacle = obstacle.label != lastAnnouncedLabel
        val cooldownElapsed = now - lastAnnouncedAtMs > ANNOUNCE_COOLDOWN_MS
        if (!changedObstacle && !cooldownElapsed) return

        val text = if (verboseFeedback) {
            val sideText = when (obstacle.side) {
                Side.LEFT -> "a la izquierda"
                Side.RIGHT -> "a la derecha"
                Side.CENTER -> "adelante"
            }
            "${obstacle.label} $sideText"
        } else {
            obstacle.label
        }
        announcer.announce(text)
        alertHistory.record(obstacle.label, obstacle.confidence, obstacle.side.name)
        lastAnnouncedLabel = obstacle.label
        lastAnnouncedAtMs = now
    }

    override fun onCleared() {
        classifier.close()
        announcer.shutdown()
    }

    private companion object {
        const val ANNOUNCE_COOLDOWN_MS = 3_000L

        // El mismo objeto tiene que ser el top-1 en 2 de los últimos 3 frames. Agrega
        // como mucho ~1 frame (~35-50 ms) antes de hablar y filtra detecciones sueltas.
        const val CONFIRM_WINDOW_FRAMES = 3
        const val CONFIRM_MIN_FRAMES = 2
        const val LATENCY_WINDOW = 30
        const val TAG = "ObstacleDetection"
    }
}

data class LatencyStats(val p50Ms: Int, val p95Ms: Int)
