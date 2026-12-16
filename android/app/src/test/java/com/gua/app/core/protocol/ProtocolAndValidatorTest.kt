package com.gua.app.core.protocol

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ProtocolAndValidatorTest {

    private val codec = JsonPacketCodec()
    private val json = JsonPacketCodec.DefaultProtocolJson

    @Test
    fun utf8ByteLimit_handlesMultiByteChineseAndEmojiSafely() {
        // 每个汉字 3 字节，226 * 3 = 678 <= 680，227 * 3 = 681 > 680
        val okChinese = "中".repeat(226)
        val tooLongChinese = "中".repeat(227)
        assertTrue(MessageValidator.isTextWithinLimit(okChinese))
        assertFalse(MessageValidator.isTextWithinLimit(tooLongChinese))

        // 4 字节代理对 emoji 截断时绝不破坏代理对
        val emojis = "\uD83D\uDE02".repeat(200) // 800 bytes
        val trimmed = MessageValidator.trimToUtf8Limit(emojis, 680)
        assertEquals(680, MessageValidator.utf8ByteLength(trimmed))
        assertEquals(170, trimmed.codePointCount(0, trimmed.length))
        assertFalse(Character.isHighSurrogate(trimmed.last()))
    }

    @Test
    fun inlineEmojiParsing_andSingleEmojiEnlargement() {
        val known = setOf("heart", "doge", "fire", "gg")

        assertEquals("heart", MessageValidator.extractSingleEmojiCode("  ::heart:: ", known))
        assertNull(MessageValidator.extractSingleEmojiCode("你好::heart::", known))
        assertNull(MessageValidator.extractSingleEmojiCode("::unknown::", known))

        val segments = MessageValidator.parseTextSegments("你好::heart:: 世界::unknown::::gg::", known)
        assertEquals(
            listOf(
                TextSegment.Plain("你好"),
                TextSegment.Emoji("heart"),
                TextSegment.Plain(" 世界::unknown::"),
                TextSegment.Emoji("gg")
            ),
            segments
        )
    }

    @Test
    fun danmakuFilter_strictlyAllowsOnlyTextMessages() {
        val textMsg = ChatItem(
            id = "1", uid = "u1", ts = 1L, name = "A", avatar = 0,
            type = ChatTypes.TEXT,
            body = json.toJsonObject(TextBody("hello"))
        )
        val fileMsg = ChatItem(
            id = "2", uid = "u1", ts = 2L, name = "A", avatar = 0,
            type = ChatTypes.FILE,
            body = json.toJsonObject(
                FileBody(kind = FileKinds.IMAGE, url = "https://example.com/a.webp", fileName = "a.webp", size = 100)
            )
        )
        assertTrue(MessageValidator.isDanmakuEligible(textMsg))
        assertFalse(MessageValidator.isDanmakuEligible(fileMsg))
    }

    @Test
    fun sharedFixtures_decodeAndRoundTripCleanly() {
        val fixtureFile = File("../shared/protocol-fixtures/valid_packets.json").takeIf { it.exists() }
            ?: File("../../shared/protocol-fixtures/valid_packets.json")
        assertTrue("Shared fixture file should exist at ${fixtureFile.path}", fixtureFile.exists())

        val root = Json.decodeFromString<JsonObject>(fixtureFile.readText())
        for ((name, element) in root) {
            val raw = element.toString().toByteArray(Charsets.UTF_8)
            val decoded = codec.decode(raw)
            val reEncoded = codec.encode(decoded)
            assertTrue("Fixture $name must fit within 900B", reEncoded.size <= MessageValidator.MAX_PACKET_BYTES)
            assertEquals(1, decoded.v)
        }
    }
}
