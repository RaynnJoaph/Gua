package com.gua.app.ui.room

import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import android.view.Surface
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gua.app.GuaApplication
import com.gua.app.core.protocol.ChatItem
import com.gua.app.core.protocol.ChatTypes
import com.gua.app.core.protocol.DataChannelSender
import com.gua.app.core.protocol.DcPacket
import com.gua.app.core.protocol.FileBody
import com.gua.app.core.protocol.JsonPacketCodec
import com.gua.app.core.protocol.MessageValidator
import com.gua.app.core.protocol.PacketKinds
import com.gua.app.core.protocol.PresenceData
import com.gua.app.core.protocol.RoomSyncEngine
import com.gua.app.core.protocol.SendPriority
import com.gua.app.core.protocol.TextBody
import com.gua.app.core.protocol.toJsonObject
import com.gua.app.core.signing.AliyunSigner
import com.gua.app.core.storage.LocalMessageEntity
import com.gua.app.core.storage.UserProfile
import com.gua.app.live.AliRtsLivePlayer
import com.gua.app.live.LiveStreamPlayer
import com.gua.app.rtc.AliRtcVoiceEngine
import com.gua.app.rtc.NoOpRtcVoiceEngine
import com.gua.app.rtc.RtcVoiceEngine
import com.gua.app.rtc.RtcVoiceListener
import com.gua.app.service.VoiceKeepAliveService
import com.gua.app.ui.components.VoiceMemberUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class GuaUiState(
    val profile: UserProfile = UserProfile(
        uid = "",
        nickname = "好友",
        avatarId = 3,
        joinMicEnabled = true,
        liveVolume = 0.65f,
        voiceVolume = 100
    ),
    val currentRoomCode: String? = null,
    val micEnabled: Boolean = true,
    val deafened: Boolean = false,
    val localSpeaking: Boolean = false,
    val isBroadcastingLive: Boolean = false,
    val watchingStream: String? = null,
    val watchingHostName: String = "",
    val liveMuted: Boolean = false,
    val isLandscapeFullscreen: Boolean = false,
    val danmakuEnabled: Boolean = true,
    val members: List<VoiceMemberUi> = emptyList(),
    val messages: List<ChatItem> = emptyList(),
    val danmakuQueue: List<ChatItem> = emptyList(),
    val whipPushUrl: String? = null,
    val uploadingFile: Boolean = false,
    val toastMessage: String? = null
)

class RoomViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as GuaApplication
    private val config = app.cloudConfig
    private val prefs = app.userPrefs
    private val messageDao = app.database.messageDao()
    private val ossUploader = app.ossUploader
    private val codec = JsonPacketCodec()

    private val _uiState = MutableStateFlow(GuaUiState())
    val uiState: StateFlow<GuaUiState> = _uiState.asStateFlow()

    private var rtcEngine: RtcVoiceEngine? = null
    private var livePlayer: LiveStreamPlayer? = null
    private var sender: DataChannelSender? = null
    private var syncEngine: RoomSyncEngine? = null

    private var messagesJob: Job? = null
    private var peersJob: Job? = null
    private var joinedAtMs: Long = 0L
    private var currentSurface: Surface? = null

    init {
        viewModelScope.launch {
            prefs.ensureUid()
            prefs.profileFlow.collect { profile ->
                _uiState.update { it.copy(profile = profile) }
                refreshMembersUi()
            }
        }
        VoiceKeepAliveService.onToggleMicAction = { toggleMic() }
        VoiceKeepAliveService.onLeaveRoomAction = { leaveRoom() }
    }

    fun updateNickname(name: String) {
        viewModelScope.launch { prefs.updateNickname(name) }
    }

    fun updateAvatarId(avatarId: Int) {
        viewModelScope.launch { prefs.updateAvatarId(avatarId) }
    }

    fun updateJoinMicEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.updateJoinMicEnabled(enabled) }
    }

    fun consumeToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun enterRoom(roomCode: String) {
        val cleanRoom = roomCode.trim()
        if (cleanRoom.isEmpty()) return

        viewModelScope.launch {
            val uid = prefs.ensureUid()
            val profile = _uiState.value.profile.copy(uid = uid)
            joinedAtMs = System.currentTimeMillis()

            val engine = if (config.isArtcConfigured) {
                AliRtcVoiceEngine(app)
            } else {
                NoOpRtcVoiceEngine()
            }
            rtcEngine = engine

            val dcSender = DataChannelSender(codec = codec) { bytes ->
                engine.sendDataChannelMessage(bytes)
            }
            dcSender.start(viewModelScope)
            sender = dcSender

            val sync = RoomSyncEngine(
                myUid = uid,
                sender = dcSender,
                codec = codec,
                selfPresenceProvider = {
                    val cur = _uiState.value
                    PresenceData(
                        name = cur.profile.nickname,
                        avatar = cur.profile.avatarId,
                        joinedAt = joinedAtMs,
                        liveStream = if (cur.isBroadcastingLive) uid else null
                    )
                },
                queryLocalHistory = { sinceTs, limit ->
                    messageDao.queryRecent(cleanRoom, sinceTs, limit).map { it.toChatItem() }
                },
                getLatestLocalTs = { messageDao.getLatestTimestamp(cleanRoom) },
                onChatMessageReceived = { item ->
                    messageDao.insert(LocalMessageEntity.fromChatItem(cleanRoom, item))
                    pushDanmakuIfEligible(item)
                }
            )
            syncEngine = sync

            val whipUrl = if (config.isLiveConfigured) {
                AliyunSigner.buildWhipPushUrl(
                    pushDomain = config.livePushDomain,
                    appName = config.liveAppName,
                    streamName = uid,
                    authKey = config.liveAuthKey
                )
            } else {
                null
            }

            _uiState.update {
                it.copy(
                    profile = profile,
                    currentRoomCode = cleanRoom,
                    micEnabled = profile.joinMicEnabled,
                    deafened = false,
                    localSpeaking = false,
                    isBroadcastingLive = false,
                    watchingStream = null,
                    watchingHostName = "",
                    isLandscapeFullscreen = false,
                    whipPushUrl = whipUrl,
                    danmakuQueue = emptyList()
                )
            }

            observeRoomMessages(cleanRoom)
            observePeers(sync)

            val base64Token = if (config.isArtcConfigured) {
                AliyunSigner.createArtcBase64Token(
                    appId = config.artcAppId,
                    appKey = config.artcAppKey,
                    channelId = cleanRoom,
                    userId = uid
                )
            } else {
                ""
            }

            VoiceKeepAliveService.startOrUpdate(
                context = app,
                roomCode = cleanRoom,
                micMuted = !profile.joinMicEnabled
            )

            engine.joinRoom(
                base64Token = base64Token,
                displayName = profile.nickname,
                initialMicEnabled = profile.joinMicEnabled,
                initialVoiceVolume = profile.voiceVolume,
                listener = object : RtcVoiceListener {
                    override fun onJoinResult(success: Boolean, errorMessage: String?) {
                        if (success) {
                            sync.start(viewModelScope)
                        } else if (errorMessage != null) {
                            _uiState.update { it.copy(toastMessage = errorMessage) }
                        }
                    }

                    override fun onDataChannelMessage(uid: String, data: ByteArray) {
                        viewModelScope.launch {
                            sync.handleIncomingBytes(data)
                        }
                    }

                    override fun onRemoteUserOffline(uid: String) {
                        sync.onRemoteUserOffline(uid)
                    }

                    override fun onSpeakingUsersChanged(speakingUids: Set<String>, localSpeaking: Boolean) {
                        sync.updateSpeakingStates(speakingUids)
                        _uiState.update { it.copy(localSpeaking = localSpeaking) }
                        refreshMembersUi()
                    }
                }
            )
            refreshMembersUi()
        }
    }

    fun leaveRoom() {
        stopWatchingLive()
        syncEngine?.stop()
        syncEngine = null
        sender?.stop()
        sender = null
        rtcEngine?.leaveRoom()
        rtcEngine?.release()
        rtcEngine = null
        livePlayer?.release()
        livePlayer = null
        messagesJob?.cancel()
        peersJob?.cancel()
        VoiceKeepAliveService.stop(app)

        _uiState.update {
            it.copy(
                currentRoomCode = null,
                isBroadcastingLive = false,
                watchingStream = null,
                watchingHostName = "",
                isLandscapeFullscreen = false,
                members = emptyList(),
                messages = emptyList(),
                danmakuQueue = emptyList()
            )
        }
    }

    fun toggleMic() {
        val nextEnabled = !_uiState.value.micEnabled
        _uiState.update { it.copy(micEnabled = nextEnabled) }
        rtcEngine?.setMicMuted(!nextEnabled)
        _uiState.value.currentRoomCode?.let { room ->
            VoiceKeepAliveService.startOrUpdate(app, room, micMuted = !nextEnabled)
        }
        refreshMembersUi()
    }

    fun toggleDeafen() {
        val nextDeafened = !_uiState.value.deafened
        _uiState.update { it.copy(deafened = nextDeafened) }
        rtcEngine?.setDeafened(nextDeafened)
    }

    fun toggleMyLiveBroadcast() {
        val next = !_uiState.value.isBroadcastingLive
        val uid = _uiState.value.profile.uid
        val refreshedWhip = if (config.isLiveConfigured && uid.isNotBlank()) {
            AliyunSigner.buildWhipPushUrl(
                pushDomain = config.livePushDomain,
                appName = config.liveAppName,
                streamName = uid,
                authKey = config.liveAuthKey
            )
        } else {
            _uiState.value.whipPushUrl
        }
        _uiState.update {
            it.copy(
                isBroadcastingLive = next,
                whipPushUrl = refreshedWhip
            )
        }
        refreshMembersUi()
    }

    fun watchStreamer(member: VoiceMemberUi) {
        val stream = member.liveStream ?: return
        _uiState.update {
            it.copy(
                watchingStream = stream,
                watchingHostName = member.name
            )
        }
        startLivePlayback(stream)
    }

    fun stopWatchingLive() {
        livePlayer?.stop()
        _uiState.update {
            it.copy(
                watchingStream = null,
                watchingHostName = "",
                isLandscapeFullscreen = false
            )
        }
    }

    fun attachVideoSurface(surface: Surface?) {
        currentSurface = surface
        livePlayer?.attachSurface(surface)
    }

    fun setLandscapeFullscreen(fullscreen: Boolean) {
        _uiState.update { it.copy(isLandscapeFullscreen = fullscreen) }
    }

    fun toggleDanmaku() {
        _uiState.update { it.copy(danmakuEnabled = !it.danmakuEnabled) }
    }

    fun setLiveVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _uiState.update {
            it.copy(
                profile = it.profile.copy(liveVolume = clamped),
                liveMuted = clamped == 0f
            )
        }
        livePlayer?.setVolume(clamped)
        livePlayer?.setMuted(clamped == 0f)
        viewModelScope.launch { prefs.updateLiveVolume(clamped) }
    }

    fun toggleLiveMute() {
        val nextMuted = !_uiState.value.liveMuted
        _uiState.update { it.copy(liveMuted = nextMuted) }
        livePlayer?.setMuted(nextMuted)
    }

    fun setVoiceVolume(volume: Int) {
        val clamped = volume.coerceIn(0, 200)
        _uiState.update { it.copy(profile = it.profile.copy(voiceVolume = clamped)) }
        rtcEngine?.setPlayoutVolume(clamped)
        viewModelScope.launch { prefs.updateVoiceVolume(clamped) }
    }

    fun sendTextMessage(rawText: String): Boolean {
        val roomCode = _uiState.value.currentRoomCode ?: return false
        val trimmed = rawText.trim()
        if (!MessageValidator.isTextWithinLimit(trimmed)) {
            _uiState.update { it.copy(toastMessage = "消息过长，请精简后再发送") }
            return false
        }

        val profile = _uiState.value.profile
        val now = System.currentTimeMillis()
        val item = ChatItem(
            id = UUID.randomUUID().toString(),
            uid = profile.uid,
            ts = now,
            name = profile.nickname,
            avatar = profile.avatarId,
            type = ChatTypes.TEXT,
            body = codec.json.toJsonObject(TextBody(trimmed))
        )

        val packet = DcPacket(
            v = 1,
            k = PacketKinds.CHAT,
            uid = profile.uid,
            ts = now,
            d = codec.json.toJsonObject(item)
        )
        val queued = sender?.enqueue(packet, SendPriority.HIGH) ?: false
        if (!queued) {
            _uiState.update { it.copy(toastMessage = "消息超出单包上限") }
            return false
        }

        viewModelScope.launch {
            messageDao.insert(LocalMessageEntity.fromChatItem(roomCode, item))
            pushDanmakuIfEligible(item)
        }
        return true
    }

    fun sendFileFromUri(uri: Uri) {
        val roomCode = _uiState.value.currentRoomCode ?: return
        if (!config.isOssConfigured) {
            _uiState.update { it.copy(toastMessage = "当前构建未配置图片与文件上传") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(uploadingFile = true) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val cr = app.contentResolver
                    val mime = cr.getType(uri)
                    val fileName = queryDisplayName(cr, uri) ?: "file_${System.currentTimeMillis()}"
                    val bytes = cr.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("无法读取所选文件")
                    ossUploader.uploadBytes(bytes = bytes, fileName = fileName, mimeType = mime)
                        .getOrThrow()
                }
            }
            _uiState.update { it.copy(uploadingFile = false) }

            result.onSuccess { fileBody ->
                broadcastFileMessage(roomCode, fileBody)
            }.onFailure { err ->
                _uiState.update { it.copy(toastMessage = err.message ?: "发送失败") }
            }
        }
    }

    private suspend fun broadcastFileMessage(roomCode: String, fileBody: FileBody) {
        val profile = _uiState.value.profile
        val now = System.currentTimeMillis()
        val item = ChatItem(
            id = UUID.randomUUID().toString(),
            uid = profile.uid,
            ts = now,
            name = profile.nickname,
            avatar = profile.avatarId,
            type = ChatTypes.FILE,
            body = codec.json.toJsonObject(fileBody)
        )
        val packet = DcPacket(
            v = 1,
            k = PacketKinds.CHAT,
            uid = profile.uid,
            ts = now,
            d = codec.json.toJsonObject(item)
        )
        sender?.enqueue(packet, SendPriority.HIGH)
        messageDao.insert(LocalMessageEntity.fromChatItem(roomCode, item))
    }

    private fun startLivePlayback(streamName: String) {
        if (!config.isLiveConfigured) {
            _uiState.update { it.copy(toastMessage = "当前构建未配置直播拉流域名") }
            return
        }
        val player = livePlayer ?: AliRtsLivePlayer(app).also {
            livePlayer = it
            it.attachSurface(currentSurface)
        }
        val playUrl = AliyunSigner.buildRtsPlayUrl(
            playDomain = config.livePlayDomain,
            appName = config.liveAppName,
            streamName = streamName,
            authKey = config.liveAuthKey
        )
        player.start(
            url = playUrl,
            volume = _uiState.value.profile.liveVolume,
            muted = _uiState.value.liveMuted
        )
    }

    private fun observeRoomMessages(roomCode: String) {
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            messageDao.observeMessages(roomCode).collect { entities ->
                val items = entities.map { it.toChatItem() }
                _uiState.update { it.copy(messages = items) }
            }
        }
    }

    private fun observePeers(sync: RoomSyncEngine) {
        peersJob?.cancel()
        peersJob = viewModelScope.launch {
            sync.peers.collect {
                refreshMembersUi()
            }
        }
    }

    private fun refreshMembersUi() {
        val state = _uiState.value
        if (state.currentRoomCode == null) return
        val self = VoiceMemberUi(
            uid = state.profile.uid,
            name = state.profile.nickname,
            avatarId = state.profile.avatarId,
            isSelf = true,
            isSpeaking = state.localSpeaking,
            isMuted = !state.micEnabled,
            liveStream = if (state.isBroadcastingLive) state.profile.uid else null
        )
        val remotes = syncEngine?.peers?.value?.values
            ?.sortedBy { it.joinedAt }
            ?.map { peer ->
                VoiceMemberUi(
                    uid = peer.uid,
                    name = peer.name,
                    avatarId = peer.avatar,
                    isSelf = false,
                    isSpeaking = peer.speaking,
                    isMuted = false,
                    liveStream = peer.liveStream
                )
            }.orEmpty()
        _uiState.update { it.copy(members = listOf(self) + remotes) }
    }

    private fun pushDanmakuIfEligible(item: ChatItem) {
        if (!MessageValidator.isDanmakuEligible(item)) return
        _uiState.update { cur ->
            val updated = (cur.danmakuQueue + item).takeLast(12)
            cur.copy(danmakuQueue = updated)
        }
    }

    private fun queryDisplayName(cr: ContentResolver, uri: Uri): String? =
        cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }

    override fun onCleared() {
        leaveRoom()
        super.onCleared()
    }
}
