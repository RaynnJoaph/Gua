package com.gua.app.core.protocol

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomSyncEngineTest {

    private val codec = JsonPacketCodec()
    private val json = JsonPacketCodec.DefaultProtocolJson

    @Test
    fun selectSyncTarget_picksOldestJoinedAtExcludingSelfAndTried() {
        val peers = listOf(
            PeerState("u_b", "B", 1, joinedAt = 2000L, liveStream = null, lastSeenAt = 5000L),
            PeerState("u_a", "A", 0, joinedAt = 1000L, liveStream = "streamA", lastSeenAt = 5000L),
            PeerState("u_c", "C", 2, joinedAt = 1000L, liveStream = null, lastSeenAt = 5000L),
            PeerState("u_self", "Me", 3, joinedAt = 500L, liveStream = null, lastSeenAt = 5000L)
        )

        val first = selectSyncTarget(peers, selfUid = "u_self")
        assertEquals("u_a", first?.uid)

        val second = selectSyncTarget(peers, selfUid = "u_self", excludedUids = setOf("u_a"))
        assertEquals("u_c", second?.uid)

        val none = selectSyncTarget(peers, selfUid = "u_self", excludedUids = setOf("u_a", "u_b", "u_c"))
        assertNull(none)
    }

    @Test
    fun syncResponder_batches100MessagesWithin880BytesAndIgnoresNonTarget() = runTest {
        var now = 1_765_800_600_000L
        val sent = mutableListOf<ByteArray>()
        val sender = DataChannelSender(codec = codec, clockMs = { now }) { sent += it }
        sender.start(backgroundScope)

        val history = (1..100).map { idx ->
            ChatItem(
                id = "msg_$idx",
                uid = "u_host",
                ts = now - (100 - idx) * 1000L,
                name = "老王",
                avatar = 0,
                type = ChatTypes.TEXT,
                body = json.toJsonObject(TextBody("第 $idx 条测试消息 ::heart::"))
            )
        }

        val engine = RoomSyncEngine(
            myUid = "u_host",
            sender = sender,
            codec = codec,
            clockMs = { now },
            selfPresenceProvider = { PresenceData("老王", 0, joinedAt = now - 60_000L) },
            queryLocalHistory = { _, limit -> history.takeLast(limit) },
            getLatestLocalTs = { history.last().ts },
            onChatMessageReceived = {}
        )

        val batches = engine.packSyncBatches("req_1", "u_new", history, now)
        assertTrue("100 messages should pack into multiple batches", batches.size in 5..30)
        var unpackedCount = 0
        for ((index, packet) in batches.withIndex()) {
            val encoded = codec.encode(packet)
            assertTrue("Each sync_res packet must be <= 880B, got ${encoded.size}", encoded.size <= MessageValidator.SYNC_BATCH_MAX_BYTES)
            val res = json.fromJsonObject<SyncResData>(packet.d)
            assertEquals(index + 1, res.idx)
            assertEquals(batches.size, res.tot)
            assertEquals("u_new", res.toUid)
            unpackedCount += res.items.size
        }
        assertEquals(100, unpackedCount)

        // 发给其他人的 sync_req 应当完全忽略
        val reqForSomeoneElse = DcPacket(
            v = 1,
            k = PacketKinds.SYNC_REQ,
            uid = "u_new",
            ts = now,
            d = json.toJsonObject(SyncReqData("req_other", targetUid = "u_other", sinceTs = now - 60_000L))
        )
        engine.handleIncomingBytes(codec.encode(reqForSomeoneElse))
        assertEquals(0, sent.size)
        sender.stop()
    }

    @Test
    fun presence_expiresAfter10SecondsOrOnOfflineCallback() = runTest {
        var now = 10_000L
        val sender = DataChannelSender(codec = codec, clockMs = { now }) {}
        val engine = RoomSyncEngine(
            myUid = "u_me",
            sender = sender,
            codec = codec,
            clockMs = { now },
            selfPresenceProvider = { PresenceData("阿瓜", 3, joinedAt = 5_000L) },
            queryLocalHistory = { _, _ -> emptyList() },
            getLatestLocalTs = { null },
            onChatMessageReceived = {}
        )

        val p1 = DcPacket(
            v = 1,
            k = PacketKinds.PRESENCE,
            uid = "u_wang",
            ts = now,
            d = json.toJsonObject(PresenceData("老王", 0, joinedAt = 1_000L, liveStream = "laowang"))
        )
        engine.handleIncomingBytes(codec.encode(p1))
        assertEquals("laowang", engine.peers.value["u_wang"]?.liveStream)

        now += 11_000L
        engine.pruneExpiredPeers()
        assertTrue(engine.peers.value.isEmpty())

        // 再次上线后由 ARTC 离房回调立即清理
        engine.handleIncomingBytes(codec.encode(p1))
        assertEquals(1, engine.peers.value.size)
        engine.onRemoteUserOffline("u_wang")
        assertTrue(engine.peers.value.isEmpty())
    }
}
