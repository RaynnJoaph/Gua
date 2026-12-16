package com.gua.app

import android.Manifest
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gua.app.ui.join.JoinScreen
import com.gua.app.ui.room.RoomScreen
import com.gua.app.ui.room.RoomViewModel
import com.gua.app.ui.theme.GuaTheme

class MainActivity : ComponentActivity() {

    private val viewModel: RoomViewModel by viewModels()
    private var pendingRoomToJoin: String? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true || hasMicPermission()
        val room = pendingRoomToJoin
        pendingRoomToJoin = null
        if (micGranted && room != null) {
            viewModel.enterRoom(room)
        } else if (!micGranted) {
            Toast.makeText(this, "需要麦克风权限才能进入语音房间", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            GuaTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(state.isLandscapeFullscreen) {
                    requestedOrientation = if (state.isLandscapeFullscreen) {
                        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                }

                LaunchedEffect(state.toastMessage) {
                    val msg = state.toastMessage
                    if (!msg.isNullOrBlank()) {
                        Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                        viewModel.consumeToast()
                    }
                }

                if (state.currentRoomCode == null) {
                    JoinScreen(
                        nickname = state.profile.nickname,
                        avatarId = state.profile.avatarId,
                        joinMicEnabled = state.profile.joinMicEnabled,
                        onNicknameChange = viewModel::updateNickname,
                        onAvatarSelect = viewModel::updateAvatarId,
                        onJoinMicToggle = viewModel::updateJoinMicEnabled,
                        onEnterRoom = { roomCode -> requestPermissionsAndJoin(roomCode) }
                    )
                } else {
                    RoomScreen(
                        state = state,
                        onLeaveRoom = viewModel::leaveRoom,
                        onToggleMic = viewModel::toggleMic,
                        onToggleDeafen = viewModel::toggleDeafen,
                        onMemberClick = viewModel::watchStreamer,
                        onCloseLive = viewModel::stopWatchingLive,
                        onAttachSurface = viewModel::attachVideoSurface,
                        onSetFullscreen = viewModel::setLandscapeFullscreen,
                        onLiveVolumeChange = viewModel::setLiveVolume,
                        onToggleLiveMute = viewModel::toggleLiveMute,
                        onVoiceVolumeChange = viewModel::setVoiceVolume,
                        onToggleDanmaku = viewModel::toggleDanmaku,
                        onSendText = viewModel::sendTextMessage,
                        onPickFile = viewModel::sendFileFromUri,
                        onToggleBroadcast = viewModel::toggleMyLiveBroadcast
                    )
                }
            }
        }
    }

    private fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun requestPermissionsAndJoin(roomCode: String) {
        val needed = mutableListOf<String>()
        if (!hasMicPermission()) {
            needed += Manifest.permission.RECORD_AUDIO
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            needed += Manifest.permission.POST_NOTIFICATIONS
        }
        if (needed.isEmpty()) {
            viewModel.enterRoom(roomCode)
        } else {
            pendingRoomToJoin = roomCode
            permissionLauncher.launch(needed.toTypedArray())
        }
    }
}
