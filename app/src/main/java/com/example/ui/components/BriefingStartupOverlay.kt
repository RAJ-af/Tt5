package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CoreTheme
import com.example.core.OpticalCoreState
import com.example.core.StartupPhase
import com.example.ui.theme.ItachiTokens
import kotlinx.coroutines.delay

@Composable
fun BriefingStartupOverlay(
    coreTheme: CoreTheme,
    reducedMotion: Boolean,
    firestoreConnected: Boolean,
    voiceReady: Boolean,
    aiReady: Boolean? = null,
    aiStatusText: String = "Checking Gemini…",
    aiError: String? = null,
    onFinished: () -> Unit,
) {
    var phase by remember { mutableStateOf(StartupPhase.DORMANT) }
    val semantic = ItachiTokens.colors

    LaunchedEffect(reducedMotion) {
        val step = if (reducedMotion) 120L else 300L
        for (p in listOf(
            StartupPhase.INITIAL_ACTIVATION,
            StartupPhase.ASSEMBLY,
            StartupPhase.ALIGNMENT,
            StartupPhase.OPTICAL_ACTIVATION,
            StartupPhase.READINESS,
            StartupPhase.GREETING,
        )) {
            phase = p
            delay(step)
        }
        phase = StartupPhase.AMBIENT
        onFinished()
    }

    val progress by animateFloatAsState(
        targetValue = (phase.ordinal + 1).toFloat() / StartupPhase.entries.size.toFloat(),
        animationSpec = tween(260),
        label = "startup_progress",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(24.dp),
    ) {
        TextButton(
            onClick = onFinished,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .testTag("startup_skip_button"),
        ) {
            Text(stringResource(R.string.action_skip))
        }

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OpticalCore(
                coreTheme = coreTheme,
                state = if (phase.ordinal >= StartupPhase.OPTICAL_ACTIVATION.ordinal) {
                    OpticalCoreState.FAST_THINKING
                } else OpticalCoreState.IDLE,
                size = 180.dp,
                reducedMotion = reducedMotion,
                assemblyProgress = 0.45f + progress * 0.55f,
            )
            Spacer(Modifier.height(28.dp))
            Text(
                text = "ITACHI",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = phase.label.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(18.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(0.68f),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.Start,
            ) {
                val aiIsFallback = aiReady == true && !aiError.isNullOrBlank()
                val aiRowOk = if (aiIsFallback) false else aiReady
                val aiErrTint = if (aiIsFallback) semantic.warning else MaterialTheme.colorScheme.error
                InitStatusRow("Firebase AI Logic", aiStatusText, aiRowOk, semantic.verified, aiErrTint)
                if (!aiError.isNullOrBlank()) {
                    Text(
                        text = aiError,
                        style = MaterialTheme.typography.labelSmall,
                        color = aiErrTint,
                    )
                }
                InitStatusRow("Cloud Memory Sync", if (firestoreConnected) "Connected" else "Syncing…", if (firestoreConnected) true else null, semantic.verified, MaterialTheme.colorScheme.error)
                InitStatusRow("Voice Fallback", if (voiceReady) "TTS Ready" else "Initializing…", if (voiceReady) true else null, semantic.verified, MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun InitStatusRow(
    label: String,
    status: String,
    ok: Boolean?,
    okColor: androidx.compose.ui.graphics.Color,
    errColor: androidx.compose.ui.graphics.Color,
) {
    val tint = when (ok) {
        true -> okColor
        false -> errColor
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val icon = when (ok) {
        true -> Icons.Outlined.CheckCircle
        false -> Icons.Outlined.ErrorOutline
        null -> Icons.Outlined.Schedule
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = status,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "· $status",
            style = MaterialTheme.typography.labelSmall,
            color = tint,
        )
    }
}
