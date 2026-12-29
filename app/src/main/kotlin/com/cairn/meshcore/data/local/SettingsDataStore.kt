package com.cairn.meshcore.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cairn.meshcore.protocol.MeshCoreConstants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "cairn_settings")

data class AppPreferences(
    val themeId: String = "dark",
    val languageTag: String = "pl",
    val autoReconnect: Boolean = true,
    val backgroundServiceEnabled: Boolean = true,
    val lastTransportType: String = "",
    val lastBleAddress: String = "",
    val lastBleName: String = "",
    val lastTcpHost: String = "192.168.4.1",
    val lastTcpPort: Int = MeshCoreConstants.DEFAULT_TCP_PORT
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val LANGUAGE_TAG = stringPreferencesKey("language_tag")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val BG_SERVICE = booleanPreferencesKey("bg_service")
        val LAST_TRANSPORT = stringPreferencesKey("last_transport")
        val LAST_BLE_ADDR = stringPreferencesKey("last_ble_addr")
        val LAST_BLE_NAME = stringPreferencesKey("last_ble_name")
        val LAST_TCP_HOST = stringPreferencesKey("last_tcp_host")
        val LAST_TCP_PORT = intPreferencesKey("last_tcp_port")
    }

    val preferences: Flow<AppPreferences> = context.dataStore.data.map { p ->
        AppPreferences(
            themeId = p[Keys.THEME_ID] ?: "dark",
            languageTag = p[Keys.LANGUAGE_TAG] ?: "pl",
            autoReconnect = p[Keys.AUTO_RECONNECT] ?: true,
            backgroundServiceEnabled = p[Keys.BG_SERVICE] ?: true,
            lastTransportType = p[Keys.LAST_TRANSPORT] ?: "",
            lastBleAddress = p[Keys.LAST_BLE_ADDR] ?: "",
            lastBleName = p[Keys.LAST_BLE_NAME] ?: "",
            lastTcpHost = p[Keys.LAST_TCP_HOST] ?: "192.168.4.1",
            lastTcpPort = p[Keys.LAST_TCP_PORT] ?: MeshCoreConstants.DEFAULT_TCP_PORT
        )
    }

    suspend fun setThemeId(themeId: String) {
        context.dataStore.edit { it[Keys.THEME_ID] = themeId }
    }

    suspend fun setLanguageTag(tag: String) {
        context.dataStore.edit { it[Keys.LANGUAGE_TAG] = tag }
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_RECONNECT] = enabled }
    }

    suspend fun setBackgroundService(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BG_SERVICE] = enabled }
    }

    suspend fun saveLastBle(address: String, name: String) {
        context.dataStore.edit {
            it[Keys.LAST_TRANSPORT] = "BLE"
            it[Keys.LAST_BLE_ADDR] = address
            it[Keys.LAST_BLE_NAME] = name
        }
    }

    suspend fun saveLastTcp(host: String, port: Int) {
        context.dataStore.edit {
            it[Keys.LAST_TRANSPORT] = "TCP_WIFI"
            it[Keys.LAST_TCP_HOST] = host
            it[Keys.LAST_TCP_PORT] = port
        }
    }
}
