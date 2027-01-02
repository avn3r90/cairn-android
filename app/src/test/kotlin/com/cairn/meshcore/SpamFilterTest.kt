package com.cairn.meshcore

import com.cairn.meshcore.data.chat.SpamFilter
import com.cairn.meshcore.data.chat.SpamFilterConfig
import com.cairn.meshcore.data.local.MessageEntity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpamFilterTest {

    private fun msg(
        id: String,
        text: String,
        sender: String? = "Spammer",
        ts: Long = 1000L,
        isOutgoing: Boolean = false
    ) = MessageEntity(
        id = id,
        conversationKey = "ch:0",
        isChannel = true,
        senderName = sender,
        text = text,
        timestampSeconds = ts,
        isOutgoing = isOutgoing,
        deliveryStatus = 2,
        expectedAckHash = null
    )

    @Test
    fun detectsLinksKeywordsAndDuplicateFlood() {
        val cfg = SpamFilterConfig(
            enabled = true,
            blockDuplicates = true,
            blockLinks = true,
            blockedKeywordsRaw = "crypto\npromo"
        )
        assertTrue(SpamFilter.isSpam(msg("1", "Check https://example.com now"), emptyList(), cfg))
        assertTrue(SpamFilter.isSpam(msg("2", "Best CRYPTO airdrop"), emptyList(), cfg))
        assertFalse(SpamFilter.isSpam(msg("3", "Cześć wszystkim", sender = "Janek"), emptyList(), cfg))

        val first = msg("4", "Ping test", sender = "Bot", ts = 1000L)
        val dup = msg("5", "Ping test", sender = "Bot", ts = 1030L)
        assertTrue(SpamFilter.isSpam(dup, listOf(first), cfg))

        // Outgoing messages are never flagged as spam
        assertFalse(SpamFilter.isSpam(msg("6", "https://meshcore.io", isOutgoing = true), emptyList(), cfg))
    }
}
