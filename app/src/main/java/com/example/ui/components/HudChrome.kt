package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.DeviceReadingsReader
import com.example.core.DeviceReadingsSnapshot
import com.example.data.ItachiTask
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.CyanHotIce
import com.example.ui.theme.FocusGold
import com.example.ui.theme.FocusGoldHot
import com.example.ui.theme.IceWhite
import com.example.ui.theme.ItachiTokens
import com.example.ui.theme.OxaniumFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Exact reverse-engineered visual palette for the active cockpit mood
 * (Cyan in normal mode, Luminous Gold in Deep Focus — matching deep-focus.jpg / Fx.hlsl).
 */
data class HudMoodPalette(
    val accent: Color,
    val hot: Color,
    val glassTop: Color,
    val glassBottom: Color,
    val rimMetal: Color,
    val visorBg: Color,
    val ink: Color,
    val muted: Color,
    val isLight: Boolean,
)

@Composable
fun rememberHudPalette(deepFocus: Boolean): HudMoodPalette {
    val semantic = ItachiTokens.colors
    return if (!semantic.isDark) {
        if (deepFocus) {
            HudMoodPalette(
                accent = Color(0xFFD97706),
                hot = Color(0xFFB45309),
                glassTop = Color(0xF5FFFBEB),
                glassBottom = Color(0xF0FEF3C7),
                rimMetal = Color(0xFFE5D4B8),
                visorBg = Color(0xFFFAF5EC),
                ink = Color(0xFF1F1202),
                muted = Color(0xFF6B4E23),
                isLight = true,
            )
        } else {
            HudMoodPalette(
                accent = Color(0xFF0277D4),
                hot = Color(0xFF0369A1),
                glassTop = Color(0xF7FFFFFF),
                glassBottom = Color(0xF0E6F0FA),
                rimMetal = Color(0xFFCBDCEB),
                visorBg = Color(0xFFEEF4FB),
                ink = Color(0xFF061526),
                muted = Color(0xFF3E5973),
                isLight = true,
            )
        }
    } else if (deepFocus) {
        HudMoodPalette(
            accent = FocusGold,
            hot = FocusGoldHot,
            glassTop = Color(0xDC221104),
            glassBottom = Color(0xD80D0501),
            rimMetal = Color(0xFF190C03),
            visorBg = Color(0xFF090400),
            ink = IceWhite,
            muted = Color(0xFFCBB18E),
            isLight = false,
        )
    } else {
        HudMoodPalette(
            accent = CyanAccent,
            hot = CyanHotIce,
            glassTop = Color(0xDC051F3E),
            glassBottom = Color(0xD8010A16),
            rimMetal = Color(0xFF06101E),
            visorBg = Color(0xFF01050D),
            ink = IceWhite,
            muted = Color(0xFF9BB0C2),
            isLight = false,
        )
    }
}

private fun buildChamferPath(w: Float, h: Float, cut: Float): Path {
    val c = cut.coerceAtMost(minOf(w, h) * 0.42f)
    return Path().apply {
        moveTo(c, 0f)
        lineTo(w - c, 0f)
        lineTo(w, c)
        lineTo(w, h - c)
        lineTo(w - c, h)
        lineTo(c, h)
        lineTo(0f, h - c)
        lineTo(0f, c)
        close()
    }
}

/**
 * Exact reverse-engineered `ps_glass` holographic chamfered panel from techgptoffical/ITACHI.
 * Features diagonal cut corners, top-lit translucent tint, subtle micro-grid, and hot lamp corner accents.
 */
@Composable
fun HudGlassPanel(
    modifier: Modifier = Modifier,
    deepFocus: Boolean = false,
    chamfer: Dp = 13.dp,
    showGrid: Boolean = true,
    contentPadding: Dp = 14.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = rememberHudPalette(deepFocus)
    Box(
        modifier = modifier.drawBehind {
            val cut = chamfer.toPx()
            val path = buildChamferPath(size.width, size.height, cut)
            // Base glass fill lit from above
            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    colors = listOf(palette.glassTop, palette.glassBottom),
                ),
            )
            // Subtle top-edge inner sheen
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        palette.accent.copy(alpha = if (palette.isLight) 0.14f else 0.22f),
                        Color.Transparent,
                    ),
                ),
                start = Offset(cut, 2f),
                end = Offset(size.width - cut, 2f),
                strokeWidth = 6f,
            )
            // Subtle holographic dot grid on taller dark panels (ps_glass line 59)
            if (showGrid && !palette.isLight && size.height > 120f) {
                val step = 11.dp.toPx()
                val dotColor = palette.hot.copy(alpha = 0.05f)
                var y = cut
                while (y < size.height - cut) {
                    var x = cut
                    while (x < size.width - cut) {
                        drawRect(color = dotColor, topLeft = Offset(x, y), size = Size(1.4f, 1.4f))
                        x += step
                    }
                    y += step
                }
            }
            // Outer glowing hairline
            drawPath(
                path = path,
                color = palette.accent.copy(alpha = if (palette.isLight) 0.55f else 0.58f),
                style = Stroke(width = 1.2.dp.toPx()),
            )
            // Hot corner chamfer bevel strokes + top/bottom lamp strips (cn + hot in Fx.hlsl line 57)
            val hotStroke = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round)
            val cornerColor = palette.hot.copy(alpha = if (palette.isLight) 0.85f else 0.96f)
            // Top-left chamfer
            drawLine(cornerColor, Offset(0f, cut), Offset(cut, 0f), strokeWidth = hotStroke.width, cap = StrokeCap.Round)
            // Top-right chamfer
            drawLine(cornerColor, Offset(size.width - cut, 0f), Offset(size.width, cut), strokeWidth = hotStroke.width, cap = StrokeCap.Round)
            // Bottom-left chamfer
            drawLine(cornerColor, Offset(0f, size.height - cut), Offset(cut, size.height), strokeWidth = hotStroke.width, cap = StrokeCap.Round)
            // Bottom-right chamfer
            drawLine(cornerColor, Offset(size.width - cut, size.height), Offset(size.width, size.height - cut), strokeWidth = hotStroke.width, cap = StrokeCap.Round)
            // Top & bottom glowing lamp accents
            val lampW = (size.width * 0.16f).coerceIn(22f, 64f)
            drawLine(
                cornerColor,
                Offset(size.width * 0.22f, 1f),
                Offset(size.width * 0.22f + lampW, 1f),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                cornerColor,
                Offset(size.width * 0.66f, size.height - 1f),
                Offset(size.width * 0.66f + lampW * 0.85f, size.height - 1f),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content,
        )
    }
}

/**
 * Exact `Panel.Head()` header: uppercase Oxanium title, thin accent rule, glowing left cap bar,
 * optional right telemetry label & close affordance.
 */
@Composable
fun HudPanelHeader(
    title: String,
    rightLabel: String? = null,
    deepFocus: Boolean = false,
    rightAccentAmber: Boolean = false,
    onClose: (() -> Unit)? = null,
) {
    val palette = rememberHudPalette(deepFocus)
    val semantic = ItachiTokens.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title.uppercase(Locale.US),
                fontFamily = OxaniumFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                letterSpacing = 1.4.sp,
                color = palette.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (rightLabel != null) {
                Text(
                    text = rightLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (rightAccentAmber) semantic.warning else palette.muted,
                    maxLines = 1,
                )
            }
            if (onClose != null) {
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close panel",
                        tint = palette.muted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp),
        ) {
            drawLine(
                color = palette.accent.copy(alpha = 0.35f),
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 1.dp.toPx(),
            )
            drawLine(
                color = palette.hot,
                start = Offset(0f, size.height / 2f),
                end = Offset(minOf(48.dp.toPx(), size.width * 0.32f), size.height / 2f),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Full-screen metallic cockpit visor perimeter with corner bevels, glowing lamps,
 * left/right telemetry ticks, and subtle inner hairline (Cockpit.Render() in Hud.cs).
 */
@Composable
fun HudVisorFrame(
    deepFocus: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = rememberHudPalette(deepFocus)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        if (deepFocus && !palette.isLight) Color(0xFF170B02)
                        else if (!palette.isLight) Color(0xFF041328)
                        else palette.visorBg,
                        palette.visorBg,
                    ),
                ),
            )
            .drawBehind {
                val w = size.width
                val h = size.height
                val cut = 22.dp.toPx()
                val pad = 4.dp.toPx()

                // Subtle perimeter dark metallic frame shadow
                val frameColor = palette.rimMetal.copy(alpha = if (palette.isLight) 0.45f else 0.90f)
                drawRect(color = frameColor, topLeft = Offset.Zero, size = Size(w, 6.dp.toPx()))
                drawRect(color = frameColor, topLeft = Offset(0f, h - 6.dp.toPx()), size = Size(w, 6.dp.toPx()))
                drawRect(color = frameColor, topLeft = Offset.Zero, size = Size(4.dp.toPx(), h))
                drawRect(color = frameColor, topLeft = Offset(w - 4.dp.toPx(), 0f), size = Size(4.dp.toPx(), h))

                // Inner chamfered hairline following the visor rim
                val innerPath = Path().apply {
                    moveTo(pad + cut, pad)
                    lineTo(w - pad - cut, pad)
                    lineTo(w - pad, pad + cut)
                    lineTo(w - pad, h - pad - cut)
                    lineTo(w - pad - cut, h - pad)
                    lineTo(pad + cut, h - pad)
                    lineTo(pad, h - pad - cut)
                    lineTo(pad, pad + cut)
                    close()
                }
                drawPath(
                    path = innerPath,
                    color = palette.accent.copy(alpha = if (palette.isLight) 0.36f else 0.42f),
                    style = Stroke(width = 1.dp.toPx()),
                )

                // Corner bevel glowing lamp strips (Lamp() in Hud.cs)
                fun drawLamp(start: Offset, end: Offset, widthPx: Float = 3.dp.toPx()) {
                    drawLine(palette.accent.copy(alpha = if (palette.isLight) 0.25f else 0.42f), start, end, widthPx * 2.8f, StrokeCap.Round)
                    drawLine(palette.accent.copy(alpha = 0.95f), start, end, widthPx, StrokeCap.Round)
                    drawLine(palette.ink.copy(alpha = 0.85f), start, end, widthPx * 0.42f, StrokeCap.Round)
                }

                // Top flanking lamps
                drawLamp(Offset(w * 0.08f, pad), Offset(w * 0.26f, pad), 2.4.dp.toPx())
                drawLamp(Offset(w * 0.74f, pad), Offset(w * 0.92f, pad), 2.4.dp.toPx())

                // Bottom corner diagonal lamps
                drawLamp(Offset(pad, h - pad - cut * 1.15f), Offset(pad + cut * 1.15f, h - pad), 3.2.dp.toPx())
                drawLamp(Offset(w - pad, h - pad - cut * 1.15f), Offset(w - pad - cut * 1.15f, h - pad), 3.2.dp.toPx())

                // Left & right vertical dash tick scales (L(33, 250, ..., dash = 6) in Hud.cs)
                val tickColor = palette.accent.copy(alpha = if (palette.isLight) 0.35f else 0.48f)
                val tickSpacing = 8.dp.toPx()
                val startY = h * 0.24f
                val endY = h * 0.38f
                var ty = startY
                while (ty < endY) {
                    drawLine(tickColor, Offset(pad + 6.dp.toPx(), ty), Offset(pad + 6.dp.toPx(), ty + 3.dp.toPx()), 2.dp.toPx())
                    drawLine(tickColor, Offset(w - pad - 6.dp.toPx(), ty), Offset(w - pad - 6.dp.toPx(), ty + 3.dp.toPx()), 2.dp.toPx())
                    ty += tickSpacing
                }
            },
        content = content,
    )
}

/**
 * Exact top Cockpit Crown (`IRA` trapezoidal plate) + chamfered live Clock Pod +
 * left/right status tags mirroring Cockpit.Clock() & Cockpit.Corners() in Hud.cs.
 */
@Composable
fun HudTopCrown(
    assistantName: String = "IRA",
    micOpen: Boolean,
    voiceLabel: String,
    batteryPercent: Int,
    batteryCharging: Boolean,
    coreOnline: Boolean,
    deepFocus: Boolean,
    nowMillis: Long,
    modifier: Modifier = Modifier,
) {
    val palette = rememberHudPalette(deepFocus)
    val semantic = ItachiTokens.colors
    val timeText = SimpleDateFormat("h:mm a", Locale.US).format(Date(nowMillis))
    val dateText = SimpleDateFormat("EEEE, d MMMM", Locale.US).format(Date(nowMillis))

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Trapezoidal IRA crown plate
        Box(
            modifier = Modifier
                .width(196.dp)
                .height(22.dp)
                .drawBehind {
                    val path = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(size.width, 0f)
                        lineTo(size.width - 18.dp.toPx(), size.height)
                        lineTo(18.dp.toPx(), size.height)
                        close()
                    }
                    drawPath(path, palette.rimMetal.copy(alpha = 0.96f))
                    drawPath(path, palette.accent.copy(alpha = 0.55f), style = Stroke(1.dp.toPx()))
                    drawLine(
                        palette.hot,
                        Offset(20.dp.toPx(), size.height / 2f),
                        Offset(size.width * 0.34f, size.height / 2f),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        palette.hot,
                        Offset(size.width * 0.66f, size.height / 2f),
                        Offset(size.width - 20.dp.toPx(), size.height / 2f),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = assistantName,
                fontFamily = OxaniumFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 3.2.sp,
                color = palette.ink,
            )
        }

        Spacer(Modifier.height(4.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            HudStatusTag(
                icon = if (micOpen) Icons.Outlined.Mic else Icons.Outlined.MicOff,
                label = voiceLabel,
                tint = if (micOpen) semantic.verified else palette.muted,
                deepFocus = deepFocus,
                modifier = Modifier.weight(1f),
            )

            // Center Clock Pod
            Box(
                modifier = Modifier
                    .width(126.dp)
                    .drawBehind {
                        val path = buildChamferPath(size.width, size.height, 10.dp.toPx())
                        drawPath(
                            path = path,
                            brush = Brush.verticalGradient(listOf(palette.glassTop, palette.glassBottom)),
                        )
                        drawPath(
                            path = path,
                            color = palette.accent.copy(alpha = 0.72f),
                            style = Stroke(1.3.dp.toPx()),
                        )
                        // Side glowing rails matching Cockpit.Clock() lines
                        drawLine(palette.hot, Offset(-3.dp.toPx(), 6.dp.toPx()), Offset(-3.dp.toPx(), size.height - 6.dp.toPx()), 1.8.dp.toPx(), StrokeCap.Round)
                        drawLine(palette.hot, Offset(size.width + 3.dp.toPx(), 6.dp.toPx()), Offset(size.width + 3.dp.toPx(), size.height - 6.dp.toPx()), 1.8.dp.toPx(), StrokeCap.Round)
                    }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = timeText,
                        fontFamily = OxaniumFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        color = palette.ink,
                        maxLines = 1,
                    )
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        color = palette.hot,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Right Status Tag: Real Battery % or Core online state
            val rightIcon = if (batteryPercent >= 0) {
                if (batteryCharging) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryStd
            } else {
                Icons.Outlined.GraphicEq
            }
            val rightLabel = if (batteryPercent >= 0) {
                "Batt $batteryPercent%"
            } else if (coreOnline) {
                "Core ready"
            } else {
                "Core offline"
            }
            val rightTint = when {
                batteryPercent in 0..19 && !batteryCharging -> semantic.warning
                coreOnline -> semantic.verified
                else -> semantic.warning
            }
            HudStatusTag(
                icon = rightIcon,
                label = rightLabel,
                tint = rightTint,
                deepFocus = deepFocus,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun HudStatusTag(
    icon: ImageVector,
    label: String,
    tint: Color,
    deepFocus: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = rememberHudPalette(deepFocus)
    Row(
        modifier = modifier
            .drawBehind {
                val path = buildChamferPath(size.width, size.height, 7.dp.toPx())
                drawPath(path, palette.glassTop.copy(alpha = 0.85f))
                drawPath(path, palette.accent.copy(alpha = 0.45f), style = Stroke(1.dp.toPx()))
            }
            .padding(horizontal = 7.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.5.sp,
            color = palette.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Exact reverse-engineered `ps_meter` segmented light bar from Fx.hlsl & VitalsPanel in Hud.cs.
 */
@Composable
fun HudSegmentedMeter(
    fraction: Float,
    modifier: Modifier = Modifier,
    cells: Int = 24,
    deepFocus: Boolean = false,
) {
    val palette = rememberHudPalette(deepFocus)
    val clamped = fraction.coerceIn(0f, 1f)
    val barColor = if (clamped > 0.90f) Color(0xFFF5B85C) else palette.accent
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(9.dp),
    ) {
        val gap = 2.dp.toPx()
        val cellW = ((size.width - gap * (cells - 1)) / cells).coerceAtLeast(1f)
        val litCount = (clamped * cells).toInt()
        for (i in 0 until cells) {
            val x = i * (cellW + gap)
            val isLit = i < litCount
            val isTip = isLit && i == litCount - 1
            val color = when {
                isTip -> lerp(barColor, IceWhite, 0.55f)
                isLit -> lerp(barColor, IceWhite, 0.16f)
                else -> barColor.copy(alpha = if (palette.isLight) 0.16f else 0.22f)
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(x, 0f),
                size = Size(cellW, size.height),
                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx()),
            )
        }
    }
}

/**
 * Exact reverse-engineered SYSTEM STATUS card from Hud.cs (real Android readings only).
 */
@Composable
fun HudSystemStatusPanel(
    readings: DeviceReadingsSnapshot,
    deepFocus: Boolean,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
) {
    val palette = rememberHudPalette(deepFocus)
    HudGlassPanel(deepFocus = deepFocus, modifier = modifier) {
        HudPanelHeader(title = "System Status", deepFocus = deepFocus, onClose = onClose)
        Spacer(Modifier.height(10.dp))

        MeterRow(
            label = "Processor (${readings.cpuCores} cores)",
            valueText = readings.cpuUsageFraction?.let { "${(it * 100).toInt()}%" } ?: "—",
            fraction = readings.cpuUsageFraction ?: 0f,
            deepFocus = deepFocus,
        )
        Spacer(Modifier.height(8.dp))
        MeterRow(
            label = "Memory",
            valueText = if (readings.memoryTotalGb > 0) {
                "${(readings.memoryUsedFraction * 100).toInt()}% · ${String.format(Locale.US, "%.1f/%.0fG", readings.memoryUsedGb, readings.memoryTotalGb)}"
            } else "—",
            fraction = readings.memoryUsedFraction,
            deepFocus = deepFocus,
        )
        Spacer(Modifier.height(8.dp))
        MeterRow(
            label = "Battery",
            valueText = buildString {
                if (readings.batteryPercent >= 0) append("${readings.batteryPercent}%") else append("—")
                readings.batteryTempC?.let { append(" · ${it.toInt()}°C") }
            },
            fraction = if (readings.batteryPercent >= 0) readings.batteryPercent / 100f else 0f,
            deepFocus = deepFocus,
        )
        Spacer(Modifier.height(8.dp))
        MeterRow(
            label = "Storage",
            valueText = if (readings.storageTotalGb > 0) "${DeviceReadingsReader.formatGb(readings.storageFreeGb)} free" else "—",
            fraction = readings.storageUsedFraction,
            deepFocus = deepFocus,
            warnAmber = readings.storageUsedFraction > 0.90f,
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "DOWN ${DeviceReadingsReader.formatRate(readings.netDownBytesPerSec)}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.ink,
            )
            Text(
                text = "UP ${DeviceReadingsReader.formatRate(readings.netUpBytesPerSec)}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.ink,
            )
        }
    }
}

@Composable
private fun MeterRow(
    label: String,
    valueText: String,
    fraction: Float,
    deepFocus: Boolean,
    warnAmber: Boolean = false,
) {
    val palette = rememberHudPalette(deepFocus)
    val semantic = ItachiTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = palette.ink, maxLines = 1)
            Text(
                valueText,
                style = MaterialTheme.typography.labelSmall,
                color = if (warnAmber) semantic.warning else palette.hot,
                maxLines = 1,
            )
        }
        HudSegmentedMeter(fraction = fraction, deepFocus = deepFocus)
    }
}

/**
 * Exact reverse-engineered isometric 3D holographic bar widget (CoresPanel / DrivesPanel in Hud.cs)
 * driven by real Android memory history & internal storage fill (zero fake data!).
 */
@Composable
fun HudHoloTelemetryPanel(
    readings: DeviceReadingsSnapshot,
    deepFocus: Boolean,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
) {
    val palette = rememberHudPalette(deepFocus)
    val bars = rememberBars(readings)
    HudGlassPanel(deepFocus = deepFocus, modifier = modifier) {
        HudPanelHeader(
            title = "Storage & Load Holo",
            rightLabel = if (readings.storageTotalGb > 0) "${DeviceReadingsReader.formatGb(readings.storageFreeGb)} free" else null,
            deepFocus = deepFocus,
            onClose = onClose,
        )
        Spacer(Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(108.dp),
        ) {
            val w = size.width
            val h = size.height
            val baseY = h - 18.dp.toPx()
            val maxBarH = h - 32.dp.toPx()
            val gridColor = palette.accent.copy(alpha = 0.25f)

            // Tilted isometric floor grid
            val leftX = 12.dp.toPx()
            val rightX = w - 12.dp.toPx()
            val depthDx = 12.dp.toPx()
            val depthDy = 10.dp.toPx()
            for (r in 0..3) {
                val t = r / 3f
                val y = baseY - depthDy * t
                drawLine(gridColor, Offset(leftX + depthDx * t, y), Offset(rightX - depthDx * (1f - t), y), 1f)
            }
            val n = bars.size.coerceAtLeast(1)
            val spanW = (rightX - leftX - depthDx)
            val colW = spanW / n

            bars.forEachIndexed { i, bar ->
                val bx = leftX + i * colW + colW * 0.22f
                val bw = (colW * 0.52f).coerceIn(10.dp.toPx(), 32.dp.toPx())
                val bh = (maxBarH * bar.fraction.coerceIn(0.06f, 1f))
                val topY = baseY - bh
                val dx = 7.dp.toPx()
                val dy = 6.dp.toPx()
                val c = if (bar.fraction > 0.90f) Color(0xFFF5B85C) else palette.accent

                // Outer wireframe glass column (empty capacity cage)
                val cageTop = baseY - maxBarH
                val cageFront = Path().apply {
                    moveTo(bx, cageTop)
                    lineTo(bx + bw, cageTop)
                    lineTo(bx + bw, baseY)
                    lineTo(bx, baseY)
                    close()
                }
                drawPath(cageFront, palette.hot.copy(alpha = 0.22f), style = Stroke(1f))

                // Filled inner prism front face
                val front = Path().apply {
                    moveTo(bx, topY)
                    lineTo(bx + bw, topY)
                    lineTo(bx + bw, baseY)
                    lineTo(bx, baseY)
                    close()
                }
                drawPath(
                    front,
                    Brush.verticalGradient(listOf(lerp(c, IceWhite, 0.35f).copy(alpha = 0.85f), c.copy(alpha = 0.38f))),
                )
                drawPath(front, palette.hot.copy(alpha = 0.85f), style = Stroke(1.1f))

                // Top isometric cap
                val topCap = Path().apply {
                    moveTo(bx, topY)
                    lineTo(bx + dx, topY - dy)
                    lineTo(bx + bw + dx, topY - dy)
                    lineTo(bx + bw, topY)
                    close()
                }
                drawPath(topCap, lerp(c, IceWhite, 0.45f).copy(alpha = 0.82f))
                drawPath(topCap, palette.hot, style = Stroke(1f))

                // Right isometric side face
                val sideFace = Path().apply {
                    moveTo(bx + bw, topY)
                    lineTo(bx + bw + dx, topY - dy)
                    lineTo(bx + bw + dx, baseY - dy)
                    lineTo(bx + bw, baseY)
                    close()
                }
                drawPath(sideFace, c.copy(alpha = 0.42f))
                drawPath(sideFace, palette.hot.copy(alpha = 0.72f), style = Stroke(0.9f))
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            bars.forEach { bar ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(bar.label, fontFamily = OxaniumFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, color = palette.ink)
                    Text(bar.value, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = palette.muted)
                }
            }
        }
    }
}

private data class HoloBarData(val label: String, val value: String, val fraction: Float)

private fun rememberBars(readings: DeviceReadingsSnapshot): List<HoloBarData> = buildList {
    add(
        HoloBarData(
            label = "RAM",
            value = "${(readings.memoryUsedFraction * 100).toInt()}%",
            fraction = readings.memoryUsedFraction,
        ),
    )
    add(
        HoloBarData(
            label = "DISK",
            value = "${(readings.storageUsedFraction * 100).toInt()}%",
            fraction = readings.storageUsedFraction,
        ),
    )
    if (readings.batteryPercent >= 0) {
        add(
            HoloBarData(
                label = "BATT",
                value = "${readings.batteryPercent}%",
                fraction = readings.batteryPercent / 100f,
            ),
        )
    }
    if (readings.cpuUsageFraction != null) {
        add(
            HoloBarData(
                label = "CPU",
                value = "${(readings.cpuUsageFraction * 100).toInt()}%",
                fraction = readings.cpuUsageFraction,
            ),
        )
    }
    add(
        HoloBarData(
            label = "CORES",
            value = "${readings.cpuCores}",
            fraction = (readings.cpuCores / 12f).coerceIn(0.15f, 1f),
        ),
    )
}

/**
 * Exact reverse-engineered TODAY vertical timeline rail from cockpit.jpg (real Firestore tasks).
 */
@Composable
fun HudTodayTimelinePanel(
    tasks: List<ItachiTask>,
    deepFocus: Boolean,
    nowMillis: Long,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
) {
    val palette = rememberHudPalette(deepFocus)
    val open = tasks.filter { it.status !in listOf("SUCCEEDED", "CANCELLED") }.take(4)
    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val curHour = cal.get(Calendar.HOUR_OF_DAY)

    HudGlassPanel(deepFocus = deepFocus, modifier = modifier) {
        HudPanelHeader(
            title = "Today",
            rightLabel = "${open.size} open",
            deepFocus = deepFocus,
            onClose = onClose,
        )
        Spacer(Modifier.height(10.dp))
        if (open.isEmpty()) {
            Text(
                text = "No open tasks right now. Tell Ira to add one.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )
        } else {
            open.forEachIndexed { idx, task ->
                val hourSlot = (curHour + idx).coerceAtMost(23)
                val slotLabel = String.format(Locale.US, "%d %s", if (hourSlot % 12 == 0) 12 else hourSlot % 12, if (hourSlot < 12) "am" else "pm")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = slotLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        modifier = Modifier.width(42.dp),
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(18.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(
                                    if (idx == 0) palette.hot else palette.accent.copy(alpha = 0.65f),
                                ),
                        )
                        if (idx < open.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(34.dp)
                                    .background(palette.accent.copy(alpha = 0.35f)),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (task.deadlineLabel.isNotBlank()) task.deadlineLabel else task.priority,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.hot,
                        )
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = palette.ink,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (task.objective.isNotBlank()) {
                            Text(
                                text = task.objective,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Exact reverse-engineered source-node connection graph from research.jpg!
 */
@Composable
fun HudResearchGraph(
    title: String,
    items: List<String>,
    deepFocus: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = rememberHudPalette(deepFocus)
    if (items.size < 2) return
    val sources = items.dropLast(1).take(3)
    val conclusion = items.last()
    HudGlassPanel(deepFocus = deepFocus, modifier = modifier, chamfer = 10.dp, contentPadding = 10.dp) {
        HudPanelHeader(title = title.ifBlank { "Research Synthesis" }, deepFocus = deepFocus)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                sources.forEach { src ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .drawBehind {
                                val p = buildChamferPath(size.width, size.height, 6.dp.toPx())
                                drawPath(p, palette.glassTop.copy(alpha = 0.85f))
                                drawPath(p, palette.accent.copy(alpha = 0.65f), style = Stroke(1.dp.toPx()))
                            }
                            .padding(8.dp),
                    ) {
                        Text(src, style = MaterialTheme.typography.bodySmall, color = palette.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Canvas(
                modifier = Modifier
                    .width(24.dp)
                    .height(64.dp),
            ) {
                val midY = size.height / 2f
                val count = sources.size
                for (i in 0 until count) {
                    val sy = if (count == 1) midY else (i.toFloat() / (count - 1)) * (size.height - 16f) + 8f
                    drawLine(palette.hot.copy(alpha = 0.85f), Offset(0f, sy), Offset(size.width * 0.5f, sy), 1.4.dp.toPx())
                    drawLine(palette.hot.copy(alpha = 0.85f), Offset(size.width * 0.5f, sy), Offset(size.width, midY), 1.4.dp.toPx())
                }
            }
            Box(
                modifier = Modifier
                    .weight(1.05f)
                    .drawBehind {
                        val p = buildChamferPath(size.width, size.height, 8.dp.toPx())
                        drawPath(p, palette.accent.copy(alpha = 0.18f))
                        drawPath(p, palette.hot, style = Stroke(1.3.dp.toPx()))
                    }
                    .padding(10.dp),
            ) {
                Text(conclusion, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = palette.ink, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * Exact reverse-engineered Bottom Floating Chamfered Dock from Hud.cs (Dock.Paint()).
 */
data class HudDockItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val active: Boolean = false,
    val isDanger: Boolean = false,
    val testTag: String? = null,
    val onClick: () -> Unit,
)

@Composable
fun HudBottomDock(
    items: List<HudDockItem>,
    deepFocus: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = rememberHudPalette(deepFocus)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Flanking left glowing vertical rail bracket (Line(-10, 24, -10, H - 22) in Hud.cs)
        Canvas(modifier = Modifier.width(5.dp).height(44.dp)) {
            drawLine(palette.hot, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 2.5.dp.toPx(), StrokeCap.Round)
        }
        Spacer(Modifier.width(4.dp))
        Row(
            modifier = Modifier
                .weight(1f)
                .drawBehind {
                    val path = buildChamferPath(size.width, size.height, 14.dp.toPx())
                    drawPath(
                        path = path,
                        brush = Brush.verticalGradient(listOf(palette.glassTop, palette.glassBottom)),
                    )
                    drawPath(
                        path = path,
                        color = palette.accent.copy(alpha = 0.72f),
                        style = Stroke(1.3.dp.toPx()),
                    )
                    drawLine(
                        palette.hot,
                        Offset(16.dp.toPx(), 1f),
                        Offset(size.width * 0.35f, 1f),
                        2.dp.toPx(),
                        StrokeCap.Round,
                    )
                    drawLine(
                        palette.hot,
                        Offset(size.width * 0.65f, size.height - 1f),
                        Offset(size.width - 16.dp.toPx(), size.height - 1f),
                        2.dp.toPx(),
                        StrokeCap.Round,
                    )
                }
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                val ringColor = when {
                    item.isDanger -> Color(0xFFFF4D55)
                    item.active -> palette.hot
                    else -> palette.accent.copy(alpha = 0.65f)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .then(if (item.testTag != null) Modifier.testTag(item.testTag) else Modifier)
                        .clickable(onClick = item.onClick)
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .drawBehind {
                                val r = size.minDimension / 2f
                                drawCircle(
                                    color = if (item.active) ringColor.copy(alpha = 0.24f) else palette.visorBg.copy(alpha = 0.72f),
                                    radius = r,
                                )
                                drawCircle(
                                    color = ringColor,
                                    radius = r,
                                    style = Stroke(if (item.active) 2.dp.toPx() else 1.2.dp.toPx()),
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (item.active || item.isDanger) palette.ink else palette.muted,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 8.5.sp,
                        color = if (item.active) palette.ink else palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                    )
                    // Lit underline indicator bar (Line(cx - 13, 85, cx + 13, 85) in Hud.cs)
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(2.dp)
                            .background(if (item.active) palette.hot else Color.Transparent),
                    )
                }
            }
        }
        Spacer(Modifier.width(4.dp))
        // Flanking right glowing vertical rail bracket
        Canvas(modifier = Modifier.width(5.dp).height(44.dp)) {
            drawLine(palette.hot, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 2.5.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Suppress("unused")
private fun anglePoint(cx: Float, cy: Float, r: Float, deg: Double): Offset {
    val rad = Math.toRadians(deg)
    return Offset(cx + (r * cos(rad)).toFloat(), cy + (r * sin(rad)).toFloat())
}
