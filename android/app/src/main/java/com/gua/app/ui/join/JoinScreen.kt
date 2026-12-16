package com.gua.app.ui.join

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gua.app.ui.components.PresetAvatar
import com.gua.app.ui.theme.GuaColors
import kotlin.random.Random

/**
 * 极简首屏：仅含 8 套固定预设头像、昵称、空白临时房间号（不记历史）、进房默认开麦开关与「进入房间」按钮。
 */
@Composable
fun JoinScreen(
    nickname: String,
    avatarId: Int,
    joinMicEnabled: Boolean,
    onNicknameChange: (String) -> Unit,
    onAvatarSelect: (Int) -> Unit,
    onJoinMicToggle: (Boolean) -> Unit,
    onEnterRoom: (roomCode: String) -> Unit
) {
    var roomCode by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(GuaColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // 选中头像预览 + 品牌名
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PresetAvatar(
                    avatarId = avatarId,
                    size = 84.dp,
                    modifier = Modifier.border(3.dp, GuaColors.Accent, CircleShape)
                )
                Text(
                    text = "Gua",
                    color = GuaColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // 8 套本地预设头像 + 昵称输入卡片
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(GuaColors.Surface)
                    .border(1.dp, GuaColors.Border, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (row in 0..1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            for (col in 0..3) {
                                val id = row * 4 + col
                                val selected = id == avatarId
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .then(
                                            if (selected) {
                                                Modifier.border(2.5.dp, Color.White, CircleShape)
                                            } else {
                                                Modifier.alpha(0.62f)
                                            }
                                        )
                                        .clickable { onAvatarSelect(id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    PresetAvatar(avatarId = id, size = 46.dp)
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GuaColors.InputBg)
                        .border(1.dp, GuaColors.Border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (nickname.isEmpty()) {
                        Text(
                            text = "你的昵称",
                            color = GuaColors.TextSecondary,
                            fontSize = 15.sp
                        )
                    }
                    BasicTextField(
                        value = nickname,
                        onValueChange = { if (it.length <= 16) onNicknameChange(it) },
                        singleLine = true,
                        cursorBrush = SolidColor(GuaColors.Accent),
                        textStyle = TextStyle(
                            color = GuaColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 空白临时房间号 + 进房默认开麦
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(GuaColors.Surface)
                    .border(1.dp, GuaColors.Border, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(GuaColors.InputBg)
                        .border(1.dp, GuaColors.Border, RoundedCornerShape(14.dp))
                        .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (roomCode.isEmpty()) {
                            Text(
                                text = "输入房间号",
                                color = GuaColors.TextSecondary,
                                fontSize = 15.sp
                            )
                        }
                        BasicTextField(
                            value = roomCode,
                            onValueChange = { input ->
                                val filtered = input.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
                                if (filtered.length <= 32) roomCode = filtered
                            },
                            singleLine = true,
                            cursorBrush = SolidColor(GuaColors.Accent),
                            textStyle = TextStyle(
                                color = GuaColors.TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x0FFFFFFF))
                            .clickable {
                                roomCode = Random.nextInt(1000, 10000).toString()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Casino,
                            contentDescription = "随机房间号",
                            tint = Color(0xFFA5B4FC),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "进房开启麦克风",
                        color = Color(0xFFCBD5E1),
                        fontSize = 13.sp
                    )
                    Switch(
                        checked = joinMicEnabled,
                        onCheckedChange = onJoinMicToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = GuaColors.Accent,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Color(0xFF334155)
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // 主进房按钮
        Button(
            onClick = {
                val targetRoom = roomCode.trim().ifBlank {
                    Random.nextInt(1000, 10000).toString().also { roomCode = it }
                }
                onEnterRoom(targetRoom)
            },
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(listOf(GuaColors.Accent, GuaColors.AccentEnd))
                )
        ) {
            Text(
                text = "进入房间",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
