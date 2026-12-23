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
import kotlin.math.cos
import kotlin.math.sin

/**
 * Procedural vector Optical Core.
 * - ORIGINAL: Public-safe precision cyan-graphite aperture with 3 balanced iris blades.
 * - THEMED_SHARINGAN: Accurate 3-tomoe Sharingan for standard routing, smoothly
 *   morphing into a 3-bladed Mangekyo pattern when advanced reasoning is genuinely active.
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
    val cdText = stringResource(R.string.cd_optical_core)

    val isAdvanced = state == OpticalCoreState.DEEP_REASONING || state == OpticalCoreState.EXECUTING
    val isActive = state != OpticalCoreState.DORMANT && state != OpticalCoreState.IDLE

    val morphTarget = if (isAdvanced) 1f else 0f
    val morph by animateFloatAsState(
        targetValue = morphTarget,
        animationSpec = if (reducedMotion) tween(120) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "core_morph",
    )

    val pulseScale by animateFloatAsState(
        targetValue = when (state) {
            OpticalCoreState.LISTENING -> 1.06f
            OpticalCoreState.DEEP_REASONING, OpticalCoreState.EXECUTING -> 1.04f
            OpticalCoreState.SPEAKING -> 1.03f
            OpticalCoreState.VERIFIED -> 1.05f
            else -> 1.0f
        },
        animationSpec = if (reducedMotion) tween(80) else spring(stiffness = Spring.StiffnessMediumLow),
        label = "core_scale",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "core_spin")
    val spinDuration = when (state) {
        OpticalCoreState.DEEP_REASONING, OpticalCoreState.EXECUTING -> 3200
        OpticalCoreState.FAST_THINKING -> 4200
        OpticalCoreState.LISTENING -> 6400
        OpticalCoreState.SPEAKING -> 7600
        else -> 22000
    }
    val rotation by if (reducedMotion || (!isActive && state == OpticalCoreState.DORMANT)) {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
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
        remember { androidx.compose.runtime.mutableFloatStateOf(0.5f) }
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "core_breathe",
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
        OpticalCoreState.WARNING -> semantic.warning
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

            // Subtle ambient outer halo (restrained, never heavy neon)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        stateAccent.copy(alpha = if (isActive) 0.20f + 0.12f * breathe else 0.08f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = r * 1.15f,
                ),
                radius = r * 1.15f,
                center = center,
            )

            // Calibrated outer telemetry ticks
            val tickRadiusOuter = r * 0.96f
            val tickRadiusInner = r * 0.90f
            for (i in 0 until 24) {
                val angleDeg = i * 15f - rotation * 0.18f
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
                    color = stateAccent.copy(alpha = if (i % 3 == 0) 0.55f else 0.18f),
                    start = p1,
                    end = p2,
                    strokeWidth = if (i % 3 == 0) 2.2f else 1.2f,
                    cap = StrokeCap.Round,
                )
            }

            if (coreTheme == CoreTheme.THEMED_SHARINGAN) {
                drawThemedOpticalCore(center, r * 0.80f, rotation, morph, breathe, isActive)
            } else {
                drawOriginalApertureCore(
                    center = center,
                    radius = r * 0.80f,
                    rotation = rotation,
                    morph = morph,
                    breathe = breathe,
                    accent = stateAccent,
                    surface = surfaceColor,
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
    isActive: Boolean,
) {
    // Deep graphite base disc
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF141B27), Color(0xFF0A0E15)),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )

    // Outer segmented precision arc ring
    rotate(degrees = -rotation * 0.45f, pivot = center) {
        val ringR = radius * 0.90f
        val topLeft = Offset(center.x - ringR, center.y - ringR)
        val arcSize = Size(ringR * 2f, ringR * 2f)
        for (i in 0 until 3) {
            drawArc(
                color = accent.copy(alpha = 0.72f),
                startAngle = i * 120f + 12f,
                sweepAngle = 72f + morph * 18f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = radius * 0.048f, cap = StrokeCap.Round),
            )
        }
    }

    // 3 balanced curved orbital aperture blades (tighten inward in Advanced/Deep mode)
    rotate(degrees = rotation * (0.55f + morph * 0.9f), pivot = center) {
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
                    color = Color(0xFFE2E8F0).copy(alpha = 0.88f - morph * 0.12f),
                )
            }
        }
    }

    // Inner optical ring
    drawCircle(
        color = accent,
        radius = radius * (0.37f - morph * 0.05f),
        center = center,
        style = Stroke(width = radius * 0.045f),
    )

    // Central crystalline pupil
    val pupilR = radius * (0.20f + if (isActive) 0.05f * breathe else 0f)
    drawCircle(
        color = surface.copy(alpha = 0.95f),
        radius = pupilR * 1.15f,
        center = center,
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFFFFF), accent),
            center = Offset(center.x - pupilR * 0.22f, center.y - pupilR * 0.22f),
            radius = pupilR * 1.35f,
        ),
        radius = pupilR * (0.68f + morph * 0.18f),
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

    // Crimson iris base
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(crimsonBright, Color(0xFFB91C1C), crimsonDeep),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )

    // Outer limbal ring
    drawCircle(
        color = ink,
        radius = radius,
        center = center,
        style = Stroke(width = radius * 0.085f),
    )

    // Standard 3-tomoe Sharingan layer (fades/rotates inward during morph into Mangekyo)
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
                    // Tomoe head
                    drawCircle(
                        color = ink.copy(alpha = tomoeAlpha),
                        radius = headR,
                        center = Offset(tx, ty),
                    )
                    // Curved comma tail hugging the inner ring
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
        // Standard central pupil
        drawCircle(
            color = ink.copy(alpha = tomoeAlpha),
            radius = radius * (0.18f + if (isActive) 0.02f * breathe else 0f),
            center = center,
        )
    }

    // Advanced Itachi Mangekyo 3-bladed shuriken layer (expands & locks in as morph -> 1f)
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

            // Central crimson core opening inside the 3-bladed Mangekyo pattern
            drawCircle(
                color = crimsonBright.copy(alpha = morph),
                radius = radius * 0.145f * bladeScale,
                center = center,
            )
            // Subtle inner dark ring
            drawCircle(
                color = ink.copy(alpha = morph * 0.85f),
                radius = radius * 0.055f * bladeScale,
                center = center,
            )
        }
    }
}
