package com.pampai.asistentemovilidad.feature.navigation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.pampai.asistentemovilidad.core.audio.SystemTtsAnnouncer
import com.pampai.asistentemovilidad.core.data.AlertHistoryRepository
import com.pampai.asistentemovilidad.core.data.settings.UserPreferencesRepository
import com.pampai.asistentemovilidad.core.ml.MediaPipeObstacleClassifier

class ObstacleDetectionViewModelFactory(
    private val appContext: Context,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return ObstacleDetectionViewModel(
            classifier = MediaPipeObstacleClassifier(appContext),
            announcer = SystemTtsAnnouncer(appContext),
            alertHistory = AlertHistoryRepository(appContext),
            userPreferences = UserPreferencesRepository(appContext),
        ) as T
    }
}
