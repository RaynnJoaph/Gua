package com.gua.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 8 套固定预设卡通头像（编号 0..7，与 shared/avatars/manifest.json 严格对应）。
 */
@Composable
fun PresetAvatar(
    avatarId: Int,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val safeId = avatarId.coerceIn(0, 7)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            when (safeId) {
                0 -> drawOrangeCat()
                1 -> drawShiba()
                2 -> drawCoolFrog()
                3 -> drawGamerBear()
                4 -> drawAstronaut()
                5 -> drawPenguin()
                6 -> drawGhost()
                7 -> drawFox()
            }
        }
    }
}

private fun DrawScope.s(v: Float): Float = (v / 64f) * size.minDimension

private fun DrawScope.drawOrangeCat() {
    drawRect(Color(0xFFFFEDD5))
    val leftEar = Path().apply {
        moveTo(s(14f), s(26f)); lineTo(s(18f), s(10f)); lineTo(s(29f), s(20f)); close()
    }
    val rightEar = Path().apply {
        moveTo(s(50f), s(26f)); lineTo(s(46f), s(10f)); lineTo(s(35f), s(20f)); close()
    }
    drawPath(leftEar, Color(0xFFF97316))
    drawPath(rightEar, Color(0xFFF97316))
    drawCircle(Color(0xFFFB923C), radius = s(20f), center = Offset(s(32f), s(36f)))
    drawOval(Color(0xFFFFF7ED), topLeft = Offset(s(21f), s(35f)), size = Size(s(22f), s(16f)))
    drawCircle(Color(0xFF1E1B4B), radius = s(3.2f), center = Offset(s(24f), s(34f)))
    drawCircle(Color(0xFF1E1B4B), radius = s(3.2f), center = Offset(s(40f), s(34f)))
    drawCircle(Color.White, radius = s(1.1f), center = Offset(s(25f), s(33f)))
    drawCircle(Color.White, radius = s(1.1f), center = Offset(s(41f), s(33f)))
    val nose = Path().apply {
        moveTo(s(30f), s(39f)); lineTo(s(34f), s(39f)); lineTo(s(32f), s(42f)); close()
    }
    drawPath(nose, Color(0xFFF43F5E))
    drawOval(Color(0xB3FDA4AF), topLeft = Offset(s(16f), s(38f)), size = Size(s(6f), s(3.6f)))
    drawOval(Color(0xB3FDA4AF), topLeft = Offset(s(42f), s(38f)), size = Size(s(6f), s(3.6f)))
}

private fun DrawScope.drawShiba() {
    drawRect(Color(0xFFFEF9C3))
    val lEar = Path().apply {
        moveTo(s(13f), s(27f)); lineTo(s(16f), s(11f)); lineTo(s(28f), s(20f)); close()
    }
    val rEar = Path().apply {
        moveTo(s(51f), s(27f)); lineTo(s(48f), s(11f)); lineTo(s(36f), s(20f)); close()
    }
    drawPath(lEar, Color(0xFFD97706))
    drawPath(rEar, Color(0xFFD97706))
    drawCircle(Color(0xFFF59E0B), radius = s(20f), center = Offset(s(32f), s(36f)))
    drawOval(Color(0xFFFFFBEB), topLeft = Offset(s(14f), s(33f)), size = Size(s(36f), s(23f)))
    drawOval(Color(0xFFFEF3C7), topLeft = Offset(s(21f), s(25f)), size = Size(s(6.4f), s(3.6f)))
    drawOval(Color(0xFFFEF3C7), topLeft = Offset(s(36.6f), s(25f)), size = Size(s(6.4f), s(3.6f)))
    drawCircle(Color(0xFF1F2937), radius = s(3f), center = Offset(s(24f), s(34f)))
    drawCircle(Color(0xFF1F2937), radius = s(3f), center = Offset(s(40f), s(34f)))
    drawCircle(Color.White, radius = s(1f), center = Offset(s(25f), s(33f)))
    drawCircle(Color.White, radius = s(1f), center = Offset(s(41f), s(33f)))
    drawOval(Color(0xFF1F2937), topLeft = Offset(s(28.8f), s(38f)), size = Size(s(6.4f), s(4.4f)))
}

private fun DrawScope.drawCoolFrog() {
    drawRect(Color(0xFFDCFCE7))
    drawCircle(Color(0xFF22C55E), radius = s(8f), center = Offset(s(21f), s(22f)))
    drawCircle(Color(0xFF22C55E), radius = s(8f), center = Offset(s(43f), s(22f)))
    drawOval(Color(0xFF22C55E), topLeft = Offset(s(10f), s(22f)), size = Size(s(44f), s(34f)))
    drawOval(Color(0xFFBBF7D0), topLeft = Offset(s(18f), s(35f)), size = Size(s(28f), s(18f)))
    drawRoundRect(
        Color(0xFF0F172A),
        topLeft = Offset(s(13f), s(22f)),
        size = Size(s(17f), s(10f)),
        cornerRadius = CornerRadius(s(4f), s(4f))
    )
    drawRoundRect(
        Color(0xFF0F172A),
        topLeft = Offset(s(34f), s(22f)),
        size = Size(s(17f), s(10f)),
        cornerRadius = CornerRadius(s(4f), s(4f))
    )
    drawLine(Color(0xFF0F172A), Offset(s(30f), s(26f)), Offset(s(34f), s(26f)), strokeWidth = s(3f))
    drawLine(Color(0xB338BDF8), Offset(s(16f), s(25f)), Offset(s(21f), s(29f)), strokeWidth = s(1.6f), cap = StrokeCap.Round)
    drawLine(Color(0xB338BDF8), Offset(s(37f), s(25f)), Offset(s(42f), s(29f)), strokeWidth = s(1.6f), cap = StrokeCap.Round)
}

private fun DrawScope.drawGamerBear() {
    drawRect(Color(0xFFF3E8FF))
    drawArc(
        color = Color(0xFF6366F1),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(s(12f), s(15f)),
        size = Size(s(40f), s(40f)),
        style = Stroke(width = s(5f))
    )
    drawCircle(Color(0xFF92400E), radius = s(7f), center = Offset(s(19f), s(21f)))
    drawCircle(Color(0xFF92400E), radius = s(7f), center = Offset(s(45f), s(21f)))
    drawCircle(Color(0xFFB45309), radius = s(19f), center = Offset(s(32f), s(36f)))
    drawRoundRect(Color(0xFF4F46E5), Offset(s(8f), s(29f)), Size(s(7f), s(14f)), CornerRadius(s(3.5f)))
    drawRoundRect(Color(0xFF4F46E5), Offset(s(49f), s(29f)), Size(s(7f), s(14f)), CornerRadius(s(3.5f)))
    drawOval(Color(0xFFFDE68A), Offset(s(23f), s(35f)), Size(s(18f), s(14f)))
    drawCircle(Color(0xFF1C1917), radius = s(3f), center = Offset(s(24f), s(33f)))
    drawCircle(Color(0xFF1C1917), radius = s(3f), center = Offset(s(40f), s(33f)))
    drawCircle(Color.White, radius = s(1f), center = Offset(s(25f), s(32f)))
    drawCircle(Color.White, radius = s(1f), center = Offset(s(41f), s(32f)))
    drawOval(Color(0xFF1C1917), Offset(s(29f), s(37f)), Size(s(6f), s(4f)))
}

private fun DrawScope.drawAstronaut() {
    drawRect(Color(0xFF1E1B4B))
    drawCircle(Color(0xCCFFFFFF), s(1.5f), Offset(s(12f), s(12f)))
    drawCircle(Color(0xFF93C5FD), s(1.2f), Offset(s(52f), s(16f)))
    drawCircle(Color(0xFFE2E8F0), radius = s(20f), center = Offset(s(32f), s(34f)))
    drawRoundRect(Color(0xFF0F172A), Offset(s(17f), s(22f)), Size(s(30f), s(21f)), CornerRadius(s(10f)))
    drawCircle(Color(0xFF38BDF8), radius = s(2.5f), center = Offset(s(26f), s(33f)))
    drawCircle(Color(0xFF38BDF8), radius = s(2.5f), center = Offset(s(38f), s(33f)))
    drawRoundRect(Color(0xFFCBD5E1), Offset(s(20f), s(51f)), Size(s(24f), s(10f)), CornerRadius(s(5f)))
    drawRoundRect(Color(0xFFF97316), Offset(s(28f), s(53f)), Size(s(8f), s(4f)), CornerRadius(s(1.5f)))
}

private fun DrawScope.drawPenguin() {
    drawRect(Color(0xFFE0F2FE))
    drawOval(Color(0xFF1E293B), Offset(s(12f), s(16f)), Size(s(40f), s(44f)))
    drawOval(Color.White, Offset(s(18f), s(28f)), Size(s(28f), s(30f)))
    drawCircle(Color.White, radius = s(6f), center = Offset(s(25f), s(31f)))
    drawCircle(Color.White, radius = s(6f), center = Offset(s(39f), s(31f)))
    drawCircle(Color(0xFF0F172A), radius = s(2.8f), center = Offset(s(26f), s(31f)))
    drawCircle(Color(0xFF0F172A), radius = s(2.8f), center = Offset(s(38f), s(31f)))
    drawCircle(Color.White, radius = s(1f), center = Offset(s(27f), s(30f)))
    drawCircle(Color.White, radius = s(1f), center = Offset(s(39f), s(30f)))
    val beak = Path().apply {
        moveTo(s(27f), s(36f)); lineTo(s(37f), s(36f)); lineTo(s(32f), s(42f)); close()
    }
    drawPath(beak, Color(0xFFF59E0B))
    drawOval(Color(0xBFFDA4AF), Offset(s(16f), s(35.2f)), Size(s(6f), s(3.6f)))
    drawOval(Color(0xBFFDA4AF), Offset(s(42f), s(35.2f)), Size(s(6f), s(3.6f)))
}

private fun DrawScope.drawGhost() {
    drawRect(Color(0xFF312E81))
    val body = Path().apply {
        moveTo(s(16f), s(52f))
        lineTo(s(16f), s(30f))
        cubicTo(s(16f), s(14f), s(48f), s(14f), s(48f), s(30f))
        lineTo(s(48f), s(52f))
        lineTo(s(42f), s(47f))
        lineTo(s(37f), s(52f))
        lineTo(s(32f), s(47f))
        lineTo(s(27f), s(52f))
        lineTo(s(22f), s(47f))
        close()
    }
    drawPath(body, Color(0xFFF8FAFC))
    drawCircle(Color(0xFF1E1B4B), radius = s(3.2f), center = Offset(s(26f), s(31f)))
    drawCircle(Color(0xFF1E1B4B), radius = s(3.2f), center = Offset(s(38f), s(31f)))
    drawCircle(Color.White, radius = s(1.1f), center = Offset(s(27f), s(30f)))
    drawCircle(Color.White, radius = s(1.1f), center = Offset(s(39f), s(30f)))
    drawOval(Color(0xFFF43F5E), Offset(s(28.8f), s(35.5f)), Size(s(6.4f), s(5f)))
}

private fun DrawScope.drawFox() {
    drawRect(Color(0xFFFFE4E6))
    val lEar = Path().apply {
        moveTo(s(12f), s(30f)); lineTo(s(16f), s(9f)); lineTo(s(30f), s(22f)); close()
    }
    val rEar = Path().apply {
        moveTo(s(52f), s(30f)); lineTo(s(48f), s(9f)); lineTo(s(34f), s(22f)); close()
    }
    drawPath(lEar, Color(0xFFF43F5E))
    drawPath(rEar, Color(0xFFF43F5E))
    drawOval(Color(0xFFFB7185), Offset(s(11f), s(21f)), Size(s(42f), s(34f)))
    drawOval(Color(0xFFFFF1F2), Offset(s(15f), s(36f)), Size(s(34f), s(19f)))
    drawCircle(Color(0xFF1F2937), radius = s(3f), center = Offset(s(24f), s(35f)))
    drawCircle(Color(0xFF1F2937), radius = s(3f), center = Offset(s(40f), s(35f)))
    drawCircle(Color.White, radius = s(1f), center = Offset(s(25f), s(34f)))
    drawCircle(Color.White, radius = s(1f), center = Offset(s(41f), s(34f)))
    val nose = Path().apply {
        moveTo(s(30f), s(41f)); lineTo(s(34f), s(41f)); lineTo(s(32f), s(44f)); close()
    }
    drawPath(nose, Color(0xFF1F2937))
}
