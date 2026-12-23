package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ConfirmationStatus
import com.example.core.MemoryCategory
import com.example.core.PermissionDecision
import com.example.core.TaskPriority
import com.example.core.TaskStatus
import com.example.core.safeEnum
import com.example.data.AuditEntry
import com.example.data.ItachiTask
import com.example.data.MemoryRecord
import com.example.data.OfflineActionItem
import com.example.data.WorkflowRecord
import com.example.ui.TransientUiState
import com.example.ui.components.EmptyHintCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ItachiTokens

@Composable
fun MemoryTasksScreen(
    tasks: List<ItachiTask>,
    memories: List<MemoryRecord>,
    workflows: List<WorkflowRecord>,
    audits: List<AuditEntry>,
    transient: TransientUiState,
    onAddTask: (String, String, String, String, Boolean) -> Unit,
    onTransitionTask: (ItachiTask, String, String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onAddMemory: (String, String, String, String, String) -> Unit,
    onCorrectMemory: (MemoryRecord, String, String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onImportDecisions: (String) -> Unit,
    onAddWorkflow: (String, String, String, String, String) -> Unit,
    onDeleteWorkflow: (String) -> Unit,
    onRunWorkflow: (WorkflowRecord) -> Unit,
    offlineQueue: List<OfflineActionItem>,
    onEnqueueOffline: (String) -> Unit,
    onReplayOffline: (OfflineActionItem) -> Unit,
    onDeleteOffline: (String) -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var showAddTask by remember { mutableStateOf(false) }
    var showAddMemory by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showAddWorkflow by remember { mutableStateOf(false) }
    var memoryToCorrect by remember { mutableStateOf<MemoryRecord?>(null) }

    val filteredMemories = remember(memories, search) {
        if (search.isBlank()) memories
        else memories.filter {
            it.title.contains(search, ignoreCase = true) ||
                it.content.contains(search, ignoreCase = true) ||
                it.category.contains(search, ignoreCase = true)
        }
    }

    Scaffold(
        floatingActionButton = {
            when (tab) {
                0 -> FloatingActionButton(onClick = { showAddTask = true }, modifier = Modifier.testTag("add_task_fab")) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add task")
                }
                1 -> FloatingActionButton(onClick = { showAddMemory = true }, modifier = Modifier.testTag("add_memory_fab")) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add memory")
                }
                2 -> FloatingActionButton(onClick = { showAddWorkflow = true }, modifier = Modifier.testTag("add_workflow_fab")) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add workflow")
                }
            }
        },
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text("Memory & Operations", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Explicit task states, durable facts with correction history & immutable audit trail",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("Tasks", "Memory", "Flows", "Audit").forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = tab == idx,
                            onClick = { tab = idx },
                            shape = SegmentedButtonDefaults.itemShape(idx, 4),
                        ) {
                            Text(label)
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp, top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (tab) {
                    0 -> {
                        if (tasks.isEmpty()) {
                            item {
                                EmptyHintCard(
                                    Icons.Outlined.TaskAlt,
                                    "No active tasks",
                                    "Tap + to queue a task or use a quick voice command like 'Add task: Export audio'.",
                                )
                            }
                        } else {
                            itemsIndexed(tasks, key = { idx, it -> it.id.ifBlank { "task_$idx" } }) { _, task ->
                                TaskCard(task, onTransitionTask, onDeleteTask)
                            }
                        }
                    }
                    1 -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = search,
                                    onValueChange = { search = it },
                                    placeholder = { Text("Search memory…") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("memory_search_input"),
                                )
                                OutlinedButton(
                                    onClick = { showImportDialog = true },
                                    modifier = Modifier.testTag("import_memory_button"),
                                ) {
                                    Icon(Icons.Outlined.UploadFile, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Import")
                                }
                            }
                        }
                        if (transient.memoryImportBusy) {
                            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
                        }
                        if (filteredMemories.isEmpty()) {
                            item {
                                EmptyHintCard(
                                    Icons.Outlined.Memory,
                                    "No memory records yet",
                                    "Store confirmed decisions, project facts, or paste exported ChatGPT/Claude notes to extract commitments.",
                                )
                            }
                        } else {
                            itemsIndexed(filteredMemories, key = { idx, it -> it.id.ifBlank { "mem_$idx" } }) { _, mem ->
                                MemoryCard(mem, { memoryToCorrect = mem }, { onDeleteMemory(mem.id) })
                            }
                        }
                    }
                    2 -> {
                        item {
                            var offlineNote by remember { mutableStateOf("") }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Offline Action Queue", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                        StatusPill("${offlineQueue.count { it.status == "QUEUED" }} queued", MaterialTheme.colorScheme.primary)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedTextField(
                                            value = offlineNote,
                                            onValueChange = { offlineNote = it },
                                            placeholder = { Text("Queue task for reconnect…") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f).testTag("offline_queue_input"),
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                if (offlineNote.isNotBlank()) {
                                                    onEnqueueOffline(offlineNote)
                                                    offlineNote = ""
                                                }
                                            },
                                            modifier = Modifier.testTag("offline_queue_add_button"),
                                        ) { Text("Queue") }
                                    }
                                    offlineQueue.forEach { item ->
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(item.payload, style = MaterialTheme.typography.bodySmall)
                                                Text("${item.status} · ${item.idempotencyKey}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            if (item.status != "SYNCED") {
                                                TextButton(onClick = { onReplayOffline(item) }) { Text("Replay") }
                                            }
                                            IconButton(onClick = { onDeleteOffline(item.id) }) {
                                                Icon(Icons.Outlined.DeleteOutline, "Delete queued item", Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (workflows.isEmpty()) {
                            item {
                                EmptyHintCard(
                                    Icons.Outlined.AccountTree,
                                    "No learned workflows yet",
                                    "Save versioned semantic workflows (objective, preconditions, steps, verification) for repeatable creator routines.",
                                )
                            }
                        } else {
                            itemsIndexed(workflows, key = { idx, it -> it.id.ifBlank { "wf_$idx" } }) { _, wf ->
                                WorkflowCard(wf, { onRunWorkflow(wf) }) { onDeleteWorkflow(wf.id) }
                            }
                        }
                    }
                    3 -> {
                        if (audits.isEmpty()) {
                            item {
                                EmptyHintCard(
                                    Icons.Outlined.History,
                                    "Audit log is clean",
                                    "Every permission decision, AI inference, task transition, and memory correction is logged immutably here.",
                                )
                            }
                        } else {
                            itemsIndexed(audits, key = { idx, it -> it.id.ifBlank { "aud_$idx" } }) { _, entry ->
                                AuditCard(entry)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddTask) {
        AddTaskDialog(
            onDismiss = { showAddTask = false },
            onSave = { title, obj, priority, deadline, approval ->
                onAddTask(title, obj, priority, deadline, approval)
                showAddTask = false
            },
        )
    }
    if (showAddMemory) {
        AddMemoryDialog(
            onDismiss = { showAddMemory = false },
            onSave = { cat, title, content, conf, link ->
                onAddMemory(cat, title, content, conf, link)
                showAddMemory = false
            },
        )
    }
    if (showImportDialog) {
        ImportDecisionsDialog(
            onDismiss = { showImportDialog = false },
            onImport = { raw ->
                onImportDecisions(raw)
                showImportDialog = false
            },
        )
    }
    if (showAddWorkflow) {
        AddWorkflowDialog(
            onDismiss = { showAddWorkflow = false },
            onSave = { name, obj, pre, steps, ver ->
                onAddWorkflow(name, obj, pre, steps, ver)
                showAddWorkflow = false
            },
        )
    }
    memoryToCorrect?.let { mem ->
        CorrectMemoryDialog(
            memory = mem,
            onDismiss = { memoryToCorrect = null },
            onSave = { newTitle, newContent ->
                onCorrectMemory(mem, newTitle, newContent)
                memoryToCorrect = null
            },
        )
    }
}

@Composable
private fun TaskCard(
    task: ItachiTask,
    onTransition: (ItachiTask, String, String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val semantic = ItachiTokens.colors
    val status = safeEnum(task.status, TaskStatus.QUEUED)
    val priority = safeEnum(task.priority, TaskPriority.MEDIUM)
    val statusColor = when (status) {
        TaskStatus.SUCCEEDED -> semantic.verified
        TaskStatus.WAITING_FOR_APPROVAL, TaskStatus.BLOCKED -> semantic.warning
        TaskStatus.FAILED, TaskStatus.CANCELLED -> MaterialTheme.colorScheme.error
        TaskStatus.RUNNING, TaskStatus.VERIFYING -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(status.label.uppercase(), statusColor)
                StatusPill(priority.label, if (priority == TaskPriority.URGENT) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                if (task.correlationId.isNotBlank()) {
                    Text(task.correlationId, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onDelete(task.id) }) {
                    Icon(Icons.Outlined.DeleteOutline, "Delete task", Modifier.size(18.dp))
                }
            }
            Text(task.title, style = MaterialTheme.typography.titleMedium)
            if (task.objective.isNotBlank()) {
                Text(task.objective, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (task.evidence.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text("Evidence: ${task.evidence}", style = MaterialTheme.typography.bodySmall, color = semantic.verified)
            }
            if (status !in listOf(TaskStatus.SUCCEEDED, TaskStatus.CANCELLED)) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (status == TaskStatus.WAITING_FOR_APPROVAL) {
                        Button(onClick = { onTransition(task, "RUNNING", "Owner approved action") }) {
                            Text(stringResource(R.string.action_approve))
                        }
                    } else if (status == TaskStatus.QUEUED || status == TaskStatus.PLANNED) {
                        OutlinedButton(onClick = { onTransition(task, "RUNNING", "Started by owner") }) {
                            Text("Start")
                        }
                    }
                    Button(onClick = { onTransition(task, "SUCCEEDED", "Marked verified by owner") }) {
                        Icon(Icons.Outlined.CheckCircle, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Verify Done")
                    }
                    OutlinedButton(onClick = { onTransition(task, "CANCELLED", "Cancelled by owner") }) {
                        Icon(Icons.Outlined.Cancel, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryCard(
    mem: MemoryRecord,
    onCorrect: () -> Unit,
    onDelete: () -> Unit,
) {
    val semantic = ItachiTokens.colors
    val conf = safeEnum(mem.confirmationStatus, ConfirmationStatus.SUGGESTED)
    val confColor = when (conf) {
        ConfirmationStatus.CONFIRMED -> semantic.verified
        ConfirmationStatus.ESTIMATE, ConfirmationStatus.SUGGESTED -> semantic.warning
        ConfirmationStatus.SUPERSEDED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(mem.category, MaterialTheme.colorScheme.primary)
                StatusPill(conf.label.uppercase(), confColor)
                Spacer(Modifier.weight(1f))
                if (conf != ConfirmationStatus.SUPERSEDED) {
                    IconButton(onClick = onCorrect) {
                        Icon(Icons.Outlined.Edit, "Correct memory", Modifier.size(18.dp))
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, "Delete memory", Modifier.size(18.dp))
                }
            }
            Text(mem.title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(2.dp))
            Text(mem.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Source: ${mem.source}${if (mem.linkedEntity.isNotBlank()) " · Link: ${mem.linkedEntity}" else ""}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (mem.contradictionNote.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(mem.contradictionNote, style = MaterialTheme.typography.bodySmall, color = semantic.warning)
            }
        }
    }
}

@Composable
private fun WorkflowCard(wf: WorkflowRecord, onRun: () -> Unit, onDelete: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill("V${wf.version}", MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                StatusPill(
                    if (wf.tested) "TESTED" else "DRAFT",
                    if (wf.tested) ItachiTokens.colors.verified else ItachiTokens.colors.warning,
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onRun, modifier = Modifier.testTag("run_workflow_${wf.id}")) {
                    Text("Run")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, "Delete workflow", Modifier.size(18.dp))
                }
            }
            Text(wf.name, style = MaterialTheme.typography.titleMedium)
            Text(wf.objective, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (wf.steps.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                wf.steps.forEachIndexed { i, step ->
                    Text("${i + 1}. $step", style = MaterialTheme.typography.bodySmall)
                }
            }
            if (wf.verification.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text("Verify: ${wf.verification}", style = MaterialTheme.typography.labelSmall, color = ItachiTokens.colors.verified)
            }
        }
    }
}

@Composable
private fun AuditCard(entry: AuditEntry) {
    val dec = safeEnum(entry.permissionDecision, PermissionDecision.ALLOWED)
    val decColor = when (dec) {
        PermissionDecision.ALLOWED -> ItachiTokens.colors.verified
        PermissionDecision.APPROVAL_REQUIRED -> ItachiTokens.colors.warning
        else -> MaterialTheme.colorScheme.error
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(entry.operation, MaterialTheme.colorScheme.primary)
                StatusPill(dec.label.uppercase(), decColor)
                Spacer(Modifier.weight(1f))
                Text(entry.correlationId, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(entry.objective, style = MaterialTheme.typography.titleSmall)
            Text("${entry.trigger} → ${entry.result}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (entry.verificationEvidence.isNotBlank()) {
                Text("Evidence: ${entry.verificationEvidence}", style = MaterialTheme.typography.labelSmall, color = ItachiTokens.colors.verified)
            }
        }
    }
}

@Composable
private fun AddTaskDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Boolean) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var objective by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var deadline by remember { mutableStateOf("") }
    var requiresApproval by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Task") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Task title") }, singleLine = true)
                OutlinedTextField(objective, { objective = it }, label = { Text("Objective / notes") })
                OutlinedTextField(deadline, { deadline = it }, label = { Text("Deadline label (optional)") }, singleLine = true)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = requiresApproval, onCheckedChange = { requiresApproval = it })
                    Text("Requires explicit approval before running", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (title.isNotBlank()) onSave(title, objective, priority.name, deadline, requiresApproval) },
                enabled = title.isNotBlank(),
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun AddMemoryDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit,
) {
    var category by remember { mutableStateOf(MemoryCategory.DECISION) }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf(ConfirmationStatus.CONFIRMED) }
    var link by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Store Memory Record") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MemoryCategory.entries.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) })
                    }
                }
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(content, { content = it }, label = { Text("Fact or decision") }, minLines = 2)
                OutlinedTextField(link, { link = it }, label = { Text("Linked project/sponsor (optional)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(ConfirmationStatus.CONFIRMED, ConfirmationStatus.SUGGESTED, ConfirmationStatus.ESTIMATE).forEach { s ->
                        FilterChip(selected = confirmation == s, onClick = { confirmation = s }, label = { Text(s.label) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (title.isNotBlank() && content.isNotBlank()) onSave(category.name, title, content, confirmation.name, link) },
                enabled = title.isNotBlank() && content.isNotBlank(),
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun CorrectMemoryDialog(
    memory: MemoryRecord,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var title by remember { mutableStateOf(memory.title) }
    var content by remember { mutableStateOf(memory.content) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Correct Memory Record") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "The previous entry will be kept and marked SUPERSEDED so decision history stays auditable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(title, { title = it }, label = { Text("Updated title") }, singleLine = true)
                OutlinedTextField(content, { content = it }, label = { Text("Corrected fact") }, minLines = 2)
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank() && content.isNotBlank()) onSave(title, content) },
                enabled = title.isNotBlank() && content.isNotBlank(),
            ) { Text("Supersede") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun ImportDecisionsDialog(onDismiss: () -> Unit, onImport: (String) -> Unit) {
    var raw by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import Assistant Decisions") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Paste exported notes from ChatGPT, Claude, or meetings. Brainstorming is tagged SUGGESTED; explicit decisions become CONFIRMED.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(raw, { raw = it }, label = { Text("Exported text") }, minLines = 4, maxLines = 8)
            }
        },
        confirmButton = {
            Button(onClick = { if (raw.isNotBlank()) onImport(raw) }, enabled = raw.isNotBlank()) {
                Text("Extract")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun AddWorkflowDialog(onDismiss: () -> Unit, onSave: (String, String, String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var obj by remember { mutableStateOf("") }
    var pre by remember { mutableStateOf("") }
    var steps by remember { mutableStateOf("") }
    var ver by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Semantic Workflow") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Workflow name") }, singleLine = true)
                OutlinedTextField(obj, { obj = it }, label = { Text("Objective") }, singleLine = true)
                OutlinedTextField(pre, { pre = it }, label = { Text("Preconditions") }, singleLine = true)
                OutlinedTextField(steps, { steps = it }, label = { Text("Steps (one per line)") }, minLines = 3)
                OutlinedTextField(ver, { ver = it }, label = { Text("Verification check") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank() && obj.isNotBlank()) onSave(name, obj, pre, steps, ver) },
                enabled = name.isNotBlank() && obj.isNotBlank(),
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
