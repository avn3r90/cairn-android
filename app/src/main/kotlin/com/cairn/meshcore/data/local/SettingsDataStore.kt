package com.cairn.meshcore.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cairn.meshcore.protocol.MeshCoreConstants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "cairn_settings")

data class SavedCompanionEntry(
    val id: String,
    val name: String,
    val transportType: String,
    val addressOrHost: String,
    val port: Int = 5000,
    val lastConnectedMs: Long = 0L
)

data class AppPreferences(
    val themeId: String = "corefield_obsidian",
    val homeLayoutStyle: String = "hud",
    val languageTag: String = "pl",
    val autoReconnect: Boolean = true,
    val autoRetryEnabled: Boolean = false,
    val backgroundServiceEnabled: Boolean = true,
    val keepScreenOn: Boolean = false,
    val localContactArchiveEnabled: Boolean = true,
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
    val mapShowRoutes: Boolean = false,
    val mapShowOnlyFavorites: Boolean = false,
    val pathHashMode: Int = 0,
    val autoSyncClock: Boolean = true,
    val autoAdvertOnConnect: Boolean = true,
    val lastAutoAdvertMs: Long = 0L,
    val usePhoneLocationForAdvert: Boolean = false,
    val advertIntervalMinutes: Int = 0,
    val advertLocationFuzzMeters: Int = 0,
    val savedRegionsRaw: String = "",
    val activeProfileId: String = "",
    val activeProfileName: String = "",
    val notifyDm: Boolean = true,
    val notifyChannel: Boolean = true,
    val notifyMentions: Boolean = true,
    val notifyCustomKeywords: Boolean = true,
    val customNotifyPatternsRaw: String = "",
    val notifyAdverts: Boolean = false,
    val notifyReconnectMessages: Boolean = true,
    val batteryType: String = "LION",
    val batteryCapacityMah: Int = 2000,
    val notifyLowBattery: Boolean = true,
    val lowBatteryThresholdPct: Int = 15,
    val channelSortMode: String = "LATEST",
    val channelManualOrderRaw: String = "",
    val favoriteChannelIndicesRaw: String = "",
    val savedCompanionsRaw: String = "",
    val lastSeenVersionCode: Int = 0,
    val observerApiUrl: String = DEFAULT_OBSERVER_API_URL,
    val litescopeFallbackEnabled: Boolean = false,
    val litescopeFallbackUrl: String = DEFAULT_LITESCOPE_URL,
    val messageFontId: String = "montserrat",
    val messageFontSizeSp: Int = 14,
    val autoUpdateEnabled: Boolean = true,
    val autoUpdateIntervalHours: Int = 5,
    val lastUpdateCheckMs: Long = 0L,
    val dismissedUpdateTag: String = "",
    val spamFilterEnabled: Boolean = false,
    val spamBlockDuplicates: Boolean = true,
    val spamBlockLinks: Boolean = false,
    val spamBlockedKeywordsRaw: String = ""
) {
    companion object {
        const val DEFAULT_OBSERVER_API_URL = "https://mapa.routemeshcore.com"
        const val DEFAULT_LITESCOPE_URL = "https://litescope.riko.dev"
    }

    fun parsedSavedCompanions(): List<SavedCompanionEntry> = savedCompanionsRaw
        .split("\n")
        .filter { it.isNotBlank() }
        .mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size < 4) return@mapNotNull null
            SavedCompanionEntry(
                id = parts[0],
                name = parts[1],
                transportType = parts[2],
                addressOrHost = parts[3],
                port = parts.getOrNull(4)?.toIntOrNull() ?: 5000,
                lastConnectedMs = parts.getOrNull(5)?.toLongOrNull() ?: 0L
            )
        }
        .sortedByDescending { it.lastConnectedMs }
}

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val HOME_LAYOUT_STYLE = stringPreferencesKey("home_layout_style")
        val LANGUAGE_TAG = stringPreferencesKey("language_tag")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val AUTO_RETRY = booleanPreferencesKey("auto_retry")
        val BG_SERVICE = booleanPreferencesKey("bg_service")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val LOCAL_CONTACT_ARCHIVE_ENABLED = booleanPreferencesKey("local_contact_archive_enabled")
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
        val AUTO_ADVERT_ON_CONNECT = booleanPreferencesKey("auto_advert_on_connect")
        val LAST_AUTO_ADVERT_MS = longPreferencesKey("last_auto_advert_ms")
        val USE_PHONE_LOC_FOR_ADV = booleanPreferencesKey("use_phone_loc_for_adv")
        val ADVERT_INTERVAL_MIN = intPreferencesKey("advert_interval_min")
        val ADVERT_LOC_FUZZ_METERS = intPreferencesKey("advert_loc_fuzz_meters")
        val SAVED_REGIONS = stringPreferencesKey("saved_regions")
        val ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
        val ACTIVE_PROFILE_NAME = stringPreferencesKey("active_profile_name")
        val NOTIFY_DM = booleanPreferencesKey("notify_dm")
        val NOTIFY_CHANNEL = booleanPreferencesKey("notify_channel")
        val NOTIFY_MENTIONS = booleanPreferencesKey("notify_mentions")
        val NOTIFY_CUSTOM_KEYWORDS = booleanPreferencesKey("notify_custom_keywords")
        val CUSTOM_NOTIFY_PATTERNS = stringPreferencesKey("custom_notify_patterns_raw")
        val NOTIFY_ADVERTS = booleanPreferencesKey("notify_adverts")
        val NOTIFY_RECONNECT_MESSAGES = booleanPreferencesKey("notify_reconnect_messages")
        val BATTERY_TYPE = stringPreferencesKey("battery_type")
        val BATTERY_CAPACITY = intPreferencesKey("battery_capacity_mah")
        val NOTIFY_LOW_BATT = booleanPreferencesKey("notify_low_battery")
        val LOW_BATT_THRESHOLD = intPreferencesKey("low_battery_threshold")
        val CHANNEL_SORT_MODE = stringPreferencesKey("channel_sort_mode")
        val CHANNEL_MANUAL_ORDER = stringPreferencesKey("channel_manual_order")
        val FAVORITE_CHANNELS = stringPreferencesKey("favorite_channels")
        val SAVED_COMPANIONS = stringPreferencesKey("saved_companions")
        val LAST_SEEN_VERSION_CODE = intPreferencesKey("last_seen_version_code")
        val OBSERVER_API_URL = stringPreferencesKey("observer_api_url")
        val LITESCOPE_FALLBACK_ENABLED = booleanPreferencesKey("litescope_fallback_enabled")
        val LITESCOPE_FALLBACK_URL = stringPreferencesKey("litescope_fallback_url")
        val MESSAGE_FONT_ID = stringPreferencesKey("message_font_id")
        val MESSAGE_FONT_SIZE_SP = intPreferencesKey("message_font_size_sp")
        val AUTO_UPDATE_ENABLED = booleanPreferencesKey("auto_update_enabled")
        val AUTO_UPDATE_INTERVAL_HOURS = intPreferencesKey("auto_update_interval_hours")
        val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
        val DISMISSED_UPDATE_TAG = stringPreferencesKey("dismissed_update_tag")
        val SPAM_FILTER_ENABLED = booleanPreferencesKey("spam_filter_enabled")
        val SPAM_BLOCK_DUPLICATES = booleanPreferencesKey("spam_block_duplicates")
        val SPAM_BLOCK_LINKS = booleanPreferencesKey("spam_block_links")
        val SPAM_BLOCKED_KEYWORDS = stringPreferencesKey("spam_blocked_keywords")
    }

    val preferences: Flow<AppPreferences> = context.dataStore.data.map { p ->
        AppPreferences(
            themeId = p[Keys.THEME_ID] ?: "corefield_obsidian",
            homeLayoutStyle = p[Keys.HOME_LAYOUT_STYLE] ?: "hud",
            languageTag = p[Keys.LANGUAGE_TAG] ?: "pl",
            autoReconnect = p[Keys.AUTO_RECONNECT] ?: true,
            autoRetryEnabled = p[Keys.AUTO_RETRY] ?: false,
            backgroundServiceEnabled = p[Keys.BG_SERVICE] ?: true,
            keepScreenOn = p[Keys.KEEP_SCREEN_ON] ?: false,
            localContactArchiveEnabled = p[Keys.LOCAL_CONTACT_ARCHIVE_ENABLED] ?: true,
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
            mapShowRoutes = p[Keys.MAP_SHOW_ROUTES] ?: false,
            mapShowOnlyFavorites = p[Keys.MAP_SHOW_ONLY_FAVS] ?: false,
            pathHashMode = (p[Keys.PATH_HASH_MODE] ?: 0).coerceIn(0, 2),
            autoSyncClock = p[Keys.AUTO_SYNC_CLOCK] ?: true,
            autoAdvertOnConnect = p[Keys.AUTO_ADVERT_ON_CONNECT] ?: true,
            lastAutoAdvertMs = p[Keys.LAST_AUTO_ADVERT_MS] ?: 0L,
            usePhoneLocationForAdvert = p[Keys.USE_PHONE_LOC_FOR_ADV] ?: false,
            advertIntervalMinutes = (p[Keys.ADVERT_INTERVAL_MIN] ?: 0).coerceIn(0, 360),
            advertLocationFuzzMeters = (p[Keys.ADVERT_LOC_FUZZ_METERS] ?: 0).coerceIn(0, 3000),
            savedRegionsRaw = p[Keys.SAVED_REGIONS] ?: "",
            activeProfileId = p[Keys.ACTIVE_PROFILE_ID] ?: "",
            activeProfileName = p[Keys.ACTIVE_PROFILE_NAME] ?: "",
            notifyDm = p[Keys.NOTIFY_DM] ?: true,
            notifyChannel = p[Keys.NOTIFY_CHANNEL] ?: true,
            notifyMentions = p[Keys.NOTIFY_MENTIONS] ?: true,
            notifyCustomKeywords = p[Keys.NOTIFY_CUSTOM_KEYWORDS] ?: true,
            customNotifyPatternsRaw = p[Keys.CUSTOM_NOTIFY_PATTERNS] ?: "",
            notifyAdverts = p[Keys.NOTIFY_ADVERTS] ?: false,
            notifyReconnectMessages = p[Keys.NOTIFY_RECONNECT_MESSAGES] ?: true,
            batteryType = p[Keys.BATTERY_TYPE] ?: "LION",
            batteryCapacityMah = p[Keys.BATTERY_CAPACITY] ?: 2000,
            notifyLowBattery = p[Keys.NOTIFY_LOW_BATT] ?: true,
            lowBatteryThresholdPct = (p[Keys.LOW_BATT_THRESHOLD] ?: 15).coerceIn(5, 50),
            channelSortMode = p[Keys.CHANNEL_SORT_MODE] ?: "LATEST",
            channelManualOrderRaw = p[Keys.CHANNEL_MANUAL_ORDER] ?: "",
            favoriteChannelIndicesRaw = p[Keys.FAVORITE_CHANNELS] ?: "",
            savedCompanionsRaw = p[Keys.SAVED_COMPANIONS] ?: "",
            lastSeenVersionCode = p[Keys.LAST_SEEN_VERSION_CODE] ?: 0,
            observerApiUrl = (p[Keys.OBSERVER_API_URL] ?: AppPreferences.DEFAULT_OBSERVER_API_URL)
                .trim()
                .trimEnd('/')
                .ifBlank { AppPreferences.DEFAULT_OBSERVER_API_URL },
            litescopeFallbackEnabled = p[Keys.LITESCOPE_FALLBACK_ENABLED] ?: false,
            litescopeFallbackUrl = (p[Keys.LITESCOPE_FALLBACK_URL] ?: AppPreferences.DEFAULT_LITESCOPE_URL)
                .trim()
                .trimEnd('/')
                .ifBlank { AppPreferences.DEFAULT_LITESCOPE_URL },
            messageFontId = p[Keys.MESSAGE_FONT_ID] ?: "montserrat",
            messageFontSizeSp = (p[Keys.MESSAGE_FONT_SIZE_SP] ?: 14).coerceIn(11, 22),
            autoUpdateEnabled = p[Keys.AUTO_UPDATE_ENABLED] ?: true,
            autoUpdateIntervalHours = (p[Keys.AUTO_UPDATE_INTERVAL_HOURS] ?: 5).coerceIn(1, 24),
            lastUpdateCheckMs = p[Keys.LAST_UPDATE_CHECK_MS] ?: 0L,
            dismissedUpdateTag = p[Keys.DISMISSED_UPDATE_TAG] ?: ""
            ,
            spamFilterEnabled = p[Keys.SPAM_FILTER_ENABLED] ?: false,
            spamBlockDuplicates = p[Keys.SPAM_BLOCK_DUPLICATES] ?: true,
            spamBlockLinks = p[Keys.SPAM_BLOCK_LINKS] ?: false,
            spamBlockedKeywordsRaw = p[Keys.SPAM_BLOCKED_KEYWORDS] ?: ""
        )
    }

    suspend fun setThemeId(themeId: String) {
        context.dataStore.edit {
            it[Keys.THEME_ID] = themeId
            val pid = it[Keys.ACTIVE_PROFILE_ID].orEmpty()
            if (pid.isNotEmpty()) it[stringPreferencesKey("prof_${pid}_theme_id")] = themeId
        }
    }

    suspend fun setHomeLayoutStyle(style: String) {
        context.dataStore.edit { it[Keys.HOME_LAYOUT_STYLE] = style }
    }

    suspend fun setLanguageTag(tag: String) {
        context.dataStore.edit { it[Keys.LANGUAGE_TAG] = tag }
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_RECONNECT] = enabled }
    }

    suspend fun setAutoRetry(enabled: Boolean) {
        context.dataStore.edit {
            it[Keys.AUTO_RETRY] = enabled
            val pid = it[Keys.ACTIVE_PROFILE_ID] ?: ""
            if (pid.isNotEmpty()) it[booleanPreferencesKey("prof_${pid}_auto_retry")] = enabled
        }
    }

    suspend fun setBackgroundService(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BG_SERVICE] = enabled }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setLocalContactArchiveEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOCAL_CONTACT_ARCHIVE_ENABLED] = enabled }
    }

    suspend fun setQuickReplies(replies: List<String>) {
        context.dataStore.edit { it[Keys.QUICK_REPLIES] = replies.joinToString("\n") }
    }

    suspend fun setRecentEmojis(emojis: List<String>) {
        context.dataStore.edit { it[Keys.RECENT_EMOJIS] = emojis.take(24).joinToString(",") }
    }

    suspend fun setDefaultFloodScope(region: String) {
        context.dataStore.edit {
            it[Keys.DEFAULT_SCOPE] = region
            val pid = it[Keys.ACTIVE_PROFILE_ID] ?: ""
            if (pid.isNotEmpty()) it[stringPreferencesKey("prof_${pid}_default_scope")] = region
        }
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
        val m = mode.coerceIn(0, 2)
        context.dataStore.edit {
            it[Keys.PATH_HASH_MODE] = m
            val pid = it[Keys.ACTIVE_PROFILE_ID] ?: ""
            if (pid.isNotEmpty()) it[intPreferencesKey("prof_${pid}_path_hash")] = m
        }
    }

    suspend fun setAutoSyncClock(enabled: Boolean) {
        context.dataStore.edit {
            it[Keys.AUTO_SYNC_CLOCK] = enabled
            val pid = it[Keys.ACTIVE_PROFILE_ID] ?: ""
            if (pid.isNotEmpty()) it[booleanPreferencesKey("prof_${pid}_auto_sync")] = enabled
        }
    }

    suspend fun setAutoAdvertOnConnect(enabled: Boolean) {
        context.dataStore.edit {
            it[Keys.AUTO_ADVERT_ON_CONNECT] = enabled
            val pid = it[Keys.ACTIVE_PROFILE_ID] ?: ""
            if (pid.isNotEmpty()) it[booleanPreferencesKey("prof_${pid}_auto_advert_on_connect")] = enabled
        }
    }

    suspend fun setLastAutoAdvertMs(timestampMs: Long) {
        context.dataStore.edit {
            it[Keys.LAST_AUTO_ADVERT_MS] = timestampMs
            val pid = it[Keys.ACTIVE_PROFILE_ID] ?: ""
            if (pid.isNotEmpty()) it[longPreferencesKey("prof_${pid}_last_auto_advert_ms")] = timestampMs
        }
    }

    suspend fun setAdvertLocationAndInterval(
        usePhoneLoc: Boolean,
        intervalMinutes: Int,
        fuzzMeters: Int
    ) {
        val cleanInterval = intervalMinutes.coerceIn(0, 360)
        val cleanFuzz = fuzzMeters.coerceIn(0, 3000)
        context.dataStore.edit {
            it[Keys.USE_PHONE_LOC_FOR_ADV] = usePhoneLoc
            it[Keys.ADVERT_INTERVAL_MIN] = cleanInterval
            it[Keys.ADVERT_LOC_FUZZ_METERS] = cleanFuzz
            val pid = it[Keys.ACTIVE_PROFILE_ID] ?: ""
            if (pid.isNotEmpty()) {
                it[booleanPreferencesKey("prof_${pid}_use_phone_loc_adv")] = usePhoneLoc
                it[intPreferencesKey("prof_${pid}_adv_interval_min")] = cleanInterval
                it[intPreferencesKey("prof_${pid}_adv_fuzz_m")] = cleanFuzz
            }
        }
    }

    suspend fun setNotifyDm(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFY_DM] = enabled }
    }

    suspend fun setNotifyChannel(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFY_CHANNEL] = enabled }
    }

    suspend fun setNotifyMentions(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFY_MENTIONS] = enabled }
    }

    suspend fun setCustomNotificationConfig(enabled: Boolean, patternsRaw: String) {
        context.dataStore.edit {
            it[Keys.NOTIFY_CUSTOM_KEYWORDS] = enabled
            it[Keys.CUSTOM_NOTIFY_PATTERNS] = patternsRaw
        }
    }

    suspend fun setNotifyAdverts(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFY_ADVERTS] = enabled }
    }

    suspend fun setNotifyReconnectMessages(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFY_RECONNECT_MESSAGES] = enabled }
    }

    suspend fun setBatteryConfig(type: String, capacityMah: Int, notifyLow: Boolean, thresholdPct: Int) {
        context.dataStore.edit {
            it[Keys.BATTERY_TYPE] = type
            it[Keys.BATTERY_CAPACITY] = capacityMah.coerceIn(100, 50000)
            it[Keys.NOTIFY_LOW_BATT] = notifyLow
            it[Keys.LOW_BATT_THRESHOLD] = thresholdPct.coerceIn(5, 50)
            val pid = it[Keys.ACTIVE_PROFILE_ID] ?: ""
            if (pid.isNotEmpty()) {
                it[stringPreferencesKey("prof_${pid}_batt_type")] = type
                it[intPreferencesKey("prof_${pid}_batt_cap")] = capacityMah.coerceIn(100, 50000)
            }
        }
    }

    suspend fun setSavedRegions(regions: List<String>) {
        val encoded = regions.map { r -> r.trim() }.filter { r -> r.isNotEmpty() }.distinct().joinToString("\n")
        context.dataStore.edit {
            it[Keys.SAVED_REGIONS] = encoded
            val pid = it[Keys.ACTIVE_PROFILE_ID] ?: ""
            if (pid.isNotEmpty()) it[stringPreferencesKey("prof_${pid}_regions")] = encoded
        }
    }

    suspend fun switchProfile(profileId: String, nodeName: String): Boolean {
        if (profileId.isBlank()) return false
        var isNewProfile = false
        context.dataStore.edit { p ->
            val seenKey = booleanPreferencesKey("prof_${profileId}_seen")
            val isKnown = p[seenKey] == true
            isNewProfile = !isKnown
            p[Keys.ACTIVE_PROFILE_ID] = profileId
            p[Keys.ACTIVE_PROFILE_NAME] = nodeName
            if (isKnown) {
                p[Keys.PATH_HASH_MODE] = (p[intPreferencesKey("prof_${profileId}_path_hash")] ?: 0).coerceIn(0, 2)
                p[Keys.DEFAULT_SCOPE] = p[stringPreferencesKey("prof_${profileId}_default_scope")] ?: ""
                p[Keys.SAVED_REGIONS] = p[stringPreferencesKey("prof_${profileId}_regions")] ?: ""
                p[Keys.AUTO_SYNC_CLOCK] = p[booleanPreferencesKey("prof_${profileId}_auto_sync")] ?: true
                p[Keys.AUTO_ADVERT_ON_CONNECT] = p[booleanPreferencesKey("prof_${profileId}_auto_advert_on_connect")] ?: true
                p[Keys.LAST_AUTO_ADVERT_MS] = p[longPreferencesKey("prof_${profileId}_last_auto_advert_ms")] ?: 0L
                p[Keys.USE_PHONE_LOC_FOR_ADV] = p[booleanPreferencesKey("prof_${profileId}_use_phone_loc_adv")] ?: false
                p[Keys.ADVERT_INTERVAL_MIN] = (p[intPreferencesKey("prof_${profileId}_adv_interval_min")] ?: 0).coerceIn(0, 360)
                p[Keys.ADVERT_LOC_FUZZ_METERS] = (p[intPreferencesKey("prof_${profileId}_adv_fuzz_m")] ?: 0).coerceIn(0, 3000)
                p[Keys.AUTO_RETRY] = p[booleanPreferencesKey("prof_${profileId}_auto_retry")] ?: false
                p[Keys.BATTERY_TYPE] = p[stringPreferencesKey("prof_${profileId}_batt_type")] ?: "LION"
                p[Keys.BATTERY_CAPACITY] = p[intPreferencesKey("prof_${profileId}_batt_cap")] ?: 2000
                p[Keys.THEME_ID] = p[stringPreferencesKey("prof_${profileId}_theme_id")]
                    ?: p[Keys.THEME_ID]
                    ?: "corefield_obsidian"
            } else {
                p[seenKey] = true
                val initialTheme = p[Keys.THEME_ID] ?: "corefield_obsidian"
                p[stringPreferencesKey("prof_${profileId}_theme_id")] = initialTheme
                p[intPreferencesKey("prof_${profileId}_path_hash")] = 0
                p[stringPreferencesKey("prof_${profileId}_default_scope")] = ""
                p[stringPreferencesKey("prof_${profileId}_regions")] = ""
                p[booleanPreferencesKey("prof_${profileId}_auto_sync")] = true
                p[booleanPreferencesKey("prof_${profileId}_auto_advert_on_connect")] = true
                p[longPreferencesKey("prof_${profileId}_last_auto_advert_ms")] = 0L
                p[booleanPreferencesKey("prof_${profileId}_use_phone_loc_adv")] = false
                p[intPreferencesKey("prof_${profileId}_adv_interval_min")] = 0
                p[intPreferencesKey("prof_${profileId}_adv_fuzz_m")] = 0
                p[booleanPreferencesKey("prof_${profileId}_auto_retry")] = false
                p[Keys.PATH_HASH_MODE] = 0
                p[Keys.DEFAULT_SCOPE] = ""
                p[Keys.SAVED_REGIONS] = ""
                p[Keys.AUTO_SYNC_CLOCK] = true
                p[Keys.AUTO_ADVERT_ON_CONNECT] = true
                p[Keys.LAST_AUTO_ADVERT_MS] = 0L
                p[Keys.USE_PHONE_LOC_FOR_ADV] = false
                p[Keys.ADVERT_INTERVAL_MIN] = 0
                p[Keys.ADVERT_LOC_FUZZ_METERS] = 0
                p[Keys.AUTO_RETRY] = false
            }
        }
        return isNewProfile
    }

    suspend fun saveChannelScope(profileId: String, channelIndex: Int, scope: String?) {
        if (profileId.isBlank()) return
        context.dataStore.edit { p ->
            val key = stringPreferencesKey("prof_${profileId}_ch_scope_$channelIndex")
            if (scope.isNullOrBlank()) p.remove(key) else p[key] = scope
        }
    }

    suspend fun getChannelScope(profileId: String, channelIndex: Int): String? {
        if (profileId.isBlank()) return null
        val prefs = context.dataStore.data.map { p -> p[stringPreferencesKey("prof_${profileId}_ch_scope_$channelIndex")] }
        return prefs.firstOrNull()
    }

    suspend fun saveChannelMuted(profileId: String, channelIndex: Int, muted: Boolean) {
        if (profileId.isBlank()) return
        context.dataStore.edit { p ->
            p[booleanPreferencesKey("prof_${profileId}_ch_muted_$channelIndex")] = muted
        }
    }

    suspend fun getChannelMuted(profileId: String, channelIndex: Int): Boolean? {
        if (profileId.isBlank()) return null
        val prefs = context.dataStore.data.map { p -> p[booleanPreferencesKey("prof_${profileId}_ch_muted_$channelIndex")] }
        return prefs.firstOrNull()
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

    suspend fun setChannelSortMode(mode: String) {
        context.dataStore.edit { it[Keys.CHANNEL_SORT_MODE] = mode }
    }

    suspend fun setChannelManualOrder(indices: List<Int>) {
        context.dataStore.edit { it[Keys.CHANNEL_MANUAL_ORDER] = indices.joinToString(",") }
    }

    suspend fun toggleFavoriteChannel(index: Int) {
        context.dataStore.edit { p ->
            val current = (p[Keys.FAVORITE_CHANNELS] ?: "")
                .split(",")
                .mapNotNull { it.trim().toIntOrNull() }
                .toMutableSet()
            if (!current.add(index)) current.remove(index)
            p[Keys.FAVORITE_CHANNELS] = current.sorted().joinToString(",")
        }
    }

    suspend fun recordConnectedCompanion(
        id: String,
        name: String,
        transportType: String
    ) {
        if (id.isBlank()) return
        context.dataStore.edit { p ->
            val addrOrHost = when (transportType) {
                "BLE" -> p[Keys.LAST_BLE_ADDR] ?: ""
                "TCP_WIFI" -> p[Keys.LAST_TCP_HOST] ?: ""
                else -> ""
            }
            val port = p[Keys.LAST_TCP_PORT] ?: MeshCoreConstants.DEFAULT_TCP_PORT
            val cleanName = name.replace("|", " ").replace("\n", " ").ifBlank { id }
            val existing = (p[Keys.SAVED_COMPANIONS] ?: "")
                .split("\n")
                .filter { it.isNotBlank() }
                .mapNotNull { line ->
                    val parts = line.split("|")
                    if (parts.size < 4) null else SavedCompanionEntry(
                        id = parts[0],
                        name = parts[1],
                        transportType = parts[2],
                        addressOrHost = parts[3],
                        port = parts.getOrNull(4)?.toIntOrNull() ?: 5000,
                        lastConnectedMs = parts.getOrNull(5)?.toLongOrNull() ?: 0L
                    )
                }
                .filterNot { it.id == id }
            val entry = SavedCompanionEntry(
                id = id,
                name = cleanName,
                transportType = transportType,
                addressOrHost = addrOrHost,
                port = port,
                lastConnectedMs = System.currentTimeMillis()
            )
            p[Keys.SAVED_COMPANIONS] = (listOf(entry) + existing)
                .take(10)
                .joinToString("\n") { e ->
                    "${e.id}|${e.name}|${e.transportType}|${e.addressOrHost}|${e.port}|${e.lastConnectedMs}"
                }
        }
    }

    suspend fun setLastSeenVersionCode(code: Int) {
        context.dataStore.edit { it[Keys.LAST_SEEN_VERSION_CODE] = code }
    }

    suspend fun setObserverConfig(
        primaryUrl: String,
        fallbackEnabled: Boolean,
        fallbackUrl: String
    ) {
        val cleanPrimary = primaryUrl.trim().trimEnd('/').ifBlank { AppPreferences.DEFAULT_OBSERVER_API_URL }
        val cleanFallback = fallbackUrl.trim().trimEnd('/').ifBlank { AppPreferences.DEFAULT_LITESCOPE_URL }
        context.dataStore.edit {
            it[Keys.OBSERVER_API_URL] = cleanPrimary
            it[Keys.LITESCOPE_FALLBACK_ENABLED] = fallbackEnabled
            it[Keys.LITESCOPE_FALLBACK_URL] = cleanFallback
        }
    }

    suspend fun setMessageTypography(fontId: String, fontSizeSp: Int) {
        context.dataStore.edit {
            it[Keys.MESSAGE_FONT_ID] = fontId.trim().ifBlank { "montserrat" }
            it[Keys.MESSAGE_FONT_SIZE_SP] = fontSizeSp.coerceIn(11, 22)
        }
    }

    suspend fun setAutoUpdateConfig(enabled: Boolean, intervalHours: Int) {
        context.dataStore.edit {
            it[Keys.AUTO_UPDATE_ENABLED] = enabled
            it[Keys.AUTO_UPDATE_INTERVAL_HOURS] = intervalHours.coerceIn(1, 24)
        }
    }

    suspend fun setLastUpdateCheckMs(timestampMs: Long) {
        context.dataStore.edit { it[Keys.LAST_UPDATE_CHECK_MS] = timestampMs }
    }

    suspend fun setDismissedUpdateTag(tag: String) {
        context.dataStore.edit { it[Keys.DISMISSED_UPDATE_TAG] = tag.trim() }
    }

    suspend fun setSpamFilterConfig(
        enabled: Boolean,
        blockDuplicates: Boolean,
        blockLinks: Boolean,
        blockedKeywordsRaw: String
    ) {
        context.dataStore.edit {
            it[Keys.SPAM_FILTER_ENABLED] = enabled
            it[Keys.SPAM_BLOCK_DUPLICATES] = blockDuplicates
            it[Keys.SPAM_BLOCK_LINKS] = blockLinks
            it[Keys.SPAM_BLOCKED_KEYWORDS] = blockedKeywordsRaw
        }
    }
}
