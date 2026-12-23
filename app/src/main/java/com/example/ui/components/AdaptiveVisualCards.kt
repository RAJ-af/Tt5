package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddTask
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.BusinessCenter
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.core.ControlActionEngine
import com.example.core.ControlActionId
import com.example.ui.theme.ItachiTokens

@Composable
fun AdaptiveVisualCard(
    cardType: String,
    title: String,
    subtitle: String,
    items: List<String>,
    modelName: String,
    latencyMs: Long,
    onCreateSuggestedTask: ((String) -> Unit)? = null,
    suggestedTaskTitle: String = "",
    modifier: Modifier = Modifier,
) {
    val visibleItems = items.map { it.trim() }.filter { it.isNotEmpty() }
    if (cardType.isBlank() || cardType == "NONE" || (title.isBlank() && visibleItems.isEmpty())) return
    if (cardType == "CHECKLIST" && visibleItems.isEmpty()) return
    val semantic = ItachiTokens.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val (accent, icon) = when (cardType) {
        "RISK_ALERT" -> semantic.warning to Icons.Outlined.WarningAmber
        "SPONSOR" -> MaterialTheme.colorScheme.primary to Icons.Outlined.BusinessCenter
        "TIMELINE" -> MaterialTheme.colorScheme.primary to Icons.Outlined.Schedule
        "COMPARISON" -> MaterialTheme.colorScheme.secondary to Icons.Outlined.CompareArrows
        "CHECKLIST" -> semantic.verified to Icons.Outlined.Checklist
        "PORTRAIT" -> MaterialTheme.colorScheme.primary to Icons.Outlined.Person
        "PRODUCT" -> MaterialTheme.colorScheme.primary to Icons.Outlined.Devices
        "CODE" -> semantic.verified to Icons.Outlined.Code
        "MAP_ROUTE" -> MaterialTheme.colorScheme.primary to Icons.Outlined.Map
        "METRICS" -> MaterialTheme.colorScheme.primary to Icons.Outlined.Analytics
        "PROGRESS" -> MaterialTheme.colorScheme.primary to Icons.Outlined.Speed
        "MEDIA" -> semantic.warning to Icons.Outlined.Movie
        else -> MaterialTheme.colorScheme.primary to Icons.Outlined.Lightbulb
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = cardType,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = cardType.replace('_', ' '),
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                )
                Spacer(Modifier.weight(1f))
                if (modelName.isNotBlank()) {
                    Text(
                        text = if (latencyMs > 0) "${latencyMs}ms" else modelName.take(12),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (title.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (cardType == "PROGRESS") {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = accent)
            }
            if (visibleItems.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                if (cardType == "CODE") {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = visibleItems.joinToString("\n"),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        visibleItems.forEachIndexed { idx, bullet ->
                            Row(verticalAlignment = Alignment.Top) {
                                Text(
                                    text = if (cardType == "TIMELINE") "${idx + 1}." else "•",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = accent,
                                    modifier = Modifier.width(if (cardType == "TIMELINE") 18.dp else 12.dp),
                                )
                                Text(
                                    text = bullet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (cardType == "CODE" && visibleItems.isNotEmpty()) {
                    TextButton(
                        onClick = { clipboard.setText(AnnotatedString(visibleItems.joinToString("\n"))) },
                    ) {
                        Icon(Icons.Outlined.ContentCopy, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy")
                    }
                }
                if (cardType == "MAP_ROUTE") {
                    TextButton(
                        onClick = {
                            ControlActionEngine.executeIntentAction(
                                context,
                                ControlActionId.OPEN_MAPS,
                                title.ifBlank { items.firstOrNull().orEmpty() },
                            )
                        },
                    ) {
                        Icon(Icons.Outlined.Map, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Open Maps")
                    }
                }
                if (onCreateSuggestedTask != null && suggestedTaskTitle.isNotBlank()) {
                    TextButton(
                        onClick = { onCreateSuggestedTask(suggestedTaskTitle) },
                    ) {
                        Icon(Icons.Outlined.AddTask, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Track: ${suggestedTaskTitle.take(28)}")
                    }
                }
            }
        }
    }
}
