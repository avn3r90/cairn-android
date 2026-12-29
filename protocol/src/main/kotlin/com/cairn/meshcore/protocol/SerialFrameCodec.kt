/*
 * Adapted from meshcore-open (https://github.com/zjs81/meshcore-open)
 * Copyright (c) meshcore-open contributors
 * Licensed under the MIT License.
 */
package com.cairn.meshcore.protocol

/**
 * USB Serial / TCP stream framing for MeshCore Companion Protocol:
 * - App -> Radio: [0x3C ('<')][len_lo][len_hi][payload (max 172 B)]
 * - Radio -> App: [0x3E ('>')][len_lo][len_hi][payload (max 176 B)]
 */
object SerialFrameCodec {
    const val TX_FRAME_START: Byte = 0x3C // '<'
    const val RX_FRAME_START: Byte = 0x3E // '>'
    const val HEADER_LENGTH = 3

    fun wrapTxFrame(payload: ByteArray): ByteArray {
        require(payload.size <= MeshCoreConstants.MAX_TX_FRAME_SIZE) {
            "Serial payload (${payload.size} B) exceeds max ${MeshCoreConstants.MAX_TX_FRAME_SIZE} B"
        }
        val packet = ByteArray(HEADER_LENGTH + payload.size)
        packet[0] = TX_FRAME_START
        packet[1] = (payload.size and 0xFF).toByte()
        packet[2] = ((payload.size ushr 8) and 0xFF).toByte()
        System.arraycopy(payload, 0, packet, HEADER_LENGTH, payload.size)
        return packet
    }
}

data class DecodedSerialPacket(
    val frameStart: Byte,
    val payload: ByteArray
) {
    val isRxFrame: Boolean get() = frameStart == SerialFrameCodec.RX_FRAME_START

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DecodedSerialPacket) return false
        return frameStart == other.frameStart && payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int = 31 * frameStart.hashCode() + payload.contentHashCode()
}

class SerialFrameDecoder {
    private val buffer = ArrayList<Byte>(512)
    private var startIndex = 0

    fun reset() {
        buffer.clear()
        startIndex = 0
    }

    fun ingest(bytes: ByteArray): List<DecodedSerialPacket> {
        if (bytes.isEmpty()) return emptyList()
        for (b in bytes) buffer.add(b)

        val packets = mutableListOf<DecodedSerialPacket>()
        while (true) {
            if (startIndex >= buffer.size) {
                buffer.clear()
                startIndex = 0
                return packets
            }

            val marker = buffer[startIndex]
            if (marker != SerialFrameCodec.RX_FRAME_START && marker != SerialFrameCodec.TX_FRAME_START) {
                startIndex++
                compactIfNeeded(force = false)
                continue
            }

            val available = buffer.size - startIndex
            if (available < SerialFrameCodec.HEADER_LENGTH) {
                compactIfNeeded(force = true)
                return packets
            }

            val lenLo = buffer[startIndex + 1].toInt() and 0xFF
            val lenHi = buffer[startIndex + 2].toInt() and 0xFF
            val payloadLength = lenLo or (lenHi shl 8)

            if (payloadLength > MeshCoreConstants.MAX_RX_FRAME_SIZE) {
                startIndex++
                compactIfNeeded(force = false)
                continue
            }

            val packetLength = SerialFrameCodec.HEADER_LENGTH + payloadLength
            if (available < packetLength) {
                compactIfNeeded(force = true)
                return packets
            }

            val payload = ByteArray(payloadLength) { idx ->
                buffer[startIndex + SerialFrameCodec.HEADER_LENGTH + idx]
            }
            startIndex += packetLength
            compactIfNeeded(force = false)
            packets.add(DecodedSerialPacket(frameStart = marker, payload = payload))
        }
    }

    private fun compactIfNeeded(force: Boolean) {
        if (startIndex == 0) return
        if (!force && startIndex < 1024 && startIndex < buffer.size / 2) return
        buffer.subList(0, startIndex).clear()
        startIndex = 0
    }
}
