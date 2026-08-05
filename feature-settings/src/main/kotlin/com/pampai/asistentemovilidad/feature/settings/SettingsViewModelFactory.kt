package com.pampai.asistentemovilidad.feature.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.pampai.asistentemovilidad.core.data.AlertHistoryRepository
import com.pampai.asistentemovilidad.core.data.settings.UserPreferencesRepository

class SettingsViewModelFactory(
    private val appContext: Context,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return SettingsViewModel(
            preferences = UserPreferencesRepository(appContext),
            alertHistory = AlertHistoryRepository(appContext),
        ) as T
    }
}
