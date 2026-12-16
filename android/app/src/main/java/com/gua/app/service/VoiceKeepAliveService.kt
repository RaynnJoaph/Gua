package com.gua.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.gua.app.MainActivity

/**
 * 房间语音后台保活前台服务：
 * - 进房时启动，退房时立即停止，防止后台空跑
 * - 通知栏提供一键闭麦/开麦与退房操作
 */
class VoiceKeepAliveService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_MIC -> {
                onToggleMicAction?.invoke()
                return START_NOT_STICKY
            }
            ACTION_LEAVE_ROOM -> {
                onLeaveRoomAction?.invoke()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                val roomCode = intent?.getStringExtra(EXTRA_ROOM_CODE).orEmpty()
                val micMuted = intent?.getBooleanExtra(EXTRA_MIC_MUTED, false) ?: false
                ensureChannel()
                val notification = buildNotification(roomCode, micMuted)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "语音通话",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "保持房间语音在后台正常运行"
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(roomCode: String, micMuted: Boolean): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val toggleMicIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, VoiceKeepAliveService::class.java).setAction(ACTION_TOGGLE_MIC),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val leaveIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, VoiceKeepAliveService::class.java).setAction(ACTION_LEAVE_ROOM),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("正在房间 $roomCode 语音中")
            .setContentText(if (micMuted) "麦克风已关闭" else "麦克风已开启")
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, if (micMuted) "开麦" else "闭麦", toggleMicIntent)
            .addAction(0, "退房", leaveIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "gua_voice_keepalive"
        private const val NOTIFICATION_ID = 1001
        private const val EXTRA_ROOM_CODE = "room_code"
        private const val EXTRA_MIC_MUTED = "mic_muted"
        private const val ACTION_START = "com.gua.app.action.START_VOICE"
        private const val ACTION_TOGGLE_MIC = "com.gua.app.action.TOGGLE_MIC"
        private const val ACTION_LEAVE_ROOM = "com.gua.app.action.LEAVE_ROOM"
        private const val ACTION_STOP = "com.gua.app.action.STOP_VOICE"

        var onToggleMicAction: (() -> Unit)? = null
        var onLeaveRoomAction: (() -> Unit)? = null

        fun startOrUpdate(context: Context, roomCode: String, micMuted: Boolean) {
            val intent = Intent(context, VoiceKeepAliveService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_ROOM_CODE, roomCode)
                putExtra(EXTRA_MIC_MUTED, micMuted)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, VoiceKeepAliveService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
