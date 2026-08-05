package com.pampai.asistentemovilidad.feature.sos

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.pampai.asistentemovilidad.core.data.settings.UserPreferencesRepository

class SosViewModelFactory(private val appContext: Context) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return SosViewModel(UserPreferencesRepository(appContext)) as T
    }
}
