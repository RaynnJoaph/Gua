package com.gua.app.core.protocol

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.UUID
import kotlin.math.max

data class PeerState(
    val uid: String,
    val name: String,
    val avatar: Int,
    val joinedAt: Long,
    val liveStream: String?,
    val lastSeenAt: Long,
    val speaking: Boolean = false
)

/**
 * 房间级无后端协议引擎：
 * - 单一 3 秒定时 presence 心跳广播（不做额外事件补发）
 * - 超过 10 秒未收到心跳或远端离房自动清理
 * - 进房端对端最近 10 分钟 ∩ 上限 100 条历史同步（单主应答防风暴 + 最多 2 次顺延重试）
 */
class RoomSyncEngine(
    private val myUid: String,
    private val sender: DataChannelSender,
    private val codec: PacketCodec = JsonPacketCodec(),
    private val json: Json = JsonPacketCodec.DefaultProtocolJson,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val selfPresenceProvider: () -> PresenceData,
    private val queryLocalHistory: suspend (sinceTs: Long, limit: Int) -> List<ChatItem>,
    private val getLatestLocalTs: suspend () -> Long?,
    private val onChatMessageReceived: suspend (ChatItem) -> Unit
) {
    companion object {
        const val PRESENCE_INTERVAL_MS = 3_000L
        const val PEER_TIMEOUT_MS = 10_000L
        const val SYNC_WINDOW_MS = 10 * 60 * 1000L
        const val SYNC_CLOCK_SKEW_MS = 30 * 1000L
        const val SYNC_LIMIT = 100
        const val SYNC_INITIAL_WAIT_MS = 3_500L
        const val SYNC_RETRY_TIMEOUT_MS = 3_000L
        const val SYNC_MAX_RETRIES = 2
    }

    private val _peers = MutableStateFlow<Map<String, PeerState>>(emptyMap())
    val peers: StateFlow<Map<String, PeerState>> = _peers.asStateFlow()

    private var heartbeatJob: Job? = null
    private var syncJob: Job? = null
    private var activeSyncReqId: String? = null
    private var receivedSyncResponseForActiveReq = false

    fun start(scope: CoroutineScope) {
        stop()
        // 单一 3 秒定时心跳 + 超时清理
        heartbeatJob = scope.launch {
            while (isActive) {
                sendPresenceBeacon()
                pruneExpiredPeers()
                delay(PRESENCE_INTERVAL_MS)
            }
        }
        // 进房后等待收集心跳并自动发起最近 10 分钟 / 100 条历史同步
        syncJob = scope.launch {
            delay(SYNC_INITIAL_WAIT_MS)
            performAutoSync()
        }
    }

    fun stop() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        syncJob?.cancel()
        syncJob = null
        activeSyncReqId = null
        receivedSyncResponseForActiveReq = false
        _peers.value = emptyMap()
    }

    fun sendPresenceBeacon() {
        val now = clockMs()
        val packet = DcPacket(
            v = 1,
            k = PacketKinds.PRESENCE,
            uid = myUid,
            ts = now,
            d = json.toJsonObject(selfPresenceProvider())
        )
        sender.enqueue(packet, SendPriority.NORMAL)
    }

    fun onRemoteUserOffline(uid: String) {
        _peers.update { it - uid }
    }

    fun updateSpeakingStates(speakingUids: Set<String>) {
        _peers.update { current ->
            current.mapValues { (uid, state) ->
                state.copy(speaking = uid in speakingUids)
            }
        }
    }

    suspend fun handleIncomingBytes(raw: ByteArray) {
        val packet = runCatching { codec.decode(raw) }.getOrNull() ?: return
        if (packet.uid == myUid) return

        when (packet.k) {
            PacketKinds.PRESENCE -> handlePresence(packet)
            PacketKinds.CHAT -> handleChat(packet)
            PacketKinds.SYNC_REQ -> handleSyncReq(packet)
            PacketKinds.SYNC_RES -> handleSyncRes(packet)
        }
    }

    private fun handlePresence(packet: DcPacket) {
        val data = runCatching { json.fromJsonObject<PresenceData>(packet.d) }.getOrNull() ?: return
        val now = clockMs()
        _peers.update { current ->
            val existing = current[packet.uid]
            current + (packet.uid to PeerState(
                uid = packet.uid,
                name = data.name,
                avatar = data.avatar.coerceIn(0, 7),
                joinedAt = data.joinedAt,
                liveStream = data.liveStream?.takeIf { it.isNotBlank() },
                lastSeenAt = now,
                speaking = existing?.speaking ?: false
            ))
        }
    }

    private suspend fun handleChat(packet: DcPacket) {
        val item = runCatching { json.fromJsonObject<ChatItem>(packet.d) }.getOrNull() ?: return
        val normalized = item.copy(
            uid = item.uid.ifBlank { packet.uid },
            ts = if (item.ts > 0L) item.ts else packet.ts
        )
        onChatMessageReceived(normalized)
    }

    private suspend fun handleSyncReq(packet: DcPacket) {
        val req = runCatching { json.fromJsonObject<SyncReqData>(packet.d) }.getOrNull() ?: return
        // 单主应答防风暴：只有被选中的唯一 targetUid 才回复
        if (req.targetUid != myUid) return

        val now = clockMs()
        val floorTs = now - SYNC_WINDOW_MS - SYNC_CLOCK_SKEW_MS
        val effectiveSince = max(req.sinceTs, floorTs)
        val effectiveLimit = req.limit.coerceIn(1, SYNC_LIMIT)

        val items = queryLocalHistory(effectiveSince, effectiveLimit)
        val batches = packSyncBatches(
            reqId = req.reqId,
            toUid = packet.uid,
            items = items,
            ts = now
        )
        for (batch in batches) {
            sender.enqueue(batch, SendPriority.LOW)
        }
    }

    private suspend fun handleSyncRes(packet: DcPacket) {
        val res = runCatching { json.fromJsonObject<SyncResData>(packet.d) }.getOrNull() ?: return
        if (res.toUid != myUid) return
        if (res.reqId == activeSyncReqId) {
            receivedSyncResponseForActiveReq = true
        }
        for (item in res.items) {
            onChatMessageReceived(item)
        }
    }

    private suspend fun performAutoSync() {
        val tried = mutableSetOf<String>()
        var attempts = 0
        while (attempts <= SYNC_MAX_RETRIES) {
            pruneExpiredPeers()
            val candidate = selectSyncTarget(_peers.value.values, myUid, tried) ?: return
            tried += candidate.uid

            val reqId = "s_${UUID.randomUUID().toString().take(8)}"
            activeSyncReqId = reqId
            receivedSyncResponseForActiveReq = false

            val now = clockMs()
            val windowFloor = now - SYNC_WINDOW_MS - SYNC_CLOCK_SKEW_MS
            val latestTs = getLatestLocalTs() ?: 0L
            val sinceTs = max(latestTs, windowFloor)

            val reqPacket = DcPacket(
                v = 1,
                k = PacketKinds.SYNC_REQ,
                uid = myUid,
                ts = now,
                d = json.toJsonObject(
                    SyncReqData(
                        reqId = reqId,
                        targetUid = candidate.uid,
                        sinceTs = sinceTs,
                        limit = SYNC_LIMIT
                    )
                )
            )
            sender.enqueue(reqPacket, SendPriority.NORMAL)

            delay(SYNC_RETRY_TIMEOUT_MS)
            if (receivedSyncResponseForActiveReq) return
            attempts++
        }
    }

    fun pruneExpiredPeers() {
        val now = clockMs()
        _peers.update { current ->
            current.filterValues { now - it.lastSeenAt <= PEER_TIMEOUT_MS }
        }
    }

    /**
     * 将历史消息按每包 <= 880 B 装箱为若干 sync_res 包。
     */
    internal fun packSyncBatches(
        reqId: String,
        toUid: String,
        items: List<ChatItem>,
        ts: Long
    ): List<DcPacket> {
        if (items.isEmpty()) {
            return listOf(
                DcPacket(
                    v = 1,
                    k = PacketKinds.SYNC_RES,
                    uid = myUid,
                    ts = ts,
                    d = json.toJsonObject(
                        SyncResData(reqId = reqId, toUid = toUid, idx = 1, tot = 1, items = emptyList())
                    )
                )
            )
        }

        val grouped = mutableListOf<List<ChatItem>>()
        var currentBatch = mutableListOf<ChatItem>()

        for (item in items) {
            val candidate = currentBatch + item
            val probe = DcPacket(
                v = 1,
                k = PacketKinds.SYNC_RES,
                uid = myUid,
                ts = ts,
                d = json.toJsonObject(
                    SyncResData(reqId = reqId, toUid = toUid, idx = 99, tot = 99, items = candidate)
                )
            )
            if (codec.encode(probe).size <= MessageValidator.SYNC_BATCH_MAX_BYTES) {
                currentBatch.add(item)
            } else {
                if (currentBatch.isNotEmpty()) {
                    grouped += currentBatch.toList()
                    currentBatch = mutableListOf(item)
                } else {
                    // 极端单条逼近上限时独立尝试
                    val singleProbe = DcPacket(
                        v = 1,
                        k = PacketKinds.SYNC_RES,
                        uid = myUid,
                        ts = ts,
                        d = json.toJsonObject(
                            SyncResData(reqId = reqId, toUid = toUid, idx = 99, tot = 99, items = listOf(item))
                        )
                    )
                    if (codec.encode(singleProbe).size <= MessageValidator.MAX_PACKET_BYTES) {
                        grouped += listOf(item)
                    }
                }
            }
        }
        if (currentBatch.isNotEmpty()) {
            grouped += currentBatch.toList()
        }

        val total = grouped.size
        return grouped.mapIndexed { index, batchItems ->
            DcPacket(
                v = 1,
                k = PacketKinds.SYNC_RES,
                uid = myUid,
                ts = ts,
                d = json.toJsonObject(
                    SyncResData(
                        reqId = reqId,
                        toUid = toUid,
                        idx = index + 1,
                        tot = total,
                        items = batchItems
                    )
                )
            )
        }
    }
}

/**
 * 确定性单主选择：挑出在线最久（joinedAt 最小，相同则 uid 字典序最小）且未尝试过的唯一好友。
 */
fun selectSyncTarget(
    peers: Collection<PeerState>,
    selfUid: String,
    excludedUids: Set<String> = emptySet()
): PeerState? = peers
    .asSequence()
    .filter { it.uid != selfUid && it.uid !in excludedUids }
    .sortedWith(compareBy<PeerState>({ it.joinedAt }, { it.uid }))
    .firstOrNull()
