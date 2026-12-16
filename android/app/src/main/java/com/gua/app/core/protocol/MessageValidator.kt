package com.gua.app.core.protocol

import java.nio.charset.StandardCharsets

sealed interface TextSegment {
    data class Plain(val text: String) : TextSegment
    data class Emoji(val code: String) : TextSegment
}

/**
 * Unicode / UTF-8 字节长度校验、行内 ::emoji:: 解析与弹幕类型过滤器。
 */
object MessageValidator {
    const val MAX_TEXT_UTF8_BYTES = 680
    const val MAX_PACKET_BYTES = 900
    const val SYNC_BATCH_MAX_BYTES = 880

    val EMOJI_REGEX = Regex("::([a-zA-Z0-9_-]{1,24})::")
    private val SINGLE_EMOJI_REGEX = Regex("^::([a-zA-Z0-9_-]{1,24})::$")

    fun utf8ByteLength(text: String): Int =
        text.toByteArray(StandardCharsets.UTF_8).size

    fun isTextWithinLimit(text: String): Boolean {
        val trimmed = text.trim()
        return trimmed.isNotEmpty() && utf8ByteLength(trimmed) <= MAX_TEXT_UTF8_BYTES
    }

    /**
     * 安全按 UTF-8 字节上限截断，绝不劈裂多字节 Unicode 码点或代理对。
     */
    fun trimToUtf8Limit(text: String, maxBytes: Int = MAX_TEXT_UTF8_BYTES): String {
        if (utf8ByteLength(text) <= maxBytes) return text
        val sb = StringBuilder()
        var used = 0
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val charCount = Character.charCount(cp)
            val cpBytes = when {
                cp <= 0x7F -> 1
                cp <= 0x7FF -> 2
                cp <= 0xFFFF -> 3
                else -> 4
            }
            if (used + cpBytes > maxBytes) break
            sb.appendCodePoint(cp)
            used += cpBytes
            i += charCount
        }
        return sb.toString()
    }

    fun extractSingleEmojiCode(text: String, knownCodes: Set<String>? = null): String? {
        val match = SINGLE_EMOJI_REGEX.matchEntire(text.trim()) ?: return null
        val code = match.groupValues[1]
        return if (knownCodes == null || code in knownCodes) code else null
    }

    fun parseTextSegments(text: String, knownCodes: Set<String>? = null): List<TextSegment> {
        if (text.isEmpty()) return emptyList()
        val result = mutableListOf<TextSegment>()
        var cursor = 0
        for (match in EMOJI_REGEX.findAll(text)) {
            val code = match.groupValues[1]
            if (knownCodes != null && code !in knownCodes) continue
            if (match.range.first > cursor) {
                result += TextSegment.Plain(text.substring(cursor, match.range.first))
            }
            result += TextSegment.Emoji(code)
            cursor = match.range.last + 1
        }
        if (cursor < text.length) {
            result += TextSegment.Plain(text.substring(cursor))
        }
        return result
    }

    /**
     * 横屏弹幕严格过滤非文字消息（仅消费 text，忽略 file）。
     */
    fun isDanmakuEligible(item: ChatItem): Boolean = item.type == ChatTypes.TEXT
}
