package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CoreTheme
import com.example.core.OpticalCoreState
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.CyanHotIce
import com.example.ui.theme.FocusGold
import com.example.ui.theme.FocusGoldHot
import com.example.ui.theme.IceWhite
import com.example.ui.theme.ItachiTokens
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Exact reverse-engineered Oculus & Dial from techgptoffical/ITACHI (`Oculus.cs` + `Hud.cs` + `Fx.hlsl`):
 * - Outer 144-tick hour dial + 60-tick minute ring displaying the REAL clock hands!
 * - 3 unequal spinning segmented metallic arcs ([-20..88], [100..172], [184..328])
 * - Cardinal crosshairs + glowing dots + 4 corner L-reticle brackets
 * - Center 3D sapphire fibrous glass iris sphere with glossy dome reflection highlight
 * - Deep Focus Mode morphs into the exact luminous GOLD 12-point geometric lattice (`lattice()` in Fx.hlsl)
 *   with two tilted 3D orbital rings and traveling pearl highlights!
 * - Optional Crimson Sharingan theme remains available when explicitly chosen in Settings.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OpticalCore(
    coreTheme: CoreTheme,
    state: OpticalCoreState,
    size: Dp = 200.dp,
    reducedMotion: Boolean = false,
    assemblyProgress: Float = 1f,
    onTap: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val semantic = ItachiTokens.colors
    val isDark = semantic.isDark
    val cdText = stringResource(R.string.cd_optical_core)

    val isAdvanced = state == OpticalCoreState.DEEP_REASONING || state == OpticalCoreState.EXECUTING
    val isThinking = state == OpticalCoreState.FAST_THINKING || isAdvanced
    val isListening = state == OpticalCoreState.LISTENING
    val isSpeaking = state == OpticalCoreState.SPEAKING
    val isAlert = state == OpticalCoreState.INTERRUPTED || state == OpticalCoreState.WARNING
    val isActive = state != OpticalCoreState.DORMANT && state != OpticalCoreState.IDLE

    val morph by animateFloatAsState(
        targetValue = if (isAdvanced) 1f else 0f,
        animationSpec = if (reducedMotion) tween(120) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "oculus_morph",
    )

    val pulseScale by animateFloatAsState(
        targetValue = when (state) {
            OpticalCoreState.LISTENING -> 1.04f
            OpticalCoreState.DEEP_REASONING, OpticalCoreState.EXECUTING -> 1.05f
            OpticalCoreState.SPEAKING -> 1.04f
            OpticalCoreState.VERIFIED -> 1.03f
            OpticalCoreState.INTERRUPTED -> 0.96f
            else -> 1.0f
        },
        animationSpec = if (reducedMotion) tween(80) else spring(stiffness = Spring.StiffnessMediumLow),
        label = "oculus_scale",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "oculus_motion")
    val spinDuration = when (state) {
        OpticalCoreState.DEEP_REASONING, OpticalCoreState.EXECUTING -> 5200
        OpticalCoreState.FAST_THINKING -> 4200
        OpticalCoreState.LISTENING -> 8500
        OpticalCoreState.SPEAKING -> 7600
        else -> 28000
    }
    val rotation by if (reducedMotion || state == OpticalCoreState.DORMANT) {
        remember { mutableFloatStateOf(0f) }
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = spinDuration, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "oculus_rotation",
        )
    }

    val breathe by if (reducedMotion || !isActive) {
        remember { mutableFloatStateOf(0.45f) }
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when {
                        isSpeaking -> 520
                        isListening -> 920
                        isAlert -> 680
                        else -> 1250
                    },
                    easing = FastOutSlowInEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "oculus_breathe",
        )
    }

    val waveProgress by if (reducedMotion || (!isListening && !isSpeaking)) {
        remember { mutableFloatStateOf(0f) }
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (isSpeaking) 980 else 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "oculus_wave",
        )
    }

    val clickableMod = if (onTap != null || onLongPress != null) {
        Modifier.combinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = { onTap?.invoke() },
            onLongClick = { onLongPress?.invoke() },
        )
    } else Modifier

    val useCrimson = coreTheme == CoreTheme.THEMED_SHARINGAN && morph > 0.08f
    val accentColor = when {
        state == OpticalCoreState.VERIFIED -> semantic.verified
        isAlert -> semantic.warning
        useCrimson -> semantic.opticalCrimson
        morph > 0.2f -> lerp(CyanAccent, FocusGold, morph)
        isDark -> CyanAccent
        else -> Color(0xFF0277D4)
    }
    val hotColor = when {
        state == OpticalCoreState.VERIFIED -> lerp(semantic.verified, IceWhite, 0.45f)
        isAlert -> lerp(semantic.warning, IceWhite, 0.4f)
        useCrimson -> Color(0xFFFF9E96)
        morph > 0.2f -> lerp(CyanHotIce, FocusGoldHot, morph)
        isDark -> CyanHotIce
        else -> Color(0xFF0369A1)
    }

    val cal = remember(state) { Calendar.getInstance() }
    val minuteFrac = (cal.get(Calendar.MINUTE) + cal.get(Calendar.SECOND) / 60f) / 60f
    val hourFrac = ((cal.get(Calendar.HOUR_OF_DAY) % 12) + minuteFrac) / 12f

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .semantics { contentDescription = cdText }
            .then(clickableMod),
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val r = ((this.size.minDimension / 2f) * pulseScale * assemblyProgress.coerceIn(0.25f, 1f)).coerceAtLeast(1f)
            val center = Offset(this.size.width / 2f, this.size.height / 2f)

            // Deep outer halo (Fx.Glow)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = if (isDark) (0.28f + 0.14f * breathe) else 0.16f),
                        accentColor.copy(alpha = if (isDark) 0.09f else 0.05f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = r * 1.05f,
                ),
                radius = r * 1.05f,
                center = center,
            )

            // Four corner L-reticle brackets (Cockpit.Dial line 90)
            val br = r * 0.96f
            val arm = r * 0.16f
            val bracketStroke = (r * 0.018f).coerceAtLeast(1.8f)
            for ((sx, sy) in listOf(1f to 1f, -1f to 1f, 1f to -1f, -1f to -1f)) {
                val px = center.x + sx * br
                val py = center.y + sy * br
                drawLine(hotColor.copy(alpha = 0.85f), Offset(px, py), Offset(px - sx * arm, py), bracketStroke, StrokeCap.Round)
                drawLine(hotColor.copy(alpha = 0.85f), Offset(px, py), Offset(px, py - sy * arm), bracketStroke, StrokeCap.Round)
            }

            // Cardinal crosshairs with endpoint dots (Cockpit.Dial line 89)
            val chInner = r * 0.84f
            val chOuter = r * 0.97f
            for (deg in listOf(0f, 90f, 180f, 270f)) {
                val rad = deg * (PI / 180.0)
                val sx = sin(rad).toFloat()
                val cy = -cos(rad).toFloat()
                drawLine(
                    accentColor.copy(alpha = 0.78f),
                    Offset(center.x + sx * chInner, center.y + cy * chInner),
                    Offset(center.x + sx * chOuter, center.y + cy * chOuter),
                    strokeWidth = 1.4f,
                )
                drawCircle(
                    color = hotColor,
                    radius = (r * 0.018f).coerceAtLeast(2f),
                    center = Offset(center.x + sx * (chOuter + 3f), center.y + cy * (chOuter + 3f)),
                )
            }

            // Outer 144-tick hour dial + 12 bold hour ticks (Cockpit.Dial line 85)
            val dialR = r * 0.81f
            drawCircle(
                color = accentColor.copy(alpha = 0.65f),
                radius = dialR,
                center = center,
                style = Stroke(width = 1.2f),
            )
            for (i in 0 until 72) {
                val isHour = i % 6 == 0
                val rad = (i * 5f - 90f) * (PI / 180.0)
                val inner = dialR - if (isHour) r * 0.055f else r * 0.032f
                drawLine(
                    color = if (isHour) hotColor.copy(alpha = 0.96f) else accentColor.copy(alpha = 0.50f),
                    start = Offset(center.x + (inner * cos(rad)).toFloat(), center.y + (inner * sin(rad)).toFloat()),
                    end = Offset(center.x + (dialR * cos(rad)).toFloat(), center.y + (dialR * sin(rad)).toFloat()),
                    strokeWidth = if (isHour) 2.2f else 1.0f,
                )
            }

            // Inner 60-minute ring with live sweep arc (Cockpit.Dial line 86)
            val minR = r * 0.70f
            drawCircle(
                color = accentColor.copy(alpha = 0.35f),
                radius = minR,
                center = center,
                style = Stroke(width = 1f),
            )
            drawArc(
                color = hotColor.copy(alpha = 0.88f),
                startAngle = -90f,
                sweepAngle = (minuteFrac * 360f).coerceAtLeast(8f),
                useCenter = false,
                topLeft = Offset(center.x - minR, center.y - minR),
                size = Size(minR * 2f, minR * 2f),
                style = Stroke(width = (r * 0.022f).coerceAtLeast(2f), cap = StrokeCap.Round),
            )

            // Real hour & minute indicator ticks on the dial (Cockpit.Dial line 87)
            val hrRad = (hourFrac * 360f - 90f) * (PI / 180.0)
            drawLine(
                IceWhite,
                Offset(center.x + ((dialR - r * 0.04f) * cos(hrRad)).toFloat(), center.y + ((dialR - r * 0.04f) * sin(hrRad)).toFloat()),
                Offset(center.x + ((dialR + r * 0.03f) * cos(hrRad)).toFloat(), center.y + ((dialR + r * 0.03f) * sin(hrRad)).toFloat()),
                strokeWidth = 3.2f,
                cap = StrokeCap.Round,
            )
            val minRad = (minuteFrac * 360f - 90f) * (PI / 180.0)
            drawLine(
                IceWhite,
                Offset(center.x + ((minR - r * 0.035f) * cos(minRad)).toFloat(), center.y + ((minR - r * 0.035f) * sin(minRad)).toFloat()),
                Offset(center.x + ((minR + r * 0.025f) * cos(minRad)).toFloat(), center.y + ((minR + r * 0.025f) * sin(minRad)).toFloat()),
                strokeWidth = 2.4f,
                cap = StrokeCap.Round,
            )

            // 3 unequal spinning segmented metallic arcs (Parts in Oculus.cs: [-20..88], [100..172], [184..328])
            val parts = listOf(-20f to 88f, 100f to 172f, 184f to 328f)
            val segR = r * (0.58f + morph * 0.04f)
            val segTopLeft = Offset(center.x - segR, center.y - segR)
            val segSize = Size(segR * 2f, segR * 2f)
            rotate(degrees = rotation * 0.65f, pivot = center) {
                parts.forEachIndexed { idx, (a0, a1) ->
                    val sweep = a1 - a0 - 10f
                    drawArc(
                        color = accentColor.copy(alpha = if (idx == 1) 0.92f else 0.78f),
                        startAngle = a0 + 5f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = segTopLeft,
                        size = segSize,
                        style = Stroke(width = (r * 0.036f).coerceAtLeast(3f), cap = StrokeCap.Butt),
                    )
                    drawArc(
                        color = hotColor.copy(alpha = 0.85f),
                        startAngle = a0 + 8f,
                        sweepAngle = sweep * 0.55f,
                        useCenter = false,
                        topLeft = Offset(center.x - (segR + r * 0.032f), center.y - (segR + r * 0.032f)),
                        size = Size((segR + r * 0.032f) * 2f, (segR + r * 0.032f) * 2f),
                        style = Stroke(width = 1.4f, cap = StrokeCap.Round),
                    )
                }
            }

            // Counter-rotating sweeping progress arcs during Thinking / Deep Focus
            if (isThinking) {
                rotate(degrees = -rotation * 1.45f, pivot = center) {
                    val orbitR = r * 0.75f
                    drawArc(
                        color = hotColor,
                        startAngle = 0f,
                        sweepAngle = 78f,
                        useCenter = false,
                        topLeft = Offset(center.x - orbitR, center.y - orbitR),
                        size = Size(orbitR * 2f, orbitR * 2f),
                        style = Stroke(width = (r * 0.028f).coerceAtLeast(2.4f), cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = accentColor.copy(alpha = 0.7f),
                        startAngle = 180f,
                        sweepAngle = 54f,
                        useCenter = false,
                        topLeft = Offset(center.x - orbitR, center.y - orbitR),
                        size = Size(orbitR * 2f, orbitR * 2f),
                        style = Stroke(width = (r * 0.022f).coerceAtLeast(2f), cap = StrokeCap.Round),
                    )
                }
            }

            // Two tilted 3D orbital rings in Deep Focus Gold (Oculus.Orbits() / deep-focus.jpg)
            if (morph > 0.08f && !useCrimson) {
                drawTiltedOrbits(
                    center = center,
                    rx = r * 0.72f,
                    ry = r * 0.28f,
                    rotationDeg = rotation * 0.9f,
                    accent = accentColor,
                    hot = hotColor,
                    alpha = morph,
                )
            }

            // Voice-reactive radial equalizer bars (ps_voice in Fx.hlsl)
            if (isSpeaking || isListening) {
                val barCount = 48
                val innerR = r * 0.83f
                for (i in 0 until barCount) {
                    val rad = (i * (360f / barCount)) * (PI / 180.0)
                    val hWave = abs(sin((waveProgress * 2.0 * PI) + i * 0.65)).toFloat()
                    val len = r * (0.02f + (if (isSpeaking) 0.13f else 0.08f) * hWave)
                    drawLine(
                        color = (if (isSpeaking) hotColor else accentColor).copy(alpha = 0.35f + 0.60f * hWave),
                        start = Offset(center.x + (innerR * cos(rad)).toFloat(), center.y + (innerR * sin(rad)).toFloat()),
                        end = Offset(center.x + ((innerR + len) * cos(rad)).toFloat(), center.y + ((innerR + len) * sin(rad)).toFloat()),
                        strokeWidth = (r * 0.018f).coerceIn(1.6f, 3.6f),
                        cap = StrokeCap.Round,
                    )
                }
            }

            // Center 3D Iris Sphere (ps_iris in Fx.hlsl)
            val irisR = r * 0.45f
            when {
                useCrimson -> drawCrimsonSharinganIris(center, irisR, rotation, morph, breathe)
                morph > 0.15f -> drawGoldenLatticeIris(center, irisR, rotation, morph, breathe)
                else -> drawSapphireOculusIris(center, irisR, rotation, breathe, isActive, accentColor, hotColor, isDark)
            }
        }
    }
}

private fun DrawScope.drawTiltedOrbits(
    center: Offset,
    rx: Float,
    ry: Float,
    rotationDeg: Float,
    accent: Color,
    hot: Color,
    alpha: Float,
) {
    for (sign in listOf(-1f, 1f)) {
        val tilt = sign * 36f + rotationDeg * 0.25f * sign
        rotate(degrees = tilt, pivot = center) {
            drawOval(
                color = accent.copy(alpha = 0.65f * alpha),
                topLeft = Offset(center.x - rx, center.y - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = 1.6f),
            )
            // Orbiting pearl highlight
            val a = ((rotationDeg * sign) * PI / 180.0)
            val px = center.x + (rx * cos(a)).toFloat()
            val py = center.y + (ry * sin(a)).toFloat()
            drawCircle(color = accent.copy(alpha = 0.45f * alpha), radius = 10f, center = Offset(px, py))
            drawCircle(color = hot.copy(alpha = 0.96f * alpha), radius = 3.2f, center = Offset(px, py))
        }
    }
}

/**
 * Exact reverse-engineered deep sapphire-blue fibrous iris sphere from cockpit.jpg / ps_iris.
 */
private fun DrawScope.drawSapphireOculusIris(
    center: Offset,
    radius: Float,
    rotation: Float,
    breathe: Float,
    isActive: Boolean,
    accent: Color,
    hot: Color,
    isDark: Boolean,
) {
    // Deep oceanic glass bowl
    drawCircle(
        brush = Brush.radialGradient(
            colors = if (isDark) {
                listOf(Color(0xFF0A4DA8), Color(0xFF042254), Color(0xFF010B1F))
            } else {
                listOf(Color(0xFF0EA5E9), Color(0xFF0369A1), Color(0xFF082F49))
            },
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )

    // 48 fibrous radial iris striations (f1/f2/f3 in Fx.hlsl line 166)
    rotate(degrees = rotation * 0.25f, pivot = center) {
        for (i in 0 until 48) {
            val rad = (i * 7.5f) * (PI / 180.0)
            val alt = if (i % 3 == 0) 0.72f else if (i % 2 == 0) 0.42f else 0.22f
            val inner = radius * 0.36f
            val outer = radius * (0.78f + (i % 5) * 0.032f)
            drawLine(
                color = lerp(accent, IceWhite, if (i % 6 == 0) 0.55f else 0.2f).copy(alpha = alt),
                start = Offset(center.x + (inner * cos(rad)).toFloat(), center.y + (inner * sin(rad)).toFloat()),
                end = Offset(center.x + (outer * cos(rad)).toFloat(), center.y + (outer * sin(rad)).toFloat()),
                strokeWidth = if (i % 4 == 0) 1.8f else 0.9f,
            )
        }
    }

    // Outer recessed bezel seat ring
    drawCircle(
        color = accent.copy(alpha = 0.85f),
        radius = radius * 0.96f,
        center = center,
        style = Stroke(width = radius * 0.055f),
    )

    // Deep dark pupil with luminous cyan aperture rim
    val pupilR = radius * (0.34f + if (isActive) 0.04f * breathe else 0f)
    drawCircle(color = Color(0xFF010612), radius = pupilR, center = center)
    drawCircle(color = hot.copy(alpha = 0.92f), radius = pupilR, center = center, style = Stroke(width = radius * 0.035f))

    // Center pinpoint specular light inside pupil (Fx.hlsl line 171)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(IceWhite, hot.copy(alpha = 0.4f), Color.Transparent),
            center = center,
            radius = pupilR * 0.55f,
        ),
        radius = pupilR * 0.55f,
        center = center,
    )

    // Iconic tilted oval glass dome reflection highlight (hl in Fx.hlsl line 194)
    rotate(degrees = -28f, pivot = Offset(center.x - radius * 0.34f, center.y - radius * 0.36f)) {
        drawOval(
            color = Color.White.copy(alpha = 0.88f),
            topLeft = Offset(center.x - radius * 0.56f, center.y - radius * 0.44f),
            size = Size(radius * 0.44f, radius * 0.16f),
        )
    }
    // Lower-right subtle bounce glint
    drawOval(
        color = hot.copy(alpha = 0.36f),
        topLeft = Offset(center.x + radius * 0.16f, center.y + radius * 0.38f),
        size = Size(radius * 0.24f, radius * 0.10f),
    )
}

/**
 * Exact reverse-engineered Deep Focus 12-point golden geometric lattice iris (`lattice()` in Fx.hlsl, deep-focus.jpg).
 */
private fun DrawScope.drawGoldenLatticeIris(
    center: Offset,
    radius: Float,
    rotation: Float,
    morph: Float,
    breathe: Float,
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFD64A), Color(0xFFD97706), Color(0xFF3A1602)),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )

    // Exact 12-point star lattice: each vertex joined to the 5th vertex after it around open center
    val latticeR = radius * 0.80f
    val pts = List(12) { i ->
        val rad = (i * 30.0 + rotation * 0.45 - 90.0) * (PI / 180.0)
        Offset(center.x + (latticeR * cos(rad)).toFloat(), center.y + (latticeR * sin(rad)).toFloat())
    }
    val ink = Color(0xFF281002).copy(alpha = 0.86f * morph)
    for (i in 0 until 12) {
        val next = (i + 5) % 12
        drawLine(ink, pts[i], pts[next], strokeWidth = (radius * 0.045f).coerceAtLeast(2f))
        drawCircle(color = ink, radius = radius * 0.055f, center = pts[i])
    }
    drawCircle(color = ink, radius = latticeR, center = center, style = Stroke(width = radius * 0.038f))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFF7D6), FocusGold, Color(0xFF78350F)),
            center = center,
            radius = radius * (0.20f + 0.03f * breathe),
        ),
        radius = radius * (0.20f + 0.03f * breathe),
        center = center,
    )

    // Dome highlight
    rotate(degrees = -28f, pivot = Offset(center.x - radius * 0.34f, center.y - radius * 0.36f)) {
        drawOval(
            color = Color.White.copy(alpha = 0.85f),
            topLeft = Offset(center.x - radius * 0.54f, center.y - radius * 0.42f),
            size = Size(radius * 0.40f, radius * 0.14f),
        )
    }
    drawCircle(color = FocusGoldHot, radius = radius * 0.96f, center = center, style = Stroke(width = radius * 0.04f))
}

private fun DrawScope.drawCrimsonSharinganIris(
    center: Offset,
    radius: Float,
    rotation: Float,
    morph: Float,
    breathe: Float,
) {
    val crimsonBright = Color(0xFFFF2126)
    val ink = Color(0xFF0A0304)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(crimsonBright, Color(0xFFB91C1C), Color(0xFF45070B)),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
    drawCircle(color = ink, radius = radius, center = center, style = Stroke(width = radius * 0.08f))

    val bladeScale = 0.55f + 0.45f * morph
    rotate(degrees = rotation * 1.45f, pivot = center) {
        val mR = radius * 0.88f * bladeScale
        val path = Path().apply {
            for (i in 0 until 3) {
                val a0 = (i * 120.0 - 90.0) * (PI / 180.0)
                val aMid = (i * 120.0 - 30.0) * (PI / 180.0)
                val aNext = ((i + 1) * 120.0 - 90.0) * (PI / 180.0)
                val tipX = center.x + (mR * cos(a0)).toFloat()
                val tipY = center.y + (mR * sin(a0)).toFloat()
                val nextTipX = center.x + (mR * cos(aNext)).toFloat()
                val nextTipY = center.y + (mR * sin(aNext)).toFloat()
                val ctrlX = center.x + (mR * 0.46f * cos(aMid)).toFloat()
                val ctrlY = center.y + (mR * 0.46f * sin(aMid)).toFloat()
                if (i == 0) moveTo(tipX, tipY)
                quadraticTo(ctrlX, ctrlY, nextTipX, nextTipY)
            }
            close()
        }
        drawPath(path, color = ink.copy(alpha = morph))
        drawCircle(color = crimsonBright, radius = radius * (0.14f + 0.02f * breathe), center = center)
        drawCircle(color = ink, radius = radius * 0.055f, center = center)
    }
}
