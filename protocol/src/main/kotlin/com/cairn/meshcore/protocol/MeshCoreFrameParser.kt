package com.cairn.meshcore.protocol

sealed interface MeshCoreFrame {
    data object Ok : MeshCoreFrame
    data class Error(val errCode: Int) : MeshCoreFrame
    data object Disabled : MeshCoreFrame

    data class ContactsStart(val totalCount: Long) : MeshCoreFrame
    data class Contact(val contact: RadioContact) : MeshCoreFrame
    data class EndOfContacts(val mostRecentLastMod: Long) : MeshCoreFrame

    data class SelfInfoFrame(val selfInfo: SelfInfo) : MeshCoreFrame
    data class DeviceInfoFrame(val deviceInfo: DeviceInfo) : MeshCoreFrame
    data class Sent(val info: SentAckInfo) : MeshCoreFrame

    data class ContactMsgRecv(val message: ReceivedContactMessage) : MeshCoreFrame
    data class ChannelMsgRecv(val message: ReceivedChannelMessage) : MeshCoreFrame
    data class ChannelDataRecv(val datagram: ChannelDataDatagram) : MeshCoreFrame
    data object NoMoreMessages : MeshCoreFrame

    data class CurrentTime(val epochSeconds: Long) : MeshCoreFrame
    data class ExportedContact(val rawAdvertPacket: ByteArray) : MeshCoreFrame
    data class BattAndStorage(val data: BatteryAndStorage) : MeshCoreFrame
    data class ChannelInfoFrame(val channel: ChannelInfo) : MeshCoreFrame
    data class StatsFrame(val stats: CompanionStats) : MeshCoreFrame
    data class DefaultFloodScope(val name: String?, val key: ByteArray?) : MeshCoreFrame
    data class CliReply(val reply: String) : MeshCoreFrame
    data class AutoAddConfig(val flags: Int, val maxHops: Int) : MeshCoreFrame
    data class PrivateKeyFrame(val privateKey: ByteArray) : MeshCoreFrame

    // Async pushes (0x80..0x90)
    data class PushAdvert(val publicKey: ByteArray) : MeshCoreFrame
    data class PushNewAdvert(val contact: RadioContact) : MeshCoreFrame
    data class PushPathUpdated(val publicKey: ByteArray) : MeshCoreFrame
    data class PushSendConfirmed(val ackHash: Long, val roundTripMs: Long) : MeshCoreFrame
    data object PushMsgWaiting : MeshCoreFrame
    data class PushLoginSuccess(
        val permissions: Int,
        val pubKeyPrefix: ByteArray,
        val serverTimestamp: Long?,
        val aclPermissions: Int?,
        val firmwareVerLevel: Int?
    ) : MeshCoreFrame
    data class PushLoginFail(val pubKeyPrefix: ByteArray) : MeshCoreFrame
    data class PushStatusResponse(val pubKeyPrefix: ByteArray, val statusBytes: ByteArray) : MeshCoreFrame
    data class PushLogRxData(val snrDb: Double, val rssiDbm: Int, val rawPacketBytes: ByteArray) : MeshCoreFrame
    data class PushTraceData(val result: TraceResult) : MeshCoreFrame
    data class PushTelemetryResponse(val pubKeyPrefix: ByteArray, val lppPayload: ByteArray) : MeshCoreFrame
    data class PushBinaryResponse(val tag: Long, val payload: ByteArray) : MeshCoreFrame
    data class PushPathDiscoveryResponse(val result: PathDiscoveryResult) : MeshCoreFrame
    data class PushControlData(val snrDb: Double, val rssiDbm: Int, val pathLen: Int, val payload: ByteArray) : MeshCoreFrame
    data class PushContactDeleted(val publicKey: ByteArray) : MeshCoreFrame
    data object PushContactsFull : MeshCoreFrame

    data class Unknown(val code: Int, val raw: ByteArray) : MeshCoreFrame
}

object MeshCoreFrameParser {

    fun parse(frame: ByteArray): MeshCoreFrame {
        if (frame.isEmpty()) return MeshCoreFrame.Unknown(-1, frame)
        val r = BufferReader(frame)
        val code = r.readByte()

        return runCatching {
            when (code) {
                MeshCoreConstants.RESP_CODE_OK -> MeshCoreFrame.Ok
                MeshCoreConstants.RESP_CODE_ERR -> MeshCoreFrame.Error(if (r.remaining >= 1) r.readByte() else 0)
                MeshCoreConstants.RESP_CODE_DISABLED -> MeshCoreFrame.Disabled
                MeshCoreConstants.RESP_CODE_CONTACTS_START -> MeshCoreFrame.ContactsStart(r.readUInt32LE())
                MeshCoreConstants.RESP_CODE_CONTACT -> MeshCoreFrame.Contact(parseContact(r))
                MeshCoreConstants.RESP_CODE_END_OF_CONTACTS -> {
                    val lastMod = if (r.remaining >= 4) r.readUInt32LE() else 0L
                    MeshCoreFrame.EndOfContacts(lastMod)
                }
                MeshCoreConstants.RESP_CODE_SELF_INFO -> MeshCoreFrame.SelfInfoFrame(parseSelfInfo(r))
                MeshCoreConstants.RESP_CODE_DEVICE_INFO -> MeshCoreFrame.DeviceInfoFrame(parseDeviceInfo(r))
                MeshCoreConstants.RESP_CODE_SENT -> {
                    val isFlood = r.readByte() == 1
                    val ackHash = r.readUInt32LE()
                    val timeoutMs = r.readUInt32LE()
                    MeshCoreFrame.Sent(SentAckInfo(isFlood, ackHash, timeoutMs))
                }
                MeshCoreConstants.RESP_CODE_CONTACT_MSG_RECV -> MeshCoreFrame.ContactMsgRecv(parseContactMsg(r, isV3 = false))
                MeshCoreConstants.RESP_CODE_CONTACT_MSG_RECV_V3 -> MeshCoreFrame.ContactMsgRecv(parseContactMsg(r, isV3 = true))
                MeshCoreConstants.RESP_CODE_CHANNEL_MSG_RECV -> MeshCoreFrame.ChannelMsgRecv(parseChannelMsg(r, isV3 = false))
                MeshCoreConstants.RESP_CODE_CHANNEL_MSG_RECV_V3 -> MeshCoreFrame.ChannelMsgRecv(parseChannelMsg(r, isV3 = true))
                MeshCoreConstants.RESP_CODE_CHANNEL_DATA_RECV -> MeshCoreFrame.ChannelDataRecv(parseChannelData(r))
                MeshCoreConstants.RESP_CODE_NO_MORE_MESSAGES -> MeshCoreFrame.NoMoreMessages
                MeshCoreConstants.RESP_CODE_CURR_TIME -> MeshCoreFrame.CurrentTime(r.readUInt32LE())
                MeshCoreConstants.RESP_CODE_EXPORT_CONTACT -> MeshCoreFrame.ExportedContact(r.readRemainingBytes())
                MeshCoreConstants.RESP_CODE_BATT_AND_STORAGE -> {
                    val mv = r.readUInt16LE()
                    val used = r.readUInt32LE()
                    val total = r.readUInt32LE()
                    MeshCoreFrame.BattAndStorage(BatteryAndStorage(mv, used, total))
                }
                MeshCoreConstants.RESP_CODE_CHANNEL_INFO -> {
                    val idx = r.readByte()
                    val name = r.readCStringGreedy(MeshCoreConstants.MAX_NAME_SIZE)
                    val secret = r.readBytes(16)
                    MeshCoreFrame.ChannelInfoFrame(ChannelInfo(idx, name, secret))
                }
                MeshCoreConstants.RESP_CODE_STATS -> parseStats(r)?.let { MeshCoreFrame.StatsFrame(it) }
                    ?: MeshCoreFrame.Unknown(code, frame)
                MeshCoreConstants.RESP_CODE_AUTOADD_CONFIG -> {
                    val flags = r.readByte()
                    val maxHops = if (r.remaining >= 1) r.readByte() else 0
                    MeshCoreFrame.AutoAddConfig(flags, maxHops)
                }
                MeshCoreConstants.RESP_CODE_DEFAULT_FLOOD_SCOPE -> {
                    if (r.remaining < MeshCoreConstants.DEFAULT_FLOOD_SCOPE_NAME_SIZE + MeshCoreConstants.FLOOD_SCOPE_KEY_SIZE) {
                        MeshCoreFrame.DefaultFloodScope(null, null)
                    } else {
                        val name = r.readCStringGreedy(MeshCoreConstants.DEFAULT_FLOOD_SCOPE_NAME_SIZE).trim()
                        val key = r.readBytes(MeshCoreConstants.FLOOD_SCOPE_KEY_SIZE)
                        if (name.isEmpty()) MeshCoreFrame.DefaultFloodScope(null, null)
                        else MeshCoreFrame.DefaultFloodScope(name, key)
                    }
                }
                MeshCoreConstants.RESP_CODE_CLI_REPLY -> {
                    val reply = r.readRemainingBytes().toString(Charsets.UTF_8).trimEnd('\u0000')
                    MeshCoreFrame.CliReply(reply)
                }
                MeshCoreConstants.RESP_CODE_PRIVATE_KEY -> {
                    MeshCoreFrame.PrivateKeyFrame(r.readBytes(64))
                }

                // Async Pushes
                MeshCoreConstants.PUSH_CODE_ADVERT -> MeshCoreFrame.PushAdvert(r.readBytes(MeshCoreConstants.PUB_KEY_SIZE))
                MeshCoreConstants.PUSH_CODE_NEW_ADVERT -> MeshCoreFrame.PushNewAdvert(parseContact(r))
                MeshCoreConstants.PUSH_CODE_PATH_UPDATED -> MeshCoreFrame.PushPathUpdated(r.readBytes(MeshCoreConstants.PUB_KEY_SIZE))
                MeshCoreConstants.PUSH_CODE_SEND_CONFIRMED -> {
                    val ackHash = r.readUInt32LE()
                    val rttMs = r.readUInt32LE()
                    MeshCoreFrame.PushSendConfirmed(ackHash, rttMs)
                }
                MeshCoreConstants.PUSH_CODE_MSG_WAITING -> MeshCoreFrame.PushMsgWaiting
                MeshCoreConstants.PUSH_CODE_LOGIN_SUCCESS -> {
                    val perms = r.readByte()
                    val prefix = r.readBytes(6)
                    val ts = if (r.remaining >= 4) r.readUInt32LE() else null
                    val acl = if (r.remaining >= 1) r.readByte() else null
                    val fw = if (r.remaining >= 1) r.readByte() else null
                    MeshCoreFrame.PushLoginSuccess(perms, prefix, ts, acl, fw)
                }
                MeshCoreConstants.PUSH_CODE_LOGIN_FAIL -> {
                    r.skipBytes(1) // reserved
                    MeshCoreFrame.PushLoginFail(r.readBytes(6))
                }
                MeshCoreConstants.PUSH_CODE_STATUS_RESPONSE -> {
                    r.skipBytes(1) // reserved
                    val prefix = r.readBytes(6)
                    MeshCoreFrame.PushStatusResponse(prefix, r.readRemainingBytes())
                }
                MeshCoreConstants.PUSH_CODE_LOG_RX_DATA -> {
                    val snr = r.readInt8() / 4.0
                    val rssi = r.readInt8()
                    MeshCoreFrame.PushLogRxData(snr, rssi, r.readRemainingBytes())
                }
                MeshCoreConstants.PUSH_CODE_TRACE_DATA -> parseTrace(r)
                MeshCoreConstants.PUSH_CODE_TELEMETRY_RESPONSE -> {
                    r.skipBytes(1)
                    val prefix = r.readBytes(6)
                    MeshCoreFrame.PushTelemetryResponse(prefix, r.readRemainingBytes())
                }
                MeshCoreConstants.PUSH_CODE_BINARY_RESPONSE -> {
                    r.skipBytes(1)
                    val tag = r.readUInt32LE()
                    MeshCoreFrame.PushBinaryResponse(tag, r.readRemainingBytes())
                }
                MeshCoreConstants.PUSH_CODE_PATH_DISCOVERY_RESPONSE -> {
                    r.skipBytes(1)
                    val prefix = r.readBytes(6)
                    val outLen = r.readByte()
                    val outPath = r.readBytes((outLen and 63) * ((outLen ushr 6) + 1))
                    val inLen = r.readByte()
                    val inPath = r.readBytes((inLen and 63) * ((inLen ushr 6) + 1))
                    MeshCoreFrame.PushPathDiscoveryResponse(
                        PathDiscoveryResult(prefix, outLen, outPath, inLen, inPath)
                    )
                }
                MeshCoreConstants.PUSH_CODE_CONTROL_DATA -> {
                    val snr = r.readInt8() / 4.0
                    val rssi = r.readInt8()
                    val pathLen = r.readByte()
                    MeshCoreFrame.PushControlData(snr, rssi, pathLen, r.readRemainingBytes())
                }
                MeshCoreConstants.PUSH_CODE_CONTACT_DELETED -> MeshCoreFrame.PushContactDeleted(r.readBytes(MeshCoreConstants.PUB_KEY_SIZE))
                MeshCoreConstants.PUSH_CODE_CONTACTS_FULL -> MeshCoreFrame.PushContactsFull
                else -> MeshCoreFrame.Unknown(code, frame)
            }
        }.getOrElse {
            MeshCoreFrame.Unknown(code, frame)
        }
    }

    private fun parseSelfInfo(r: BufferReader): SelfInfo {
        val advType = r.readByte()
        val txPower = r.readInt8()
        val maxTxPower = r.readInt8()
        val pubKey = r.readBytes(MeshCoreConstants.PUB_KEY_SIZE)
        val lat = r.readInt32LE() / 1_000_000.0
        val lon = r.readInt32LE() / 1_000_000.0
        val multiAcks = r.readByte()
        val advertLocPolicy = r.readByte()
        val telemetryPerms = r.readByte()
        val manualAdd = r.readByte()
        val freqHz = r.readUInt32LE() * 1000L
        val bwHz = r.readUInt32LE()
        val sf = r.readByte()
        val cr = r.readByte()
        val nodeName = r.readRemainingBytes().toString(Charsets.UTF_8).trimEnd('\u0000')
        return SelfInfo(
            advType = advType,
            txPowerDbm = txPower,
            maxTxPowerDbm = maxTxPower,
            publicKey = pubKey,
            latitude = lat,
            longitude = lon,
            multiAcks = multiAcks,
            advertLocPolicy = advertLocPolicy,
            telemetryPermissionsByte = telemetryPerms,
            manualAddContacts = manualAdd,
            freqHz = freqHz,
            bwHz = bwHz,
            sf = sf,
            cr = cr,
            nodeName = nodeName
        )
    }

    private fun parseDeviceInfo(r: BufferReader): DeviceInfo {
        val fwCode = r.readByte()
        val maxContacts = if (r.remaining >= 1) r.readByte() * 2 else 100
        val maxChannels = if (r.remaining >= 1) r.readByte() else 8
        val blePin = if (r.remaining >= 4) r.readUInt32LE() else 0L
        val buildDate = if (r.remaining >= 12) r.readCStringGreedy(12) else ""
        val manufacturer = if (r.remaining >= 40) r.readCStringGreedy(40) else ""
        val fwVersion = if (r.remaining >= 20) r.readCStringGreedy(20) else ""
        val clientRepeat = if (r.remaining >= 1) r.readByte() != 0 else false
        val pathHashMode = if (r.remaining >= 1) r.readByte() else 0
        return DeviceInfo(
            firmwareVerCode = fwCode,
            maxContacts = maxContacts,
            maxChannels = maxChannels,
            blePin = blePin,
            buildDate = buildDate,
            manufacturerName = manufacturer,
            firmwareVersion = fwVersion,
            clientRepeatEnabled = clientRepeat,
            pathHashMode = pathHashMode
        )
    }

    private fun parseContact(r: BufferReader): RadioContact {
        val pubKey = r.readBytes(MeshCoreConstants.PUB_KEY_SIZE)
        val type = ContactType.fromCode(r.readByte())
        val flags = r.readByte()
        val outPathLen = r.readByte()
        val outPath = r.readBytes(MeshCoreConstants.MAX_PATH_SIZE)
        val name = r.readCStringGreedy(MeshCoreConstants.MAX_NAME_SIZE)
        val lastAdvert = r.readUInt32LE()
        val latRaw = r.readInt32LE()
        val lonRaw = r.readInt32LE()
        val hasLatLon = latRaw != 0 || lonRaw != 0
        val lastMod = if (r.remaining >= 4) r.readUInt32LE() else 0L
        return RadioContact(
            publicKey = pubKey,
            type = type,
            flags = flags,
            outPathLen = outPathLen,
            outPath = outPath,
            name = name,
            lastAdvertTimestamp = lastAdvert,
            latitude = if (hasLatLon) latRaw / 1_000_000.0 else null,
            longitude = if (hasLatLon) lonRaw / 1_000_000.0 else null,
            lastModified = lastMod
        )
    }

    private fun parseContactMsg(r: BufferReader, isV3: Boolean): ReceivedContactMessage {
        val snr = if (isV3) {
            val s = r.readInt8() / 4.0
            r.skipBytes(2)
            s
        } else null
        val prefix = r.readBytes(6)
        val pathLen = r.readByte()
        val txtType = r.readByte()
        val ts = r.readUInt32LE()
        val sigPrefix = if (txtType == MeshCoreConstants.TXT_TYPE_SIGNED_PLAIN) r.readBytes(4) else null
        val text = r.readRemainingBytes().toString(Charsets.UTF_8).trimEnd('\u0000')
        return ReceivedContactMessage(snr, prefix, pathLen, txtType, ts, sigPrefix, text)
    }

    private fun parseChannelMsg(r: BufferReader, isV3: Boolean): ReceivedChannelMessage {
        val snr = if (isV3) {
            val s = r.readInt8() / 4.0
            r.skipBytes(2)
            s
        } else null
        val channelIdx = r.readByte()
        val pathLen = r.readByte()
        val txtType = r.readByte()
        val ts = r.readUInt32LE()
        val text = r.readRemainingBytes().toString(Charsets.UTF_8).trimEnd('\u0000')
        return ReceivedChannelMessage(snr, channelIdx, pathLen, txtType, ts, text)
    }

    private fun parseChannelData(r: BufferReader): ChannelDataDatagram {
        val snr = r.readInt8() / 4.0
        r.skipBytes(2)
        val channelIdx = r.readByte()
        val pathLen = r.readByte()
        val dataType = r.readUInt16LE()
        val dataLen = r.readByte()
        val payload = r.readBytes(dataLen)
        return ChannelDataDatagram(snr, channelIdx, pathLen, dataType, payload)
    }

    private fun parseStats(r: BufferReader): CompanionStats? {
        return when (r.readByte()) {
            MeshCoreConstants.STATS_TYPE_CORE -> CompanionStats.Core(
                batteryMillivolts = r.readUInt16LE(),
                uptimeSeconds = r.readUInt32LE(),
                errFlags = r.readUInt16LE(),
                outboundQueueLen = r.readByte()
            )
            MeshCoreConstants.STATS_TYPE_RADIO -> CompanionStats.Radio(
                noiseFloorDbm = r.readInt16LE(),
                lastRssiDbm = r.readInt8(),
                lastSnrDb = r.readInt8() / 4.0,
                txAirSeconds = r.readUInt32LE(),
                rxAirSeconds = r.readUInt32LE()
            )
            MeshCoreConstants.STATS_TYPE_PACKETS -> CompanionStats.Packets(
                totalRecv = r.readUInt32LE(),
                totalSent = r.readUInt32LE(),
                sentFlood = r.readUInt32LE(),
                sentDirect = r.readUInt32LE(),
                recvFlood = r.readUInt32LE(),
                recvDirect = r.readUInt32LE(),
                recvErrors = r.readUInt32LE()
            )
            else -> null
        }
    }

    private fun parseTrace(r: BufferReader): MeshCoreFrame.PushTraceData {
        r.skipBytes(1) // reserved
        val pathLen = r.readByte()
        val flags = r.readByte()
        val pathSz = flags and 0x03
        val tag = r.readUInt32LE()
        val auth = r.readUInt32LE()
        val hashes = r.readBytes(pathLen)
        val snrCount = pathLen ushr pathSz
        val snrs = buildList {
            repeat(snrCount) { add(r.readInt8() / 4.0) }
            add(r.readInt8() / 4.0) // final SNR to our node
        }
        return MeshCoreFrame.PushTraceData(TraceResult(pathLen, flags, tag, auth, hashes, snrs))
    }

    fun parseNodeDiscoverResponse(push: MeshCoreFrame.PushControlData): NodeDiscoverResponse? {
        if (push.payload.size < 6 + 8) return null
        val r = BufferReader(push.payload)
        val typeByte = r.readByte()
        if ((typeByte ushr 4) != MeshCoreConstants.CONTROL_SUBTYPE_DISCOVER_RESP) return null
        val remoteSnr = r.readInt8() / 4.0
        val tag = r.readUInt32LE()
        val keyBytes = r.readRemainingBytes()
        val keyLen = if (keyBytes.size >= MeshCoreConstants.PUB_KEY_SIZE) MeshCoreConstants.PUB_KEY_SIZE else 8
        return NodeDiscoverResponse(
            nodeType = ContactType.fromCode(typeByte and 0x0F),
            snrDb = push.snrDb,
            rssiDbm = push.rssiDbm,
            remoteSnrDb = remoteSnr,
            tag = tag,
            publicKey = keyBytes.copyOfRange(0, keyLen)
        )
    }
}
