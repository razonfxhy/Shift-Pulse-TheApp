package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.shiftPulseDataStore: DataStore<Preferences> by preferencesDataStore(name = "shiftpulse_prefs")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromRaw(raw: String?): ThemeMode {
            return entries.firstOrNull { it.name == raw } ?: SYSTEM
        }
    }
}

class ThemePreferenceStore(private val context: Context) {
    private val themeModeKey = stringPreferencesKey("theme_mode")

    val themeModeFlow: Flow<ThemeMode> = context.applicationContext.shiftPulseDataStore.data
        .map { prefs -> ThemeMode.fromRaw(prefs[themeModeKey]) }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.applicationContext.shiftPulseDataStore.edit { prefs ->
            prefs[themeModeKey] = mode.name
        }
    }
}
