package com.cairn.meshcore.data.chat

/**
 * Helpers for CAIRN/MeshCore chat formatting:
 * - Reply quotes (`> [preview]\ntext`)
 * - Emoji reactions (`!react:<emoji>:<targetSnippet>` or parsing incoming reactions)
 * - Channel sender extraction (`Sender: message`)
 * - Default Quick Replies (10 presets from CAIRN manual)
 */
object ChatHelpers {

    val defaultQuickRepliesPl = listOf(
        "Przyjąłem",
        "Tak",
        "Nie",
        "Czekaj",
        "Jestem w drodze",
        "Dotarłem",
        "Zadzwoń",
        "Potrzebuję pomocy",
        "Nie mogę teraz rozmawiać",
        "Próba łączności?"
    )

    val defaultQuickRepliesEn = listOf(
        "Roger",
        "Yes",
        "No",
        "Standby",
        "On my way",
        "Arrived",
        "Call me",
        "Need assistance",
        "Cannot talk now",
        "Signal check?"
    )

    val cairnEmojiPalette = listOf(
        "👍", "👎", "❤️", "😂", "🔥", "🎉", "📡", "🏔️",
        "🌲", "☀️", "🌧️", "⚡", "🔋", "📍", "✅", "❌",
        "⚠️", "🆘", "👋", "🙏", "👌", "👀", "🤔", "💬"
    )

    fun formatReplyPayload(replyToText: String?, body: String): String {
        if (replyToText.isNullOrBlank()) return body
        val snippet = replyToText.replace("\n", " ").take(42).let {
            if (replyToText.length > 42) "$it…" else it
        }
        return "↩ $snippet\n$body"
    }

    fun splitReplyAndBody(rawText: String): Pair<String?, String> {
        if (rawText.startsWith("↩ ")) {
            val nl = rawText.indexOf('\n')
            if (nl > 2) {
                return rawText.substring(2, nl) to rawText.substring(nl + 1)
            }
        }
        return null to rawText
    }

    fun splitChannelSender(rawText: String): Pair<String?, String> {
        val colonIdx = rawText.indexOf(": ")
        if (colonIdx in 1..31) {
            val sender = rawText.substring(0, colonIdx)
            val body = rawText.substring(colonIdx + 2)
            return sender to body
        }
        return null to rawText
    }

    fun parseReactions(json: String): Map<String, Int> {
        if (json.isBlank()) return emptyMap()
        val map = linkedMapOf<String, Int>()
        json.split("|").forEach { entry ->
            val parts = entry.split(":")
            if (parts.size == 2) {
                val count = parts[1].toIntOrNull() ?: 1
                if (count > 0) map[parts[0]] = count
            }
        }
        return map
    }

    fun addReaction(json: String, emoji: String): String {
        val map = parseReactions(json).toMutableMap()
        map[emoji] = (map[emoji] ?: 0) + 1
        return map.entries.joinToString("|") { "${it.key}:${it.value}" }
    }

    fun formatReactionWireText(emoji: String, targetText: String): String {
        val snippet = targetText.replace("\n", " ").take(24)
        return "r:$emoji:$snippet"
    }

    fun parseReactionWireText(text: String): Pair<String, String>? {
        if (!text.startsWith("r:")) return null
        val secondColon = text.indexOf(':', startIndex = 2)
        if (secondColon <= 2) return null
        val emoji = text.substring(2, secondColon)
        val snippet = text.substring(secondColon + 1)
        return emoji to snippet
    }

    val defaultQuickEmojis = cairnEmojiPalette.take(8)

    fun encodeList(items: List<String>): String =
        items.filter { it.isNotBlank() }.joinToString("\n") { it.replace("\n", " ") }

    fun decodeList(raw: String, fallback: List<String>): List<String> {
        if (raw.isBlank()) return fallback
        val parsed = raw.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        return if (parsed.isEmpty()) fallback else parsed
    }
}
