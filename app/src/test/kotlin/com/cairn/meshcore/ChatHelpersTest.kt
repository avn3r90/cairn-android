package com.cairn.meshcore

import com.cairn.meshcore.data.chat.ChatHelpers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatHelpersTest {

    @Test
    fun replyPayloadFormatsAndSplitsCleanly() {
        val wire = ChatHelpers.formatReplyPayload("Cześć, jaka pozycja?", "Jestem na przełęczy")
        val (quote, body) = ChatHelpers.splitReplyAndBody(wire)
        assertEquals("Cześć, jaka pozycja?", quote)
        assertEquals("Jestem na przełęczy", body)
    }

    @Test
    fun plainMessageSplitsWithNullQuote() {
        val (quote, body) = ChatHelpers.splitReplyAndBody("Zwykła wiadomość ąćęłńóśźż")
        assertNull(quote)
        assertEquals("Zwykła wiadomość ąćęłńóśźż", body)
    }

    @Test
    fun channelSenderSplitsPrefix() {
        val (sender, body) = ChatHelpers.splitChannelSender("SP9XYZ: Próba łączności")
        assertEquals("SP9XYZ", sender)
        assertEquals("Próba łączności", body)
    }

    @Test
    fun reactionsAccumulateAndSerialize() {
        val once = ChatHelpers.addReaction("", "👍")
        val twice = ChatHelpers.addReaction(once, "👍")
        val withFire = ChatHelpers.addReaction(twice, "🔥")
        val parsed = ChatHelpers.parseReactions(withFire)
        assertEquals(2, parsed["👍"])
        assertEquals(1, parsed["🔥"])
    }

    @Test
    fun reactionWireTextRoundTrips() {
        val wire = ChatHelpers.formatReactionWireText("🏔️", "Dotarłem na szczyt")
        val parsed = ChatHelpers.parseReactionWireText(wire)
        assertEquals("🏔️" to "Dotarłem na szczyt", parsed)
    }

    @Test
    fun encodeAndDecodeListUsesFallbackWhenBlank() {
        assertEquals(ChatHelpers.defaultQuickRepliesPl, ChatHelpers.decodeList("", ChatHelpers.defaultQuickRepliesPl))
        val encoded = ChatHelpers.encodeList(listOf("Tak", "Nie", ""))
        assertEquals(listOf("Tak", "Nie"), ChatHelpers.decodeList(encoded, emptyList()))
    }
}
