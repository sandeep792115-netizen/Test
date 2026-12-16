package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.library.BackupCodec
import com.example.model.AppSettings
import com.example.model.DspConfig
import com.example.model.ThemeConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.auralisDataStore by preferencesDataStore(name = "auralis_prefs")

data class SavedPlaybackSession(
    val queueIds: List<String> = emptyList(),
    val index: Int = 0,
    val positionMs: Long = 0L
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val THEME_JSON = stringPreferencesKey("theme_json")
        val SETTINGS_JSON = stringPreferencesKey("settings_json")
        val DSP_JSON = stringPreferencesKey("dsp_json")
        val CUSTOM_EQ_FREQS = stringPreferencesKey("custom_eq_freqs")
        val LAST_QUEUE_IDS = stringPreferencesKey("last_queue_ids")
        val LAST_QUEUE_INDEX = intPreferencesKey("last_queue_index")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
    }

    val themeConfig: Flow<ThemeConfig> = context.auralisDataStore.data.map { prefs ->
        prefs[Keys.THEME_JSON]?.let {
            runCatching { BackupCodec.themeConfigFromJson(JSONObject(it)) }.getOrNull()
        } ?: ThemeConfig()
    }

    val appSettings: Flow<AppSettings> = context.auralisDataStore.data.map { prefs ->
        prefs[Keys.SETTINGS_JSON]?.let {
            runCatching { BackupCodec.settingsFromJson(JSONObject(it)) }.getOrNull()
        } ?: AppSettings()
    }

    val dspConfig: Flow<DspConfig> = context.auralisDataStore.data.map { prefs ->
        prefs[Keys.DSP_JSON]?.let {
            runCatching { BackupCodec.dspConfigFromJson(JSONObject(it)) }.getOrNull()
        } ?: DspConfig()
    }

    suspend fun saveThemeConfig(config: ThemeConfig) {
        context.auralisDataStore.edit {
            it[Keys.THEME_JSON] = BackupCodec.themeConfigToJson(config).toString()
        }
    }

    suspend fun saveAppSettings(settings: AppSettings) {
        context.auralisDataStore.edit {
            it[Keys.SETTINGS_JSON] = BackupCodec.settingsToJson(settings).toString()
        }
    }

    suspend fun saveDspConfig(config: DspConfig) {
        context.auralisDataStore.edit {
            it[Keys.DSP_JSON] = BackupCodec.dspConfigToJson(config).toString()
        }
    }

    suspend fun saveCustomEqFreqs(freqs: List<Float>) {
        context.auralisDataStore.edit {
            it[Keys.CUSTOM_EQ_FREQS] = JSONArray(freqs.map { f -> f.toDouble() }).toString()
        }
    }

    suspend fun getCustomEqFreqs(): List<Float>? {
        val raw = context.auralisDataStore.data.first()[Keys.CUSTOM_EQ_FREQS] ?: return null
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.optDouble(it, 1000.0).toFloat() }
        }.getOrNull()
    }

    suspend fun savePlaybackSession(queueIds: List<String>, index: Int, positionMs: Long) {
        context.auralisDataStore.edit {
            it[Keys.LAST_QUEUE_IDS] = JSONArray(queueIds.take(300)).toString()
            it[Keys.LAST_QUEUE_INDEX] = index.coerceAtLeast(0)
            it[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    suspend fun loadPlaybackSession(): SavedPlaybackSession {
        val prefs = context.auralisDataStore.data.first()
        val ids = prefs[Keys.LAST_QUEUE_IDS]?.let { raw ->
            runCatching {
                val arr = JSONArray(raw)
                List(arr.length()) { arr.optString(it) }.filter { it.isNotEmpty() }
            }.getOrDefault(emptyList())
        } ?: emptyList()
        return SavedPlaybackSession(
            queueIds = ids,
            index = prefs[Keys.LAST_QUEUE_INDEX] ?: 0,
            positionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L
        )
    }

    suspend fun getThemeOnce(): ThemeConfig = themeConfig.first()
    suspend fun getSettingsOnce(): AppSettings = appSettings.first()
    suspend fun getDspOnce(): DspConfig = dspConfig.first()
}
