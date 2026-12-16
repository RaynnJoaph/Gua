package com.gua.app.core.signing

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Base64

@Serializable
data class ArtcTokenPayload(
    val appid: String,
    val channelid: String,
    val userid: String,
    val nonce: String = "",
    val timestamp: Long,
    val token: String
)

/**
 * 阿里云 ARTC Token 与 视频直播 A 类 URL 鉴权签名器。
 * 算法与测试向量定义见仓库根目录 specs/signing.md。
 */
object AliyunSigner {

    private val json = Json { encodeDefaults = true }

    fun computeArtcTokenHash(
        appId: String,
        appKey: String,
        channelId: String,
        userId: String,
        timestampSeconds: Long,
        nonce: String = ""
    ): String {
        val raw = appId + appKey + channelId + userId + nonce + timestampSeconds
        return sha256Hex(raw)
    }

    fun createArtcBase64Token(
        appId: String,
        appKey: String,
        channelId: String,
        userId: String,
        expireAtSeconds: Long = (System.currentTimeMillis() / 1000L) + 24L * 3600L,
        nonce: String = ""
    ): String {
        val token = computeArtcTokenHash(
            appId = appId,
            appKey = appKey,
            channelId = channelId,
            userId = userId,
            timestampSeconds = expireAtSeconds,
            nonce = nonce
        )
        val payload = ArtcTokenPayload(
            appid = appId,
            channelid = channelId,
            userid = userId,
            nonce = nonce,
            timestamp = expireAtSeconds,
            token = token
        )
        val rawJson = json.encodeToString(payload)
        return Base64.getEncoder().encodeToString(rawJson.toByteArray(StandardCharsets.UTF_8))
    }

    fun computeLiveTypeAAuthKey(
        uri: String,
        authKey: String,
        expireAtSeconds: Long,
        rand: String = "0",
        uid: String = "0"
    ): String {
        val normalizedUri = if (uri.startsWith("/")) uri else "/$uri"
        val sstring = "$normalizedUri-$expireAtSeconds-$rand-$uid-$authKey"
        val hash = md5Hex(sstring)
        return "$expireAtSeconds-$rand-$uid-$hash"
    }

    /**
     * 生成 PC OBS 30+ 原生 WHIP 推流地址（https://<pushDomain>/<appName>/<streamName>?auth_key=...）。
     */
    fun buildWhipPushUrl(
        pushDomain: String,
        appName: String,
        streamName: String,
        authKey: String,
        expireAtSeconds: Long = (System.currentTimeMillis() / 1000L) + 3600L,
        rand: String = "0"
    ): String {
        val uri = "/$appName/$streamName"
        val signedKey = computeLiveTypeAAuthKey(
            uri = uri,
            authKey = authKey,
            expireAtSeconds = expireAtSeconds,
            rand = rand
        )
        return "https://$pushDomain$uri?auth_key=$signedKey"
    }

    /**
     * 生成阿里云 RTS 2.0 超低延时拉流地址（artc://<playDomain>/<appName>/<streamName>?auth_key=...）。
     */
    fun buildRtsPlayUrl(
        playDomain: String,
        appName: String,
        streamName: String,
        authKey: String,
        expireAtSeconds: Long = (System.currentTimeMillis() / 1000L) + 3600L,
        rand: String = "0"
    ): String {
        val uri = "/$appName/$streamName"
        val signedKey = computeLiveTypeAAuthKey(
            uri = uri,
            authKey = authKey,
            expireAtSeconds = expireAtSeconds,
            rand = rand
        )
        return "artc://$playDomain$uri?auth_key=$signedKey"
    }

    internal fun sha256Hex(input: String): String = digestHex("SHA-256", input)

    internal fun md5Hex(input: String): String = digestHex("MD5", input)

    private fun digestHex(algorithm: String, input: String): String {
        val digest = MessageDigest.getInstance(algorithm)
            .digest(input.toByteArray(StandardCharsets.UTF_8))
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            val v = b.toInt() and 0xff
            if (v < 0x10) sb.append('0')
            sb.append(v.toString(16))
        }
        return sb.toString()
    }
}
