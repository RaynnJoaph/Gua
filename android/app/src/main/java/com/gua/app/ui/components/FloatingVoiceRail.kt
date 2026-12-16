package com.gua.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gua.app.ui.theme.GuaColors

data class VoiceMemberUi(
    val uid: String,
    val name: String,
    val avatarId: Int,
    val isSelf: Boolean,
    val isSpeaking: Boolean,
    val isMuted: Boolean,
    val liveStream: String?
)

/**
 * 右侧紧凑浮动语音成员纵列：
 * - 28dp 小头像，严格限定在消息列表区域内，绝不遮挡底部输入框
 * - 带直播红标头像点击即拉流/切换主播视角
 * - 支持一键折叠/展开
 */
@Composable
fun FloatingVoiceRail(
    members: List<VoiceMemberUi>,
    activeLiveStream: String?,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
    onMemberClick: (VoiceMemberUi) -> Unit,
    modifier: Modifier = Modifier,
    showCollapseButton: Boolean = true
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(GuaColors.Glass)
            .border(1.dp, GuaColors.Border, RoundedCornerShape(24.dp))
            .padding(horizontal = 5.dp, vertical = 7.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (collapsed) {
            Text(
                text = "${members.size}",
                color = GuaColors.Speaking,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        } else {
            members.forEach { member ->
                val isWatching = member.liveStream != null && member.liveStream == activeLiveStream
                val ringColor = when {
                    isWatching -> GuaColors.LiveRed
                    member.isSpeaking && !member.isMuted -> GuaColors.Speaking
                    else -> Color(0x26FFFFFF)
                }
                val ringWidth = if (isWatching || (member.isSpeaking && !member.isMuted)) 2.dp else 1.dp

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clickable { onMemberClick(member) },
                    contentAlignment = Alignment.Center
                ) {
                    PresetAvatar(
                        avatarId = member.avatarId,
                        size = 28.dp,
                        modifier = Modifier.border(ringWidth, ringColor, CircleShape)
                    )

                    if (member.liveStream != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(GuaColors.LiveRed)
                                .border(1.5.dp, GuaColors.Surface, CircleShape)
                        )
                    }

                    if (member.isMuted) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(GuaColors.Background)
                                .border(1.dp, GuaColors.Border, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MicOff,
                                contentDescription = null,
                                tint = GuaColors.LiveRed,
                                modifier = Modifier.size(8.dp)
                            )
                        }
                    }
                }
            }
        }

        if (showCollapseButton) {
            Box(
                modifier = Modifier
                    .size(width = 24.dp, height = 18.dp)
                    .clip(CircleShape)
                    .background(Color(0x12FFFFFF))
                    .clickable { onToggleCollapse() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (collapsed) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                    contentDescription = null,
                    tint = GuaColors.TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}
