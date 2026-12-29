package com.cairn.meshcore.protocol

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Simulated MeshCore Companion Radio for testing UI & protocol flows without physical hardware.
 * Responds to handshake, contacts, channels, messages (including Polish UTF-8), stats, and emits
 * periodic RX traffic frames.
 */
class DemoRadioTransport(
    private val nodeName: String = "Marek-L2 (Demo)"
) : RadioTransport {

    override val transportType: TransportType = TransportType.DEMO

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _connectionState = MutableStateFlow<TransportState>(TransportState.Disconnected)
    override val connectionState: StateFlow<TransportState> = _connectionState.asStateFlow()

    private val _incomingFrames = MutableSharedFlow<ByteArray>(extraBufferCapacity = 64)
    override val incomingFrames: Flow<ByteArray> = _incomingFrames.asSharedFlow()

    private var trafficJob: Job? = null
    private var batteryMv = 3980
    private var deviceTime = System.currentTimeMillis() / 1000L
    private var freqHz = 869_618_000L
    private var bwHz = 62_500L
    private var sf = 8
    private var cr = 5
    private var txPower = 22
    private var pathHashMode = 0
    private var uptimeStart = System.currentTimeMillis() / 1000L - 3 * 86400 - 4 * 3600

    private val selfPubKey = ByteArray(32) { (0xA0 + it).toByte() }
    private val bobPubKey = ByteArray(32) { (0x10 + it).toByte() }
    private val alicePubKey = ByteArray(32) { (0x20 + it).toByte() }
    private val rptPubKey = ByteArray(32) { (0x30 + it).toByte() }
    private val roomPubKey = ByteArray(32) { (0x40 + it).toByte() }
    private val sensorPubKey = ByteArray(32) { (0x50 + it).toByte() }

    private val demoContacts = listOf(
        RadioContact(
            publicKey = bobPubKey,
            type = ContactType.CHAT,
            flags = MeshCoreConstants.CONTACT_FLAG_FAVORITE,
            outPathLen = 0,
            outPath = ByteArray(64),
            name = "Bob",
            lastAdvertTimestamp = deviceTime - 120,
            latitude = 49.2850,
            longitude = 19.9610,
            lastModified = deviceTime - 120
        ),
        RadioContact(
            publicKey = rptPubKey,
            type = ContactType.REPEATER,
            flags = MeshCoreConstants.CONTACT_FLAG_FAVORITE,
            outPathLen = 1,
            outPath = ByteArray(64).apply { this[0] = 0x4E },
            name = "RPT-Giewont",
            lastAdvertTimestamp = deviceTime - 60,
            latitude = 49.2510,
            longitude = 19.9340,
            lastModified = deviceTime - 60
        ),
        RadioContact(
            publicKey = roomPubKey,
            type = ContactType.ROOM,
            flags = 0,
            outPathLen = 2,
            outPath = ByteArray(64).apply { this[0] = 0x4E; this[1] = 0xA1.toByte() },
            name = "WzgórzeRoom",
            lastAdvertTimestamp = deviceTime - 3600,
            latitude = 49.2992,
            longitude = 19.9496,
            lastModified = deviceTime - 3600
        ),
        RadioContact(
            publicKey = alicePubKey,
            type = ContactType.CHAT,
            flags = 0,
            outPathLen = 1,
            outPath = ByteArray(64).apply { this[0] = 0x4E },
            name = "Alicja",
            lastAdvertTimestamp = deviceTime - 86400,
            latitude = 49.3100,
            longitude = 19.9800,
            lastModified = deviceTime - 86400
        ),
        RadioContact(
            publicKey = sensorPubKey,
            type = ContactType.SENSOR,
            flags = 0,
            outPathLen = 0,
            outPath = ByteArray(64),
            name = "Polana-WX",
            lastAdvertTimestamp = deviceTime - 720,
            latitude = 49.2700,
            longitude = 19.9100,
            lastModified = deviceTime - 720
        )
    )

    private val demoChannels = mutableListOf(
        ChannelInfo(0, "Public", MeshCoreConstants.PUBLIC_CHANNEL_PSK),
        ChannelInfo(1, "#tatry-ratunek", MeshCoreProtocolHelper.hashtagChannelKey("#tatry-ratunek"))
    )
    private var defaultScopeName: String = ""

    private val offlineMessages = ArrayDeque<ByteArray>()

    override suspend fun connect() {
        _connectionState.value = TransportState.Connecting("Demo Radio")
        delay(250)
        seedInitialMessages()
        _connectionState.value = TransportState.Connected("Demo: $nodeName")
        startBackgroundTraffic()
    }

    override suspend fun disconnect() {
        trafficJob?.cancel()
        trafficJob = null
        _connectionState.value = TransportState.Disconnected
    }

    private fun seedInitialMessages() {
        offlineMessages.clear()
        // DM from Bob with Polish characters
        offlineMessages.addLast(buildContactMsgV3(
            snrDb = 8.5,
            prefix = bobPubKey.copyOfRange(0, 6),
            pathLen = 0xFF,
            ts = deviceTime - 180,
            text = "Cześć! Jestem już na przełęczy, sygnał bardzo czysty 🏔️"
        ))
        // Channel message on #Public
        offlineMessages.addLast(buildChannelMsgV3(
            snrDb = 5.25,
            channelIdx = 0,
            pathLen = 1,
            ts = deviceTime - 300,
            text = "Alicja: Ktoś testuje pasmo 869.618 MHz?"
        ))
    }

    private fun startBackgroundTraffic() {
        trafficJob?.cancel()
        trafficJob = scope.launch {
            var tick = 0
            while (isActive) {
                delay(4_500)
                tick++
                val snr = if (tick % 2 == 0) 6.5 else 3.25
                val rssi = if (tick % 2 == 0) -87 else -94
                val pktType = if (tick % 3 == 0) MeshCoreConstants.PAYLOAD_TYPE_ADVERT else MeshCoreConstants.PAYLOAD_TYPE_GRP_TXT
                val header = (pktType shl 2) or RawPacket.ROUTE_FLOOD
                val rawPkt = byteArrayOf(header.toByte(), 0x01, 0x4E) + "DEMO_PKT_$tick".toByteArray()
                val w = BufferWriter()
                w.writeByte(MeshCoreConstants.PUSH_CODE_LOG_RX_DATA)
                w.writeByte((snr * 4).toInt().toByte().toInt())
                w.writeByte(rssi.toByte().toInt())
                w.writeBytes(rawPkt)
                _incomingFrames.emit(w.toBytes())
            }
        }
    }

    override suspend fun sendFrame(frame: ByteArray) {
        if (frame.isEmpty()) return
        val cmd = frame[0].toInt() and 0xFF
        delay(35)
        when (cmd) {
            MeshCoreConstants.CMD_APP_START -> emitSelfInfo()
            MeshCoreConstants.CMD_DEVICE_QUERY -> emitDeviceInfo()
            MeshCoreConstants.CMD_GET_DEVICE_TIME -> {
                val w = BufferWriter()
                w.writeByte(MeshCoreConstants.RESP_CODE_CURR_TIME)
                w.writeUInt32LE(deviceTime)
                _incomingFrames.emit(w.toBytes())
            }
            MeshCoreConstants.CMD_SET_DEVICE_TIME -> {
                if (frame.size >= 5) deviceTime = BufferReader(frame.copyOfRange(1, 5)).readUInt32LE()
                _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_OK.toByte()))
            }
            MeshCoreConstants.CMD_GET_CONTACTS -> emitContacts()
            MeshCoreConstants.CMD_GET_CHANNEL -> {
                val idx = if (frame.size >= 2) frame[1].toInt() and 0xFF else 0
                val ch = demoChannels.firstOrNull { it.index == idx }
                if (ch != null) {
                    val w = BufferWriter()
                    w.writeByte(MeshCoreConstants.RESP_CODE_CHANNEL_INFO)
                    w.writeByte(ch.index)
                    w.writeCString(ch.name, 32)
                    w.writeBytesPadded(ch.secret, 16)
                    _incomingFrames.emit(w.toBytes())
                } else {
                    _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_ERR.toByte(), MeshCoreConstants.ERR_CODE_NOT_FOUND.toByte()))
                }
            }
            MeshCoreConstants.CMD_SYNC_NEXT_MESSAGE -> {
                val next = offlineMessages.removeFirstOrNull()
                if (next != null) {
                    _incomingFrames.emit(next)
                } else {
                    _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_NO_MORE_MESSAGES.toByte()))
                }
            }
            MeshCoreConstants.CMD_GET_BATT_AND_STORAGE -> {
                val w = BufferWriter()
                w.writeByte(MeshCoreConstants.RESP_CODE_BATT_AND_STORAGE)
                w.writeUInt16LE(batteryMv)
                w.writeUInt32LE(128L)
                w.writeUInt32LE(4096L)
                _incomingFrames.emit(w.toBytes())
            }
            MeshCoreConstants.CMD_GET_STATS -> {
                val sub = if (frame.size >= 2) frame[1].toInt() and 0xFF else 0
                emitStats(sub)
            }
            MeshCoreConstants.CMD_SEND_SELF_ADVERT -> {
                _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_OK.toByte()))
            }
            MeshCoreConstants.CMD_SET_CHANNEL -> {
                if (frame.size >= 50) {
                    val r = BufferReader(frame)
                    r.skipBytes(1)
                    val idx = r.readByte()
                    val name = r.readCStringGreedy(32)
                    val secret = r.readBytes(16)
                    demoChannels.removeAll { it.index == idx }
                    if (name.isNotBlank() || secret.any { it != 0.toByte() }) {
                        demoChannels.add(ChannelInfo(idx, name, secret))
                    }
                    _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_OK.toByte()))
                } else {
                    _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_ERR.toByte(), MeshCoreConstants.ERR_CODE_ILLEGAL_ARG.toByte()))
                }
            }
            MeshCoreConstants.CMD_SEND_TXT_MSG -> handleSendText(frame)
            MeshCoreConstants.CMD_SEND_CHANNEL_TXT_MSG -> {
                _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_OK.toByte()))
            }
            MeshCoreConstants.CMD_SEND_LOGIN -> {
                val prefix = if (frame.size >= 7) frame.copyOfRange(1, 7) else ByteArray(6)
                val w = BufferWriter()
                w.writeByte(MeshCoreConstants.PUSH_CODE_LOGIN_SUCCESS)
                w.writeByte(1) // admin permissions
                w.writeBytes(prefix)
                w.writeUInt32LE(System.currentTimeMillis() / 1000L)
                w.writeByte(0xFF)
                w.writeByte(2)
                _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_SENT.toByte(), 0, 1, 2, 3, 4, 0x88.toByte(), 0x13, 0, 0))
                scope.launch {
                    delay(350)
                    _incomingFrames.emit(w.toBytes())
                }
            }
            MeshCoreConstants.CMD_RESET_PATH -> {
                _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_OK.toByte()))
            }
            MeshCoreConstants.CMD_EXPORT_CONTACT -> {
                val targetKey = if (frame.size >= 33) frame.copyOfRange(1, 33) else selfPubKey
                val match = demoContacts.firstOrNull { it.publicKey.contentEquals(targetKey) }
                val w = BufferWriter()
                w.writeByte(MeshCoreConstants.RESP_CODE_EXPORT_CONTACT)
                w.writeBytes(targetKey)
                w.writeByte(match?.type?.code ?: ContactType.CHAT.code)
                w.writeString(match?.name ?: nodeName)
                _incomingFrames.emit(w.toBytes())
            }
            MeshCoreConstants.CMD_SHARE_CONTACT,
            MeshCoreConstants.CMD_REMOVE_CONTACT,
            MeshCoreConstants.CMD_ADD_UPDATE_CONTACT,
            MeshCoreConstants.CMD_IMPORT_CONTACT -> {
                _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_OK.toByte()))
            }
            MeshCoreConstants.CMD_SEND_TRACE_PATH -> {
                val tag = if (frame.size >= 5) BufferReader(frame.copyOfRange(1, 5)).readUInt32LE() else 1L
                val auth = if (frame.size >= 9) BufferReader(frame.copyOfRange(5, 9)).readUInt32LE() else 0L
                _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_SENT.toByte(), 0, 1, 2, 3, 4, 0x88.toByte(), 0x13, 0, 0))
                scope.launch {
                    delay(400)
                    val w = BufferWriter()
                    w.writeByte(MeshCoreConstants.PUSH_CODE_TRACE_DATA)
                    w.writeByte(0)
                    w.writeByte(2) // pathLen = 2 hops
                    w.writeByte(0) // flags
                    w.writeUInt32LE(tag)
                    w.writeUInt32LE(auth)
                    w.writeByte(0x4E) // RPT-Giewont
                    w.writeByte(0x10) // Bob
                    w.writeByte((8.5 * 4).toInt())
                    w.writeByte((6.0 * 4).toInt())
                    _incomingFrames.emit(w.toBytes())
                }
            }
            MeshCoreConstants.CMD_SEND_PATH_DISCOVERY_REQ -> {
                val prefix = if (frame.size >= 8) frame.copyOfRange(2, 8) else ByteArray(6)
                _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_SENT.toByte(), 1, 5, 6, 7, 8, 0x88.toByte(), 0x13, 0, 0))
                scope.launch {
                    delay(450)
                    val w = BufferWriter()
                    w.writeByte(MeshCoreConstants.PUSH_CODE_PATH_DISCOVERY_RESPONSE)
                    w.writeByte(0)
                    w.writeBytes(prefix)
                    w.writeByte(1)
                    w.writeByte(0x4E)
                    w.writeByte(1)
                    w.writeByte(0x4E)
                    _incomingFrames.emit(w.toBytes())
                }
            }
            MeshCoreConstants.CMD_SET_DEFAULT_FLOOD_SCOPE -> {
                defaultScopeName = if (frame.size > 1) {
                    BufferReader(frame.copyOfRange(1, frame.size)).readCStringGreedy(31).trim()
                } else ""
                _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_OK.toByte()))
            }
            MeshCoreConstants.CMD_GET_DEFAULT_FLOOD_SCOPE -> {
                val w = BufferWriter()
                w.writeByte(MeshCoreConstants.RESP_CODE_DEFAULT_FLOOD_SCOPE)
                if (defaultScopeName.isNotEmpty()) {
                    w.writeCString(defaultScopeName, 31)
                    w.writeBytes(MeshCoreProtocolHelper.hashtagChannelKey(defaultScopeName))
                }
                _incomingFrames.emit(w.toBytes())
            }
            MeshCoreConstants.CMD_RUN_CLI_COMMAND -> {
                val cli = frame.copyOfRange(1, frame.size).toString(Charsets.UTF_8).trim()
                val reply = when {
                    cli == "ver" -> "v1.19.0 (Build: Cairn142-Demo)"
                    cli == "board" -> "Seeed Wio Tracker L2 Pro (Demo)"
                    else -> "OK: $cli"
                }
                val w = BufferWriter()
                w.writeByte(MeshCoreConstants.RESP_CODE_CLI_REPLY)
                w.writeString(reply)
                _incomingFrames.emit(w.toBytes())
            }
            MeshCoreConstants.CMD_SEND_STATUS_REQ -> {
                val prefix = if (frame.size >= 7) frame.copyOfRange(1, 7) else rptPubKey.copyOfRange(0, 6)
                _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_SENT.toByte(), 0, 1, 2, 3, 4, 0x88.toByte(), 0x13, 0, 0))
                scope.launch {
                    delay(350)
                    val w = BufferWriter()
                    w.writeByte(MeshCoreConstants.PUSH_CODE_STATUS_RESPONSE)
                    w.writeByte(0)
                    w.writeBytes(prefix)
                    w.writeUInt16LE(4120) // 4.12V solar
                    w.writeUInt16LE(0)    // txQueue
                    w.writeInt16LE(-114)  // noise floor
                    w.writeInt16LE(-68)   // last rssi
                    w.writeUInt32LE(1428) // nbRecv
                    w.writeUInt32LE(1190) // nbSent
                    w.writeUInt32LE(385)  // airtime
                    w.writeUInt32LE(612_400) // uptime ~7d
                    w.writeUInt32LE(720)
                    w.writeUInt32LE(470)
                    w.writeUInt32LE(910)
                    w.writeUInt32LE(518)
                    w.writeUInt16LE(2)    // errEvents
                    w.writeInt16LE(34)    // lastSnr * 4 = 8.5 dB
                    w.writeUInt16LE(14)
                    w.writeUInt16LE(63)
                    _incomingFrames.emit(w.toBytes())
                }
            }
            MeshCoreConstants.CMD_SEND_TELEMETRY_REQ,
            MeshCoreConstants.CMD_SEND_BINARY_REQ -> {
                val prefix = if (frame.size >= 7) frame.copyOfRange(1, 7) else rptPubKey.copyOfRange(0, 6)
                _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_SENT.toByte(), 0, 1, 2, 3, 4, 0x88.toByte(), 0x13, 0, 0))
                scope.launch {
                    delay(380)
                    val w = BufferWriter()
                    w.writeByte(MeshCoreConstants.PUSH_CODE_TELEMETRY_RESPONSE)
                    w.writeByte(0)
                    w.writeBytes(prefix)
                    // CayenneLPP: ch1 Voltage 4.12V, ch2 Temp 4.5C, ch3 Humidity 78%, ch4 Pressure 812.4 hPa
                    w.writeBytes(
                        byteArrayOf(
                            0x01, 0x74, 0x01, 0x9C.toByte(),
                            0x02, 0x67, 0x00, 0x2D,
                            0x03, 0x68, 0x9C.toByte(),
                            0x04, 0x73, 0x1F, 0xBC.toByte()
                        )
                    )
                    _incomingFrames.emit(w.toBytes())
                }
            }
            MeshCoreConstants.CMD_GET_AUTOADD_CONFIG -> {
                _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_AUTOADD_CONFIG.toByte(), 0x0F, 3))
            }
            MeshCoreConstants.CMD_SET_RADIO_PARAMS -> {
                if (frame.size >= 11) {
                    val br = BufferReader(frame.copyOfRange(1, frame.size))
                    freqHz = br.readUInt32LE() * 1000L
                    bwHz = br.readUInt32LE()
                    sf = br.readByte()
                    cr = br.readByte()
                }
                _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_OK.toByte()))
            }
            MeshCoreConstants.CMD_SET_RADIO_TX_POWER -> {
                if (frame.size >= 2) txPower = frame[1].toInt() and 0xFF
                _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_OK.toByte()))
            }
            MeshCoreConstants.CMD_SET_PATH_HASH_MODE -> {
                if (frame.size >= 2) pathHashMode = (frame[1].toInt() and 0xFF).coerceIn(0, 2)
                _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_OK.toByte()))
            }
            else -> _incomingFrames.emit(byteArrayOf(MeshCoreConstants.RESP_CODE_OK.toByte()))
        }
    }

    private suspend fun handleSendText(frame: ByteArray) {
        val r = BufferReader(frame)
        r.skipBytes(1) // cmd
        val txtType = r.readByte()
        val attempt = r.readByte()
        val ts = r.readUInt32LE()
        val prefix = r.readBytes(6)
        val text = r.readCString()
        val ackHash = MeshCoreProtocolHelper.computeExpectedAckHash(ts, attempt, text, selfPubKey)
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.RESP_CODE_SENT)
        w.writeByte(0) // direct
        w.writeUInt32LE(ackHash)
        w.writeUInt32LE(4500L)
        _incomingFrames.emit(w.toBytes())

        scope.launch {
            delay(500)
            val ack = BufferWriter()
            ack.writeByte(MeshCoreConstants.PUSH_CODE_SEND_CONFIRMED)
            ack.writeUInt32LE(ackHash)
            ack.writeUInt32LE(480L)
            _incomingFrames.emit(ack.toBytes())

            if (txtType == MeshCoreConstants.TXT_TYPE_CLI_DATA) {
                delay(400)
                val now = System.currentTimeMillis() / 1000L
                val reply = when (text.trim()) {
                    "ver" -> "v1.19.0-repeater (Giewont Solar)"
                    "clock" -> "UTC ${java.time.Instant.ofEpochSecond(now)}"
                    "neighbors" -> "3 neighbors: 10 (Bob -72dBm), A0 (Marek -68dBm), 4E (Kasprowy -81dBm)"
                    "get freq" -> "869.618 MHz, BW 62.5, SF 8, CR 5"
                    else -> "OK> ${text.trim()}"
                }
                offlineMessages.addLast(
                    buildContactMsgV3(
                        snrDb = 8.5,
                        prefix = prefix,
                        pathLen = 1,
                        ts = now,
                        text = reply,
                        txtType = MeshCoreConstants.TXT_TYPE_CLI_DATA
                    )
                )
                _incomingFrames.emit(byteArrayOf(MeshCoreConstants.PUSH_CODE_MSG_WAITING.toByte()))
                return@launch
            }

            // Simulate an automatic reply from Bob on plain DMs
            if (!text.startsWith("r:") && prefix.contentEquals(bobPubKey.copyOfRange(0, 6))) {
                delay(900)
                val now = System.currentTimeMillis() / 1000L
                // Emit RX log packet with 2-hop path (0x4E = RPT-Giewont, 0x30 = RPT) so route preview works in Demo
                val pathWidthCode = pathHashMode.coerceIn(0, 2)
                val hashBytesPerHop = pathWidthCode + 1
                val hop1 = ByteArray(hashBytesPerHop) { if (it == 0) 0x4E else 0x30 }
                val hop2 = ByteArray(hashBytesPerHop) { if (it == 0) 0x30 else 0x10 }
                val rxW = BufferWriter()
                rxW.writeByte(MeshCoreConstants.PUSH_CODE_LOG_RX_DATA)
                rxW.writeByte((9.0 * 4).toInt())
                rxW.writeByte(-72)
                rxW.writeByte((MeshCoreConstants.PAYLOAD_TYPE_TXT_MSG shl 2) or RawPacket.ROUTE_FLOOD)
                rxW.writeByte((pathWidthCode shl 6) or 2)
                rxW.writeBytes(hop1)
                rxW.writeBytes(hop2)
                rxW.writeBytes(byteArrayOf(0x10, 0xA0.toByte(), 0x01, 0x02, 0x03, 0x04))
                _incomingFrames.emit(rxW.toBytes())

                offlineMessages.addLast(
                    buildContactMsgV3(
                        snrDb = 9.0,
                        prefix = bobPubKey.copyOfRange(0, 6),
                        pathLen = 2,
                        ts = now,
                        text = "Odebrałem: \"$text\" — dzięki! 👍"
                    )
                )
                _incomingFrames.emit(byteArrayOf(MeshCoreConstants.PUSH_CODE_MSG_WAITING.toByte()))
            }
        }
    }

    private suspend fun emitSelfInfo() {
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.RESP_CODE_SELF_INFO)
        w.writeByte(MeshCoreConstants.ADV_TYPE_CHAT)
        w.writeByte(txPower)
        w.writeByte(22)
        w.writeBytes(selfPubKey)
        w.writeInt32LE((49.2992 * 1_000_000).toInt())
        w.writeInt32LE((19.9496 * 1_000_000).toInt())
        w.writeByte(1) // multiAcks
        w.writeByte(1) // advertLocPolicy
        w.writeByte(0x2A) // telemetry perms
        w.writeByte(0) // manualAddContacts
        w.writeUInt32LE(freqHz / 1000L)
        w.writeUInt32LE(bwHz)
        w.writeByte(sf)
        w.writeByte(cr)
        w.writeString(nodeName)
        _incomingFrames.emit(w.toBytes())
    }

    private suspend fun emitDeviceInfo() {
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.RESP_CODE_DEVICE_INFO)
        w.writeByte(14) // FIRMWARE_VER_CODE 14+
        w.writeByte(255) // MAX_CONTACTS / 2
        w.writeByte(40) // MAX_GROUP_CHANNELS
        w.writeUInt32LE(482916L)
        w.writeCString("2026-12-11", 12)
        w.writeCString("Cairn Demo Simulator", 40)
        w.writeCString("v1.19.0-Cairn142", 20)
        w.writeByte(0)
        w.writeByte(0)
        _incomingFrames.emit(w.toBytes())
    }

    private suspend fun emitContacts() {
        val start = BufferWriter()
        start.writeByte(MeshCoreConstants.RESP_CODE_CONTACTS_START)
        start.writeUInt32LE(demoContacts.size.toLong())
        _incomingFrames.emit(start.toBytes())

        for (c in demoContacts) {
            val w = BufferWriter()
            w.writeByte(MeshCoreConstants.RESP_CODE_CONTACT)
            w.writeBytes(c.publicKey)
            w.writeByte(c.type.code)
            w.writeByte(c.flags)
            w.writeByte(c.outPathLen)
            w.writeBytesPadded(c.outPath, 64)
            w.writeCString(c.name, 32)
            w.writeUInt32LE(c.lastAdvertTimestamp)
            w.writeInt32LE(((c.latitude ?: 0.0) * 1_000_000).toInt())
            w.writeInt32LE(((c.longitude ?: 0.0) * 1_000_000).toInt())
            w.writeUInt32LE(c.lastModified)
            _incomingFrames.emit(w.toBytes())
        }

        val end = BufferWriter()
        end.writeByte(MeshCoreConstants.RESP_CODE_END_OF_CONTACTS)
        end.writeUInt32LE(deviceTime)
        _incomingFrames.emit(end.toBytes())
    }

    private suspend fun emitStats(subType: Int) {
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.RESP_CODE_STATS)
        w.writeByte(subType)
        when (subType) {
            MeshCoreConstants.STATS_TYPE_CORE -> {
                w.writeUInt16LE(batteryMv)
                w.writeUInt32LE(deviceTime - uptimeStart)
                w.writeUInt16LE(0)
                w.writeByte(0)
            }
            MeshCoreConstants.STATS_TYPE_RADIO -> {
                w.writeInt16LE(-112)
                w.writeByte((-98).toByte().toInt())
                w.writeByte((6.5 * 4).toInt())
                w.writeUInt32LE(142L)
                w.writeUInt32LE(618L)
            }
            MeshCoreConstants.STATS_TYPE_PACKETS -> {
                w.writeUInt32LE(5310L)
                w.writeUInt32LE(1284L)
                w.writeUInt32LE(410L)
                w.writeUInt32LE(874L)
                w.writeUInt32LE(3800L)
                w.writeUInt32LE(1510L)
                w.writeUInt32LE(12L)
            }
        }
        _incomingFrames.emit(w.toBytes())
    }

    private fun buildContactMsgV3(
        snrDb: Double,
        prefix: ByteArray,
        pathLen: Int,
        ts: Long,
        text: String,
        txtType: Int = MeshCoreConstants.TXT_TYPE_PLAIN
    ): ByteArray {
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.RESP_CODE_CONTACT_MSG_RECV_V3)
        w.writeByte((snrDb * 4).toInt().toByte().toInt())
        w.writeBytes(byteArrayOf(0, 0))
        w.writeBytes(prefix)
        w.writeByte(pathLen)
        w.writeByte(txtType)
        w.writeUInt32LE(ts)
        w.writeString(text)
        return w.toBytes()
    }

    private fun buildChannelMsgV3(
        snrDb: Double,
        channelIdx: Int,
        pathLen: Int,
        ts: Long,
        text: String
    ): ByteArray {
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.RESP_CODE_CHANNEL_MSG_RECV_V3)
        w.writeByte((snrDb * 4).toInt().toByte().toInt())
        w.writeBytes(byteArrayOf(0, 0))
        w.writeByte(channelIdx)
        w.writeByte(pathLen)
        w.writeByte(MeshCoreConstants.TXT_TYPE_PLAIN)
        w.writeUInt32LE(ts)
        w.writeString(text)
        return w.toBytes()
    }
}
