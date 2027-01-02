package com.cairn.meshcore.data.chat

import com.cairn.meshcore.data.local.MessageEntity

data class SpamFilterConfig(
    val enabled: Boolean = false,
    val blockDuplicates: Boolean = true,
    val blockLinks: Boolean = false,
    val blockedKeywordsRaw: String = ""
) {
    val parsedKeywords: List<String> by lazy {
        blockedKeywordsRaw.lines()
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()
    }
}

object SpamFilter {
    private val linkRegex = Regex("""(?i)\b(?:https?://|www\.)\S+""")

    fun containsLink(text: String): Boolean = linkRegex.containsMatchIn(text)

    fun matchesKeywords(text: String, senderName: String?, keywords: List<String>): Boolean {
        if (keywords.isEmpty()) return false
        val bodyLower = text.lowercase()
        val senderLower = senderName?.lowercase().orEmpty()
        return keywords.any { kw ->
            bodyLower.contains(kw) || (senderLower.isNotEmpty() && senderLower.contains(kw))
        }
    }

    fun isDuplicateFlood(
        msg: MessageEntity,
        previousMessages: List<MessageEntity>,
        windowSeconds: Long = 60L
    ): Boolean {
        val cleanText = msg.text.trim()
        if (cleanText.isEmpty()) return false
        val minTs = msg.timestampSeconds - windowSeconds
        for (i in previousMessages.indices.reversed()) {
            val prev = previousMessages[i]
            if (prev.timestampSeconds < minTs) break
            if (prev.id == msg.id || prev.isOutgoing) continue
            val sameAuthor = if (msg.isChannel) {
                !msg.senderName.isNullOrBlank() && prev.senderName.equals(msg.senderName, ignoreCase = true)
            } else {
                prev.conversationKey == msg.conversationKey
            }
            if (sameAuthor && prev.text.trim().equals(cleanText, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    fun isSpam(
        msg: MessageEntity,
        previousMessages: List<MessageEntity>,
        config: SpamFilterConfig
    ): Boolean {
        if (!config.enabled || msg.isOutgoing) return false
        if (config.blockLinks && containsLink(msg.text)) return true
        if (matchesKeywords(msg.text, msg.senderName, config.parsedKeywords)) return true
        if (config.blockDuplicates && isDuplicateFlood(msg, previousMessages)) return true
        return false
    }
}
