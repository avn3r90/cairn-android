/*
 * LoRa airtime & RawPacket logic adapted from meshcore-open
 * (https://github.com/zjs81/meshcore-open), MIT License.
 */
package com.cairn.meshcore.protocol

import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.ceil
import kotlin.math.pow

enum class ContactType(val code: Int) {
    NONE(MeshCoreConstants.ADV_TYPE_NONE),
    CHAT(MeshCoreConstants.ADV_TYPE_CHAT),
    REPEATER(MeshCoreConstants.ADV_TYPE_REPEATER),
    ROOM(MeshCoreConstants.ADV_TYPE_ROOM),
    SENSOR(MeshCoreConstants.ADV_TYPE_SENSOR);

    fun shortLabel(): String = when (this) {
        CHAT -> "COMP"
        REPEATER -> "REP"
        ROOM -> "ROOM"
        SENSOR -> "SNS"
        NONE -> "---"
    }

    companion object {
        fun fromCode(code: Int): ContactType = entries.firstOrNull { it.code == code } ?: NONE
    }
}

data class SelfInfo(
    val advType: Int,
    val txPowerDbm: Int,
    val maxTxPowerDbm: Int,
    val publicKey: ByteArray,
    val latitude: Double,
    val longitude: Double,
    val multiAcks: Int,
    val advertLocPolicy: Int,
    val telemetryPermissionsByte: Int,
    val manualAddContacts: Int,
    val freqHz: Long,
    val bwHz: Long,
    val sf: Int,
    val cr: Int,
    val nodeName: String
) {
    val publicKeyHex: String get() = publicKey.toHex()
    val freqMHz: Double get() = freqHz / 1_000_000.0
    val bwKHz: Double get() = bwHz / 1000.0
}

data class DeviceInfo(
    val firmwareVerCode: Int,
    val maxContacts: Int,
    val maxChannels: Int,
    val blePin: Long,
    val buildDate: String,
    val manufacturerName: String,
    val firmwareVersion: String,
    val clientRepeatEnabled: Boolean,
    val pathHashMode: Int
) {
    val pathHashByteWidth: Int get() = (pathHashMode.coerceIn(0, 2)) + 1
}

data class RadioContact(
    val publicKey: ByteArray,
    val type: ContactType,
    val flags: Int,
    val outPathLen: Int,
    val outPath: ByteArray,
    val name: String,
    val lastAdvertTimestamp: Long,
    val latitude: Double?,
    val longitude: Double?,
    val lastModified: Long
) {
    val publicKeyHex: String get() = publicKey.toHex()
    val prefix6: ByteArray get() = publicKey.copyOfRange(0, 6)
    val prefixHex: String get() = prefix6.toHex()
    val isFavorite: Boolean get() = (flags and MeshCoreConstants.CONTACT_FLAG_FAVORITE) != 0
    val isFlood: Boolean get() = outPathLen == 0xFF
}

data class ChannelInfo(
    val index: Int,
    val name: String,
    val secret: ByteArray
) {
    val isEmpty: Boolean get() = name.isBlank() && secret.all { it == 0.toByte() }
}

data class SentAckInfo(
    val isFlood: Boolean,
    val expectedAckHash: Long,
    val estTimeoutMs: Long
)

data class ReceivedContactMessage(
    val snrDb: Double?,
    val senderPrefix: ByteArray,
    val pathLen: Int,
    val txtType: Int,
    val timestampSeconds: Long,
    val senderSignaturePrefix: ByteArray?,
    val text: String
)

data class ReceivedChannelMessage(
    val snrDb: Double?,
    val channelIndex: Int,
    val pathLen: Int,
    val txtType: Int,
    val timestampSeconds: Long,
    val text: String
)

data class ChannelDataDatagram(
    val snrDb: Double,
    val channelIndex: Int,
    val pathLen: Int,
    val dataType: Int,
    val payload: ByteArray
)

data class BatteryAndStorage(
    val batteryMillivolts: Int,
    val storageUsedKb: Long,
    val storageTotalKb: Long
) {
    val batteryVolts: Double get() = batteryMillivolts / 1000.0
}

sealed interface CompanionStats {
    data class Core(
        val batteryMillivolts: Int,
        val uptimeSeconds: Long,
        val errFlags: Int,
        val outboundQueueLen: Int
    ) : CompanionStats

    data class Radio(
        val noiseFloorDbm: Int,
        val lastRssiDbm: Int,
        val lastSnrDb: Double,
        val txAirSeconds: Long,
        val rxAirSeconds: Long
    ) : CompanionStats

    data class Packets(
        val totalRecv: Long,
        val totalSent: Long,
        val sentFlood: Long,
        val sentDirect: Long,
        val recvFlood: Long,
        val recvDirect: Long,
        val recvErrors: Long
    ) : CompanionStats
}

data class NodeDiscoverResponse(
    val nodeType: ContactType,
    val snrDb: Double,
    val rssiDbm: Int,
    val remoteSnrDb: Double,
    val tag: Long,
    val publicKey: ByteArray
)

data class PathDiscoveryResult(
    val pubKeyPrefix: ByteArray,
    val outPathLen: Int,
    val outPath: ByteArray,
    val inPathLen: Int,
    val inPath: ByteArray
)

data class TraceResult(
    val pathLen: Int,
    val flags: Int,
    val tag: Long,
    val authCode: Long,
    val pathHashes: ByteArray,
    val hopSnrsDb: List<Double>
)

data class RawPacket(
    val header: Int,
    val routeType: Int,
    val payloadType: Int,
    val payloadVer: Int,
    val pathLenRaw: Int,
    val transportCodes: ByteArray?,
    val pathBytes: ByteArray,
    val payload: ByteArray
) {
    val isFlood: Boolean
        get() = routeType == ROUTE_FLOOD || routeType == ROUTE_TRANSPORT_FLOOD

    val hopCount: Int get() = pathLenRaw and 63
    val pathHashWidth: Int get() = ((pathLenRaw ushr 6) and 0x03) + 1

    val packetHashHex: String
        get() {
            val hashInput = if (payloadType == MeshCoreConstants.PAYLOAD_TYPE_TRACE) {
                byteArrayOf(pathLenRaw.toByte(), 0) + payload
            } else {
                payload
            }
            return computePacketHash(payloadType, hashInput)
        }

    companion object {
        const val ROUTE_TRANSPORT_FLOOD = 0x00
        const val ROUTE_FLOOD = 0x01
        const val ROUTE_DIRECT = 0x02
        const val ROUTE_TRANSPORT_DIRECT = 0x03

        fun computePacketHash(payloadType: Int, payload: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(payloadType.toByte())
            digest.update(payload)
            return digest.digest().copyOfRange(0, 8).toHex()
        }

        fun tryParse(raw: ByteArray): RawPacket? {
            if (raw.isEmpty()) return null
            val header = raw[0].toInt() and 0xFF
            if ((header ushr 6) > 0) return null
            val routeType = header and 0x03
            val hasTransport = routeType == ROUTE_TRANSPORT_FLOOD || routeType == ROUTE_TRANSPORT_DIRECT
            var i = 1
            val transportEnd = if (hasTransport) i + 4 else i
            if (raw.size < transportEnd + 1) return null
            val transportCodes = if (hasTransport) raw.copyOfRange(i, transportEnd) else null
            i = transportEnd
            val pathLenRaw = raw[i++].toInt() and 0xFF
            if ((pathLenRaw ushr 6) == 3) return null
            val pathByteLen = (pathLenRaw and 63) * ((pathLenRaw ushr 6) + 1)
            val pathEnd = i + pathByteLen
            if (pathByteLen > MeshCoreConstants.MAX_PATH_SIZE || raw.size < pathEnd) return null
            return RawPacket(
                header = header,
                routeType = routeType,
                payloadType = (header ushr 2) and 0x0F,
                payloadVer = (header ushr 6) and 0x03,
                pathLenRaw = pathLenRaw,
                transportCodes = transportCodes,
                pathBytes = raw.copyOfRange(i, pathEnd),
                payload = raw.copyOfRange(pathEnd, raw.size)
            )
        }
    }
}

object LoRaAirtimeCalculator {
    fun calculateAirtimeMs(
        payloadBytes: Int,
        sf: Int,
        bwHz: Long,
        cr: Int,
        preambleSymbols: Int? = null,
        explicitHeader: Boolean = true
    ): Int {
        val symbolDurationMs = (1 shl sf).toDouble() / (bwHz / 1000.0)
        val preamble = preambleSymbols ?: if (sf <= 8) 32 else 16
        val preambleTime = (preamble + 4.25) * symbolDurationMs
        val headerBytes = if (explicitHeader) 0 else 20
        val crc = 1
        val de = if (symbolDurationMs > 16.0) 1 else 0
        val numerator = 8.0 * payloadBytes - 4.0 * sf + 28.0 + 16.0 * crc - headerBytes
        val denominator = 4.0 * (sf - 2.0 * de)
        var payloadSymbols = 8 + (ceil(numerator / denominator).toInt() * (cr + 4))
        if (payloadSymbols < 8) payloadSymbols = 8
        return ceil(preambleTime + payloadSymbols * symbolDurationMs).toInt()
    }
}

object MeshCoreProtocolHelper {
    fun computeExpectedAckHash(
        timestampSeconds: Long,
        attempt: Int,
        text: String,
        senderPubKey: ByteArray
    ): Long {
        val textBytes = text.toByteArray(Charsets.UTF_8)
        val buf = ByteArray(4 + 1 + textBytes.size + senderPubKey.size)
        buf[0] = (timestampSeconds and 0xFF).toByte()
        buf[1] = ((timestampSeconds ushr 8) and 0xFF).toByte()
        buf[2] = ((timestampSeconds ushr 16) and 0xFF).toByte()
        buf[3] = ((timestampSeconds ushr 24) and 0xFF).toByte()
        buf[4] = (attempt and 0x03).toByte()
        System.arraycopy(textBytes, 0, buf, 5, textBytes.size)
        System.arraycopy(senderPubKey, 0, buf, 5 + textBytes.size, senderPubKey.size)
        val hash = MessageDigest.getInstance("SHA-256").digest(buf)
        return (hash[0].toLong() and 0xFFL) or
            ((hash[1].toLong() and 0xFFL) shl 8) or
            ((hash[2].toLong() and 0xFFL) shl 16) or
            ((hash[3].toLong() and 0xFFL) shl 24)
    }

    fun hashtagChannelKey(channelName: String): ByteArray {
        val normalized = if (channelName.startsWith("#")) channelName else "#$channelName"
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.copyOfRange(0, 16)
    }

    fun floodTransportCode(scopeKey: ByteArray, payloadType: Int, payload: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(scopeKey, "HmacSHA256"))
        mac.update(payloadType.toByte())
        mac.update(payload)
        val code = mac.doFinal()
        if (code[0] == 0.toByte() && code[1] == 0.toByte()) return byteArrayOf(1, 0)
        if (code[0] == 0xFF.toByte() && code[1] == 0xFF.toByte()) return byteArrayOf(0xFE.toByte(), 0xFF.toByte())
        return code.copyOfRange(0, 2)
    }

    fun maxContactMessageBytes(attempt: Int = 0): Int {
        val payloadLimit = if (attempt > 3) MeshCoreConstants.MAX_TEXT_AFTER_ATTEMPT_3 else MeshCoreConstants.MAX_TEXT_PAYLOAD_BYTES
        val frameLimit = MeshCoreConstants.MAX_TX_FRAME_SIZE - (1 + 1 + 1 + 4 + 6 + 1 + 2)
        return minOf(payloadLimit, frameLimit).coerceAtLeast(0)
    }

    fun maxChannelMessageBytes(senderName: String?): Int {
        val nameBytes = senderName?.toByteArray(Charsets.UTF_8)?.size?.coerceAtMost(MeshCoreConstants.MAX_NAME_SIZE - 1)
            ?: (MeshCoreConstants.MAX_NAME_SIZE - 1)
        val payloadLimit = MeshCoreConstants.MAX_TEXT_PAYLOAD_BYTES - (nameBytes + 2)
        val frameLimit = MeshCoreConstants.MAX_TX_FRAME_SIZE - (1 + 1 + 1 + 4 + 1 + 2)
        return minOf(payloadLimit, frameLimit).coerceAtLeast(0)
    }
}
