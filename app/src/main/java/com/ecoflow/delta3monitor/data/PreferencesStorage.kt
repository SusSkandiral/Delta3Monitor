package com.ecoflow.delta3monitor.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ecoflow.delta3monitor.model.AcOutletConfig
import com.ecoflow.delta3monitor.model.ApiRegion
import com.ecoflow.delta3monitor.model.ConnectionConfig
import com.ecoflow.delta3monitor.model.ConnectionMode
import com.ecoflow.delta3monitor.model.Delta3State
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "delta3_prefs")

class PreferencesStorage(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val CONNECTION_MODE = stringPreferencesKey("connection_mode")
        val API_REGION = stringPreferencesKey("api_region")
        val ACCESS_KEY = stringPreferencesKey("access_key")
        val SECRET_KEY = stringPreferencesKey("secret_key")
        val DEVICE_SN = stringPreferencesKey("device_sn")
        val LOCAL_IP = stringPreferencesKey("local_ip")
        val SETUP_DONE = booleanPreferencesKey("setup_done")
        val OUTLET_CONFIGS = stringPreferencesKey("outlet_configs_json")
        val LAST_STATE = stringPreferencesKey("last_state_json")
        val LAST_GRID_ONLINE = booleanPreferencesKey("last_grid_online")
        val LAST_ALERT_TIME = intPreferencesKey("last_alert_epoch_sec")
    }

    val connectionConfigFlow: Flow<ConnectionConfig> = context.dataStore.data.map { prefs ->
        ConnectionConfig(
            mode = prefs[Keys.CONNECTION_MODE]?.let {
                runCatching { ConnectionMode.valueOf(it) }.getOrNull()
            } ?: ConnectionMode.DEMO,
            region = prefs[Keys.API_REGION]?.let {
                runCatching { ApiRegion.valueOf(it) }.getOrNull()
            } ?: ApiRegion.EU,
            accessKey = prefs[Keys.ACCESS_KEY] ?: "",
            secretKey = prefs[Keys.SECRET_KEY] ?: "",
            deviceSn = prefs[Keys.DEVICE_SN] ?: "EF-D3-DEMO-001",
            localStationIp = prefs[Keys.LOCAL_IP] ?: "192.168.1.55",
            isSetupCompleted = prefs[Keys.SETUP_DONE] ?: false
        )
    }

    val outletConfigsFlow: Flow<List<AcOutletConfig>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.OUTLET_CONFIGS]
        if (raw.isNullOrBlank()) {
            defaultOutlets()
        } else {
            runCatching { json.decodeFromString<List<AcOutletConfig>>(raw) }
                .getOrElse { defaultOutlets() }
        }
    }

    val cachedStateFlow: Flow<Delta3State> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.LAST_STATE]
        if (raw.isNullOrBlank()) {
            Delta3State()
        } else {
            runCatching { json.decodeFromString<Delta3State>(raw) }
                .getOrElse { Delta3State() }
        }
    }

    suspend fun saveConnectionConfig(config: ConnectionConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CONNECTION_MODE] = config.mode.name
            prefs[Keys.API_REGION] = config.region.name
            prefs[Keys.ACCESS_KEY] = config.accessKey.trim()
            prefs[Keys.SECRET_KEY] = config.secretKey.trim()
            prefs[Keys.DEVICE_SN] = config.deviceSn.trim()
            prefs[Keys.LOCAL_IP] = config.localStationIp.trim()
            prefs[Keys.SETUP_DONE] = config.isSetupCompleted
        }
    }

    suspend fun saveOutletConfigs(configs: List<AcOutletConfig>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.OUTLET_CONFIGS] = json.encodeToString(configs)
        }
    }

    suspend fun saveCachedState(state: Delta3State) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_STATE] = json.encodeToString(state)
        }
    }

    suspend fun getLastGridOnline(): Boolean {
        return context.dataStore.data.first()[Keys.LAST_GRID_ONLINE] ?: true
    }

    suspend fun setLastGridOnline(online: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_GRID_ONLINE] = online
        }
    }

    companion object {
        fun defaultOutlets(): List<AcOutletConfig> = listOf(
            AcOutletConfig(index = 1, customName = "Холодильник", calibratedWatts = 120),
            AcOutletConfig(index = 2, customName = "Котёл", calibratedWatts = 75),
            AcOutletConfig(index = 3, customName = "Ноутбук", calibratedWatts = 45),
            AcOutletConfig(index = 4, customName = "Освещение", calibratedWatts = 12)
        )
    }
}
