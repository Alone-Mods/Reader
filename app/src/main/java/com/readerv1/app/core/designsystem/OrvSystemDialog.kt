package com.readerv1.app.core.designsystem

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * ORV-inspired [System] holographic error/alert window.
 * Formats messages in bracketed system style, e.g. "[ No internet connection... ]".
 */
@Composable
fun OrvSystemDialog(
    message: String,
    subtitle: String? = null,
    primaryActionLabel: String? = "RETRY",
    onPrimaryAction: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val config = LocalGlassConfig.current
    val useBlue = config.useOrvBlueSystemDialogs

    val bgTop = if (useBlue) ReaderColors.OrvSystemBlue.copy(alpha = 0.88f) else Color(0xEB0D0D12)
    val bgBottom = if (useBlue) ReaderColors.OrvSystemBlueDeep.copy(alpha = 0.94f) else Color(0xF2050508)
    val borderGlow = if (useBlue) ReaderColors.OrvSystemBlueGlow else ReaderColors.GlowWhite
    val formattedMessage = formatBracketedSystemMessage(message)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Holographic chamfered frame drawn natively on Canvas
            Canvas(
                modifier = Modifier
                    .matchParentSize()
            ) {
                val chamfer = 18.dp.toPx()
                val w = size.width
                val h = size.height

                val outerPath = Path().apply {
                    moveTo(chamfer, 0f)
                    lineTo(w - 6.dp.toPx(), 0f)
                    lineTo(w, 6.dp.toPx())
                    lineTo(w, h - chamfer)
                    lineTo(w - chamfer, h)
                    lineTo(6.dp.toPx(), h)
                    lineTo(0f, h - 6.dp.toPx())
                    lineTo(0f, chamfer)
                    close()
                }

                // Translucent system window fill
                drawPath(
                    path = outerPath,
                    brush = Brush.verticalGradient(colors = listOf(bgTop, bgBottom)),
                )

                // Outer glow stroke
                drawPath(
                    path = outerPath,
                    color = borderGlow.copy(alpha = 0.35f),
                    style = Stroke(width = 4.dp.toPx()),
                )

                // Crisp primary border
                drawPath(
                    path = outerPath,
                    color = borderGlow.copy(alpha = 0.92f),
                    style = Stroke(width = 1.5.dp.toPx()),
                )

                // Inner inset border
                val inset = 5.dp.toPx()
                val innerChamfer = 14.dp.toPx()
                val innerPath = Path().apply {
                    moveTo(inset + innerChamfer, inset)
                    lineTo(w - inset, inset)
                    lineTo(w - inset, h - inset - innerChamfer)
                    lineTo(w - inset - innerChamfer, h - inset)
                    lineTo(inset, h - inset)
                    lineTo(inset, inset + innerChamfer)
                    close()
                }
                drawPath(
                    path = innerPath,
                    color = borderGlow.copy(alpha = 0.45f),
                    style = Stroke(width = 0.8.dp.toPx()),
                )

                // Left vertical status rail + node marker
                val railX = 14.dp.toPx()
                drawLine(
                    color = borderGlow.copy(alpha = 0.4f),
                    start = Offset(railX, 18.dp.toPx()),
                    end = Offset(railX, h - 18.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
                drawRect(
                    color = borderGlow.copy(alpha = 0.85f),
                    topLeft = Offset(railX - 2.dp.toPx(), 26.dp.toPx()),
                    size = Size(4.dp.toPx(), 8.dp.toPx()),
                )

                // Subtle pixel glitch accents along edges
                drawRect(
                    color = borderGlow.copy(alpha = 0.25f),
                    topLeft = Offset(16.dp.toPx(), -3.dp.toPx()),
                    size = Size(14.dp.toPx(), 5.dp.toPx()),
                )
                drawRect(
                    color = borderGlow.copy(alpha = 0.22f),
                    topLeft = Offset(w - 34.dp.toPx(), h - 2.dp.toPx()),
                    size = Size(18.dp.toPx(), 4.dp.toPx()),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top-right [ - ] [ □ ] [ x ] window controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SystemWindowGlyph(glyph = "−", borderColor = borderGlow, onClick = onDismiss)
                    Spacer(modifier = Modifier.size(4.dp))
                    SystemWindowGlyph(glyph = "□", borderColor = borderGlow, onClick = {})
                    Spacer(modifier = Modifier.size(4.dp))
                    SystemWindowGlyph(glyph = "×", borderColor = borderGlow, onClick = onDismiss)
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = formattedMessage,
                    color = ReaderColors.GlowWhite,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.SansSerif,
                    letterSpacing = 0.8.sp,
                    textAlign = TextAlign.Center,
                )

                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = subtitle,
                        color = ReaderColors.GlowWhite.copy(alpha = 0.78f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onPrimaryAction != null && primaryActionLabel != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(borderGlow.copy(alpha = 0.20f))
                                .border(1.dp, borderGlow.copy(alpha = 0.75f), RoundedCornerShape(6.dp))
                                .clickable(onClick = onPrimaryAction)
                                .padding(horizontal = 16.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = primaryActionLabel,
                                color = ReaderColors.GlowWhite,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.sp,
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .border(1.dp, borderGlow.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = "CLOSE",
                            color = ReaderColors.GlowWhite.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemWindowGlyph(
    glyph: String,
    borderColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(18.dp)
            .border(1.dp, borderColor.copy(alpha = 0.7f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = glyph,
            color = ReaderColors.GlowWhite,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 11.sp,
        )
    }
}

internal fun formatBracketedSystemMessage(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
        trimmed
    } else {
        "[ ${trimmed.uppercase()} ]"
    }
}
