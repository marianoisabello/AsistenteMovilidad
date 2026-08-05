package com.pampai.asistentemovilidad.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pampai.asistentemovilidad.core.data.AlertHistoryRepository
import com.pampai.asistentemovilidad.core.data.db.AlertEventEntity
import com.pampai.asistentemovilidad.core.data.settings.UserPreferencesRepository
import com.pampai.asistentemovilidad.core.data.settings.UserSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val preferences: UserPreferencesRepository,
    alertHistory: AlertHistoryRepository,
) : ViewModel() {

    val settings: StateFlow<UserSettings> = preferences.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        UserSettings(),
    )

    val recentAlerts: StateFlow<List<AlertEventEntity>> = alertHistory.recentEvents(20).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { preferences.updateSpeechRate(rate) }
    }

    fun setVerboseFeedback(enabled: Boolean) {
        viewModelScope.launch { preferences.updateVerboseFeedback(enabled) }
    }

    fun saveEmergencyContact(name: String, phone: String) {
        viewModelScope.launch { preferences.updateEmergencyContact(name, phone) }
    }
}
