package com.cairn.meshcore.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeshCoreProtocolTest {

    @Test
    fun `utf8BoundaryLength never splits Polish multi-byte characters`() {
        val text = "Zażółć gęślą jaźń"
        val bytes = text.toByteArray(Charsets.UTF_8)
        for (limit in 0..bytes.size) {
            val safeLen = utf8BoundaryLength(bytes, limit)
            assertTrue(safeLen <= limit)
            val decoded = bytes.copyOfRange(0, safeLen).toString(Charsets.UTF_8)
            assertTrue("Malformed UTF-8 at limit $limit", !decoded.contains('\uFFFD'))
        }
    }

    @Test
    fun `hashtagChannelKey matches MeshCore specification`() {
        // Companion Protocol doc vector: #test -> 9cd8fcf22a47333b591d96a2b848b73f
        val key = MeshCoreProtocolHelper.hashtagChannelKey("#test")
        assertEquals("9cd8fcf22a47333b591d96a2b848b73f", key.toHex())
        val keyNoHash = MeshCoreProtocolHelper.hashtagChannelKey("test")
        assertArrayEquals(key, keyNoHash)
    }

    @Test
    fun `parse SelfInfo and DeviceInfo frames`() {
        val pub = ByteArray(32) { it.toByte() }
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.RESP_CODE_SELF_INFO)
        w.writeByte(MeshCoreConstants.ADV_TYPE_CHAT)
        w.writeByte(22)
        w.writeByte(22)
        w.writeBytes(pub)
        w.writeInt32LE((49.2992 * 1_000_000).toInt())
        w.writeInt32LE((19.9496 * 1_000_000).toInt())
        w.writeByte(1)
        w.writeByte(1)
        w.writeByte(0x2A)
        w.writeByte(0)
        w.writeUInt32LE(869_618L)
        w.writeUInt32LE(62_500L)
        w.writeByte(8)
        w.writeByte(5)
        w.writeString("Łukasz-L2")

        val parsed = MeshCoreFrameParser.parse(w.toBytes()) as MeshCoreFrame.SelfInfoFrame
        assertEquals("Łukasz-L2", parsed.selfInfo.nodeName)
        assertEquals(869_618_000L, parsed.selfInfo.freqHz)
        assertEquals(62_500L, parsed.selfInfo.bwHz)
        assertEquals(8, parsed.selfInfo.sf)
        assertEquals(5, parsed.selfInfo.cr)
        assertArrayEquals(pub, parsed.selfInfo.publicKey)
    }

    @Test
    fun `parse RawPacket from PUSH_CODE_LOG_RX_DATA`() {
        // Header: payloadType=0x04 (ADVERT) << 2 | route=0x01 (FLOOD) -> 0x11
        val rawPkt = byteArrayOf(0x11, 0x02, 0xAA.toByte(), 0xBB.toByte(), 0x01, 0x02, 0x03)
        val w = BufferWriter()
        w.writeByte(MeshCoreConstants.PUSH_CODE_LOG_RX_DATA)
        w.writeByte((7.25 * 4).toInt()) // SNR 7.25 dB
        w.writeByte((-91).toByte().toInt()) // RSSI -91 dBm
        w.writeBytes(rawPkt)

        val frame = MeshCoreFrameParser.parse(w.toBytes()) as MeshCoreFrame.PushLogRxData
        assertEquals(7.25, frame.snrDb, 0.01)
        assertEquals(-91, frame.rssiDbm)

        val pkt = RawPacket.tryParse(frame.rawPacketBytes)
        assertNotNull(pkt)
        assertEquals(MeshCoreConstants.PAYLOAD_TYPE_ADVERT, pkt!!.payloadType)
        assertTrue(pkt.isFlood)
        assertEquals(2, pkt.hopCount)
        assertEquals(1, pkt.pathHashWidth)
        assertArrayEquals(byteArrayOf(0xAA.toByte(), 0xBB.toByte()), pkt.pathBytes)
    }

    @Test
    fun `command builder produces valid frames`() {
        val start = MeshCoreCommandBuilder.appStart("CairnAndroid", 1)
        assertEquals(MeshCoreConstants.CMD_APP_START, start[0].toInt() and 0xFF)

        val pinCmd = MeshCoreCommandBuilder.setDevicePin(482916L)
        assertEquals(5, pinCmd.size)
        assertEquals(MeshCoreConstants.CMD_SET_DEVICE_PIN, pinCmd[0].toInt() and 0xFF)

        val chanCmd = MeshCoreCommandBuilder.setChannel(0, "Public", MeshCoreConstants.PUBLIC_CHANNEL_PSK)
        assertEquals(50, chanCmd.size)
    }

    @Test
    fun `LoRa airtime calculation returns positive milliseconds`() {
        val airtime = LoRaAirtimeCalculator.calculateAirtimeMs(
            payloadBytes = 40,
            sf = 7,
            bwHz = 62_500L,
            cr = 5
        )
        assertTrue("Expected > 100 ms, got $airtime", airtime > 100)
    }
}
