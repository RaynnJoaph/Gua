package com.gua.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gua.app.core.protocol.MessageValidator
import com.gua.app.core.protocol.TextSegment
import com.gua.app.ui.theme.GuaColors

object CustomEmojis {
    val ALL_CODES = listOf("heart", "doge", "fire", "gg")
    val KNOWN_SET = ALL_CODES.toSet()
}

@Composable
fun CustomEmojiIcon(
    code: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    when (code) {
        "gg" -> Box(
            modifier = modifier
                .size(width = size * 1.45f, height = size)
                .background(GuaColors.Accent, RoundedCornerShape(size * 0.28f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "GG",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.52f).sp
            )
        }
        else -> Canvas(modifier = modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            when (code) {
                "heart" -> {
                    val p = Path().apply {
                        moveTo(w * 0.5f, h * 0.86f)
                        cubicTo(w * 0.12f, h * 0.62f, w * 0.05f, h * 0.25f, w * 0.28f, h * 0.2f)
                        cubicTo(w * 0.42f, h * 0.18f, w * 0.48f, h * 0.28f, w * 0.5f, h * 0.34f)
                        cubicTo(w * 0.52f, h * 0.28f, w * 0.58f, h * 0.18f, w * 0.72f, h * 0.2f)
                        cubicTo(w * 0.95f, h * 0.25f, w * 0.88f, h * 0.62f, w * 0.5f, h * 0.86f)
                        close()
                    }
                    drawPath(p, Color(0xFFF43F5E))
                }
                "doge" -> {
                    drawCircle(Color(0xFFF59E0B), radius = w * 0.44f)
                    drawCircle(Color(0xFF18181B), radius = w * 0.065f, center = Offset(w * 0.36f, h * 0.42f))
                    drawCircle(Color(0xFF18181B), radius = w * 0.065f, center = Offset(w * 0.64f, h * 0.42f))
                    val smile = Path().apply {
                        moveTo(w * 0.33f, h * 0.62f)
                        quadraticTo(w * 0.5f, h * 0.74f, w * 0.67f, h * 0.62f)
                    }
                    drawPath(smile, Color(0xFF18181B), style = Stroke(width = w * 0.08f, cap = StrokeCap.Round))
                }
                "fire" -> {
                    val p = Path().apply {
                        moveTo(w * 0.54f, h * 0.1f)
                        cubicTo(w * 0.78f, h * 0.32f, w * 0.84f, h * 0.62f, w * 0.7f, h * 0.82f)
                        cubicTo(w * 0.58f, h * 0.92f, w * 0.4f, h * 0.92f, w * 0.3f, h * 0.8f)
                        cubicTo(w * 0.16f, h * 0.62f, w * 0.28f, h * 0.38f, w * 0.54f, h * 0.1f)
                        close()
                    }
                    drawPath(p, Color(0xFFFB923C))
                }
            }
        }
    }
}

/**
 * 渲染支持 ::code:: 行内自定义表情的文字；
 * 若去空格后仅含单个已知表情，在聊天流中自动放大展示。
 */
@Composable
fun EmojiRichText(
    text: String,
    color: Color = GuaColors.TextPrimary,
    fontSize: TextUnit = 14.sp,
    allowLargeSingleEmoji: Boolean = true,
    modifier: Modifier = Modifier
) {
    val singleCode = if (allowLargeSingleEmoji) {
        MessageValidator.extractSingleEmojiCode(text, CustomEmojis.KNOWN_SET)
    } else {
        null
    }
    if (singleCode != null) {
        Box(modifier = modifier.padding(top = 4.dp)) {
            CustomEmojiIcon(code = singleCode, size = 40.dp)
        }
        return
    }

    val segments = MessageValidator.parseTextSegments(text, CustomEmojis.KNOWN_SET)
    val annotated = buildAnnotatedString {
        for (seg in segments) {
            when (seg) {
                is TextSegment.Plain -> append(seg.text)
                is TextSegment.Emoji -> appendInlineContent(seg.code, "::${seg.code}::")
            }
        }
    }
    val inlineContent = CustomEmojis.ALL_CODES.associateWith { code ->
        val widthSp = if (code == "gg") (fontSize.value * 1.6f).sp else (fontSize.value * 1.2f).sp
        InlineTextContent(
            placeholder = Placeholder(
                width = widthSp,
                height = (fontSize.value * 1.2f).sp,
                placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter
            )
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CustomEmojiIcon(code = code, size = (fontSize.value * 1.1f).dp)
            }
        }
    }

    Text(
        text = annotated,
        inlineContent = inlineContent,
        color = color,
        fontSize = fontSize,
        lineHeight = (fontSize.value * 1.45f).sp,
        modifier = modifier
    )
}
