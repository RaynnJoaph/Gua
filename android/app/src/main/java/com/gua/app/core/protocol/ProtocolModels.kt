package com.gua.app.core.protocol

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import java.nio.charset.StandardCharsets

object PacketKinds {
    const val PRESENCE = "presence"
    const val CHAT = "chat"
    const val SYNC_REQ = "sync_req"
    const val SYNC_RES = "sync_res"
}

object ChatTypes {
    const val TEXT = "text"
    const val FILE = "file"
}

object FileKinds {
    const val IMAGE = "image"
    const val GIF = "gif"
    const val VIDEO = "video"
    const val FILE = "file"
}

@Serializable
data class DcPacket(
    val v: Int = 1,
    val k: String,
    val uid: String,
    val ts: Long,
    val d: JsonObject
)

@Serializable
data class PresenceData(
    val name: String,
    val avatar: Int = 0,
    val joinedAt: Long,
    val liveStream: String? = null
)

@Serializable
data class TextBody(
    val text: String
)

@Serializable
data class FileBody(
    val kind: String,
    val url: String,
    val fileName: String,
    val mime: String? = null,
    val size: Long,
    val w: Int? = null,
    val h: Int? = null,
    val dur: Long? = null
)

@Serializable
data class ChatItem(
    val id: String,
    val uid: String = "",
    val ts: Long = 0L,
    val name: String,
    val avatar: Int = 0,
    val type: String,
    val body: JsonObject
)

@Serializable
data class SyncReqData(
    val reqId: String,
    val targetUid: String,
    val sinceTs: Long,
    val limit: Int = 100
)

@Serializable
data class SyncResData(
    val reqId: String,
    val toUid: String,
    val idx: Int,
    val tot: Int,
    val items: List<ChatItem>
)

interface PacketCodec {
    fun encode(packet: DcPacket): ByteArray
    fun decode(bytes: ByteArray): DcPacket
}

class JsonPacketCodec(
    val json: Json = DefaultProtocolJson
) : PacketCodec {
    override fun encode(packet: DcPacket): ByteArray =
        json.encodeToString(packet).toByteArray(StandardCharsets.UTF_8)

    override fun decode(bytes: ByteArray): DcPacket =
        json.decodeFromString(bytes.toString(StandardCharsets.UTF_8))

    companion object {
        val DefaultProtocolJson: Json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            explicitNulls = true
        }
    }
}

inline fun <reified T> Json.toJsonObject(value: T): JsonObject =
    encodeToJsonElement(value) as JsonObject

inline fun <reified T> Json.fromJsonObject(obj: JsonObject): T =
    decodeFromJsonElement(obj)
