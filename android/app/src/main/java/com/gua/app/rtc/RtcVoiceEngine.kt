package com.gua.app.rtc

interface RtcVoiceListener {
    fun onJoinResult(success: Boolean, errorMessage: String? = null)
    fun onDataChannelMessage(uid: String, data: ByteArray)
    fun onRemoteUserOffline(uid: String)
    fun onSpeakingUsersChanged(speakingUids: Set<String>, localSpeaking: Boolean)
}

interface RtcVoiceEngine {
    fun joinRoom(
        base64Token: String,
        displayName: String,
        initialMicEnabled: Boolean,
        initialVoiceVolume: Int,
        listener: RtcVoiceListener
    )

    fun leaveRoom()
    fun setMicMuted(muted: Boolean)
    fun setDeafened(deafened: Boolean)
    fun setPlayoutVolume(volume: Int)
    fun sendDataChannelMessage(bytes: ByteArray): Boolean
    fun release()
}

/**
 * 未填阿里云密钥时的本地离线演示实现，保证工程开箱即可运行 UI 与本地存储测试。
 */
class NoOpRtcVoiceEngine : RtcVoiceEngine {
    override fun joinRoom(
        base64Token: String,
        displayName: String,
        initialMicEnabled: Boolean,
        initialVoiceVolume: Int,
        listener: RtcVoiceListener
    ) {
        listener.onJoinResult(true, null)
    }

    override fun leaveRoom() = Unit
    override fun setMicMuted(muted: Boolean) = Unit
    override fun setDeafened(deafened: Boolean) = Unit
    override fun setPlayoutVolume(volume: Int) = Unit
    override fun sendDataChannelMessage(bytes: ByteArray): Boolean = true
    override fun release() = Unit
}
