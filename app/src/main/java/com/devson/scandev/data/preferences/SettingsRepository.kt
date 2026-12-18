package com.devson.scandev.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "scanner_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val AUTO_ZOOM = booleanPreferencesKey("auto_zoom_enabled")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val BEEP = booleanPreferencesKey("beep_enabled")
        val AUTO_OPEN_URLS = booleanPreferencesKey("auto_open_urls")
        val SAVE_HISTORY = booleanPreferencesKey("save_history_enabled")
    }

    val settingsFlow: Flow<ScannerSettings> = context.settingsDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            ScannerSettings(
                isAutoZoomEnabled = prefs[Keys.AUTO_ZOOM] ?: true,
                isHapticsEnabled = prefs[Keys.HAPTICS] ?: true,
                isBeepEnabled = prefs[Keys.BEEP] ?: false,
                isAutoOpenUrls = prefs[Keys.AUTO_OPEN_URLS] ?: false,
                isSaveHistoryEnabled = prefs[Keys.SAVE_HISTORY] ?: true
            )
        }

    suspend fun setAutoZoomEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_ZOOM] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setBeepEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.BEEP] = enabled }
    }

    suspend fun setAutoOpenUrls(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_OPEN_URLS] = enabled }
    }

    suspend fun setSaveHistoryEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SAVE_HISTORY] = enabled }
    }
}
