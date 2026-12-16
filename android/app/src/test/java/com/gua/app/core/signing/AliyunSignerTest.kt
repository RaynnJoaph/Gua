package com.gua.app.core.signing

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.util.Base64

class AliyunSignerTest {

    @Test
    fun artcTokenHash_matchesOfficialAlibabaCloudTestVector() {
        val hash = AliyunSigner.computeArtcTokenHash(
            appId = "abc",
            appKey = "abckey",
            channelId = "abcChannel",
            userId = "abcUser",
            timestampSeconds = 1699423634L,
            nonce = ""
        )
        assertEquals(
            "3c9ee8d9f8734f0b7560ed8022a0590659113955819724fc9345ab8eedf84f31",
            hash
        )
    }

    @Test
    fun artcBase64Token_containsExpectedJsonFields() {
        val b64 = AliyunSigner.createArtcBase64Token(
            appId = "abc",
            appKey = "abckey",
            channelId = "abcChannel",
            userId = "abcUser",
            expireAtSeconds = 1699423634L
        )
        val decodedJson = String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8)
        val parsed = Json.decodeFromString<ArtcTokenPayload>(decodedJson)
        assertEquals("abc", parsed.appid)
        assertEquals("abcChannel", parsed.channelid)
        assertEquals("abcUser", parsed.userid)
        assertEquals("", parsed.nonce)
        assertEquals(1699423634L, parsed.timestamp)
        assertEquals(
            "3c9ee8d9f8734f0b7560ed8022a0590659113955819724fc9345ab8eedf84f31",
            parsed.token
        )
    }

    @Test
    fun whipAndRtsUrls_useTypeASigningAndExpectedSchemes() {
        val ts = 1765803600L
        val expectedHash = AliyunSigner.md5Hex("/gua/laowang-1765803600-0-0-testLiveKey123")
        val expectedAuthKey = "$ts-0-0-$expectedHash"

        val whip = AliyunSigner.buildWhipPushUrl(
            pushDomain = "push.gua.cn",
            appName = "gua",
            streamName = "laowang",
            authKey = "testLiveKey123",
            expireAtSeconds = ts
        )
        val rts = AliyunSigner.buildRtsPlayUrl(
            playDomain = "play.gua.cn",
            appName = "gua",
            streamName = "laowang",
            authKey = "testLiveKey123",
            expireAtSeconds = ts
        )

        assertEquals("https://push.gua.cn/gua/laowang?auth_key=$expectedAuthKey", whip)
        assertEquals("artc://play.gua.cn/gua/laowang?auth_key=$expectedAuthKey", rts)
        assertTrue(expectedHash.length == 32)
    }
}
