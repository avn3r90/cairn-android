package com.cairn.meshcore.data.session

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import com.cairn.meshcore.MainActivity
import com.cairn.meshcore.R
import com.cairn.meshcore.data.backup.BackupCodec
import com.cairn.meshcore.data.backup.BackupItemKind
import com.cairn.meshcore.data.backup.ParsedBackup
import com.cairn.meshcore.data.chat.ChatHelpers
import com.cairn.meshcore.data.chat.SpamFilter
import com.cairn.meshcore.data.chat.SpamFilterConfig
import com.cairn.meshcore.data.geo.GeoHelpers
import com.cairn.meshcore.data.local.AppDatabase
import com.cairn.meshcore.data.local.BatterySampleEntity
import com.cairn.meshcore.data.local.ChannelEntity
import com.cairn.meshcore.data.local.ContactEntity
import com.cairn.meshcore.data.local.MessageEntity
import com.cairn.meshcore.data.local.PacketLogEntity
import com.cairn.meshcore.data.local.SettingsDataStore
import com.cairn.meshcore.protocol.BatteryAndStorage
import com.cairn.meshcore.protocol.CompanionStats
import com.cairn.meshcore.protocol.ContactType
import com.cairn.meshcore.protocol.DeviceInfo
import com.cairn.meshcore.protocol.LppReading
import com.cairn.meshcore.protocol.MeshCoreCommandBuilder
import com.cairn.meshcore.protocol.MeshCoreConstants
import com.cairn.meshcore.protocol.MeshCoreFrame
import com.cairn.meshcore.protocol.MeshCoreFrameParser
import com.cairn.meshcore.protocol.RadioContact
import com.cairn.meshcore.protocol.RadioTransport
import com.cairn.meshcore.protocol.RawPacket
import com.cairn.meshcore.protocol.RepeaterStatus
import com.cairn.meshcore.protocol.SelfInfo
import com.cairn.meshcore.protocol.TelemetryDecoders
import com.cairn.meshcore.protocol.TransportState
import com.cairn.meshcore.protocol.TransportType
import com.cairn.meshcore.protocol.hexToBytes
import com.cairn.meshcore.protocol.toHex
import com.cairn.meshcore.service.MeshForegroundService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import kotlin.math.min

enum class RfPulseType { TX, RX }

data class EphemeralNotice(
    val text: String,
    val isError: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

data class ZeroHopDiscoveryEntry(
    val publicKeyHex: String,
    val name: String,
    val nodeType: ContactType,
    val snrDb: Double,
    val rssiDbm: Int,
    val remoteSnrDb: Double,
    val seenAtMs: Long
)

data class RadioSessionState(
    val transportType: TransportType? = null,
    val transportState: TransportState = TransportState.Disconnected,
    val selfInfo: SelfInfo? = null,
    val deviceInfo: DeviceInfo? = null,
    val battery: BatteryAndStorage? = null,
    val batteryPercent: Int? = null,
    val coreStats: CompanionStats.Core? = null,
    val radioStats: CompanionStats.Radio? = null,
    val packetStats: CompanionStats.Packets? = null,
    val newAdvertCount: Int = 0,
    val isSyncing: Boolean = false,
    val syncProgress: Float = 0f,
    val syncStageLabel: String = "",
    val reconnectAttempt: Int = 0,
    val notice: EphemeralNotice? = null,
    val lastTraceSummary: String? = null,
    val repeaterStatus: RepeaterStatus? = null,
    val repeaterTelemetry: List<LppReading> = emptyList(),
    val repeaterCliHistory: List<Pair<String, String>> = emptyList(),
    val repeaterSettingsCache: Map<String, String> = emptyMap(),
    val repeaterIsAdmin: Boolean? = null,
    val autoAddFlags: Int = 0x0F,
    val autoAddMaxHops: Int = 3,
    val autoAddLoadedFromRadio: Boolean = false,
    val defaultFloodScope: String = "",
    val localCliReply: String? = null,
    val pathHashMode: Int = 0,
    val isDiscoveringZeroHop: Boolean = false,
    val zeroHopDiscovered: List<ZeroHopDiscoveryEntry> = emptyList(),
    val lastZeroHopScanMs: Long? = null,
    val newCompanionProfile: Pair<String, String>? = null,
    val radioReportedContactsCount: Long? = null,
    val lastSyncReceivedContactsCount: Int? = null,
    val lastSyncStatus: String? = null,
    val pushAdvertCount: Int = 0,
    val pushNewAdvertCount: Int = 0,
    val pushContactsFullCount: Int = 0,
    val getContactErrorsCount: Int = 0,
    val lastGetContactError: String? = null,
    val bleMtu: Int? = null
) {
    val isConnected: Boolean get() = transportState is TransportState.Connected
}

/**
 * Coordinates a single active [RadioTransport], serializes command-response exchanges,
 * runs the MeshCore Companion handshake, manages DM delivery/ACK/auto-retry, channels,
 * rooms, and persists synced data into Room.
 */
class RadioSessionManager(
    context: Context,
    private val db: AppDatabase,
    private val settings: SettingsDataStore
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(RadioSessionState())
    val state: StateFlow<RadioSessionState> = _state.asStateFlow()

    private val _rfPulse = MutableSharedFlow<RfPulseType>(extraBufferCapacity = 32)
    val rfPulse: SharedFlow<RfPulseType> = _rfPulse.asSharedFlow()

    private val commandMutex = Mutex()
    private val drainMutex = Mutex()
    private var activeTransport: RadioTransport? = null
    private var transportFactory: (() -> RadioTransport)? = null
    private var manualDisconnect = false

    private var stateCollectJob: Job? = null
    private var frameCollectJob: Job? = null
    @Volatile
    private var activeConversationKey: String? = null
    @Volatile
    private var isAppInForeground: Boolean = false

    fun setUiContext(inForeground: Boolean, conversationKey: String?) {
        isAppInForeground = inForeground
        activeConversationKey = conversationKey
    }
    private var lastRepeaterGetKey: String? = null
    private var activeDiscoverTag: Long? = null
    private var discoverTimeoutJob: Job? = null
    private var pollJob: Job? = null
    private var periodicZeroHopJob: Job? = null
    private var reconnectJob: Job? = null

    private data class PendingChannelAck(
        val messageId: String,
        val channelIndex: Int,
        val channelHashByte: Byte?,
        val secretBytes: ByteArray?,
        val timestampSeconds: Long
    )

    private data class QueuedDirectMessage(
        val messageId: String,
        val contactPrefixHex: String,
        val wireText: String
    )

    private val retryJobs = ConcurrentHashMap<String, Job>()
    private val pendingChannelAcks = ConcurrentHashMap<String, PendingChannelAck>()
    private val pendingDmAcks = ConcurrentHashMap<Long, String>()
    private val dmQueuesLock = Any()
    private val dmQueues = HashMap<String, ArrayDeque<QueuedDirectMessage>>()
    private val dmQueueJobs = ConcurrentHashMap<String, Job>()
    private val dmCompletionSignals = ConcurrentHashMap<String, CompletableDeferred<Unit>>()
    private val channelSendMutex = Mutex()
    private val pendingNotificationLines = ConcurrentHashMap<String, MutableList<String>>()
    private var lastOutgoingMessageId: String? = null
    private var lastOutgoingTimeMs: Long = 0L
    private data class CachedRxPacket(
        val packet: RawPacket,
        val receivedAtMs: Long
    )

    private val rxPacketsLock = Any()
    private val recentRxTextPackets = ArrayDeque<CachedRxPacket>()

    private fun clearRxPacketCache() {
        synchronized(rxPacketsLock) {
            recentRxTextPackets.clear()
        }
    }

    private fun recordRxTextPacket(pkt: RawPacket) {
        val nowMs = System.currentTimeMillis()
        synchronized(rxPacketsLock) {
            recentRxTextPackets.addLast(CachedRxPacket(pkt, nowMs))
            while (recentRxTextPackets.size > 64) {
                recentRxTextPackets.removeFirst()
            }
            while (recentRxTextPackets.isNotEmpty() && nowMs - recentRxTextPackets.first().receivedAtMs > 120_000L) {
                recentRxTextPackets.removeFirst()
            }
        }
    }

    private fun decryptChannelPacketTimestamp(secretBytes: ByteArray, pkt: RawPacket): Long? {
        val payload = pkt.payload
        if (secretBytes.size != 16 || payload.size < 3 + 16) return null
        val encLen = ((payload.size - 3) / 16) * 16
        if (encLen < 16) return null
        return runCatching {
            val cipher = Cipher.getInstance("AES/ECB/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(secretBytes, "AES"))
            val plain = cipher.doFinal(payload, 3, 16)
            ((plain[0].toLong() and 0xFFL)) or
                ((plain[1].toLong() and 0xFFL) shl 8) or
                ((plain[2].toLong() and 0xFFL) shl 16) or
                ((plain[3].toLong() and 0xFFL) shl 24)
        }.getOrNull()
    }

    private fun findMatchingRxChannelPacket(
        channelSecretHex: String?,
        timestampSeconds: Long
    ): RawPacket? {
        val nowMs = System.currentTimeMillis()
        val candidates = synchronized(rxPacketsLock) {
            recentRxTextPackets
                .filter { it.packet.payloadType == MeshCoreConstants.PAYLOAD_TYPE_GRP_TXT && nowMs - it.receivedAtMs <= 120_000L }
                .map { it.packet }
        }
        if (candidates.isEmpty()) return null

        val secretBytes = channelSecretHex
            ?.takeIf { it.length == 32 }
            ?.let { runCatching { it.hexToBytes() }.getOrNull() }
            ?.takeIf { it.size == 16 }
        if (secretBytes != null) {
            val hashByte = MessageDigest.getInstance("SHA-256").digest(secretBytes)[0]
            val cryptoMatches = candidates.filter { pkt ->
                pkt.payload.isNotEmpty() &&
                    pkt.payload[0] == hashByte &&
                    decryptChannelPacketTimestamp(secretBytes, pkt) == timestampSeconds
            }
            if (cryptoMatches.isNotEmpty()) {
                // Prefer packets carrying transportCodes (so scopeRegion is never lost), then fewest hops
                return cryptoMatches.sortedWith(
                    compareByDescending<RawPacket> { it.transportCodes != null }
                        .thenBy { it.hopCount }
                ).first()
            }
        }

        // Fallback when channel secret is unavailable: only trust a very recent packet (< 6s)
        val recentOnly = synchronized(rxPacketsLock) {
            recentRxTextPackets
                .filter { it.packet.payloadType == MeshCoreConstants.PAYLOAD_TYPE_GRP_TXT && nowMs - it.receivedAtMs <= 6_000L }
                .map { it.packet }
        }
        return recentOnly.lastOrNull()
    }

    private fun findMatchingRxDirectPacket(senderPrefixByte: Byte?): RawPacket? {
        val nowMs = System.currentTimeMillis()
        val candidates = synchronized(rxPacketsLock) {
            recentRxTextPackets
                .filter { it.packet.payloadType == MeshCoreConstants.PAYLOAD_TYPE_TXT_MSG && nowMs - it.receivedAtMs <= 30_000L }
                .map { it.packet }
        }
        if (candidates.isEmpty()) return null
        if (senderPrefixByte != null) {
            val matched = candidates.filter { pkt -> pkt.payload.size >= 2 && pkt.payload[1] == senderPrefixByte }
            if (matched.isNotEmpty()) {
                return matched.sortedWith(
                    compareByDescending<RawPacket> { it.transportCodes != null }
                        .thenBy { it.hopCount }
                ).first()
            }
        }
        return candidates.lastOrNull()
    }

    suspend fun backfillScopeFromObserver(packetHashHex: String, scopeName: String?) {
        val cleanScope = scopeName?.trim()?.removePrefix("#")?.takeIf { it.isNotEmpty() } ?: return
        val pid = activeProfileId()
        val existing = db.messageDao().findByPacketHash(pid, packetHashHex.trim().lowercase()) ?: return
        if (existing.scopeRegion.isNullOrBlank()) {
            db.messageDao().upsert(existing.copy(scopeRegion = cleanScope))
        }
    }
    private var lowBatteryNotified = false
    private var lastContactsFullNoticeMs: Long = 0L
    private var pendingNewCompanionProfile: Pair<String, String>? = null

    fun dismissNewCompanionOnboarding() {
        pendingNewCompanionProfile = null
        _state.update { it.copy(newCompanionProfile = null) }
    }

    private val contactsLock = Any()
    private var pendingContacts = mutableListOf<RadioContact>()
    private var expectedContactsCount: Long = -1L
    @Volatile
    private var isBulkSyncingContacts = false
    @Volatile
    private var bulkSyncStartedAtMs: Long = 0L

    private fun resetBulkContactSyncState() {
        synchronized(contactsLock) {
            isBulkSyncingContacts = false
            bulkSyncStartedAtMs = 0L
            expectedContactsCount = -1L
            pendingContacts.clear()
        }
    }

    private suspend fun syncContactsFromRadio(timeoutMs: Long = 25_000L): MeshCoreFrame? {
        resetBulkContactSyncState()
        val reply = sendCommandExpecting(MeshCoreCommandBuilder.getContacts(), timeoutMs = timeoutMs) {
            it is MeshCoreFrame.EndOfContacts || it is MeshCoreFrame.Error
        }
        if (reply !is MeshCoreFrame.EndOfContacts) {
            // Timeout or error: never leave bulk-sync stuck true (would swallow live Contact updates)
            val partial = synchronized(contactsLock) {
                isBulkSyncingContacts = false
                bulkSyncStartedAtMs = 0L
                expectedContactsCount = -1L
                val snapshot = pendingContacts.toList()
                pendingContacts.clear()
                snapshot
            }
            if (partial.isNotEmpty()) {
                val nowSec = System.currentTimeMillis() / 1000L
                db.contactDao().upsertAll(partial.map { c -> contactToEntity(c, nowSec) })
            }
            val status = when (reply) {
                is MeshCoreFrame.Error -> "err=${reply.errCode}"
                null -> if (partial.isNotEmpty()) "partial/timeout (${partial.size})" else "timeout"
                else -> "incomplete"
            }
            _state.update {
                it.copy(
                    lastSyncReceivedContactsCount = partial.size,
                    lastSyncStatus = status
                )
            }
        }
        return reply
    }

    suspend fun resyncContactsNow() {
        if (!_state.value.isConnected) {
            showNotice("Brak połączenia z radiem", isError = true)
            return
        }
        _state.update { it.copy(syncProgress = 0.25f, syncStageLabel = "Kontakty…", isSyncing = true) }
        try {
            loadAutoAddAndScope()
            val reply = syncContactsFromRadio(timeoutMs = 25_000L)
            val st = _state.value
            val msg = if (reply is MeshCoreFrame.EndOfContacts) {
                "Sync kontaktów: ${st.lastSyncReceivedContactsCount ?: 0}/${st.radioReportedContactsCount ?: "?"}"
            } else {
                "Sync niepełny: ${st.lastSyncStatus ?: "błąd"}"
            }
            showNotice(msg, isError = reply !is MeshCoreFrame.EndOfContacts)
        } finally {
            _state.update { it.copy(isSyncing = false, syncProgress = 0f, syncStageLabel = "") }
        }
    }
    private var pendingReplySignal: CompletableDeferred<MeshCoreFrame>? = null
    private var pendingReplyPredicate: ((MeshCoreFrame) -> Boolean)? = null

    private fun activeProfileId(): String =
        _state.value.selfInfo?.publicKey?.toHex()?.take(16).orEmpty()

    suspend fun connectWith(isReconnect: Boolean = false, factory: () -> RadioTransport) {
        manualDisconnect = false
        reconnectJob?.cancel()
        transportFactory = factory
        startConnection(factory, isReconnect = isReconnect)
    }

    suspend fun disconnect() {
        manualDisconnect = true
        reconnectJob?.cancel()
        pollJob?.cancel()
        periodicZeroHopJob?.cancel()
        frameCollectJob?.cancel()
        stateCollectJob?.cancel()
        retryJobs.values.forEach { it.cancel() }
        retryJobs.clear()
        clearDmQueues()
        pendingChannelAcks.clear()
        pendingDmAcks.clear()
        clearRxPacketCache()
        resetBulkContactSyncState()
        runCatching { activeTransport?.disconnect() }
        activeTransport = null
        _state.update {
            it.copy(
                transportState = TransportState.Disconnected,
                isSyncing = false,
                reconnectAttempt = 0,
                bleMtu = null
            )
        }
    }

    private suspend fun startConnection(
        factory: () -> RadioTransport,
        isReconnect: Boolean = false,
        usePassiveBleAutoConnect: Boolean = false
    ): Boolean {
        pollJob?.cancel()
        frameCollectJob?.cancel()
        stateCollectJob?.cancel()
        clearRxPacketCache()
        resetBulkContactSyncState()
        runCatching { activeTransport?.disconnect() }

        val transport = factory()
        activeTransport = transport
        _state.update {
            it.copy(
                transportType = transport.transportType,
                transportState = TransportState.Connecting(transport.transportType.name),
                notice = null
            )
        }

        var hasBeenConnected = false
        stateCollectJob = scope.launch {
            transport.connectionState.collect { tState ->
                _state.update { it.copy(transportState = tState) }
                if (tState is TransportState.Connected) {
                    hasBeenConnected = true
                } else if (hasBeenConnected && (tState is TransportState.Disconnected || tState is TransportState.Error)) {
                    if (!manualDisconnect && transportFactory != null) {
                        scheduleReconnectIfEnabled()
                    }
                }
            }
        }

        frameCollectJob = scope.launch {
            transport.incomingFrames.collect { raw ->
                try {
                    _rfPulse.tryEmit(RfPulseType.RX)
                    val parsed = MeshCoreFrameParser.parse(raw)
                    handleIncomingFrame(parsed)
                } catch (_: Throwable) {
                    // Never allow a single malformed frame or DB error to kill the RX collector
                }
            }
        }

        return try {
            if (transport is com.cairn.meshcore.data.transport.BleRadioTransport) {
                transport.connect(autoConnect = usePassiveBleAutoConnect)
            } else {
                transport.connect()
            }
            val mtu = (transport as? com.cairn.meshcore.data.transport.BleRadioTransport)?.negotiatedMtu
            _state.update { it.copy(reconnectAttempt = 0, bleMtu = mtu) }
            val syncedCount = runInitialHandshake()
            if (isReconnect && syncedCount > 0) {
                notifyReconnectMessages(syncedCount)
            }
            startPolling()
            true
        } catch (t: Throwable) {
            _state.update {
                it.copy(
                    transportState = TransportState.Error(t.message ?: "Connection failed", t),
                    notice = EphemeralNotice(t.message ?: "Connection failed", isError = true)
                )
            }
            if (!manualDisconnect && reconnectJob?.isActive != true) {
                scheduleReconnectIfEnabled()
            }
            false
        }
    }

    private fun scheduleReconnectIfEnabled() {
        if (reconnectJob?.isActive == true) return
        reconnectJob = scope.launch {
            var attempt = 1
            while (isActive && !manualDisconnect) {
                val prefs = settings.preferences.first()
                if (!prefs.autoReconnect) {
                    _state.update { it.copy(reconnectAttempt = 0) }
                    return@launch
                }
                val backoffMs = if (attempt == 1) 2_000L else min(15_000L, 2_000L * (1 shl min(attempt - 1, 3)))
                _state.update { it.copy(reconnectAttempt = attempt) }
                delay(backoffMs)
                if (manualDisconnect) break
                val factory = transportFactory ?: break
                val usePassiveBle = attempt >= 2
                val ok = startConnection(
                    factory = factory,
                    isReconnect = true,
                    usePassiveBleAutoConnect = usePassiveBle
                )
                if (ok) {
                    _state.update { it.copy(reconnectAttempt = 0) }
                    break
                }
                attempt++
            }
        }
    }

    private suspend fun runInitialHandshake(): Int {
        var syncedMessagesCount = 0
        _state.update { it.copy(isSyncing = true, syncProgress = 0.05f, syncStageLabel = "Urządzenie…") }
        try {
            sendCommandExpecting(MeshCoreCommandBuilder.appStart("CoreField", 1)) {
                it is MeshCoreFrame.SelfInfoFrame
            }
            _state.update { it.copy(syncProgress = 0.12f, syncStageLabel = "Informacje o urządzeniu…") }
            val devReply = sendCommandExpecting(MeshCoreCommandBuilder.deviceQuery()) {
                it is MeshCoreFrame.DeviceInfoFrame
            } as? MeshCoreFrame.DeviceInfoFrame
            val devInfo = devReply?.deviceInfo
            _state.update { it.copy(syncProgress = 0.22f, syncStageLabel = "Konfiguracja radia…") }
            val prefs = settings.preferences.first()
            if (prefs.autoSyncClock) {
                sendCommandExpecting(MeshCoreCommandBuilder.setDeviceTime(System.currentTimeMillis() / 1000L)) {
                    it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
                }
            }
            if (prefs.pathHashMode > 0) {
                sendCommandExpecting(MeshCoreCommandBuilder.setPathHashMode(prefs.pathHashMode)) {
                    it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
                }
            } else if (devInfo != null && devInfo.firmwareVerCode >= 10 && devInfo.pathHashMode in 1..2) {
                settings.setPathHashMode(devInfo.pathHashMode)
                _state.update { it.copy(pathHashMode = devInfo.pathHashMode) }
            }
            if (prefs.defaultFloodScope.isNotBlank()) {
                sendCommandExpecting(MeshCoreCommandBuilder.setDefaultFloodScope(prefs.defaultFloodScope)) {
                    it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
                }
            } else if (devInfo != null && devInfo.firmwareVerCode >= 11) {
                val scopeReply = sendCommandExpecting(MeshCoreCommandBuilder.getDefaultFloodScope(), timeoutMs = 2_000L) {
                    it is MeshCoreFrame.DefaultFloodScope || it is MeshCoreFrame.Error
                } as? MeshCoreFrame.DefaultFloodScope
                val radioScope = scopeReply?.name?.trim().orEmpty()
                if (radioScope.isNotBlank()) {
                    settings.setDefaultFloodScope(radioScope)
                    val curRegions = settings.preferences.first().savedRegionsRaw
                        .lines()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                    if (curRegions.none { it.equals(radioScope, ignoreCase = true) }) {
                        settings.setSavedRegions(curRegions + radioScope)
                    }
                    _state.update { it.copy(defaultFloodScope = radioScope) }
                }
            }
            _state.update { it.copy(syncProgress = 0.32f, syncStageLabel = "Reguły Auto-Add…") }
            val aaReply = sendCommandExpecting(MeshCoreCommandBuilder.getAutoAddConfig(), timeoutMs = 2_000L) {
                it is MeshCoreFrame.AutoAddConfig || it is MeshCoreFrame.Error
            }
            if (aaReply is MeshCoreFrame.AutoAddConfig) {
                _state.update {
                    it.copy(
                        autoAddFlags = aaReply.flags,
                        autoAddMaxHops = aaReply.maxHops,
                        autoAddLoadedFromRadio = true
                    )
                }
            }
            _state.update { it.copy(syncProgress = 0.36f, syncStageLabel = "Kontakty…") }
            syncContactsFromRadio(timeoutMs = 25_000L)
            val maxCh = (_state.value.deviceInfo?.maxChannels ?: 8).coerceAtMost(40)
            for (idx in 0 until maxCh) {
                val chProgress = 0.48f + (0.30f * (idx + 1).toFloat() / maxCh.coerceAtLeast(1))
                _state.update { it.copy(syncProgress = chProgress, syncStageLabel = "Kanały (${idx + 1}/$maxCh)…") }
                val reply = sendCommandExpecting(MeshCoreCommandBuilder.getChannel(idx), timeoutMs = 2_000L) {
                    it is MeshCoreFrame.ChannelInfoFrame || it is MeshCoreFrame.Error
                }
                if (reply is MeshCoreFrame.Error) break
            }
            _state.update { it.copy(syncProgress = 0.82f, syncStageLabel = "Wiadomości…") }
            syncedMessagesCount = drainOfflineMessages(updateSyncProgress = true)
            _state.update { it.copy(syncProgress = 0.94f, syncStageLabel = "Telemetria…") }
            refreshTelemetrySnapshot()
            val latestPrefs = settings.preferences.first()
            val nowMs = System.currentTimeMillis()
            val connectCooldownMs = if (latestPrefs.advertIntervalMinutes > 0) {
                latestPrefs.advertIntervalMinutes * 60_000L
            } else {
                AUTO_ADVERT_COOLDOWN_MS
            }
            if (_state.value.transportType != TransportType.DEMO &&
                shouldSendAutoAdvert(
                    enabled = latestPrefs.autoAdvertOnConnect,
                    lastAdvertMs = latestPrefs.lastAutoAdvertMs,
                    nowMs = nowMs,
                    cooldownMs = connectCooldownMs
                )
            ) {
                _state.update { it.copy(syncProgress = 0.97f, syncStageLabel = "Rozgłoszenie…") }
                val ok = prepareAndSendSelfAdvert(flood = true, isAuto = true)
                if (ok) {
                    showNotice("Wysłano automatyczny advert (Flood)")
                }
            }
            _state.update { it.copy(syncProgress = 1.0f, syncStageLabel = "Zsynchronizowano") }
            delay(400L)
        } finally {
            val discoveredNew = pendingNewCompanionProfile
            pendingNewCompanionProfile = null
            _state.update {
                it.copy(
                    isSyncing = false,
                    syncProgress = 0f,
                    syncStageLabel = "",
                    newCompanionProfile = discoveredNew ?: it.newCompanionProfile
                )
            }
        }
        return syncedMessagesCount
    }

    private suspend fun drainOfflineMessages(updateSyncProgress: Boolean = false): Int {
        return drainMutex.withLock {
            var count = 0
            repeat(64) {
                val reply = sendCommandExpecting(MeshCoreCommandBuilder.syncNextMessage(), timeoutMs = 3_000L) {
                    it is MeshCoreFrame.ContactMsgRecv ||
                        it is MeshCoreFrame.ChannelMsgRecv ||
                        it is MeshCoreFrame.ChannelDataRecv ||
                        it is MeshCoreFrame.NoMoreMessages ||
                        it is MeshCoreFrame.Error
                }
                if (reply == null || reply is MeshCoreFrame.NoMoreMessages || reply is MeshCoreFrame.Error) {
                    return@withLock count
                }
                count++
                if (updateSyncProgress) {
                    _state.update {
                        it.copy(
                            syncProgress = (0.82f + (count * 0.01f)).coerceAtMost(0.92f),
                            syncStageLabel = "Wiadomości ($count)…"
                        )
                    }
                }
            }
            count
        }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                delay(30_000L)
                if (_state.value.isConnected) {
                    if (settings.preferences.first().autoSyncClock) {
                        sendCommandExpecting(MeshCoreCommandBuilder.setDeviceTime(System.currentTimeMillis() / 1000L)) {
                            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
                        }
                    }
                    drainOfflineMessages()
                    refreshTelemetrySnapshot()
                    val pollPrefs = settings.preferences.first()
                    if (_state.value.transportType != TransportType.DEMO && pollPrefs.advertIntervalMinutes > 0) {
                        val nowMs = System.currentTimeMillis()
                        val intervalMs = pollPrefs.advertIntervalMinutes * 60_000L
                        if (shouldSendAutoAdvert(
                                enabled = true,
                                lastAdvertMs = pollPrefs.lastAutoAdvertMs,
                                nowMs = nowMs,
                                cooldownMs = intervalMs
                            )
                        ) {
                            prepareAndSendSelfAdvert(flood = true, isAuto = true)
                        }
                    }
                }
            }
        }
        periodicZeroHopJob?.cancel()
        periodicZeroHopJob = scope.launch {
            delay(7_000L)
            if (_state.value.isConnected && !_state.value.isDiscoveringZeroHop) {
                scanZeroHopRepeaters(clearExisting = false)
            }
            while (isActive) {
                delay(5 * 60_000L)
                if (_state.value.isConnected && !_state.value.isDiscoveringZeroHop) {
                    scanZeroHopRepeaters(clearExisting = false)
                }
            }
        }
    }

    suspend fun refreshTelemetrySnapshot() {
        sendCommandExpecting(MeshCoreCommandBuilder.getBattAndStorage(), timeoutMs = 3_000L) {
            it is MeshCoreFrame.BattAndStorage || it is MeshCoreFrame.Error
        }
        sendCommandExpecting(MeshCoreCommandBuilder.getStats(MeshCoreConstants.STATS_TYPE_CORE), timeoutMs = 3_000L) {
            it is MeshCoreFrame.StatsFrame || it is MeshCoreFrame.Error
        }
        sendCommandExpecting(MeshCoreCommandBuilder.getStats(MeshCoreConstants.STATS_TYPE_RADIO), timeoutMs = 3_000L) {
            it is MeshCoreFrame.StatsFrame || it is MeshCoreFrame.Error
        }
    }

    // ---- Stage 2: Messaging, Channels, Rooms, Path & Scope ----

    private fun completeDmSignal(messageId: String) {
        dmCompletionSignals.remove(messageId)?.complete(Unit)
    }

    private fun clearDmQueues() {
        synchronized(dmQueuesLock) {
            dmQueues.clear()
        }
        dmQueueJobs.values.forEach { it.cancel() }
        dmQueueJobs.clear()
        dmCompletionSignals.values.forEach { it.complete(Unit) }
        dmCompletionSignals.clear()
    }

    private fun enqueueDirectMessage(
        conversationKey: String,
        messageId: String,
        contactPrefixHex: String,
        wireText: String
    ): Boolean {
        val isQueuedBehindActive: Boolean
        synchronized(dmQueuesLock) {
            val q = dmQueues.getOrPut(conversationKey) { ArrayDeque() }
            if (q.none { it.messageId == messageId }) {
                q.addLast(QueuedDirectMessage(messageId, contactPrefixHex, wireText))
            }
            isQueuedBehindActive = dmQueueJobs[conversationKey]?.isActive == true
        }
        if (!isQueuedBehindActive) {
            dmQueueJobs[conversationKey] = scope.launch {
                try {
                    while (isActive) {
                        val next = synchronized(dmQueuesLock) {
                            dmQueues[conversationKey]?.removeFirstOrNull()
                        } ?: break
                        val pid = activeProfileId()
                        val latestMsg = db.messageDao().getById(pid, next.messageId) ?: continue
                        if (latestMsg.deliveryStatus == 2) continue
                        val latestContact = db.contactDao().findByKeyOrPrefix(pid, next.contactPrefixHex)
                        if (latestContact == null) {
                            db.messageDao().upsert(latestMsg.copy(deliveryStatus = 3, retryLabel = null))
                            continue
                        }
                        val preparedMsg = latestMsg.copy(
                            deliveryStatus = 0,
                            retryLabel = null,
                            timestampSeconds = maxOf(latestMsg.timestampSeconds, System.currentTimeMillis() / 1000L)
                        )
                        db.messageDao().upsert(preparedMsg)
                        val done = CompletableDeferred<Unit>()
                        dmCompletionSignals[next.messageId] = done
                        try {
                            dispatchDirectAttempt(preparedMsg, latestContact, next.wireText, attempt = 0)
                            done.await()
                        } finally {
                            dmCompletionSignals.remove(next.messageId)
                        }
                    }
                } finally {
                    synchronized(dmQueuesLock) {
                        if (dmQueues[conversationKey]?.isEmpty() == true) {
                            dmQueues.remove(conversationKey)
                        }
                    }
                    dmQueueJobs.remove(conversationKey)
                }
            }
        }
        return isQueuedBehindActive
    }

    suspend fun sendDirectMessage(
        contact: ContactEntity,
        rawBody: String,
        replyToText: String? = null
    ) {
        val wireText = ChatHelpers.formatReplyPayload(replyToText, rawBody)
        val ts = System.currentTimeMillis() / 1000L
        val msgId = UUID.randomUUID().toString()
        val prefs = settings.preferences.first()
        val pid = activeProfileId()
        val hasActiveQueue = dmQueueJobs[contact.prefixHex]?.isActive == true
        val msg = MessageEntity(
            id = msgId,
            conversationKey = contact.prefixHex,
            isChannel = false,
            senderName = _state.value.selfInfo?.nodeName,
            text = rawBody,
            replyToText = replyToText,
            timestampSeconds = ts,
            isOutgoing = true,
            deliveryStatus = 0, // sending / queued
            retryLabel = if (hasActiveQueue) "w kolejce" else null,
            expectedAckHash = null,
            pathHex = if (contact.outPathLen != 0xFF) contact.outPathHex else "",
            scopeRegion = prefs.defaultFloodScope.ifBlank { null },
            pathHashBytes = (prefs.pathHashMode + 1).coerceIn(1, 3),
            isRead = true,
            profileId = pid
        )
        db.messageDao().upsert(msg)
        enqueueDirectMessage(contact.prefixHex, msgId, contact.prefixHex, wireText)
    }

    suspend fun resendMessage(message: MessageEntity) {
        if (message.isChannel) {
            val chIdx = message.conversationKey.removePrefix("ch:").toIntOrNull() ?: return
            sendChannelMessage(chIdx, message.text, message.replyToText, existingMessageId = message.id)
            return
        }
        val pid = activeProfileId()
        val contact = db.contactDao().findByKeyOrPrefix(pid, message.conversationKey) ?: return
        retryJobs[message.id]?.cancel()
        completeDmSignal(message.id)
        val hasActiveQueue = dmQueueJobs[message.conversationKey]?.isActive == true
        val freshTs = System.currentTimeMillis() / 1000L
        val updated = message.copy(
            deliveryStatus = 0,
            retryLabel = if (hasActiveQueue) "w kolejce" else null,
            timestampSeconds = freshTs
        )
        db.messageDao().upsert(updated)
        val wireText = ChatHelpers.formatReplyPayload(message.replyToText, message.text)
        enqueueDirectMessage(message.conversationKey, updated.id, contact.prefixHex, wireText)
    }

    private suspend fun dispatchDirectAttempt(
        msg: MessageEntity,
        contact: ContactEntity,
        wireText: String,
        attempt: Int
    ) {
        lastOutgoingMessageId = msg.id
        lastOutgoingTimeMs = System.currentTimeMillis()

        val cmd = MeshCoreCommandBuilder.sendTextMsg(
            recipientPubKey = contact.publicKeyHex.hexToBytes(),
            text = wireText,
            attempt = attempt,
            timestampSeconds = msg.timestampSeconds
        )
        val reply = sendCommandExpecting(cmd, timeoutMs = 5_000L) {
            it is MeshCoreFrame.Sent || it is MeshCoreFrame.Error
        }
        if (reply is MeshCoreFrame.Sent) {
            pendingDmAcks[reply.info.expectedAckHash] = msg.id
            val sent = msg.copy(
                deliveryStatus = 0,
                expectedAckHash = reply.info.expectedAckHash
            )
            db.messageDao().upsert(sent)
            scheduleDeliveryWatchdog(sent, contact, wireText, attempt, reply.info.estTimeoutMs)
        } else {
            db.messageDao().upsert(msg.copy(deliveryStatus = 3, retryLabel = null))
            showNotice("Nie udało się wysłać wiadomości", isError = true)
            completeDmSignal(msg.id)
        }
    }

    private fun scheduleDeliveryWatchdog(
        msg: MessageEntity,
        contact: ContactEntity,
        wireText: String,
        attempt: Int,
        estTimeoutMs: Long
    ) {
        retryJobs[msg.id]?.cancel()
        retryJobs[msg.id] = scope.launch {
            val waitMs = estTimeoutMs.coerceIn(6_000L, 45_000L)
            delay(waitMs)
            val pid = msg.profileId
            val current = db.messageDao().getById(pid, msg.id)
            if (current == null || current.deliveryStatus == 2) {
                completeDmSignal(msg.id)
                return@launch // ACK already received
            }

            val prefs = settings.preferences.first()
            if (!prefs.autoRetryEnabled) {
                db.messageDao().upsert(current.copy(deliveryStatus = 3, retryLabel = null))
                completeDmSignal(msg.id)
                return@launch
            }

            // CAIRN Auto-retry: up to 3 path attempts (0..2), then reset path + up to 2 flood attempts (3..4)
            val nextAttempt = attempt + 1
            if (nextAttempt <= 4) {
                val backoff = when (nextAttempt) {
                    1 -> 10_000L
                    2 -> 20_000L
                    3 -> 30_000L
                    else -> 60_000L
                }
                val label = if (nextAttempt < 3) "retry ${nextAttempt + 1}/3" else "flood ${nextAttempt - 2}/2"
                db.messageDao().upsert(current.copy(deliveryStatus = 0, retryLabel = label))
                delay(backoff)
                val checkAgain = db.messageDao().getById(pid, msg.id)
                if (checkAgain == null || checkAgain.deliveryStatus == 2) {
                    completeDmSignal(msg.id)
                    return@launch
                }

                if (nextAttempt == 3) {
                    // Reset path before flood attempts
                    sendCommandExpecting(MeshCoreCommandBuilder.resetPath(contact.publicKeyHex.hexToBytes())) {
                        it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
                    }
                }
                dispatchDirectAttempt(checkAgain, contact, wireText, nextAttempt)
            } else {
                db.messageDao().upsert(current.copy(deliveryStatus = 3, retryLabel = null))
                completeDmSignal(msg.id)
            }
        }
    }

    suspend fun sendChannelMessage(
        channelIndex: Int,
        rawBody: String,
        replyToText: String? = null,
        existingMessageId: String? = null
    ) {
        val wireText = ChatHelpers.formatReplyPayload(replyToText, rawBody)
        val ts = System.currentTimeMillis() / 1000L
        val msgId = existingMessageId ?: UUID.randomUUID().toString()
        val selfName = _state.value.selfInfo?.nodeName ?: "Ja"
        val prefs = settings.preferences.first()
        val pid = activeProfileId()
        val channel = db.channelDao().observeAll(pid).first().firstOrNull { it.index == channelIndex }
        val scopeRegion = channel?.scopeRegion?.takeIf { it.isNotBlank() } ?: prefs.defaultFloodScope.ifBlank { null }

        retryJobs.remove(msgId)?.cancel()
        pendingChannelAcks.remove(msgId)

        val secretBytes = channel?.secretHex
            ?.takeIf { it.length == 32 }
            ?.let { runCatching { it.hexToBytes() }.getOrNull() }
            ?.takeIf { it.size == 16 }
        val channelHashByte = secretBytes?.let {
            MessageDigest.getInstance("SHA-256").digest(it)[0]
        }

        val msg = MessageEntity(
            id = msgId,
            conversationKey = "ch:$channelIndex",
            isChannel = true,
            senderName = selfName,
            text = rawBody,
            replyToText = replyToText,
            timestampSeconds = ts,
            isOutgoing = true,
            deliveryStatus = 0,
            expectedAckHash = null,
            scopeRegion = scopeRegion,
            pathHashBytes = (prefs.pathHashMode + 1).coerceIn(1, 3),
            isRead = true,
            profileId = pid
        )
        db.messageDao().upsert(msg)
        lastOutgoingMessageId = msgId
        lastOutgoingTimeMs = System.currentTimeMillis()

        pendingChannelAcks[msgId] = PendingChannelAck(
            messageId = msgId,
            channelIndex = channelIndex,
            channelHashByte = channelHashByte,
            secretBytes = secretBytes,
            timestampSeconds = ts
        )

        val res = channelSendMutex.withLock {
            // Apply per-channel scope if configured
            if (!channel?.scopeRegion.isNullOrBlank()) {
                sendCommandExpecting(MeshCoreCommandBuilder.setFloodScope(channel!!.scopeRegion!!)) {
                    it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
                }
            }

            val sendRes = sendCommandExpecting(
                MeshCoreCommandBuilder.sendChannelTextMsg(channelIndex, wireText, ts)
            ) {
                it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
            }

            if (!scopeRegion.isNullOrBlank()) {
                sendCommandExpecting(MeshCoreCommandBuilder.setFloodScope("")) {
                    it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
                }
            }
            delay(800L)
            sendRes
        }

        if (res !is MeshCoreFrame.Ok) {
            pendingChannelAcks.remove(msgId)
            db.messageDao().upsert(msg.copy(deliveryStatus = 3))
            return
        }

        if (_state.value.transportType == TransportType.DEMO) {
            retryJobs[msgId] = scope.launch {
                delay(600L)
                pendingChannelAcks.remove(msgId)
                val current = db.messageDao().getById(pid, msgId) ?: return@launch
                if (current.deliveryStatus != 2) {
                    db.messageDao().upsert(
                        current.copy(
                            deliveryStatus = 2,
                            retryLabel = null,
                            heardCount = maxOf(current.heardCount, 1)
                        )
                    )
                }
            }
        } else {
            retryJobs[msgId] = scope.launch {
                delay(10_000L)
                val removed = pendingChannelAcks.remove(msgId)
                if (removed != null) {
                    val current = db.messageDao().getById(pid, msgId) ?: return@launch
                    if (current.deliveryStatus == 0) {
                        db.messageDao().upsert(current.copy(deliveryStatus = 3, retryLabel = null))
                    }
                }
            }
        }
    }

    suspend fun sendReaction(
        conversationKey: String,
        isChannel: Boolean,
        targetMessage: MessageEntity,
        emoji: String
    ) {
        // Optimistically attach reaction chip locally
        val newReactions = ChatHelpers.addReaction(targetMessage.reactionsJson, emoji)
        db.messageDao().upsert(targetMessage.copy(reactionsJson = newReactions))

        val wireText = ChatHelpers.formatReactionWireText(emoji, targetMessage.text)
        if (isChannel) {
            val chIdx = conversationKey.removePrefix("ch:").toIntOrNull() ?: return
            sendCommandExpecting(MeshCoreCommandBuilder.sendChannelTextMsg(chIdx, wireText)) {
                it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
            }
        } else {
            val pid = activeProfileId()
            val contact = db.contactDao().findByKeyOrPrefix(pid, conversationKey) ?: return
            sendCommandExpecting(MeshCoreCommandBuilder.sendTextMsg(contact.publicKeyHex.hexToBytes(), wireText)) {
                it is MeshCoreFrame.Sent || it is MeshCoreFrame.Error
            }
        }
    }

    suspend fun joinChannel(name: String, secret16: ByteArray): Boolean {
        val pid = activeProfileId()
        val existing = db.channelDao().observeAll(pid).first()
        val maxCh = _state.value.deviceInfo?.maxChannels ?: 40
        val usedIndices = existing.map { it.index }.toSet()
        val freeIdx = (0 until maxCh).firstOrNull { it !in usedIndices } ?: return false

        val res = sendCommandExpecting(MeshCoreCommandBuilder.setChannel(freeIdx, name, secret16)) {
            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
        }
        return if (res is MeshCoreFrame.Ok) {
            db.channelDao().upsert(ChannelEntity(index = freeIdx, name = name, secretHex = secret16.toHex(), profileId = pid))
            showNotice("Dołączono do $name")
            true
        } else {
            showNotice("Nie udało się zapisać kanału", isError = true)
            false
        }
    }

    suspend fun leaveChannel(index: Int) {
        val pid = activeProfileId()
        val res = sendCommandExpecting(MeshCoreCommandBuilder.setChannel(index, "", ByteArray(16))) {
            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
        }
        if (res is MeshCoreFrame.Ok) {
            db.channelDao().deleteByIndex(pid, index)
            db.messageDao().deleteConversation(pid, "ch:$index")
            showNotice("Opuszczono kanał")
        }
    }

    suspend fun loginRoom(contact: ContactEntity, password: String): Boolean {
        val res = sendCommandExpecting(
            MeshCoreCommandBuilder.sendLogin(contact.publicKeyHex.hexToBytes(), password),
            timeoutMs = 10_000L
        ) {
            it is MeshCoreFrame.PushLoginSuccess || it is MeshCoreFrame.PushLoginFail || it is MeshCoreFrame.Error
        }
        val ok = res is MeshCoreFrame.PushLoginSuccess
        if (res is MeshCoreFrame.PushLoginSuccess) {
            _state.update { it.copy(repeaterIsAdmin = res.permissions > 0) }
        }
        showNotice(
            if (ok) "Zalogowano do ${contact.name}" else "Brak odpowiedzi z pokoju ${contact.name}",
            isError = !ok
        )
        return ok
    }

    suspend fun resetContactPath(contact: ContactEntity) {
        val res = sendCommandExpecting(MeshCoreCommandBuilder.resetPath(contact.publicKeyHex.hexToBytes())) {
            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
        }
        if (res is MeshCoreFrame.Ok) {
            db.contactDao().setPath(activeProfileId(), contact.publicKeyHex, 0xFF, "")
            showNotice("Ścieżka zresetowana · kolejna wiadomość pójdzie flood")
        }
    }

    suspend fun discoverContactPath(contact: ContactEntity) {
        val res = sendCommandExpecting(
            MeshCoreCommandBuilder.sendPathDiscoveryRequest(contact.publicKeyHex.hexToBytes()),
            timeoutMs = 10_000L
        ) {
            it is MeshCoreFrame.PushPathDiscoveryResponse || it is MeshCoreFrame.Error
        }
        if (res is MeshCoreFrame.PushPathDiscoveryResponse) {
            val hops = res.result.outPathLen and 63
            db.contactDao().setPath(activeProfileId(), contact.publicKeyHex, res.result.outPathLen, res.result.outPath.toHex())
            showNotice("Znaleziono ścieżkę · $hops skoków")
        } else {
            showNotice("Nie udało się wykryć ścieżki", isError = true)
        }
    }

    suspend fun toggleFavorite(contact: ContactEntity) {
        val newFlags = contact.flags xor MeshCoreConstants.CONTACT_FLAG_FAVORITE
        val isFav = (newFlags and MeshCoreConstants.CONTACT_FLAG_FAVORITE) != 0
        val pathBytes = if (contact.outPathHex.isNotEmpty()) contact.outPathHex.hexToBytes() else ByteArray(0)
        val res = sendCommandExpecting(
            MeshCoreCommandBuilder.addUpdateContact(
                pubKey = contact.publicKeyHex.hexToBytes(),
                type = ContactType.fromCode(contact.typeCode),
                flags = newFlags,
                pathLen = contact.outPathLen,
                path = pathBytes,
                name = contact.name,
                lastAdvertSeconds = contact.lastAdvertTimestamp,
                lat = contact.latitude,
                lon = contact.longitude
            )
        ) {
            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
        }
        if (res is MeshCoreFrame.Ok) {
            db.contactDao().setFlags(activeProfileId(), contact.publicKeyHex, newFlags)
            showNotice(if (isFav) "Dodano ${contact.name} do ulubionych ★" else "Usunięto ${contact.name} z ulubionych")
        }
    }

    suspend fun shareContactZeroHop(contact: ContactEntity) {
        val res = sendCommandExpecting(MeshCoreCommandBuilder.shareContact(contact.publicKeyHex.hexToBytes())) {
            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
        }
        showNotice(
            if (res is MeshCoreFrame.Ok) "Udostępniono kontakt ${contact.name} (0-hop)" else "Błąd udostępniania",
            isError = res !is MeshCoreFrame.Ok
        )
    }

    suspend fun setContactBlocked(contact: ContactEntity, blocked: Boolean) {
        db.contactDao().setBlocked(activeProfileId(), contact.publicKeyHex, blocked)
        showNotice(if (blocked) "Zablokowano ${contact.name}" else "Odblokowano ${contact.name}")
    }

    suspend fun removeContact(contact: ContactEntity) {
        val res = sendCommandExpecting(MeshCoreCommandBuilder.removeContact(contact.publicKeyHex.hexToBytes())) {
            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
        }
        if (res is MeshCoreFrame.Ok) {
            db.contactDao().deleteByPubKey(activeProfileId(), contact.publicKeyHex)
            showNotice("Usunięto węzeł ${contact.name}")
        } else {
            showNotice("Nie udało się usunąć węzła", isError = true)
        }
    }

    suspend fun exportContactUri(contact: ContactEntity?): String? {
        val keyBytes = contact?.publicKeyHex?.hexToBytes()
        val res = sendCommandExpecting(MeshCoreCommandBuilder.exportContact(keyBytes)) {
            it is MeshCoreFrame.ExportedContact || it is MeshCoreFrame.Error
        }
        return if (res is MeshCoreFrame.ExportedContact) {
            "meshcore://${res.rawAdvertPacket.toHex()}"
        } else {
            null
        }
    }

    suspend fun importContactFromInput(rawInput: String, customName: String? = null): Boolean {
        val trimmed = rawInput.trim()
        val payloadHex = when {
            trimmed.startsWith("meshcore://", ignoreCase = true) -> trimmed.substringAfter("://").trim()
            else -> trimmed
        }
        val cleanHex = payloadHex.replace(" ", "").replace(":", "")
        if (cleanHex.length == 64 && cleanHex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            val pubKey = cleanHex.hexToBytes()
            val name = customName?.takeIf { it.isNotBlank() } ?: "Node-${cleanHex.take(6).uppercase()}"
            val now = System.currentTimeMillis() / 1000L
            val res = sendCommandExpecting(
                MeshCoreCommandBuilder.addUpdateContact(
                    pubKey = pubKey,
                    type = ContactType.CHAT,
                    flags = 0,
                    pathLen = 0xFF,
                    path = ByteArray(0),
                    name = name,
                    lastAdvertSeconds = now
                )
            ) {
                it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
            }
            if (res is MeshCoreFrame.Ok) {
                db.contactDao().upsert(
                    ContactEntity(
                        publicKeyHex = cleanHex.lowercase(),
                        prefixHex = cleanHex.take(12).lowercase(),
                        name = name,
                        typeCode = ContactType.CHAT.code,
                        flags = 0,
                        outPathLen = 0xFF,
                        outPathHex = "",
                        lastAdvertTimestamp = now,
                        latitude = null,
                        longitude = null,
                        lastModified = now,
                        profileId = activeProfileId()
                    )
                )
                showNotice("Dodano kontakt $name")
                return true
            }
            return false
        }
        if (cleanHex.length > 64 && cleanHex.length % 2 == 0 && cleanHex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            val bytes = cleanHex.hexToBytes()
            val res = sendCommandExpecting(MeshCoreCommandBuilder.importContact(bytes)) {
                it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
            }
            if (res is MeshCoreFrame.Ok) {
                // Re-sync contacts list from radio
                val total = syncContactsFromRadio(timeoutMs = 25_000L)
                if (total is MeshCoreFrame.EndOfContacts) {
                    showNotice("Zaimportowano kontakt z ramki")
                } else {
                    showNotice("Zaimportowano kontakt")
                }
                return true
            }
        }
        showNotice("Nieprawidłowy format URI/klucza", isError = true)
        return false
    }

    fun scanZeroHopRepeaters(clearExisting: Boolean = true) {
        if (!state.value.isConnected) {
            showNotice("Brak połączenia z radiem", isError = true)
            return
        }
        val tag = kotlin.random.Random.nextLong(1L, 0xFFFFFFFFL)
        activeDiscoverTag = tag
        _state.update {
            it.copy(
                isDiscoveringZeroHop = true,
                zeroHopDiscovered = if (clearExisting) emptyList() else it.zeroHopDiscovered,
                lastZeroHopScanMs = System.currentTimeMillis()
            )
        }
        discoverTimeoutJob?.cancel()
        discoverTimeoutJob = scope.launch {
            delay(5_000L)
            _state.update { it.copy(isDiscoveringZeroHop = false) }
        }
        scope.launch {
            val frame = sendCommandExpecting(
                MeshCoreCommandBuilder.sendControlDiscoverReq(
                    tag = tag,
                    prefixOnly = false,
                    typeMask = (1 shl MeshCoreConstants.ADV_TYPE_REPEATER)
                ),
                timeoutMs = 3_000L
            ) {
                it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
            }
            if (frame is MeshCoreFrame.Error) {
                discoverTimeoutJob?.cancel()
                _state.update { it.copy(isDiscoveringZeroHop = false) }
                showNotice("Błąd skanu 0-hop (${frame.errCode})", isError = true)
            }
        }
    }

    suspend fun tracePath(contact: ContactEntity?) {
        val tag = (System.currentTimeMillis() and 0x7FFFFFFFL)
        val hasPath = contact != null && contact.outPathLen != 0xFF && contact.outPathHex.isNotEmpty()
        val pathBytes = if (hasPath) contact!!.outPathHex.hexToBytes() else ByteArray(0)
        val width = if (hasPath) ((contact!!.outPathLen and 0xC0) ushr 6) + 1 else 1
        val flags = when (width) {
            2 -> 1
            4 -> 2
            else -> 0
        }
        val res = sendCommandExpecting(
            MeshCoreCommandBuilder.sendTracePath(tag = tag, authCode = 0L, flags = flags, path = pathBytes),
            timeoutMs = 10_000L
        ) {
            it is MeshCoreFrame.PushTraceData || it is MeshCoreFrame.Error
        }
        if (res is MeshCoreFrame.PushTraceData) {
            val summary = buildTraceSummary(res.result)
            _state.update { it.copy(lastTraceSummary = summary) }
            showNotice(summary)
        } else {
            showNotice("Brak odpowiedzi na śledzenie trasy", isError = true)
        }
    }

    fun clearTraceSummary() {
        _state.update { it.copy(lastTraceSummary = null) }
    }

    private suspend fun buildTraceSummary(result: com.cairn.meshcore.protocol.TraceResult): String {
        val pid = activeProfileId()
        val contacts = db.contactDao().observeAll(pid).first()
        val bytesPerHop = (1 shl (result.flags and 0x03)).coerceIn(1, 4)
        val hopHexes = result.pathHashes.toList().chunked(bytesPerHop).map { chunk ->
            chunk.joinToString("") { "%02X".format(it) }
        }
        val hopsLine = if (hopHexes.isEmpty()) {
            "direct"
        } else {
            hopHexes.mapIndexed { idx, hex ->
                val matches = contacts.filter { it.publicKeyHex.startsWith(hex, ignoreCase = true) }
                val label = when {
                    matches.size == 1 -> "${matches.first().name} ($hex)"
                    matches.size > 1 -> "$hex (kolizja ${matches.size}×)"
                    else -> hex
                }
                val snr = result.hopSnrsDb.getOrNull(idx)?.let { " ${"%.1f".format(it)}dB" } ?: ""
                "$label$snr"
            }.joinToString(" → ")
        }
        val finalSnr = result.hopSnrsDb.lastOrNull()?.let { " · końcowy SNR ${"%.1f".format(it)} dB" } ?: ""
        val tip = if (bytesPerHop == 1) {
            "\nWskazówka: przy prefiksach 2B/3B (Ustawienia radia) rozpoznawanie RPT w Trace działa dokładniej."
        } else ""
        return "Trace (${hopHexes.size}h): $hopsLine$finalSnr$tip"
    }

    fun clearRepeaterAdminState() {
        _state.update {
            it.copy(
                repeaterStatus = null,
                repeaterTelemetry = emptyList(),
                repeaterCliHistory = emptyList(),
                repeaterSettingsCache = emptyMap(),
                repeaterIsAdmin = null
            )
        }
    }

    suspend fun requestRepeaterStatus(contact: ContactEntity) {
        val res = sendCommandExpecting(
            MeshCoreCommandBuilder.sendStatusRequest(contact.publicKeyHex.hexToBytes()),
            timeoutMs = 10_000L
        ) {
            it is MeshCoreFrame.PushStatusResponse || it is MeshCoreFrame.Error
        }
        if (res is MeshCoreFrame.PushStatusResponse) {
            val decoded = TelemetryDecoders.decodeRepeaterStatus(res.statusBytes)
            _state.update { it.copy(repeaterStatus = decoded) }
            if (decoded != null) {
                showNotice("Pobrano status repeatera ${contact.name}")
            }
        } else {
            showNotice("Brak odpowiedzi statusu repeatera", isError = true)
        }
    }

    suspend fun requestRepeaterTelemetry(contact: ContactEntity) {
        val res = sendCommandExpecting(
            MeshCoreCommandBuilder.sendBinaryRequest(
                contact.publicKeyHex.hexToBytes(),
                byteArrayOf(MeshCoreConstants.REQ_TYPE_GET_TELEMETRY.toByte())
            ),
            timeoutMs = 10_000L
        ) {
            it is MeshCoreFrame.PushTelemetryResponse || it is MeshCoreFrame.Error
        }
        if (res is MeshCoreFrame.PushTelemetryResponse) {
            val readings = TelemetryDecoders.decodeCayenneLpp(res.lppPayload)
            _state.update { it.copy(repeaterTelemetry = readings) }
            showNotice("Odebrano telemetrię (${readings.size} odczytów)")
        } else {
            showNotice("Brak odpowiedzi telemetrii", isError = true)
        }
    }

    suspend fun sendRepeaterCli(contact: ContactEntity, command: String) {
        val cmd = command.trim()
        if (cmd.isEmpty()) return
        lastRepeaterGetKey = if (cmd.startsWith("get ", ignoreCase = true)) {
            cmd.substring(4).trim()
        } else null
        _state.update { it.copy(repeaterCliHistory = (it.repeaterCliHistory + (">" to cmd)).takeLast(40)) }
        val res = sendCommandExpecting(
            MeshCoreCommandBuilder.sendTextMsg(
                recipientPubKey = contact.publicKeyHex.hexToBytes(),
                text = cmd,
                txtType = MeshCoreConstants.TXT_TYPE_CLI_DATA
            )
        ) {
            it is MeshCoreFrame.Sent || it is MeshCoreFrame.Error
        }
        if (res !is MeshCoreFrame.Sent) {
            _state.update {
                it.copy(repeaterCliHistory = (it.repeaterCliHistory + ("!" to "Błąd wysyłania komendy CLI")).takeLast(40))
            }
        }
    }

    suspend fun setRadioParams(freqHz: Long, bwHz: Long, sf: Int, cr: Int, txPowerDbm: Int): Boolean {
        val r1 = sendCommandExpecting(MeshCoreCommandBuilder.setRadioParams(freqHz, bwHz, sf, cr)) {
            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
        }
        val r2 = sendCommandExpecting(MeshCoreCommandBuilder.setRadioTxPower(txPowerDbm)) {
            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
        }
        val ok = r1 is MeshCoreFrame.Ok && r2 is MeshCoreFrame.Ok
        if (ok) {
            _state.update { cur ->
                cur.copy(
                    selfInfo = cur.selfInfo?.copy(
                        freqHz = freqHz,
                        bwHz = bwHz,
                        sf = sf,
                        cr = cr,
                        txPowerDbm = txPowerDbm
                    )
                )
            }
            showNotice("Zapisano parametry LoRa (${"%.3f".format(java.util.Locale.US, freqHz / 1_000_000.0)} MHz)")
        } else {
            showNotice("Błąd zapisu parametrów LoRa", isError = true)
        }
        return ok
    }

    suspend fun setSelfLocation(lat: Double, lon: Double): Boolean {
        val res = sendCommandExpecting(MeshCoreCommandBuilder.setAdvertLatLon(lat, lon)) {
            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
        }
        val ok = res is MeshCoreFrame.Ok
        if (ok) {
            _state.update { cur ->
                cur.copy(selfInfo = cur.selfInfo?.copy(latitude = lat, longitude = lon))
            }
            showNotice("Zapisano lokalizację (${"%.4f".format(java.util.Locale.US, lat)}, ${"%.4f".format(java.util.Locale.US, lon)})")
        } else {
            showNotice("Nie udało się zapisać lokalizacji", isError = true)
        }
        return ok
    }

    suspend fun setAdvertIdentity(name: String, lat: Double?, lon: Double?, manualAdd: Boolean, locPolicy: Int): Boolean {
        val rName = sendCommandExpecting(MeshCoreCommandBuilder.setAdvertName(name)) {
            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
        }
        if (lat != null && lon != null) {
            sendCommandExpecting(MeshCoreCommandBuilder.setAdvertLatLon(lat, lon)) {
                it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
            }
        }
        val rOther = sendCommandExpecting(
            MeshCoreCommandBuilder.setOtherParams(
                manualAddContacts = if (manualAdd) 1 else 0,
                telemetryFlags = _state.value.selfInfo?.telemetryPermissionsByte ?: 0,
                advertLocPolicy = locPolicy,
                multiAcks = _state.value.selfInfo?.multiAcks ?: 0
            )
        ) {
            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
        }
        val ok = rName is MeshCoreFrame.Ok && rOther is MeshCoreFrame.Ok
        if (ok) {
            _state.update { cur ->
                cur.copy(
                    selfInfo = cur.selfInfo?.copy(
                        nodeName = name,
                        latitude = lat ?: cur.selfInfo.latitude,
                        longitude = lon ?: cur.selfInfo.longitude,
                        manualAddContacts = if (manualAdd) 1 else 0,
                        advertLocPolicy = locPolicy
                    )
                )
            }
            showNotice("Zaktualizowano tożsamość węzła")
        } else {
            showNotice("Błąd aktualizacji tożsamości", isError = true)
        }
        return ok
    }

    suspend fun loadAutoAddAndScope() {
        val aa = sendCommandExpecting(MeshCoreCommandBuilder.getAutoAddConfig()) {
            it is MeshCoreFrame.AutoAddConfig || it is MeshCoreFrame.Error
        }
        if (aa is MeshCoreFrame.AutoAddConfig) {
            _state.update {
                it.copy(
                    autoAddFlags = aa.flags,
                    autoAddMaxHops = aa.maxHops,
                    autoAddLoadedFromRadio = true
                )
            }
        }
        val sc = sendCommandExpecting(MeshCoreCommandBuilder.getDefaultFloodScope()) {
            it is MeshCoreFrame.DefaultFloodScope || it is MeshCoreFrame.Error
        }
        if (sc is MeshCoreFrame.DefaultFloodScope) {
            _state.update { it.copy(defaultFloodScope = sc.name ?: "") }
        }
    }

    suspend fun setAutoAddConfig(flags: Int, maxHops: Int) {
        val res = sendCommandExpecting(MeshCoreCommandBuilder.setAutoAddConfig(flags, maxHops)) {
            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
        }
        if (res is MeshCoreFrame.Ok) {
            _state.update { it.copy(autoAddFlags = flags, autoAddMaxHops = maxHops) }
            showNotice("Zapisano reguły Auto-Add")
        }
    }

    suspend fun setDefaultFloodScope(region: String) {
        val clean = region.trim()
        val res = sendCommandExpecting(MeshCoreCommandBuilder.setDefaultFloodScope(clean)) {
            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
        }
        if (res is MeshCoreFrame.Ok) {
            settings.setDefaultFloodScope(clean)
            _state.update { it.copy(defaultFloodScope = clean) }
            showNotice(if (clean.isEmpty()) "Wyczyszczono domyślny region flood" else "Region flood: $clean")
        }
    }

    suspend fun setPathHashMode(mode: Int) {
        val clamped = mode.coerceIn(0, 2)
        val res = sendCommandExpecting(MeshCoreCommandBuilder.setPathHashMode(clamped)) {
            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
        }
        settings.setPathHashMode(clamped)
        _state.update { it.copy(pathHashMode = clamped) }
        if (res is MeshCoreFrame.Ok) {
            showNotice("Rozmiar hasha ścieżki: ${clamped + 1}B")
        }
    }

    suspend fun syncDeviceClock() {
        val now = System.currentTimeMillis() / 1000L
        val res = sendCommandExpecting(MeshCoreCommandBuilder.setDeviceTime(now)) {
            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
        }
        showNotice(
            if (res is MeshCoreFrame.Ok) "Zsynchronizowano zegar radia" else "Błąd synchronizacji zegara",
            isError = res !is MeshCoreFrame.Ok
        )
    }

    suspend fun setDevicePin(pin: Long): Boolean {
        val res = sendCommandExpecting(MeshCoreCommandBuilder.setDevicePin(pin)) {
            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
        }
        showNotice(
            if (res is MeshCoreFrame.Ok) "Ustawiono nowy PIN BLE" else "Nie udało się ustawić PIN-u",
            isError = res !is MeshCoreFrame.Ok
        )
        return res is MeshCoreFrame.Ok
    }

    suspend fun runLocalCli(command: String): String? {
        val res = sendCommandExpecting(MeshCoreCommandBuilder.runCliCommand(command.trim())) {
            it is MeshCoreFrame.CliReply || it is MeshCoreFrame.Error
        }
        val reply = (res as? MeshCoreFrame.CliReply)?.reply
        _state.update { it.copy(localCliReply = reply ?: "ERR") }
        return reply
    }

    suspend fun rebootRadio() {
        sendCommandExpecting(MeshCoreCommandBuilder.reboot()) {
            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
        }
        showNotice("Wysłano polecenie restartu radia")
    }

    suspend fun factoryResetRadio() {
        sendCommandExpecting(MeshCoreCommandBuilder.factoryReset()) {
            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
        }
        showNotice("Wysłano reset fabryczny radia", isError = true)
    }

    private suspend fun prepareAndSendSelfAdvert(flood: Boolean, isAuto: Boolean): Boolean {
        val prefs = settings.preferences.first()
        if (prefs.usePhoneLocationForAdvert) {
            val phonePos = GeoHelpers.readLastKnownPhoneGps(appContext)
            if (phonePos != null) {
                val (lat, lon) = GeoHelpers.fuzzLocationMeters(
                    lat = phonePos.first,
                    lon = phonePos.second,
                    radiusMeters = prefs.advertLocationFuzzMeters
                )
                val locRes = sendCommandExpecting(MeshCoreCommandBuilder.setAdvertLatLon(lat, lon), timeoutMs = 3_000L) {
                    it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
                }
                if (locRes is MeshCoreFrame.Ok) {
                    _state.update { cur ->
                        cur.copy(selfInfo = cur.selfInfo?.copy(latitude = lat, longitude = lon))
                    }
                }
            }
            val curSelf = _state.value.selfInfo
            if (curSelf != null && curSelf.advertLocPolicy == 0) {
                val pRes = sendCommandExpecting(
                    MeshCoreCommandBuilder.setOtherParams(
                        manualAddContacts = curSelf.manualAddContacts,
                        telemetryFlags = curSelf.telemetryPermissionsByte,
                        advertLocPolicy = 1,
                        multiAcks = curSelf.multiAcks
                    ),
                    timeoutMs = 3_000L
                ) { it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error }
                if (pRes is MeshCoreFrame.Ok) {
                    _state.update { cur ->
                        cur.copy(selfInfo = cur.selfInfo?.copy(advertLocPolicy = 1))
                    }
                }
            }
        }
        val res = sendCommandExpecting(MeshCoreCommandBuilder.sendSelfAdvert(flood), timeoutMs = 3_000L) {
            it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
        }
        val ok = res is MeshCoreFrame.Ok
        if (ok && isAuto) {
            settings.setLastAutoAdvertMs(System.currentTimeMillis())
        }
        return ok
    }

    suspend fun sendSelfAdvert(flood: Boolean) {
        val ok = prepareAndSendSelfAdvert(flood = flood, isAuto = false)
        val msg = if (ok) {
            if (flood) "Wysłano rozgłoszenie (Flood)" else "Wysłano rozgłoszenie (Zero-hop)"
        } else {
            "Błąd wysyłania rozgłoszenia"
        }
        showNotice(msg, isError = !ok)
    }

    fun showNotice(text: String, isError: Boolean = false) {
        _state.update { it.copy(notice = EphemeralNotice(text, isError)) }
        scope.launch {
            delay(4_000L)
            _state.update { cur ->
                if (cur.notice?.text == text) cur.copy(notice = null) else cur
            }
        }
    }

    fun clearNewAdverts() {
        _state.update { it.copy(newAdvertCount = 0) }
    }

    suspend fun sendCommandExpecting(
        frame: ByteArray,
        timeoutMs: Long = 5_000L,
        predicate: (MeshCoreFrame) -> Boolean
    ): MeshCoreFrame? = commandMutex.withLock {
        val transport = activeTransport ?: return@withLock null
        val signal = CompletableDeferred<MeshCoreFrame>()
        pendingReplySignal = signal
        pendingReplyPredicate = predicate
        return@withLock try {
            _rfPulse.tryEmit(RfPulseType.TX)
            transport.sendFrame(frame)
            withTimeoutOrNull(timeoutMs) { signal.await() }
        } catch (_: Throwable) {
            null
        } finally {
            pendingReplySignal = null
            pendingReplyPredicate = null
        }
    }

    private suspend fun handleIncomingFrame(frame: MeshCoreFrame) {
        when (frame) {
            is MeshCoreFrame.SelfInfoFrame -> {
                val prevProfileId = activeProfileId()
                val profileId = frame.selfInfo.publicKey.toHex().take(16)
                if (prevProfileId.isNotEmpty() && prevProfileId != profileId) {
                    retryJobs.values.forEach { it.cancel() }
                    retryJobs.clear()
                    clearDmQueues()
                    pendingChannelAcks.clear()
                    pendingDmAcks.clear()
                    clearRepeaterAdminState()
                    _state.update {
                        it.copy(
                            selfInfo = frame.selfInfo,
                            zeroHopDiscovered = emptyList(),
                            lastTraceSummary = null,
                            newAdvertCount = 0,
                            radioReportedContactsCount = null,
                            lastSyncReceivedContactsCount = null,
                            lastSyncStatus = null,
                            autoAddLoadedFromRadio = false,
                            pushAdvertCount = 0,
                            pushNewAdvertCount = 0,
                            pushContactsFullCount = 0,
                            getContactErrorsCount = 0,
                            lastGetContactError = null
                        )
                    }
                } else {
                    _state.update { it.copy(selfInfo = frame.selfInfo) }
                }
                val isNewProfile = settings.switchProfile(profileId, frame.selfInfo.nodeName)
                if (isNewProfile && _state.value.transportType != TransportType.DEMO) {
                    pendingNewCompanionProfile = profileId to frame.selfInfo.nodeName
                }
                settings.recordConnectedCompanion(
                    id = profileId,
                    name = frame.selfInfo.nodeName,
                    transportType = _state.value.transportType?.name ?: "DEMO"
                )
            }
            is MeshCoreFrame.DeviceInfoFrame -> {
                _state.update { it.copy(deviceInfo = frame.deviceInfo) }
            }
            is MeshCoreFrame.ContactsStart -> {
                synchronized(contactsLock) {
                    isBulkSyncingContacts = true
                    bulkSyncStartedAtMs = System.currentTimeMillis()
                    expectedContactsCount = frame.totalCount
                    pendingContacts.clear()
                }
                _state.update { it.copy(radioReportedContactsCount = frame.totalCount) }
            }
            is MeshCoreFrame.Contact -> {
                val buffered = synchronized(contactsLock) {
                    if (isBulkSyncingContacts && System.currentTimeMillis() - bulkSyncStartedAtMs > 30_000L) {
                        isBulkSyncingContacts = false
                        bulkSyncStartedAtMs = 0L
                        expectedContactsCount = -1L
                        pendingContacts.clear()
                    }
                    if (isBulkSyncingContacts) {
                        pendingContacts.add(frame.contact)
                        true
                    } else {
                        false
                    }
                }
                if (!buffered) {
                    val nowSec = System.currentTimeMillis() / 1000L
                    db.contactDao().upsert(contactToEntity(frame.contact, nowSec))
                }
            }
            is MeshCoreFrame.EndOfContacts -> {
                val (snapshot, expected) = synchronized(contactsLock) {
                    val s = pendingContacts.toList()
                    val e = expectedContactsCount
                    isBulkSyncingContacts = false
                    bulkSyncStartedAtMs = 0L
                    expectedContactsCount = -1L
                    pendingContacts.clear()
                    s to e
                }
                val pid = activeProfileId()
                val nowSec = System.currentTimeMillis() / 1000L
                val blockedKeys = db.contactDao().getBlockedPubKeys(pid).toSet()
                val entities = snapshot.map { c ->
                    contactToEntity(c, nowSec).let { entity ->
                        if (entity.publicKeyHex in blockedKeys) entity.copy(isBlocked = true) else entity
                    }
                }
                val isManualAdd = (_state.value.selfInfo?.manualAddContacts ?: 0) != 0
                val archiveEnabled = settings.preferences.first().localContactArchiveEnabled
                // Avoid wiping existing contacts on partial burst sync, missing ContactsStart, or manual-add mode
                val syncStatus = when {
                    expected < 0L -> "missing start (${entities.size})"
                    expected > 0L && entities.size < expected -> "partial (${entities.size}/$expected)"
                    else -> "OK"
                }
                val isFullSync = !isManualAdd && (expected == 0L || (expected > 0L && entities.size >= expected))
                if (isFullSync) {
                    if (archiveEnabled) {
                        db.contactDao().markAllLocalOnly(pid)
                    } else {
                        db.contactDao().clearAll(pid)
                    }
                }
                if (entities.isNotEmpty()) {
                    db.contactDao().upsertAll(entities)
                }
                if (archiveEnabled && isFullSync) {
                    val cutoffSec = (nowSec - 30L * 24L * 3600L).coerceAtLeast(0L)
                    db.contactDao().pruneExpiredLocalContacts(
                        profileId = pid,
                        cutoffEpochSec = cutoffSec,
                        favFlag = MeshCoreConstants.CONTACT_FLAG_FAVORITE
                    )
                }
                _state.update {
                    it.copy(
                        lastSyncReceivedContactsCount = entities.size,
                        lastSyncStatus = syncStatus
                    )
                }
            }
            is MeshCoreFrame.ChannelInfoFrame -> {
                if (!frame.channel.isEmpty) {
                    val pid = activeProfileId()
                    val existing = db.channelDao().observeAll(pid).first().firstOrNull { it.index == frame.channel.index }
                    val profScope = settings.getChannelScope(pid, frame.channel.index)
                    val profMuted = settings.getChannelMuted(pid, frame.channel.index)
                    db.channelDao().upsert(
                        ChannelEntity(
                            index = frame.channel.index,
                            name = frame.channel.name,
                            secretHex = frame.channel.secret.toHex(),
                            isMuted = profMuted ?: existing?.isMuted ?: false,
                            scopeRegion = profScope ?: existing?.scopeRegion,
                            profileId = pid
                        )
                    )
                }
            }
            is MeshCoreFrame.PushSendConfirmed -> {
                val pid = activeProfileId()
                val mappedId = pendingDmAcks.remove(frame.ackHash)
                val existing = (mappedId?.let { db.messageDao().getById(pid, it) })
                    ?: db.messageDao().findByAckHash(pid, frame.ackHash)
                if (existing != null) {
                    retryJobs[existing.id]?.cancel()
                    db.messageDao().upsert(existing.copy(deliveryStatus = 2, retryLabel = null))
                    completeDmSignal(existing.id)
                }
            }
            is MeshCoreFrame.ContactMsgRecv -> {
                val pid = activeProfileId()
                val m = frame.message
                val prefixHex = m.senderPrefix.toHex()
                val contact = db.contactDao().findByKeyOrPrefix(pid, prefixHex)
                if (contact?.isBlocked == true) return

                if (m.txtType == MeshCoreConstants.TXT_TYPE_CLI_DATA) {
                    val replyText = m.text
                    val getKey = lastRepeaterGetKey
                    if (getKey != null && replyText.startsWith(">")) {
                        val value = replyText.removePrefix(">").trim()
                        lastRepeaterGetKey = null
                        _state.update {
                            it.copy(repeaterSettingsCache = it.repeaterSettingsCache + (getKey to value))
                        }
                    } else if (replyText.contains("reboot", ignoreCase = true)) {
                        showNotice("Zapisano — wymagany reboot repeatera!")
                    }
                    _state.update {
                        it.copy(repeaterCliHistory = (it.repeaterCliHistory + ("<" to replyText)).takeLast(40))
                    }
                    return
                }

                val reaction = ChatHelpers.parseReactionWireText(m.text)
                if (reaction != null) {
                    applyIncomingReaction(prefixHex, reaction.first, reaction.second)
                    return
                }

                val (replyQuote, body) = ChatHelpers.splitReplyAndBody(m.text)
                val rxPkt = findMatchingRxDirectPacket(m.senderPrefix.firstOrNull())
                val hopCnt = if (m.pathLen == 0xFF) 0 else m.pathLen and 63
                val prefs = settings.preferences.first()
                val hashWidth = rxPkt?.pathHashWidth ?: (prefs.pathHashMode + 1).coerceIn(1, 3)
                val channelsForPid = db.channelDao().observeAll(pid).first()
                val knownRegions = (
                    prefs.savedRegionsRaw.lines() +
                        listOf(prefs.defaultFloodScope) +
                        channelsForPid.mapNotNull { it.scopeRegion } +
                        channelsForPid.map { it.name }.filter { it.startsWith("#") }.map { it.removePrefix("#") }
                    ).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                val senderScope = resolveIncomingScopeRegion(rxPkt, knownRegions)
                val senderName = contact?.name ?: prefixHex.take(8)
                val existingDup = db.messageDao().findIncomingDuplicate(pid, prefixHex, m.timestampSeconds, body)
                val resolvedScope = senderScope ?: existingDup?.scopeRegion
                val spamConfig = SpamFilterConfig(
                    enabled = prefs.spamFilterEnabled,
                    blockDuplicates = prefs.spamBlockDuplicates,
                    blockLinks = prefs.spamBlockLinks,
                    blockedKeywordsRaw = prefs.spamBlockedKeywordsRaw
                )
                val recentConvMsgs = if (spamConfig.enabled) {
                    db.messageDao().observeConversation(pid, prefixHex).first().takeLast(20)
                } else emptyList()
                val candidateMsg = MessageEntity(
                    id = existingDup?.id ?: UUID.randomUUID().toString(),
                    conversationKey = prefixHex,
                    isChannel = false,
                    senderName = senderName,
                    text = body,
                    replyToText = replyQuote,
                    reactionsJson = existingDup?.reactionsJson ?: "",
                    timestampSeconds = m.timestampSeconds,
                    isOutgoing = false,
                    deliveryStatus = 2,
                    expectedAckHash = null,
                    packetHashHex = rxPkt?.packetHashHex ?: existingDup?.packetHashHex,
                    pathHex = rxPkt?.pathBytes?.toHex() ?: existingDup?.pathHex ?: "",
                    scopeRegion = resolvedScope,
                    pathHashBytes = hashWidth,
                    heardCount = rxPkt?.hopCount ?: hopCnt,
                    altPathsCount = existingDup?.altPathsCount ?: 0,
                    altPathsJson = existingDup?.altPathsJson ?: "",
                    snrDb = m.snrDb,
                    hopCount = hopCnt,
                    isRead = false,
                    profileId = pid
                )
                val isSpam = SpamFilter.isSpam(candidateMsg, recentConvMsgs, spamConfig)
                val inSameChat = isAppInForeground && activeConversationKey == prefixHex
                db.messageDao().upsert(
                    candidateMsg.copy(isRead = (existingDup?.isRead == true) || inSameChat || isSpam)
                )
                if (existingDup != null || isSpam) return
                val senderLabel = senderName
                if (!inSameChat) {
                    showNotice("Nowa wiadomość od $senderLabel")
                }
                val customMatch = if (prefs.notifyCustomKeywords) {
                    matchesCustomNotificationPattern(body, senderLabel, prefs.customNotifyPatternsRaw)
                } else null
                if (prefs.notifyDm) {
                    notifyIncomingMessage(senderLabel, body, conversationKey = prefixHex, messageId = candidateMsg.id)
                } else if (customMatch != null) {
                    notifyIncomingMessage("Fraza ($customMatch) · $senderLabel", body, conversationKey = prefixHex, messageId = candidateMsg.id)
                }
            }
            is MeshCoreFrame.ChannelMsgRecv -> {
                val m = frame.message
                val convKey = "ch:${m.channelIndex}"
                val (sender, rawAfterSender) = ChatHelpers.splitChannelSender(m.text)
                val pid = activeProfileId()
                if (!sender.isNullOrBlank()) {
                    val isSenderBlocked = db.contactDao().observeAll(pid).first().any {
                        it.isBlocked && it.name.equals(sender, ignoreCase = true)
                    }
                    if (isSenderBlocked) return
                }

                val reaction = ChatHelpers.parseReactionWireText(rawAfterSender)
                if (reaction != null) {
                    applyIncomingReaction(convKey, reaction.first, reaction.second)
                    return
                }

                val (replyQuote, body) = ChatHelpers.splitReplyAndBody(rawAfterSender)
                val hopCnt = if (m.pathLen == 0xFF) 0 else m.pathLen and 63
                val prefs = settings.preferences.first()
                val channelsForPid = db.channelDao().observeAll(pid).first()
                val channel = channelsForPid.firstOrNull { it.index == m.channelIndex }
                val rxPkt = findMatchingRxChannelPacket(channel?.secretHex, m.timestampSeconds)
                val knownRegions = (
                    prefs.savedRegionsRaw.lines() +
                        listOf(prefs.defaultFloodScope) +
                        channelsForPid.mapNotNull { it.scopeRegion } +
                        channelsForPid.map { it.name }.filter { it.startsWith("#") }.map { it.removePrefix("#") }
                    ).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                val senderScope = resolveIncomingScopeRegion(rxPkt, knownRegions)
                val hashWidth = rxPkt?.pathHashWidth ?: (prefs.pathHashMode + 1).coerceIn(1, 3)
                val existingDup = db.messageDao().findIncomingDuplicate(pid, convKey, m.timestampSeconds, body)
                val resolvedScope = senderScope ?: existingDup?.scopeRegion
                val spamConfig = SpamFilterConfig(
                    enabled = prefs.spamFilterEnabled,
                    blockDuplicates = prefs.spamBlockDuplicates,
                    blockLinks = prefs.spamBlockLinks,
                    blockedKeywordsRaw = prefs.spamBlockedKeywordsRaw
                )
                val recentConvMsgs = if (spamConfig.enabled) {
                    db.messageDao().observeConversation(pid, convKey).first().takeLast(20)
                } else emptyList()
                val candidateMsg = MessageEntity(
                    id = existingDup?.id ?: UUID.randomUUID().toString(),
                    conversationKey = convKey,
                    isChannel = true,
                    senderName = sender,
                    text = body,
                    replyToText = replyQuote,
                    reactionsJson = existingDup?.reactionsJson ?: "",
                    timestampSeconds = m.timestampSeconds,
                    isOutgoing = false,
                    deliveryStatus = 2,
                    expectedAckHash = null,
                    packetHashHex = rxPkt?.packetHashHex ?: existingDup?.packetHashHex,
                    pathHex = rxPkt?.pathBytes?.toHex() ?: existingDup?.pathHex ?: "",
                    scopeRegion = resolvedScope,
                    pathHashBytes = hashWidth,
                    heardCount = rxPkt?.hopCount ?: hopCnt,
                    altPathsCount = existingDup?.altPathsCount ?: 0,
                    altPathsJson = existingDup?.altPathsJson ?: "",
                    snrDb = m.snrDb,
                    hopCount = hopCnt,
                    isRead = false,
                    profileId = pid
                )
                val isSpam = SpamFilter.isSpam(candidateMsg, recentConvMsgs, spamConfig)
                val inSameChat = isAppInForeground && activeConversationKey == convKey
                db.messageDao().upsert(
                    candidateMsg.copy(isRead = (existingDup?.isRead == true) || inSameChat || isSpam)
                )
                if (existingDup != null || isSpam) return
                val ch = db.channelDao().observeAll(pid).first().firstOrNull { it.index == m.channelIndex }
                val selfNick = _state.value.selfInfo?.nodeName?.trim().orEmpty()
                val isMention = selfNick.isNotEmpty() && (
                    body.contains("@[$selfNick]", ignoreCase = true) ||
                        body.contains("@$selfNick", ignoreCase = true)
                    )
                val customMatch = if (prefs.notifyCustomKeywords) {
                    matchesCustomNotificationPattern(body, sender, prefs.customNotifyPatternsRaw)
                } else null
                val title = ch?.name ?: "#Kanał ${m.channelIndex}"
                if (isMention && prefs.notifyMentions) {
                    if (!inSameChat) {
                        showNotice("Wzmianka od ${sender ?: "?"} ($title)")
                    }
                    notifyIncomingMessage("Wzmianka · $title", "${sender ?: "?"}: $body", conversationKey = convKey, messageId = candidateMsg.id)
                } else if (customMatch != null) {
                    if (!inSameChat) {
                        showNotice("Fraza \"$customMatch\" od ${sender ?: "?"} ($title)")
                    }
                    notifyIncomingMessage("Fraza ($customMatch) · $title", "${sender ?: "?"}: $body", conversationKey = convKey, messageId = candidateMsg.id)
                } else if (prefs.notifyChannel && ch?.isMuted != true) {
                    notifyIncomingMessage(title, "${sender ?: "?"}: $body", conversationKey = convKey, messageId = candidateMsg.id)
                }
            }
            is MeshCoreFrame.BattAndStorage -> {
                val mv = frame.data.batteryMillivolts
                val prefs = settings.preferences.first()
                val pct = estimateBatteryPercent(mv, prefs.batteryType)
                _state.update { it.copy(battery = frame.data, batteryPercent = pct) }
                if (mv >= 2000) {
                    db.batteryDao().insert(
                        BatterySampleEntity(
                            timestampMs = System.currentTimeMillis(),
                            millivolts = mv,
                            percent = pct,
                            profileId = activeProfileId()
                        )
                    )
                    if (prefs.notifyLowBattery && pct <= prefs.lowBatteryThresholdPct && !lowBatteryNotified) {
                        lowBatteryNotified = true
                        val msg = "Niski stan akumulatora: $pct% ($mv mV · ${prefs.batteryCapacityMah} mAh)"
                        showNotice(msg, isError = true)
                        notifyIncomingMessage("Uwaga: Niska bateria", msg)
                    } else if (pct >= prefs.lowBatteryThresholdPct + 5) {
                        lowBatteryNotified = false
                    }
                }
            }
            is MeshCoreFrame.StatsFrame -> {
                when (val s = frame.stats) {
                    is CompanionStats.Core -> _state.update { it.copy(coreStats = s) }
                    is CompanionStats.Radio -> _state.update { it.copy(radioStats = s) }
                    is CompanionStats.Packets -> _state.update { it.copy(packetStats = s) }
                }
            }
            is MeshCoreFrame.PushMsgWaiting -> {
                scope.launch { drainOfflineMessages() }
            }
            is MeshCoreFrame.PushAdvert -> {
                val pid = activeProfileId()
                val pubHex = frame.publicKey.toHex()
                val nowSec = System.currentTimeMillis() / 1000L
                val existing = db.contactDao().findByKeyOrPrefix(pid, pubHex)
                    ?: db.contactDao().findByKeyOrPrefix(pid, pubHex.take(12))
                _state.update {
                    it.copy(
                        pushAdvertCount = it.pushAdvertCount + 1,
                        newAdvertCount = if (existing != null) it.newAdvertCount + 1 else it.newAdvertCount
                    )
                }
                if (existing != null) {
                    db.contactDao().upsert(existing.copy(lastAdvertTimestamp = nowSec, lastModified = nowSec))
                    if (settings.preferences.first().notifyAdverts) {
                        val type = ContactType.fromCode(existing.typeCode)
                        notifyIncomingMessage("Advert · ${type.shortLabel()}", existing.name)
                    }
                }
                if (frame.publicKey.size >= MeshCoreConstants.PUB_KEY_SIZE) {
                    scope.launch {
                        val reply = sendCommandExpecting(
                            MeshCoreCommandBuilder.getContactByKey(frame.publicKey),
                            timeoutMs = 2_000L
                        ) {
                            it is MeshCoreFrame.Contact || it is MeshCoreFrame.Error
                        }
                        when (reply) {
                            is MeshCoreFrame.Contact -> {
                                if (existing == null) {
                                    _state.update { it.copy(newAdvertCount = it.newAdvertCount + 1) }
                                }
                            }
                            is MeshCoreFrame.Error -> {
                                _state.update {
                                    it.copy(
                                        getContactErrorsCount = it.getContactErrorsCount + 1,
                                        lastGetContactError = "err=${reply.errCode} (${pubHex.take(8)})"
                                    )
                                }
                            }
                            null -> {
                                _state.update {
                                    it.copy(
                                        getContactErrorsCount = it.getContactErrorsCount + 1,
                                        lastGetContactError = "timeout (${pubHex.take(8)})"
                                    )
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
            is MeshCoreFrame.PushPathUpdated -> {
                if (frame.publicKey.size >= MeshCoreConstants.PUB_KEY_SIZE) {
                    val pubHex = frame.publicKey.toHex()
                    scope.launch {
                        val reply = sendCommandExpecting(
                            MeshCoreCommandBuilder.getContactByKey(frame.publicKey),
                            timeoutMs = 2_000L
                        ) {
                            it is MeshCoreFrame.Contact || it is MeshCoreFrame.Error
                        }
                        if (reply is MeshCoreFrame.Error || reply == null) {
                            val err = if (reply is MeshCoreFrame.Error) "err=${reply.errCode}" else "timeout"
                            _state.update {
                                it.copy(
                                    getContactErrorsCount = it.getContactErrorsCount + 1,
                                    lastGetContactError = "$err (${pubHex.take(8)})"
                                )
                            }
                        }
                    }
                }
            }
            is MeshCoreFrame.PushNewAdvert -> {
                val c = frame.contact
                val nowSec = System.currentTimeMillis() / 1000L
                _state.update {
                    it.copy(
                        pushNewAdvertCount = it.pushNewAdvertCount + 1,
                        newAdvertCount = it.newAdvertCount + 1
                    )
                }
                db.contactDao().upsertAll(
                    listOf(contactToEntity(c, nowSec, defaultToNowIfZero = true))
                )
                val prefs = settings.preferences.first()
                if (prefs.notifyAdverts) {
                    notifyIncomingMessage("Advert · ${c.type.shortLabel()}", c.name)
                }
            }
            is MeshCoreFrame.PushLogRxData -> {
                val pid = activeProfileId()
                val pkt = RawPacket.tryParse(frame.rawPacketBytes)
                db.packetLogDao().insert(
                    PacketLogEntity(
                        timestampMs = System.currentTimeMillis(),
                        payloadType = pkt?.payloadType ?: -1,
                        routeType = pkt?.routeType ?: -1,
                        hopCount = pkt?.hopCount ?: 0,
                        pathHex = pkt?.pathBytes?.toHex() ?: "",
                        rssiDbm = frame.rssiDbm,
                        snrDb = frame.snrDb,
                        packetHashHex = pkt?.packetHashHex ?: "",
                        summary = payloadTypeCode(pkt?.payloadType ?: -1),
                        profileId = pid
                    )
                )
                db.packetLogDao().trimToLimit(pid)

                if (pkt?.payloadType == MeshCoreConstants.PAYLOAD_TYPE_TXT_MSG ||
                    pkt?.payloadType == MeshCoreConstants.PAYLOAD_TYPE_GRP_TXT
                ) {
                    recordRxTextPacket(pkt)

                    if (pkt.payloadType == MeshCoreConstants.PAYLOAD_TYPE_GRP_TXT && pkt.hopCount >= 1 && pendingChannelAcks.isNotEmpty()) {
                        val matched = pendingChannelAcks.values.firstOrNull { matchesPendingChannelAck(it, pkt) }
                        if (matched != null) {
                            pendingChannelAcks.remove(matched.messageId)
                            retryJobs.remove(matched.messageId)?.cancel()
                            val existing = db.messageDao().getById(pid, matched.messageId)
                            if (existing != null) {
                                db.messageDao().upsert(
                                    existing.copy(
                                        deliveryStatus = 2,
                                        retryLabel = null,
                                        hopCount = pkt.hopCount,
                                        pathHex = pkt.pathBytes.toHex(),
                                        packetHashHex = pkt.packetHashHex,
                                        heardCount = existing.heardCount + 1
                                    )
                                )
                            }
                        }
                    }

                    // Correlate alternative paths by exact packetHashHex
                    val hash = pkt.packetHashHex
                    val newPath = pkt.pathBytes.toHex()
                    if (hash.isNotEmpty() && newPath.isNotEmpty()) {
                        val existing = db.messageDao().findByPacketHash(pid, hash)
                        if (existing != null) {
                            if (existing.pathHex.isEmpty()) {
                                db.messageDao().upsert(existing.copy(pathHex = newPath))
                            } else if (!newPath.equals(existing.pathHex, ignoreCase = true)) {
                                val knownAlts = existing.altPathsJson.split("|").filter { it.isNotEmpty() }
                                if (knownAlts.none { it.equals(newPath, ignoreCase = true) }) {
                                    val updatedAlts = (knownAlts + newPath).joinToString("|")
                                    db.messageDao().upsert(
                                        existing.copy(
                                            altPathsCount = existing.altPathsCount + 1,
                                            altPathsJson = updatedAlts,
                                            heardCount = if (existing.isOutgoing && existing.isChannel) {
                                                existing.heardCount + 1
                                            } else {
                                                existing.heardCount
                                            }
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
            is MeshCoreFrame.PushContactDeleted -> {
                db.contactDao().deleteByPubKey(activeProfileId(), frame.publicKey.toHex())
            }
            is MeshCoreFrame.PushContactsFull -> {
                _state.update { it.copy(pushContactsFullCount = it.pushContactsFullCount + 1) }
                val nowMs = System.currentTimeMillis()
                if (nowMs - lastContactsFullNoticeMs > 30_000L) {
                    lastContactsFullNoticeMs = nowMs
                    showNotice("Pamięć kontaktów w radiu jest pełna", isError = true)
                }
            }
            is MeshCoreFrame.PushTraceData -> {
                val summary = buildTraceSummary(frame.result)
                _state.update { it.copy(lastTraceSummary = summary) }
            }
            is MeshCoreFrame.PushControlData -> {
                val resp = MeshCoreFrameParser.parseNodeDiscoverResponse(frame)
                if (resp != null && (activeDiscoverTag == null || resp.tag == activeDiscoverTag)) {
                    val pid = activeProfileId()
                    val pubHex = resp.publicKey.toHex()
                    val known = db.contactDao().findByKeyOrPrefix(pid, pubHex)
                        ?: db.contactDao().findByKeyOrPrefix(pid, pubHex.take(12))
                    val entry = ZeroHopDiscoveryEntry(
                        publicKeyHex = known?.publicKeyHex ?: pubHex,
                        name = known?.name ?: pubHex.take(12),
                        nodeType = resp.nodeType,
                        snrDb = resp.snrDb,
                        rssiDbm = resp.rssiDbm,
                        remoteSnrDb = resp.remoteSnrDb,
                        seenAtMs = System.currentTimeMillis()
                    )
                    _state.update { st ->
                        val updated = (st.zeroHopDiscovered.filterNot {
                            it.publicKeyHex.startsWith(pubHex.take(12), ignoreCase = true) ||
                                pubHex.startsWith(it.publicKeyHex.take(12), ignoreCase = true)
                        } + entry).sortedByDescending { it.snrDb }
                        st.copy(zeroHopDiscovered = updated)
                    }
                }
            }
            else -> Unit
        }

        val predicate = pendingReplyPredicate
        if (predicate != null && predicate(frame)) {
            pendingReplySignal?.complete(frame)
        }
    }

    private suspend fun applyIncomingReaction(conversationKey: String, emoji: String, snippet: String) {
        val msgs = db.messageDao().observeConversation(activeProfileId(), conversationKey).first()
        val target = msgs.lastOrNull { it.text.contains(snippet, ignoreCase = true) } ?: msgs.lastOrNull() ?: return
        db.messageDao().upsert(target.copy(reactionsJson = ChatHelpers.addReaction(target.reactionsJson, emoji)))
    }

    private fun notifyIncomingMessage(
        title: String,
        body: String,
        conversationKey: String? = null,
        messageId: String? = null
    ) {
        if (isAppInForeground && conversationKey != null && conversationKey == activeConversationKey) {
            runCatching {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                RingtoneManager.getRingtone(appContext, uri)?.play()
            }
            return
        }
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (conversationKey != null) {
                putExtra("open_conversation_key", conversationKey)
            }
            if (messageId != null) {
                putExtra("open_message_id", messageId)
            }
        }
        val tag = notificationTagFor(conversationKey)
        val notifId = notificationIdFor(conversationKey)
        val pi = PendingIntent.getActivity(
            appContext,
            notifId,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = NotificationCompat.Builder(appContext, MeshForegroundService.CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_stat_corefield)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pi)

        if (conversationKey != null) {
            val lines = pendingNotificationLines.computeIfAbsent(tag) { java.util.Collections.synchronizedList(mutableListOf()) }
            synchronized(lines) {
                lines.add(body)
                if (lines.size > 6) lines.removeAt(0)
                if (lines.size > 1) {
                    val inbox = NotificationCompat.InboxStyle().setBigContentTitle("$title (${lines.size})")
                    lines.forEach { line -> inbox.addLine(line) }
                    builder.setStyle(inbox).setNumber(lines.size)
                }
            }
        }

        nm.notify(tag, notifId, builder.build())
    }

    fun cancelNotificationForConversation(conversationKey: String) {
        pendingNotificationLines.remove(notificationTagFor(conversationKey))
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.cancel(notificationTagFor(conversationKey), notificationIdFor(conversationKey))
    }

    fun cancelAllMessageNotifications() {
        pendingNotificationLines.clear()
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching {
            nm.activeNotifications
                .filter { it.tag?.startsWith(MSG_NOTIFICATION_TAG_PREFIX) == true }
                .forEach { nm.cancel(it.tag, it.id) }
        }
    }

    private fun notificationTagFor(conversationKey: String?): String =
        if (conversationKey != null) "$MSG_NOTIFICATION_TAG_PREFIX$conversationKey" else "${MSG_NOTIFICATION_TAG_PREFIX}misc"

    private fun notificationIdFor(conversationKey: String?): Int =
        MSG_NOTIFICATION_ID_BASE + ((conversationKey ?: "misc").hashCode() and 0x7FFF)

    private suspend fun notifyReconnectMessages(count: Int) {
        val prefs = settings.preferences.first()
        if (!prefs.notifyReconnectMessages) return
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            appContext,
            RECONNECT_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val isPolish = prefs.languageTag.startsWith("pl")
        val noun = when {
            !isPolish -> if (count == 1) "new message" else "new messages"
            count == 1 -> "nową wiadomość"
            count % 10 in 2..4 && count % 100 !in 12..14 -> "nowe wiadomości"
            else -> "nowych wiadomości"
        }
        val title = if (isPolish) "Połączono ponownie z companionem" else "Reconnected to companion"
        val body = if (isPolish) "Odebrano $count $noun." else "Received $count $noun."
        val notif = NotificationCompat.Builder(appContext, MeshForegroundService.CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_stat_corefield)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        nm.notify(RECONNECT_NOTIFICATION_TAG, RECONNECT_NOTIFICATION_ID, notif)
    }

    internal companion object {
        const val MSG_NOTIFICATION_TAG_PREFIX = "cairn_msg_"
        const val MSG_NOTIFICATION_ID_BASE = 20_000
        const val RECONNECT_NOTIFICATION_TAG = "cairn_reconnect_sync"
        const val RECONNECT_NOTIFICATION_ID = 29_999
        const val AUTO_ADVERT_COOLDOWN_MS = 30L * 60L * 1000L

        fun shouldSendAutoAdvert(
            enabled: Boolean,
            lastAdvertMs: Long,
            nowMs: Long,
            cooldownMs: Long = AUTO_ADVERT_COOLDOWN_MS
        ): Boolean {
            if (!enabled) return false
            if (lastAdvertMs <= 0L) return true
            if (nowMs < lastAdvertMs) return true
            return (nowMs - lastAdvertMs) >= cooldownMs
        }

        internal fun matchesCustomNotificationPattern(
            text: String,
            senderName: String?,
            patternsRaw: String
        ): String? {
            if (patternsRaw.isBlank()) return null
            val patterns = patternsRaw.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            for (pattern in patterns) {
                if (pattern.contains('*')) {
                    val regexBody = pattern.split('*')
                        .joinToString(".*") { Regex.escape(it) }
                    val regex = Regex(regexBody, setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    if (regex.containsMatchIn(text) || (senderName != null && regex.containsMatchIn(senderName))) {
                        return pattern
                    }
                } else {
                    if (text.contains(pattern, ignoreCase = true) ||
                        (senderName != null && senderName.contains(pattern, ignoreCase = true))
                    ) {
                        return pattern
                    }
                }
            }
            return null
        }

        private val LION_CURVE = listOf(
            3300 to 0,
            3500 to 5,
            3620 to 13,
            3700 to 25,
            3750 to 38,
            3800 to 50,
            3870 to 62,
            3950 to 73,
            4020 to 82,
            4100 to 90,
            4150 to 95,
            4200 to 100
        )
        private val LION_HV_CURVE = listOf(
            3350 to 0,
            3500 to 4,
            3650 to 12,
            3750 to 28,
            3850 to 46,
            3980 to 62,
            4100 to 76,
            4200 to 86,
            4280 to 94,
            4350 to 100
        )
        private val LIFEPO4_CURVE = listOf(
            2800 to 0,
            3000 to 3,
            3150 to 10,
            3240 to 25,
            3280 to 50,
            3310 to 75,
            3340 to 90,
            3400 to 98,
            3600 to 100
        )

        internal fun estimateBatteryPercent(mv: Int, batteryType: String): Int {
            if (mv < 2000) return 0
            val curve = when (batteryType) {
                "LIFEPO4" -> LIFEPO4_CURVE
                "LION_HV" -> LION_HV_CURVE
                else -> LION_CURVE
            }
            if (mv <= curve.first().first) return curve.first().second
            if (mv >= curve.last().first) return curve.last().second
            for (i in 0 until curve.lastIndex) {
                val (v0, p0) = curve[i]
                val (v1, p1) = curve[i + 1]
                if (mv in v0..v1) {
                    return p0 + ((mv - v0) * (p1 - p0)) / (v1 - v0)
                }
            }
            return 100
        }
    }

    private fun contactToEntity(
        c: RadioContact,
        nowSec: Long,
        defaultToNowIfZero: Boolean = false
    ): ContactEntity {
        val pathByteLen = if (c.outPathLen == 0xFF) {
            0
        } else {
            val width = ((c.outPathLen and 0xC0) ushr 6) + 1
            val hops = c.outPathLen and 0x3F
            (hops * width).coerceAtMost(c.outPath.size)
        }
        val ts = when {
            c.lastAdvertTimestamp > 0L -> minOf(c.lastAdvertTimestamp, nowSec)
            defaultToNowIfZero -> nowSec
            else -> 0L
        }
        val mod = if (c.lastModified > 0L) minOf(c.lastModified, nowSec) else 0L
        return ContactEntity(
            publicKeyHex = c.publicKeyHex,
            prefixHex = c.prefixHex,
            name = c.name,
            typeCode = c.type.code,
            flags = c.flags,
            outPathLen = c.outPathLen,
            outPathHex = if (pathByteLen > 0) c.outPath.copyOfRange(0, pathByteLen).toHex() else "",
            lastAdvertTimestamp = ts,
            latitude = c.latitude,
            longitude = c.longitude,
            lastModified = mod,
            profileId = activeProfileId()
        )
    }

    private fun resolveIncomingScopeRegion(rxPkt: RawPacket?, knownRegions: List<String>): String? {
        val codes = rxPkt?.transportCodes ?: return null
        if (codes.size < 2) return null
        val c0 = codes[0]
        val c1 = codes[1]
        for (region in knownRegions) {
            val clean = region.trim()
            if (clean.isEmpty()) continue
            val key = com.cairn.meshcore.protocol.MeshCoreProtocolHelper.hashtagChannelKey(clean)
            val expected = com.cairn.meshcore.protocol.MeshCoreProtocolHelper.floodTransportCode(key, rxPkt.payloadType, rxPkt.payload)
            if (expected[0] == c0 && expected[1] == c1) {
                return clean
            }
        }
        return null
    }

    private fun payloadTypeCode(type: Int): String = when (type) {
        MeshCoreConstants.PAYLOAD_TYPE_REQ -> "REQ"
        MeshCoreConstants.PAYLOAD_TYPE_RESPONSE -> "RSP"
        MeshCoreConstants.PAYLOAD_TYPE_TXT_MSG -> "MSG"
        MeshCoreConstants.PAYLOAD_TYPE_ACK -> "ACK"
        MeshCoreConstants.PAYLOAD_TYPE_ADVERT -> "ADV"
        MeshCoreConstants.PAYLOAD_TYPE_GRP_TXT -> "GTX"
        MeshCoreConstants.PAYLOAD_TYPE_GRP_DATA -> "GDA"
        MeshCoreConstants.PAYLOAD_TYPE_ANON_REQ -> "ANQ"
        MeshCoreConstants.PAYLOAD_TYPE_PATH -> "PTH"
        MeshCoreConstants.PAYLOAD_TYPE_TRACE -> "TRC"
        MeshCoreConstants.PAYLOAD_TYPE_MULTIPART -> "MPT"
        MeshCoreConstants.PAYLOAD_TYPE_CONTROL -> "CTL"
        else -> "RAW"
    }

    private fun matchesPendingChannelAck(pending: PendingChannelAck, pkt: RawPacket): Boolean {
        val payload = pkt.payload
        if (payload.isEmpty()) return false
        if (pending.channelHashByte != null && payload[0] != pending.channelHashByte) {
            return false
        }
        val secret = pending.secretBytes
        if (secret != null && secret.size == 16 && payload.size >= 3 + 16) {
            val decryptedTs = decryptChannelPacketTimestamp(secret, pkt)
            if (decryptedTs != null) {
                return decryptedTs == pending.timestampSeconds
            }
        }
        return pending.channelHashByte != null
    }

    suspend fun exportBackupJson(
        included: Set<BackupItemKind>,
        password: String
    ): String? {
        val selfInfo = _state.value.selfInfo ?: return null
        val prefs = settings.preferences.first()
        val pid = activeProfileId()
        val channels = db.channelDao().observeAll(pid).first()
        val contacts = db.contactDao().observeAll(pid).first()
        val privateKey64 = if (BackupItemKind.IDENTITY_AND_KEY in included && _state.value.isConnected) {
            val res = sendCommandExpecting(MeshCoreCommandBuilder.exportPrivateKey(), timeoutMs = 4_000L) {
                it is MeshCoreFrame.PrivateKeyFrame || it is MeshCoreFrame.Error || it is MeshCoreFrame.Disabled
            }
            (res as? MeshCoreFrame.PrivateKeyFrame)?.privateKey
        } else null

        return if (password.isNotEmpty()) {
            BackupCodec.exportMeshcoreOpenEncryptedJson(
                selfInfo = selfInfo,
                privateKey64 = privateKey64,
                pathHashMode = prefs.pathHashMode,
                defaultFloodScope = prefs.defaultFloodScope,
                channels = channels,
                contacts = contacts,
                included = included,
                password = password
            )
        } else {
            BackupCodec.exportOfficialJson(
                selfInfo = selfInfo,
                privateKey64 = privateKey64,
                channels = channels,
                contacts = contacts,
                included = included
            )
        }
    }

    suspend fun restoreBackup(
        backup: ParsedBackup,
        selected: Set<BackupItemKind>
    ): Boolean {
        if (!_state.value.isConnected) {
            showNotice("Połącz się z radiem przed przywróceniem kopii", isError = true)
            return false
        }
        var anyApplied = false
        if (BackupItemKind.IDENTITY_AND_KEY in selected) {
            backup.nodeName?.let { name ->
                sendCommandExpecting(MeshCoreCommandBuilder.setAdvertName(name)) {
                    it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
                }
                anyApplied = true
            }
            backup.privateKey64?.let { key ->
                if (key.size == 64) {
                    sendCommandExpecting(MeshCoreCommandBuilder.importPrivateKey(key)) {
                        it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error || it is MeshCoreFrame.Disabled
                    }
                    anyApplied = true
                }
            }
        }
        if (BackupItemKind.RADIO_SETTINGS in selected) {
            val f = backup.freqHz
            val bw = backup.bwHz
            val sf = backup.sf
            val cr = backup.cr
            if (f != null && bw != null && sf != null && cr != null) {
                val tx = backup.txPowerDbm ?: _state.value.selfInfo?.txPowerDbm ?: 22
                setRadioParams(f, bw, sf, cr, tx)
                anyApplied = true
            }
            backup.pathHashWidth?.let { w ->
                setPathHashMode((w - 1).coerceIn(0, 2))
                anyApplied = true
            }
            backup.defaultFloodScope?.let { sc ->
                setDefaultFloodScope(sc)
                anyApplied = true
            }
        }
        if (BackupItemKind.LOCATION in selected && backup.latitude != null && backup.longitude != null) {
            sendCommandExpecting(MeshCoreCommandBuilder.setAdvertLatLon(backup.latitude, backup.longitude)) {
                it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
            }
            anyApplied = true
        }
        val pid = activeProfileId()
        if (BackupItemKind.CHANNELS in selected && backup.channels.isNotEmpty()) {
            for (ch in backup.channels) {
                val res = sendCommandExpecting(MeshCoreCommandBuilder.setChannel(ch.index, ch.name, ch.secret16)) {
                    it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error
                }
                if (res is MeshCoreFrame.Ok) {
                    db.channelDao().upsert(
                        ChannelEntity(
                            index = ch.index,
                            name = ch.name,
                            secretHex = ch.secret16.toHex(),
                            isMuted = false,
                            scopeRegion = null,
                            profileId = pid
                        )
                    )
                    anyApplied = true
                }
            }
        }
        if (BackupItemKind.CONTACTS in selected && backup.contacts.isNotEmpty()) {
            for (c in backup.contacts) {
                val cmd = MeshCoreCommandBuilder.addUpdateContact(
                    pubKey = c.publicKey32,
                    type = ContactType.fromCode(c.typeCode),
                    flags = c.flags,
                    pathLen = c.outPathLen,
                    path = c.outPathBytes,
                    name = c.name,
                    lastAdvertSeconds = c.lastAdvertSec,
                    lat = c.latitude,
                    lon = c.longitude
                )
                sendCommandExpecting(cmd) { it is MeshCoreFrame.Ok || it is MeshCoreFrame.Error }
            }
            val nowSec = System.currentTimeMillis() / 1000L
            db.contactDao().upsertAll(
                backup.contacts.map { c ->
                    val pubHex = c.publicKey32.toHex()
                    ContactEntity(
                        publicKeyHex = pubHex,
                        prefixHex = pubHex.take(12),
                        name = c.name,
                        typeCode = c.typeCode,
                        flags = c.flags,
                        outPathLen = c.outPathLen,
                        outPathHex = c.outPathBytes.toHex(),
                        lastAdvertTimestamp = if (c.lastAdvertSec > 0L) minOf(c.lastAdvertSec, nowSec) else 0L,
                        latitude = c.latitude,
                        longitude = c.longitude,
                        lastModified = if (c.lastModifiedSec > 0L) minOf(c.lastModifiedSec, nowSec) else nowSec,
                        profileId = pid
                    )
                }
            )
            anyApplied = true
        }
        if (anyApplied) {
            showNotice("Przywrócono wybrane elementy z kopii zapasowej")
        }
        return anyApplied
    }
}
