package com.gua.app.rtc

import android.content.Context
import com.alivc.rtc.AliRtcEngine
import com.alivc.rtc.AliRtcEngineEventListener
import com.alivc.rtc.AliRtcEngineNotify

/**
 * 阿里云 ARTC 原生封装：
 * - 固定使用 AliRtcSceneMusicMode（STREAM_MUSIC 媒体通道 + 机身麦 + 软件 3A，蓝牙耳机保持 A2DP 高音质）
 * - 闭麦始终使用 muteLocalMic(true) 推静音帧，确保 DataChannel 不断链
 */
class AliRtcVoiceEngine(
    private val context: Context
) : RtcVoiceEngine {

    private var engine: AliRtcEngine? = null
    private var listener: RtcVoiceListener? = null
    private var savedVoiceVolume: Int = 100
    private var isDeafened: Boolean = false

    override fun joinRoom(
        base64Token: String,
        displayName: String,
        initialMicEnabled: Boolean,
        initialVoiceVolume: Int,
        listener: RtcVoiceListener
    ) {
        this.listener = listener
        this.savedVoiceVolume = initialVoiceVolume.coerceIn(0, 200)
        this.isDeafened = false

        val rtc = ensureEngine()
        // 必须在入会前设置音频模式与场景：固定媒体通道高音质
        rtc.setAudioProfile(
            AliRtcEngine.AliRtcAudioProfile.AliRtcEngineHighQualityMode,
            AliRtcEngine.AliRtcAudioScenario.AliRtcSceneMusicMode
        )
        rtc.setChannelProfile(AliRtcEngine.AliRTCSdkChannelProfile.AliRTCSdkInteractiveLive)
        rtc.setClientRole(AliRtcEngine.AliRTCSdkClientRole.AliRTCSdkInteractive)

        // 开启双向自定义消息通道（DataChannel）
        rtc.setParameter("{\"data\":{\"enablePubDataChannel\":true,\"enableSubDataChannel\":true}}")

        // 纯语音房间：关闭视频推拉，保留音频流支撑 DataChannel
        rtc.publishLocalVideoStream(false)
        rtc.publishLocalAudioStream(true)
        rtc.setDefaultSubscribeAllRemoteVideoStreams(false)
        rtc.setDefaultSubscribeAllRemoteAudioStreams(true)

        // 说话音量回调（每 400ms）
        rtc.enableAudioVolumeIndication(400, 3, 1)
        rtc.registerAudioVolumeObserver(volumeObserver)

        // 按进房开关设置初始开/闭麦与音量
        rtc.muteLocalMic(
            !initialMicEnabled,
            AliRtcEngine.AliRtcMuteLocalAudioMode.AliRtcMuteAllAudioMode
        )
        rtc.setPlayoutVolume(savedVoiceVolume)

        val code = rtc.joinChannel(base64Token, null, null, displayName)
        if (code != 0) {
            listener.onJoinResult(false, "进房失败 ($code)")
        }
    }

    override fun leaveRoom() {
        engine?.apply {
            unRegisterAudioVolumeObserver()
            leaveChannel()
        }
        listener = null
    }

    override fun setMicMuted(muted: Boolean) {
        engine?.muteLocalMic(
            muted,
            AliRtcEngine.AliRtcMuteLocalAudioMode.AliRtcMuteAllAudioMode
        )
    }

    override fun setDeafened(deafened: Boolean) {
        isDeafened = deafened
        engine?.setPlayoutVolume(if (deafened) 0 else savedVoiceVolume)
    }

    override fun setPlayoutVolume(volume: Int) {
        savedVoiceVolume = volume.coerceIn(0, 200)
        if (!isDeafened) {
            engine?.setPlayoutVolume(savedVoiceVolume)
        }
    }

    override fun sendDataChannelMessage(bytes: ByteArray): Boolean {
        val rtc = engine ?: return false
        val msg = AliRtcEngine.AliRtcDataChannelMsg().apply {
            type = AliRtcEngine.AliRtcDataMsgType.AliEngineDataMsgCustom
            data = bytes
        }
        return rtc.sendDataChannelMsg(msg) == 0
    }

    override fun release() {
        engine?.apply {
            unRegisterAudioVolumeObserver()
            leaveChannel()
            destroy()
        }
        engine = null
        listener = null
    }

    private fun ensureEngine(): AliRtcEngine {
        engine?.let { return it }
        val created = AliRtcEngine.getInstance(context.applicationContext)
        created.setRtcEngineEventListener(eventListener)
        created.setRtcEngineNotify(engineNotify)
        engine = created
        return created
    }

    private val eventListener = object : AliRtcEngineEventListener() {
        override fun onJoinChannelResult(result: Int, channel: String?, userId: String?, elapsed: Int) {
            listener?.onJoinResult(result == 0, if (result == 0) null else "进房失败 ($result)")
        }

        override fun onOccurError(error: Int, message: String?) {
            // 留作日志排查，不直接向用户界面泄露错误码术语
        }
    }

    private val engineNotify = object : AliRtcEngineNotify() {
        override fun onRemoteUserOffLineNotify(uid: String?, reason: AliRtcEngine.AliRtcUserOfflineReason?) {
            if (!uid.isNullOrBlank()) {
                listener?.onRemoteUserOffline(uid)
            }
        }

        override fun onDataChannelMessage(uid: String?, msg: AliRtcEngine.AliRtcDataChannelMsg?) {
            val payload = msg?.data ?: return
            if (!uid.isNullOrBlank()) {
                listener?.onDataChannelMessage(uid, payload)
            }
        }
    }

    private val volumeObserver = object : AliRtcEngine.AliRtcAudioVolumeObserver() {
        override fun onAudioVolume(speakers: MutableList<AliRtcEngine.AliRtcAudioVolume>?, totalVolume: Int) {
            if (speakers.isNullOrEmpty()) return
            var localSpeaking = false
            val remoteSpeaking = mutableSetOf<String>()
            for (item in speakers) {
                val active = item.mSpeechstate == 1 || item.mVolume > 20
                if (!active) continue
                when (item.mUserId) {
                    "0" -> localSpeaking = true
                    "1", null, "" -> Unit
                    else -> remoteSpeaking += item.mUserId
                }
            }
            listener?.onSpeakingUsersChanged(remoteSpeaking, localSpeaking)
        }
    }
}
