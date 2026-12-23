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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CoreTheme
import com.example.core.OpticalCoreState
import com.example.ui.theme.ItachiTokens
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Procedural theme-aware Optical Core with unmistakable motion states:
 * - LISTENING: concentric acoustic ripple rings + responsive glow.
 * - FAST_THINKING / DEEP_REASONING / EXECUTING: calibrated spinning orbital arc sweep.
 * - SPEAKING: smooth radial harmonic voice bars animating around the aperture.
 * - INTERRUPTED / WARNING: calm amber double-ring pulse.
 * - VERIFIED: emerald confirmation halo.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OpticalCore(
    coreTheme: CoreTheme,
    state: OpticalCoreState,
    size: Dp = 180.dp,
    reducedMotion: Boolean = false,
    assemblyProgress: Float = 1f,
    onTap: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val semantic = ItachiTokens.colors
    val primaryColor = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surface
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
        label = "core_morph",
    )

    val pulseScale by animateFloatAsState(
        targetValue = when (state) {
            OpticalCoreState.LISTENING -> 1.05f
            OpticalCoreState.DEEP_REASONING, OpticalCoreState.EXECUTING -> 1.04f
            OpticalCoreState.SPEAKING -> 1.04f
            OpticalCoreState.VERIFIED -> 1.03f
            OpticalCoreState.INTERRUPTED -> 0.97f
            else -> 1.0f
        },
        animationSpec = if (reducedMotion) tween(80) else spring(stiffness = Spring.StiffnessMediumLow),
        label = "core_scale",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "core_motion")
    val spinDuration = when (state) {
        OpticalCoreState.DEEP_REASONING, OpticalCoreState.EXECUTING -> 2400
        OpticalCoreState.FAST_THINKING -> 3000
        OpticalCoreState.LISTENING -> 5600
        OpticalCoreState.SPEAKING -> 6200
        else -> 24000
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
            label = "core_rotation",
        )
    }

    val breathe by if (reducedMotion || !isActive) {
        remember { mutableFloatStateOf(0.45f) }
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0.2f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when {
                        isSpeaking -> 580
                        isListening -> 980
                        isAlert -> 700
                        else -> 1250
                    },
                    easing = FastOutSlowInEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "core_breathe",
        )
    }

    val waveProgress by if (reducedMotion || (!isListening && !isSpeaking)) {
        remember { mutableFloatStateOf(0f) }
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (isSpeaking) 1100 else 1700, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "core_wave",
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

    val stateAccent = when (state) {
        OpticalCoreState.VERIFIED -> semantic.verified
        OpticalCoreState.WARNING, OpticalCoreState.INTERRUPTED -> semantic.warning
        OpticalCoreState.DEEP_REASONING, OpticalCoreState.EXECUTING ->
            if (coreTheme == CoreTheme.THEMED_SHARINGAN) semantic.opticalCrimson else primaryColor
        else ->
            if (coreTheme == CoreTheme.THEMED_SHARINGAN) semantic.opticalCrimson else primaryColor
    }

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

            // Ambient outer aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        stateAccent.copy(alpha = if (isActive) (0.20f + 0.14f * breathe) else 0.08f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = r * 1.12f,
                ),
                radius = r * 1.12f,
                center = center,
            )

            // LISTENING: Expanding acoustic ripple rings
            if (isListening && !reducedMotion) {
                for (i in 0..1) {
                    val phase = (waveProgress + i * 0.5f) % 1f
                    val ringRadius = r * (0.76f + phase * 0.30f)
                    val alpha = (1f - phase) * 0.55f
                    drawCircle(
                        color = stateAccent.copy(alpha = alpha),
                        radius = ringRadius,
                        center = center,
                        style = Stroke(width = 2.6f),
                    )
                }
            }

            // SPEAKING: Smooth animated radial voice equalizer bars
            if (isSpeaking) {
                val barCount = 24
                val innerBarR = r * 0.84f
                for (i in 0 until barCount) {
                    val angleDeg = i * (360f / barCount) + rotation * 0.2f
                    val rad = angleDeg * (PI / 180.0)
                    val harmonic = abs(sin((waveProgress * 2.0 * PI) + i * 0.72)).toFloat()
                    val len = r * (0.045f + 0.125f * harmonic)
                    val p1 = Offset(
                        center.x + (innerBarR * cos(rad)).toFloat(),
                        center.y + (innerBarR * sin(rad)).toFloat(),
                    )
                    val p2 = Offset(
                        center.x + ((innerBarR + len) * cos(rad)).toFloat(),
                        center.y + ((innerBarR + len) * sin(rad)).toFloat(),
                    )
                    drawLine(
                        color = stateAccent.copy(alpha = 0.48f + 0.46f * harmonic),
                        start = p1,
                        end = p2,
                        strokeWidth = (r * 0.032f).coerceIn(2.2f, 5.2f),
                        cap = StrokeCap.Round,
                    )
                }
            } else {
                // THINKING: sweeping orbital progress arcs
                if (isThinking) {
                    val orbitR = r * 0.94f
                    val topLeft = Offset(center.x - orbitR, center.y - orbitR)
                    val arcSize = Size(orbitR * 2f, orbitR * 2f)
                    rotate(degrees = rotation * 1.35f, pivot = center) {
                        drawArc(
                            color = stateAccent.copy(alpha = 0.9f),
                            startAngle = 0f,
                            sweepAngle = 78f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = (r * 0.042f).coerceAtLeast(3f), cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = stateAccent.copy(alpha = 0.45f),
                            startAngle = 180f,
                            sweepAngle = 52f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = (r * 0.03f).coerceAtLeast(2f), cap = StrokeCap.Round),
                        )
                    }
                }

                // Calibrated telemetry ticks
                val tickRadiusOuter = r * 0.92f
                val tickRadiusInner = r * 0.86f
                for (i in 0 until 24) {
                    val angleDeg = i * 15f - rotation * 0.14f
                    val rad = angleDeg * (PI / 180.0)
                    val p1 = Offset(
                        center.x + (tickRadiusInner * cos(rad)).toFloat(),
                        center.y + (tickRadiusInner * sin(rad)).toFloat(),
                    )
                    val p2 = Offset(
                        center.x + (tickRadiusOuter * cos(rad)).toFloat(),
                        center.y + (tickRadiusOuter * sin(rad)).toFloat(),
                    )
                    drawLine(
                        color = stateAccent.copy(alpha = if (i % 3 == 0) 0.50f else 0.16f),
                        start = p1,
                        end = p2,
                        strokeWidth = if (i % 3 == 0) 2.2f else 1.2f,
                        cap = StrokeCap.Round,
                    )
                }
            }

            // INTERRUPTED / WARNING double pulse halo
            if (isAlert) {
                drawCircle(
                    color = stateAccent.copy(alpha = 0.35f + 0.35f * breathe),
                    radius = r * 0.98f,
                    center = center,
                    style = Stroke(width = 2.4f),
                )
            }

            if (coreTheme == CoreTheme.THEMED_SHARINGAN) {
                drawThemedOpticalCore(center, r * 0.76f, rotation, morph, breathe, isActive)
            } else {
                drawOriginalApertureCore(
                    center = center,
                    radius = r * 0.76f,
                    rotation = rotation,
                    morph = morph,
                    breathe = breathe,
                    accent = stateAccent,
                    surface = surfaceColor,
                    isDark = isDark,
                    isActive = isActive,
                )
            }
        }
    }
}

private fun DrawScope.drawOriginalApertureCore(
    center: Offset,
    radius: Float,
    rotation: Float,
    morph: Float,
    breathe: Float,
    accent: Color,
    surface: Color,
    isDark: Boolean,
    isActive: Boolean,
) {
    // Theme-aware base disc (deep obsidian in dark mode, frosted pearl-slate in light mode)
    val baseColors = if (isDark) {
        listOf(Color(0xFF172131), Color(0xFF0A0F18))
    } else {
        listOf(Color(0xFFFFFFFF), Color(0xFFE2ECF5))
    }
    drawCircle(
        brush = Brush.radialGradient(colors = baseColors, center = center, radius = radius),
        radius = radius,
        center = center,
    )
    drawCircle(
        color = accent.copy(alpha = if (isDark) 0.28f else 0.36f),
        radius = radius,
        center = center,
        style = Stroke(width = radius * 0.032f),
    )

    // Outer segmented precision arc ring
    rotate(degrees = -rotation * 0.45f, pivot = center) {
        val ringR = radius * 0.88f
        val topLeft = Offset(center.x - ringR, center.y - ringR)
        val arcSize = Size(ringR * 2f, ringR * 2f)
        for (i in 0 until 3) {
            drawArc(
                color = accent.copy(alpha = 0.78f),
                startAngle = i * 120f + 12f,
                sweepAngle = 70f + morph * 20f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = radius * 0.05f, cap = StrokeCap.Round),
            )
        }
    }

    // 3 curved balanced iris blades
    val bladeColor = if (isDark) Color(0xFFE2E8F0) else Color(0xFF1E293B)
    rotate(degrees = rotation * (0.52f + morph * 0.85f), pivot = center) {
        for (i in 0 until 3) {
            rotate(degrees = i * 120f, pivot = center) {
                val innerR = radius * (0.44f - morph * 0.12f)
                val blade = Path().apply {
                    moveTo(center.x, center.y - innerR)
                    cubicTo(
                        center.x + radius * (0.42f + morph * 0.14f),
                        center.y - radius * 0.62f,
                        center.x + radius * 0.74f,
                        center.y - radius * 0.12f,
                        center.x + radius * 0.56f,
                        center.y + radius * 0.36f,
                    )
                    cubicTo(
                        center.x + radius * 0.40f,
                        center.y - radius * 0.06f,
                        center.x + radius * 0.24f,
                        center.y - innerR * 0.85f,
                        center.x,
                        center.y - innerR,
                    )
                    close()
                }
                drawPath(
                    path = blade,
                    color = bladeColor.copy(alpha = (if (isDark) 0.86f else 0.78f) - morph * 0.10f),
                )
            }
        }
    }

    // Inner optical ring
    drawCircle(
        color = accent,
        radius = radius * (0.37f - morph * 0.05f),
        center = center,
        style = Stroke(width = radius * 0.048f),
    )

    // Crystalline core pupil
    val pupilR = radius * (0.20f + if (isActive) 0.055f * breathe else 0f)
    drawCircle(
        color = surface.copy(alpha = 0.96f),
        radius = pupilR * 1.15f,
        center = center,
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFFFFF), accent),
            center = Offset(center.x - pupilR * 0.22f, center.y - pupilR * 0.22f),
            radius = pupilR * 1.35f,
        ),
        radius = pupilR * (0.70f + morph * 0.18f),
        center = center,
    )
}

private fun DrawScope.drawThemedOpticalCore(
    center: Offset,
    radius: Float,
    rotation: Float,
    morph: Float,
    breathe: Float,
    isActive: Boolean,
) {
    val crimsonBright = Color(0xFFE11D2A)
    val crimsonDeep = Color(0xFF7A0710)
    val ink = Color(0xFF090A0D)

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(crimsonBright, Color(0xFFB91C1C), crimsonDeep),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
    drawCircle(
        color = ink,
        radius = radius,
        center = center,
        style = Stroke(width = radius * 0.085f),
    )

    val tomoeAlpha = (1f - morph * 1.15f).coerceIn(0f, 1f)
    if (tomoeAlpha > 0.01f) {
        val innerRingR = radius * (0.56f - morph * 0.14f)
        drawCircle(
            color = ink.copy(alpha = tomoeAlpha),
            radius = innerRingR,
            center = center,
            style = Stroke(width = radius * 0.032f),
        )
        rotate(degrees = rotation * 0.65f + morph * 90f, pivot = center) {
            for (i in 0 until 3) {
                rotate(degrees = i * 120f, pivot = center) {
                    val tx = center.x
                    val ty = center.y - innerRingR
                    val headR = radius * 0.105f * (1f - morph * 0.35f)
                    drawCircle(
                        color = ink.copy(alpha = tomoeAlpha),
                        radius = headR,
                        center = Offset(tx, ty),
                    )
                    val tail = Path().apply {
                        moveTo(tx, ty - headR * 0.92f)
                        quadraticTo(
                            tx + radius * 0.18f,
                            ty - radius * 0.07f,
                            tx + radius * 0.17f,
                            ty + radius * 0.12f,
                        )
                        quadraticTo(
                            tx + radius * 0.09f,
                            ty + radius * 0.02f,
                            tx - headR * 0.1f,
                            ty + headR * 0.85f,
                        )
                        close()
                    }
                    drawPath(tail, color = ink.copy(alpha = tomoeAlpha))
                }
            }
        }
        drawCircle(
            color = ink.copy(alpha = tomoeAlpha),
            radius = radius * (0.18f + if (isActive) 0.02f * breathe else 0f),
            center = center,
        )
    }

    if (morph > 0.02f) {
        val bladeScale = 0.55f + 0.45f * morph
        rotate(degrees = rotation * 1.45f - (1f - morph) * 80f, pivot = center) {
            val mR = radius * 0.90f * bladeScale
            val mangekyoPath = Path().apply {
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
            drawPath(mangekyoPath, color = ink.copy(alpha = morph))
            drawCircle(
                color = crimsonBright.copy(alpha = morph),
                radius = radius * 0.145f * bladeScale,
                center = center,
            )
            drawCircle(
                color = ink.copy(alpha = morph * 0.85f),
                radius = radius * 0.055f * bladeScale,
                center = center,
            )
        }
    }
}
