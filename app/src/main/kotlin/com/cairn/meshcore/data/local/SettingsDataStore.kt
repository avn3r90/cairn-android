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
    val autoRetryEnabled: Boolean = false,
    val backgroundServiceEnabled: Boolean = true,
    val lastTransportType: String = "",
    val lastBleAddress: String = "",
    val lastBleName: String = "",
    val lastTcpHost: String = "192.168.4.1",
    val lastTcpPort: Int = MeshCoreConstants.DEFAULT_TCP_PORT,
    val quickRepliesRaw: String = "",
    val recentEmojisRaw: String = "",
    val defaultFloodScope: String = "",
    val mapTileSource: String = "OSM_ONLINE",
    val offlineTilesPath: String = "",
    val mapShowRoutes: Boolean = true,
    val mapShowOnlyFavorites: Boolean = false,
    val pathHashMode: Int = 0,
    val autoSyncClock: Boolean = true,
    val savedRegionsRaw: String = ""
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val LANGUAGE_TAG = stringPreferencesKey("language_tag")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val AUTO_RETRY = booleanPreferencesKey("auto_retry")
        val BG_SERVICE = booleanPreferencesKey("bg_service")
        val LAST_TRANSPORT = stringPreferencesKey("last_transport")
        val LAST_BLE_ADDR = stringPreferencesKey("last_ble_addr")
        val LAST_BLE_NAME = stringPreferencesKey("last_ble_name")
        val LAST_TCP_HOST = stringPreferencesKey("last_tcp_host")
        val LAST_TCP_PORT = intPreferencesKey("last_tcp_port")
        val QUICK_REPLIES = stringPreferencesKey("quick_replies")
        val RECENT_EMOJIS = stringPreferencesKey("recent_emojis")
        val DEFAULT_SCOPE = stringPreferencesKey("default_flood_scope")
        val MAP_TILE_SOURCE = stringPreferencesKey("map_tile_source")
        val OFFLINE_TILES_PATH = stringPreferencesKey("offline_tiles_path")
        val MAP_SHOW_ROUTES = booleanPreferencesKey("map_show_routes")
        val MAP_SHOW_ONLY_FAVS = booleanPreferencesKey("map_show_only_favs")
        val PATH_HASH_MODE = intPreferencesKey("path_hash_mode")
        val AUTO_SYNC_CLOCK = booleanPreferencesKey("auto_sync_clock")
        val SAVED_REGIONS = stringPreferencesKey("saved_regions")
    }

    val preferences: Flow<AppPreferences> = context.dataStore.data.map { p ->
        AppPreferences(
            themeId = p[Keys.THEME_ID] ?: "dark",
            languageTag = p[Keys.LANGUAGE_TAG] ?: "pl",
            autoReconnect = p[Keys.AUTO_RECONNECT] ?: true,
            autoRetryEnabled = p[Keys.AUTO_RETRY] ?: false,
            backgroundServiceEnabled = p[Keys.BG_SERVICE] ?: true,
            lastTransportType = p[Keys.LAST_TRANSPORT] ?: "",
            lastBleAddress = p[Keys.LAST_BLE_ADDR] ?: "",
            lastBleName = p[Keys.LAST_BLE_NAME] ?: "",
            lastTcpHost = p[Keys.LAST_TCP_HOST] ?: "192.168.4.1",
            lastTcpPort = p[Keys.LAST_TCP_PORT] ?: MeshCoreConstants.DEFAULT_TCP_PORT,
            quickRepliesRaw = p[Keys.QUICK_REPLIES] ?: "",
            recentEmojisRaw = p[Keys.RECENT_EMOJIS] ?: "",
            defaultFloodScope = p[Keys.DEFAULT_SCOPE] ?: "",
            mapTileSource = p[Keys.MAP_TILE_SOURCE] ?: "OSM_ONLINE",
            offlineTilesPath = p[Keys.OFFLINE_TILES_PATH] ?: "",
            mapShowRoutes = p[Keys.MAP_SHOW_ROUTES] ?: true,
            mapShowOnlyFavorites = p[Keys.MAP_SHOW_ONLY_FAVS] ?: false,
            pathHashMode = (p[Keys.PATH_HASH_MODE] ?: 0).coerceIn(0, 2),
            autoSyncClock = p[Keys.AUTO_SYNC_CLOCK] ?: true,
            savedRegionsRaw = p[Keys.SAVED_REGIONS] ?: ""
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

    suspend fun setAutoRetry(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_RETRY] = enabled }
    }

    suspend fun setBackgroundService(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BG_SERVICE] = enabled }
    }

    suspend fun setQuickReplies(replies: List<String>) {
        context.dataStore.edit { it[Keys.QUICK_REPLIES] = replies.joinToString("\n") }
    }

    suspend fun setRecentEmojis(emojis: List<String>) {
        context.dataStore.edit { it[Keys.RECENT_EMOJIS] = emojis.take(24).joinToString(",") }
    }

    suspend fun setDefaultFloodScope(region: String) {
        context.dataStore.edit { it[Keys.DEFAULT_SCOPE] = region }
    }

    suspend fun setMapTileSource(source: String) {
        context.dataStore.edit { it[Keys.MAP_TILE_SOURCE] = source }
    }

    suspend fun setOfflineTilesPath(path: String) {
        context.dataStore.edit { it[Keys.OFFLINE_TILES_PATH] = path }
    }

    suspend fun setMapShowRoutes(show: Boolean) {
        context.dataStore.edit { it[Keys.MAP_SHOW_ROUTES] = show }
    }

    suspend fun setMapShowOnlyFavorites(onlyFavs: Boolean) {
        context.dataStore.edit { it[Keys.MAP_SHOW_ONLY_FAVS] = onlyFavs }
    }

    suspend fun setPathHashMode(mode: Int) {
        context.dataStore.edit { it[Keys.PATH_HASH_MODE] = mode.coerceIn(0, 2) }
    }

    suspend fun setAutoSyncClock(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SYNC_CLOCK] = enabled }
    }

    suspend fun setSavedRegions(regions: List<String>) {
        context.dataStore.edit {
            it[Keys.SAVED_REGIONS] = regions.map { r -> r.trim() }.filter { r -> r.isNotEmpty() }.distinct().joinToString("\n")
        }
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
