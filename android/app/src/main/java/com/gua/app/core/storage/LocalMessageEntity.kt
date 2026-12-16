package com.gua.app.core.storage

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.gua.app.core.protocol.ChatItem
import com.gua.app.core.protocol.JsonPacketCodec
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

@Entity(
    tableName = "local_messages",
    indices = [Index(value = ["roomId", "timestamp"])]
)
data class LocalMessageEntity(
    @PrimaryKey val id: String,
    val roomId: String,
    val senderUid: String,
    val senderName: String,
    val senderAvatar: Int,
    val type: String,
    val bodyJson: String,
    val timestamp: Long
) {
    fun toChatItem(json: Json = JsonPacketCodec.DefaultProtocolJson): ChatItem = ChatItem(
        id = id,
        uid = senderUid,
        ts = timestamp,
        name = senderName,
        avatar = senderAvatar,
        type = type,
        body = json.decodeFromString<JsonObject>(bodyJson)
    )

    companion object {
        fun fromChatItem(
            roomId: String,
            item: ChatItem,
            json: Json = JsonPacketCodec.DefaultProtocolJson
        ): LocalMessageEntity = LocalMessageEntity(
            id = item.id,
            roomId = roomId,
            senderUid = item.uid,
            senderName = item.name,
            senderAvatar = item.avatar.coerceIn(0, 7),
            type = item.type,
            bodyJson = json.encodeToString(item.body),
            timestamp = item.ts
        )
    }
}
