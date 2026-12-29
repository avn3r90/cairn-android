package com.cairn.meshcore.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SerialFrameCodecTest {

    @Test
    fun `wrapTxFrame prepends 0x3C and 2-byte little endian length`() {
        val payload = byteArrayOf(0x01, 0x02, 0x03)
        val wrapped = SerialFrameCodec.wrapTxFrame(payload)
        assertEquals(6, wrapped.size)
        assertEquals(SerialFrameCodec.TX_FRAME_START, wrapped[0])
        assertEquals(3.toByte(), wrapped[1])
        assertEquals(0.toByte(), wrapped[2])
        assertArrayEquals(payload, wrapped.copyOfRange(3, 6))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `wrapTxFrame rejects payload larger than 172 bytes`() {
        SerialFrameCodec.wrapTxFrame(ByteArray(MeshCoreConstants.MAX_TX_FRAME_SIZE + 1))
    }

    @Test
    fun `decoder handles fragmented chunks and leading noise`() {
        val decoder = SerialFrameDecoder()
        val p1 = byteArrayOf(0x05, 0x11, 0x22, 0x33)
        val frame1 = byteArrayOf(SerialFrameCodec.RX_FRAME_START, 4, 0) + p1
        val noisy = byteArrayOf(0x00, 0x55, 0x3E, 0xFA.toByte(), 0x00) // garbage + invalid len > 176
        val stream = noisy + frame1

        val part1 = decoder.ingest(stream.copyOfRange(0, 7))
        assertTrue(part1.isEmpty())

        val part2 = decoder.ingest(stream.copyOfRange(7, stream.size))
        assertEquals(1, part2.size)
        assertTrue(part2[0].isRxFrame)
        assertArrayEquals(p1, part2[0].payload)
    }
}
