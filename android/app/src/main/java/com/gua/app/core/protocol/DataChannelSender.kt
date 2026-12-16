package com.gua.app.core.protocol

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.ArrayDeque
import kotlin.math.max

enum class SendPriority {
    HIGH,   // 实时 chat
    NORMAL, // presence 心跳 & sync_req
    LOW     // sync_res 历史补发批次
}

/**
 * 单一优先级限速发包队列。
 * 保守限制在 20 KB/s、30 包/秒以内，单包硬上限 900 B，不进行消息分片。
 */
class DataChannelSender(
    private val codec: PacketCodec = JsonPacketCodec(),
    private val maxBytesPerSec: Int = 20 * 1024,
    private val maxPacketsPerSec: Int = 30,
    private val lowPrioritySpacingMs: Long = 50L,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val transmit: (ByteArray) -> Unit
) {
    private data class QueuedPacket(
        val kind: String,
        val bytes: ByteArray,
        val priority: SendPriority
    )

    private val lock = Any()
    private val highQueue = ArrayDeque<QueuedPacket>()
    private val normalQueue = ArrayDeque<QueuedPacket>()
    private val lowQueue = ArrayDeque<QueuedPacket>()
    private val wakeup = Channel<Unit>(Channel.CONFLATED)

    private val recentWindow = ArrayDeque<Pair<Long, Int>>()
    private var lastLowSendMs = 0L
    private var workerJob: Job? = null

    fun start(scope: CoroutineScope) {
        if (workerJob?.isActive == true) return
        workerJob = scope.launch {
            while (isActive) {
                val next = pollNext()
                if (next == null) {
                    wakeup.receive()
                    continue
                }
                waitForRateBudget(next)
                transmit(next.bytes)
                val now = clockMs()
                recentWindow.addLast(now to next.bytes.size)
                if (next.priority == SendPriority.LOW) {
                    lastLowSendMs = now
                }
            }
        }
    }

    fun stop() {
        workerJob?.cancel()
        workerJob = null
        synchronized(lock) {
            highQueue.clear()
            normalQueue.clear()
            lowQueue.clear()
        }
    }

    /**
     * 入队发包；若单包超过 900 B 直接拒绝返回 false。
     */
    fun enqueue(packet: DcPacket, priority: SendPriority): Boolean {
        val bytes = codec.encode(packet)
        if (bytes.size > MessageValidator.MAX_PACKET_BYTES) {
            return false
        }
        val item = QueuedPacket(packet.k, bytes, priority)
        synchronized(lock) {
            when (priority) {
                SendPriority.HIGH -> highQueue.addLast(item)
                SendPriority.NORMAL -> {
                    // 队列中若已有旧 presence 心跳，直接替换为最新一条防止堆积
                    if (packet.k == PacketKinds.PRESENCE) {
                        val it = normalQueue.iterator()
                        while (it.hasNext()) {
                            if (it.next().kind == PacketKinds.PRESENCE) it.remove()
                        }
                    }
                    normalQueue.addLast(item)
                }
                SendPriority.LOW -> lowQueue.addLast(item)
            }
        }
        wakeup.trySend(Unit)
        return true
    }

    private fun pollNext(): QueuedPacket? = synchronized(lock) {
        highQueue.pollFirst() ?: normalQueue.pollFirst() ?: lowQueue.pollFirst()
    }

    private suspend fun waitForRateBudget(item: QueuedPacket) {
        while (true) {
            val now = clockMs()
            while (recentWindow.isNotEmpty() && now - recentWindow.first.first >= 1000L) {
                recentWindow.removeFirst()
            }
            val usedBytes = recentWindow.sumOf { it.second }
            val usedPackets = recentWindow.size
            val lowDelay = if (item.priority == SendPriority.LOW) {
                max(0L, lowPrioritySpacingMs - (now - lastLowSendMs))
            } else {
                0L
            }
            val overBytes = usedBytes + item.bytes.size > maxBytesPerSec
            val overCount = usedPackets + 1 > maxPacketsPerSec
            if (!overBytes && !overCount && lowDelay == 0L) return

            val windowWait = if ((overBytes || overCount) && recentWindow.isNotEmpty()) {
                max(10L, 1000L - (now - recentWindow.first.first))
            } else {
                0L
            }
            delay(max(windowWait, lowDelay).coerceAtLeast(10L))
        }
    }
}
