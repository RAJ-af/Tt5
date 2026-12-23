package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.mcp.McpServerState
import com.example.mcp.McpServerStatus
import com.example.mcp.McpUrlValidator
import com.example.mcp.UrlValidationResult
import com.example.ui.theme.ItachiTokens
import com.example.voice.IRA_LIVE_VOICES
import com.example.voice.LiveVoiceStatus

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeminiLiveVoiceCard(
    liveStatus: LiveVoiceStatus,
    onToggleLiveEnabled: (Boolean) -> Unit,
    onSelectVoice: (String) -> Unit,
    onPreviewVoice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = ItachiTokens.colors
    val selectedOption = remember(liveStatus.selectedVoice) {
        IRA_LIVE_VOICES.firstOrNull { it.name == liveStatus.selectedVoice } ?: IRA_LIVE_VOICES.first()
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Gemini Live Voice",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = liveStatus.activeEngineLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = liveStatus.liveEnabled,
                    onCheckedChange = onToggleLiveEnabled,
                    modifier = Modifier.testTag("live_voice_toggle"),
                )
            }

            if (!liveStatus.lastError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = semantic.warningContainer,
                    border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Last Live error (fell back to Android TTS): ${liveStatus.lastError}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Text(
                text = "Voice Picker · ${selectedOption.name} (${selectedOption.tone})",
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = selectedOption.bestFor,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IRA_LIVE_VOICES.forEach { voice ->
                    FilterChip(
                        selected = liveStatus.selectedVoice == voice.name,
                        onClick = { onSelectVoice(voice.name) },
                        label = { Text(voice.name) },
                        modifier = Modifier.testTag("voice_option_${voice.name.lowercase()}"),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    onClick = { onPreviewVoice(liveStatus.selectedVoice) },
                    enabled = !liveStatus.previewBusy,
                    modifier = Modifier.testTag("preview_live_voice_button"),
                ) {
                    if (liveStatus.previewBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Icon(Icons.Outlined.PlayArrow, null, Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (liveStatus.previewBusy) "Previewing…" else "Preview ${liveStatus.selectedVoice}")
                }
                if (liveStatus.interruptionCount > 0) {
                    StatusPill(
                        text = "${liveStatus.interruptionCount} barge-in",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (liveStatus.previewStatusText.isNotBlank()) {
                Text(
                    text = liveStatus.previewStatusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun McpServersCard(
    servers: List<McpServerState>,
    onAddServer: (name: String, url: String) -> Unit,
    onRefreshServer: (serverId: String) -> Unit,
    onToggleServer: (serverId: String, enabled: Boolean) -> Unit,
    onRemoveServer: (serverId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val semantic = ItachiTokens.colors
    var showAddDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(semantic.verified.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Hub,
                        contentDescription = null,
                        tint = semantic.verified,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MCP Servers (No Login)",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Connect external Streamable HTTP tools · asks before writes",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("add_mcp_server_button"),
                ) {
                    Icon(Icons.Outlined.Add, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }

            if (servers.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No MCP servers added yet. Tap Add and paste a no-login https:// MCP server URL to connect its tools to Ira.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else {
                servers.forEach { state ->
                    McpServerRow(
                        state = state,
                        onRefresh = { onRefreshServer(state.config.id) },
                        onToggle = { onToggleServer(state.config.id, it) },
                        onRemove = { onRemoveServer(state.config.id) },
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddMcpServerDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { name, url ->
                onAddServer(name, url)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun McpServerRow(
    state: McpServerState,
    onRefresh: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onRemove: () -> Unit,
) {
    val semantic = ItachiTokens.colors
    var expanded by remember { mutableStateOf(false) }

    val statusTint = when {
        !state.config.enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        state.status == McpServerStatus.CONNECTED -> semantic.verified
        state.status == McpServerStatus.CONNECTING -> MaterialTheme.colorScheme.primary
        state.status == McpServerStatus.ERROR -> MaterialTheme.colorScheme.error
        else -> semantic.warning
    }
    val statusText = when {
        !state.config.enabled -> "DISABLED"
        state.status == McpServerStatus.CONNECTED -> "CONNECTED · ${state.tools.size} TOOLS"
        else -> state.status.label.uppercase()
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, statusTint.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(state.config.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        state.config.url,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = state.config.enabled,
                    onCheckedChange = onToggle,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatusPill(text = statusText, tint = statusTint)
                Spacer(Modifier.weight(1f))
                if (state.tools.isNotEmpty()) {
                    IconButton(onClick = { expanded = !expanded }) {
                        Icon(
                            imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = if (expanded) "Hide tools" else "Show tools",
                        )
                    }
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = state.config.enabled && state.status != McpServerStatus.CONNECTING,
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh MCP server")
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove MCP server")
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            AnimatedVisibility(visible = expanded && state.tools.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Spacer(Modifier.height(2.dp))
                    state.tools.forEach { tool ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = tool.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.weight(1f),
                                    )
                                    StatusPill(
                                        text = if (tool.requiresConfirmation) "WRITE · ASKS" else "READ",
                                        tint = if (tool.requiresConfirmation) semantic.warning else semantic.verified,
                                    )
                                }
                                Text(
                                    text = tool.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddMcpServerDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, url: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add MCP Server") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Only no-login Streamable HTTP MCP endpoints are supported. Write actions always ask before running.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("mcp_name_input"),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        validationError = null
                    },
                    label = { Text("Server URL (https://...)") },
                    placeholder = { Text("https://example.com/mcp") },
                    singleLine = true,
                    isError = validationError != null,
                    supportingText = validationError?.let { err -> { Text(err) } },
                    modifier = Modifier.fillMaxWidth().testTag("mcp_url_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when (val check = McpUrlValidator.validate(url)) {
                        is UrlValidationResult.Invalid -> validationError = check.reason
                        is UrlValidationResult.Valid -> onAdd(name, check.normalizedUrl)
                    }
                },
                modifier = Modifier.testTag("mcp_save_server_button"),
            ) {
                Text("Connect")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
