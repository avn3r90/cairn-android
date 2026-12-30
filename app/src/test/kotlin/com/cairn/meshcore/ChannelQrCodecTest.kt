package com.cairn.meshcore

import com.cairn.meshcore.data.geo.ChannelQrCodec
import com.cairn.meshcore.protocol.toHex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ChannelQrCodecTest {

    @Test
    fun roundTripChannelUri() {
        val secret = "0123456789abcdef0011223344556677"
        val uri = ChannelQrCodec.encodeChannelUri("Zespół Ratowniczy #1", secret)
        assertEquals(
            "meshcore://channel/add?name=Zesp%C3%B3%C5%82%20Ratowniczy%20%231&secret=$secret",
            uri
        )
        val parsed = ChannelQrCodec.parseChannelUri(uri)
        assertNotNull(parsed)
        assertEquals("Zespół Ratowniczy #1", parsed!!.first)
        assertEquals(secret, parsed.second.toHex())
    }

    @Test
    fun rejectsInvalidChannelUri() {
        assertNull(ChannelQrCodec.parseChannelUri("https://example.com"))
        assertNull(ChannelQrCodec.parseChannelUri("meshcore://channel/add?name=test&secret=abcd"))
        assertNull(ChannelQrCodec.parseChannelUri("meshcore://channel/add?name=&secret=0123456789abcdef0011223344556677"))
    }
}
