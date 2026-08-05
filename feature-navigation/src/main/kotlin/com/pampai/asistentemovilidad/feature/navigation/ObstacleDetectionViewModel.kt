package com.pampai.asistentemovilidad.feature.navigation

import android.graphics.Bitmap
import android.os.SystemClock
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
        val results = classifier.classify(frame)
        _detections.value = results
        results.firstOrNull()?.let(::maybeAnnounce)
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
    }
}
