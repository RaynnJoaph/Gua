package com.gua.app.ui.room

import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.HeadsetOff
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.gua.app.core.protocol.ChatItem
import com.gua.app.core.protocol.ChatTypes
import com.gua.app.core.protocol.FileBody
import com.gua.app.core.protocol.FileKinds
import com.gua.app.core.protocol.JsonPacketCodec
import com.gua.app.core.protocol.MessageValidator
import com.gua.app.core.protocol.TextBody
import com.gua.app.core.protocol.fromJsonObject
import com.gua.app.ui.components.CustomEmojiIcon
import com.gua.app.ui.components.CustomEmojis
import com.gua.app.ui.components.EmojiRichText
import com.gua.app.ui.components.FloatingVoiceRail
import com.gua.app.ui.components.ObsStreamSheet
import com.gua.app.ui.components.PresetAvatar
import com.gua.app.ui.components.VoiceMemberUi
import com.gua.app.ui.theme.GuaColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class BottomPanel { NONE, PLUS, EMOJI }

@Composable
fun RoomScreen(
    state: GuaUiState,
    onLeaveRoom: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleDeafen: () -> Unit,
    onMemberClick: (VoiceMemberUi) -> Unit,
    onCloseLive: () -> Unit,
    onAttachSurface: (Surface?) -> Unit,
    onSetFullscreen: (Boolean) -> Unit,
    onLiveVolumeChange: (Float) -> Unit,
    onToggleLiveMute: () -> Unit,
    onVoiceVolumeChange: (Int) -> Unit,
    onToggleDanmaku: () -> Unit,
    onSendText: (String) -> Boolean,
    onPickFile: (android.net.Uri) -> Unit,
    onToggleBroadcast: () -> Unit
) {
    if (state.isLandscapeFullscreen && state.watchingStream != null) {
        LandscapeLiveOverlay(
            state = state,
            onExitFullscreen = { onSetFullscreen(false) },
            onAttachSurface = onAttachSurface,
            onMemberClick = onMemberClick,
            onToggleDanmaku = onToggleDanmaku,
            onLiveVolumeChange = onLiveVolumeChange,
            onToggleMic = onToggleMic,
            onSendText = onSendText
        )
        return
    }

    var inputText by remember { mutableStateOf("") }
    var bottomPanel by remember { mutableStateOf(BottomPanel.NONE) }
    var railCollapsed by remember { mutableStateOf(false) }
    var mixerExpanded by remember { mutableStateOf(false) }
    var showObsSheet by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onPickFile(uri)
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onPickFile(uri)
    }

    val listState = rememberLazyListState()
    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GuaColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // 顶栏：左上返回退房 + 房间号/人数（无 # 头像）+ 右侧麦克风与闭耳
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GuaColors.Surface)
                .border(width = 0.5.dp, color = GuaColors.Border)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable { onLeaveRoom() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "退出房间",
                        tint = GuaColors.TextPrimary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Text(
                    text = state.currentRoomCode.orEmpty(),
                    color = GuaColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(GuaColors.Speaking)
                    )
                    Text(
                        text = "${state.members.size}",
                        color = GuaColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeaderVoiceButton(
                    icon = if (state.micEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                    activeAlert = !state.micEnabled,
                    alertColor = GuaColors.LiveRed,
                    onClick = onToggleMic
                )
                HeaderVoiceButton(
                    icon = if (state.deafened) Icons.Rounded.HeadsetOff else Icons.Rounded.Headset,
                    activeAlert = state.deafened,
                    alertColor = GuaColors.DeafenAmber,
                    onClick = onToggleDeafen
                )
            }
        }

        // 竖屏 16:9 直播画面（仅在点击观看某位主播时展开）
        if (state.watchingStream != null) {
            PortraitLiveSection(
                hostName = state.watchingHostName,
                liveVolume = state.profile.liveVolume,
                voiceVolume = state.profile.voiceVolume,
                liveMuted = state.liveMuted,
                mixerExpanded = mixerExpanded,
                onAttachSurface = onAttachSurface,
                onToggleMixer = { mixerExpanded = !mixerExpanded },
                onLiveVolumeChange = onLiveVolumeChange,
                onVoiceVolumeChange = onVoiceVolumeChange,
                onToggleLiveMute = onToggleLiveMute,
                onEnterFullscreen = { onSetFullscreen(true) },
                onClose = {
                    mixerExpanded = false
                    onCloseLive()
                }
            )
        }

        // 中部消息区：右侧浮动语音列严格限定在本 Box 内，绝不遮挡底部输入框
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = if (railCollapsed) 44.dp else 52.dp,
                    top = 14.dp,
                    bottom = 14.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(state.messages, key = { it.id }) { item ->
                    LeftAlignedMessageRow(
                        item = item,
                        isSelf = item.uid == state.profile.uid
                    )
                }
            }

            FloatingVoiceRail(
                members = state.members,
                activeLiveStream = state.watchingStream,
                collapsed = railCollapsed,
                onToggleCollapse = { railCollapsed = !railCollapsed },
                onMemberClick = onMemberClick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 8.dp, bottom = 10.dp)
            )
        }

        // 底部输入条
        val byteLen = remember(inputText) { MessageValidator.utf8ByteLength(inputText) }
        val overLimit = byteLen > MessageValidator.MAX_TEXT_UTF8_BYTES

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GuaColors.Surface)
                .border(0.5.dp, GuaColors.Border)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(GuaColors.InputBg)
                    .border(1.dp, GuaColors.Border, RoundedCornerShape(22.dp))
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable {
                            bottomPanel = if (bottomPanel == BottomPanel.PLUS) BottomPanel.NONE else BottomPanel.PLUS
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "更多",
                        tint = GuaColors.TextSecondary,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(if (bottomPanel == BottomPanel.PLUS) 45f else 0f)
                    )
                    if (state.isBroadcastingLive) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(5.dp)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(GuaColors.LiveRed)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = "说点什么...",
                            color = Color(0xFF64748B),
                            fontSize = 14.sp
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        cursorBrush = SolidColor(GuaColors.Accent),
                        textStyle = TextStyle(
                            color = GuaColors.TextPrimary,
                            fontSize = 14.sp
                        ),
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (byteLen >= 500) {
                    Text(
                        text = "$byteLen/${MessageValidator.MAX_TEXT_UTF8_BYTES}",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = if (overLimit) GuaColors.LiveRed else GuaColors.TextSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable {
                            bottomPanel = if (bottomPanel == BottomPanel.EMOJI) BottomPanel.NONE else BottomPanel.EMOJI
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SentimentSatisfiedAlt,
                        contentDescription = "表情",
                        tint = GuaColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(GuaColors.Accent, GuaColors.AccentEnd))
                        )
                        .clickable {
                            if (inputText.isNotBlank() && !overLimit && onSendText(inputText)) {
                                inputText = ""
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "发送",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // 「+」折叠面板：图片 / 文件 / 开播
        if (bottomPanel == BottomPanel.PLUS) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GuaColors.Surface)
                    .border(0.5.dp, GuaColors.Border)
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                PlusActionTile(
                    icon = Icons.Rounded.Image,
                    tint = Color(0xFF38BDF8),
                    label = "图片",
                    showDot = false,
                    onClick = {
                        bottomPanel = BottomPanel.NONE
                        imagePicker.launch("image/*")
                    }
                )
                PlusActionTile(
                    icon = Icons.Rounded.Description,
                    tint = Color(0xFFA78BFA),
                    label = "文件",
                    showDot = false,
                    onClick = {
                        bottomPanel = BottomPanel.NONE
                        filePicker.launch("*/*")
                    }
                )
                PlusActionTile(
                    icon = Icons.Rounded.Videocam,
                    tint = Color(0xFFFB7185),
                    label = if (state.isBroadcastingLive) "直播中" else "开播",
                    showDot = state.isBroadcastingLive,
                    onClick = {
                        bottomPanel = BottomPanel.NONE
                        showObsSheet = true
                    }
                )
            }
        }

        // 表情选择面板
        if (bottomPanel == BottomPanel.EMOJI) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GuaColors.Surface)
                    .border(0.5.dp, GuaColors.Border)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CustomEmojis.ALL_CODES.forEach { code ->
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(GuaColors.Elevated)
                            .border(1.dp, GuaColors.Border, RoundedCornerShape(12.dp))
                            .clickable {
                                inputText = buildString {
                                    append(inputText)
                                    if (inputText.isNotEmpty() && !inputText.endsWith(" ")) append(" ")
                                    append("::$code::")
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        CustomEmojiIcon(code = code, size = 22.dp)
                    }
                }
            }
        }
    }

    if (showObsSheet) {
        ObsStreamSheet(
            whipUrl = state.whipPushUrl,
            isBroadcasting = state.isBroadcastingLive,
            onToggleBroadcast = onToggleBroadcast,
            onDismiss = { showObsSheet = false }
        )
    }
}

@Composable
private fun HeaderVoiceButton(
    icon: ImageVector,
    activeAlert: Boolean,
    alertColor: Color,
    onClick: () -> Unit
) {
    val bg = if (activeAlert) alertColor.copy(alpha = 0.2f) else GuaColors.Elevated
    val borderColor = if (activeAlert) alertColor.copy(alpha = 0.55f) else GuaColors.Border
    val iconTint = if (activeAlert) alertColor else GuaColors.TextPrimary

    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, borderColor, CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun PlusActionTile(
    icon: ImageVector,
    tint: Color,
    label: String,
    showDot: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(GuaColors.Elevated)
                .border(1.dp, GuaColors.Border, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
            if (showDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(GuaColors.LiveRed)
                )
            }
        }
        Text(text = label, color = Color(0xFFCBD5E1), fontSize = 12.sp)
    }
}

/**
 * 所有消息（包含自己发送的）统一左对齐渲染。
 */
@Composable
private fun LeftAlignedMessageRow(
    item: ChatItem,
    isSelf: Boolean
) {
    val timeText = remember(item.ts) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(item.ts))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        PresetAvatar(
            avatarId = item.avatar,
            size = 32.dp,
            modifier = Modifier.padding(top = 2.dp)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = item.name,
                    color = if (isSelf) GuaColors.SelfName else GuaColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = timeText,
                    color = GuaColors.TextSecondary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            when (item.type) {
                ChatTypes.TEXT -> {
                    val body = remember(item.id, item.body) {
                        runCatching {
                            JsonPacketCodec.DefaultProtocolJson.fromJsonObject<TextBody>(item.body)
                        }.getOrNull()
                    }
                    if (body != null) {
                        EmojiRichText(text = body.text)
                    }
                }
                ChatTypes.FILE -> {
                    val file = remember(item.id, item.body) {
                        runCatching {
                            JsonPacketCodec.DefaultProtocolJson.fromJsonObject<FileBody>(item.body)
                        }.getOrNull()
                    }
                    if (file != null) {
                        FileAttachmentCard(file = file)
                    }
                }
                else -> {
                    Text(
                        text = "[当前版本暂不支持此消息]",
                        color = GuaColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun FileAttachmentCard(file: FileBody) {
    if (file.kind == FileKinds.IMAGE || file.kind == FileKinds.GIF) {
        val aspect = if ((file.w ?: 0) > 0 && (file.h ?: 0) > 0) {
            (file.w!!.toFloat() / file.h!!.toFloat()).coerceIn(0.6f, 2.2f)
        } else {
            16f / 9f
        }
        AsyncImage(
            model = file.url,
            contentDescription = file.fileName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .padding(top = 4.dp)
                .widthIn(max = 220.dp)
                .fillMaxWidth()
                .aspectRatio(aspect)
                .clip(RoundedCornerShape(14.dp))
                .background(GuaColors.Surface)
                .border(1.dp, GuaColors.Border, RoundedCornerShape(14.dp))
        )
    } else {
        Row(
            modifier = Modifier
                .padding(top = 4.dp)
                .widthIn(max = 240.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(GuaColors.Surface)
                .border(1.dp, GuaColors.Border, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(GuaColors.Accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = null,
                    tint = Color(0xFF818CF8),
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.fileName,
                    color = GuaColors.TextPrimary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatFileSize(file.size),
                    color = GuaColors.TextSecondary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun PortraitLiveSection(
    hostName: String,
    liveVolume: Float,
    voiceVolume: Int,
    liveMuted: Boolean,
    mixerExpanded: Boolean,
    onAttachSurface: (Surface?) -> Unit,
    onToggleMixer: () -> Unit,
    onLiveVolumeChange: (Float) -> Unit,
    onVoiceVolumeChange: (Int) -> Unit,
    onToggleLiveMute: () -> Unit,
    onEnterFullscreen: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
        ) {
            LiveSurfaceView(
                onAttachSurface = onAttachSurface,
                modifier = Modifier.fillMaxSize()
            )

            // 顶部信息条
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(listOf(Color(0xAD000000), Color.Transparent))
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "LIVE",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(GuaColors.LiveRed)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    Text(
                        text = hostName,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(GuaColors.Glass)
                        .clickable { onClose() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "关闭画面",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // 底部控制条
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color(0xB8000000)))
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(GuaColors.Glass)
                        .clickable { onToggleMixer() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "调节音量",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(GuaColors.Glass)
                            .clickable { onToggleLiveMute() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (liveMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = "静音直播",
                            tint = if (liveMuted) GuaColors.LiveRed else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(GuaColors.Accent)
                            .clickable { onEnterFullscreen() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = "全屏",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 双轨独立音量抽屉
        if (mixerExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GuaColors.Surface)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("直播音量", color = GuaColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.width(60.dp))
                    Slider(
                        value = liveVolume,
                        onValueChange = onLiveVolumeChange,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = GuaColors.Accent, activeTrackColor = GuaColors.Accent),
                        modifier = Modifier.weight(1f)
                    )
                    Text("${(liveVolume * 100).toInt()}%", color = GuaColors.TextPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("语音音量", color = GuaColors.TextSecondary, fontSize = 12.sp, modifier = Modifier.width(60.dp))
                    Slider(
                        value = voiceVolume.toFloat(),
                        onValueChange = { onVoiceVolumeChange(it.toInt()) },
                        valueRange = 0f..200f,
                        colors = SliderDefaults.colors(thumbColor = GuaColors.Speaking, activeTrackColor = GuaColors.Speaking),
                        modifier = Modifier.weight(1f)
                    )
                    Text("$voiceVolume%", color = GuaColors.TextPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

@Composable
private fun LandscapeLiveOverlay(
    state: GuaUiState,
    onExitFullscreen: () -> Unit,
    onAttachSurface: (Surface?) -> Unit,
    onMemberClick: (VoiceMemberUi) -> Unit,
    onToggleDanmaku: () -> Unit,
    onLiveVolumeChange: (Float) -> Unit,
    onToggleMic: () -> Unit,
    onSendText: (String) -> Boolean
) {
    var quickInput by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        LiveSurfaceView(
            onAttachSurface = onAttachSurface,
            modifier = Modifier.fillMaxSize()
        )

        // 横屏弹幕层：严格仅消费 text 消息（忽略全部 file）
        if (state.danmakuEnabled) {
            val textOnly = remember(state.danmakuQueue) {
                state.danmakuQueue.filter { MessageValidator.isDanmakuEligible(it) }.takeLast(4)
            }
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 56.dp, start = 20.dp, end = 72.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                textOnly.forEach { msg ->
                    val body = runCatching {
                        JsonPacketCodec.DefaultProtocolJson.fromJsonObject<TextBody>(msg.body)
                    }.getOrNull()
                    if (body != null) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x66000000))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${msg.name}:",
                                color = Color(0xCCFFFFFF),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            EmojiRichText(
                                text = body.text,
                                color = Color.White,
                                fontSize = 13.sp,
                                allowLargeSingleEmoji = false
                            )
                        }
                    }
                }
            }
        }

        // 右侧迷你浮动头像（直接切主播视角）
        FloatingVoiceRail(
            members = state.members,
            activeLiveStream = state.watchingStream,
            collapsed = false,
            onToggleCollapse = {},
            onMemberClick = onMemberClick,
            showCollapseButton = false,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp)
        )

        // 顶部返回与主播名
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color(0xB8000000), Color.Transparent)))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(GuaColors.Glass)
                    .clickable { onExitFullscreen() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "退出全屏",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = "LIVE",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(GuaColors.LiveRed)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Text(
                text = state.watchingHostName,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        // 底部悬浮操控栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(GuaColors.Glass)
                    .clickable { onToggleDanmaku() }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    text = if (state.danmakuEnabled) "弹幕 开" else "弹幕 关",
                    color = Color.White,
                    fontSize = 12.sp
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(GuaColors.Glass)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (quickInput.isEmpty()) {
                        Text("发条弹幕...", color = Color(0x99FFFFFF), fontSize = 13.sp)
                    }
                    BasicTextField(
                        value = quickInput,
                        onValueChange = { quickInput = it },
                        singleLine = true,
                        cursorBrush = SolidColor(GuaColors.Accent),
                        textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "发送弹幕",
                    tint = Color.White,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable {
                            if (quickInput.isNotBlank() && onSendText(quickInput)) {
                                quickInput = ""
                            }
                        }
                )
            }

            Slider(
                value = state.profile.liveVolume,
                onValueChange = onLiveVolumeChange,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(thumbColor = GuaColors.Accent, activeTrackColor = GuaColors.Accent),
                modifier = Modifier.width(100.dp)
            )

            HeaderVoiceButton(
                icon = if (state.micEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                activeAlert = !state.micEnabled,
                alertColor = GuaColors.LiveRed,
                onClick = onToggleMic
            )
        }
    }
}

@Composable
private fun LiveSurfaceView(
    onAttachSurface: (Surface?) -> Unit,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            SurfaceView(ctx).apply {
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) {
                        onAttachSurface(holder.surface)
                    }

                    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

                    override fun surfaceDestroyed(holder: SurfaceHolder) {
                        onAttachSurface(null)
                    }
                })
            }
        }
    )
}

private fun formatFileSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}
