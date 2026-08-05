package com.pampai.asistentemovilidad.core.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.userSettingsDataStore by preferencesDataStore(name = "user_settings")

class UserPreferencesRepository(private val context: Context) {

    val settings: Flow<UserSettings> = context.userSettingsDataStore.data.map { prefs ->
        UserSettings(
            speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f,
            verboseFeedback = prefs[Keys.VERBOSE_FEEDBACK] ?: true,
            emergencyContactName = prefs[Keys.CONTACT_NAME] ?: "",
            emergencyContactPhone = prefs[Keys.CONTACT_PHONE] ?: "",
        )
    }

    suspend fun updateSpeechRate(rate: Float) {
        context.userSettingsDataStore.edit { it[Keys.SPEECH_RATE] = rate }
    }

    suspend fun updateVerboseFeedback(enabled: Boolean) {
        context.userSettingsDataStore.edit { it[Keys.VERBOSE_FEEDBACK] = enabled }
    }

    suspend fun updateEmergencyContact(name: String, phone: String) {
        context.userSettingsDataStore.edit {
            it[Keys.CONTACT_NAME] = name
            it[Keys.CONTACT_PHONE] = phone
        }
    }

    private object Keys {
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val VERBOSE_FEEDBACK = booleanPreferencesKey("verbose_feedback")
        val CONTACT_NAME = stringPreferencesKey("emergency_contact_name")
        val CONTACT_PHONE = stringPreferencesKey("emergency_contact_phone")
    }
}
