package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.ControlActionId
import com.example.core.WorkflowRunStep
import com.example.ui.theme.ItachiTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControlActionsLauncherCard(
    activeSteps: List<WorkflowRunStep>,
    onLaunchAction: (ControlActionId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = ItachiTokens.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Bolt, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Text("CONTROL — Safe Android Actions", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                StatusPill("INTENTS", semantic.verified)
            }
            Text(
                "Launch creator tools via official Android Intents and Share sheets. Actions halt immediately if Guardian Emergency Stop is active.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ControlActionId.entries.forEach { action ->
                    AssistChip(
                        onClick = { onLaunchAction(action) },
                        label = { Text(action.label) },
                        leadingIcon = { Icon(Icons.Outlined.OpenInNew, null, Modifier.size(15.dp)) },
                        modifier = Modifier.testTag("control_action_${action.name.lowercase()}"),
                    )
                }
            }
            if (activeSteps.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Workflow Simulation (No Real Action Checked)", style = MaterialTheme.typography.labelMedium)
                        activeSteps.forEach { step ->
                            val tint = when (step.state) {
                                "SIMULATED" -> semantic.warning
                                "RUNNING" -> MaterialTheme.colorScheme.primary
                                "CANCELLED", "FAILED" -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.PlayArrow, null, Modifier.size(14.dp), tint = tint)
                                Spacer(Modifier.width(4.dp))
                                Text("${step.index}. ${step.title}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                StatusPill(step.state, tint)
                            }
                        }
                    }
                }
            }
        }
    }
}
