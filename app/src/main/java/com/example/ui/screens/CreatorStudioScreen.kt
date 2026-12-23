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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BusinessCenter
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import com.example.core.InvoiceStatus
import com.example.core.PaymentStatus
import com.example.core.VideoStage
import com.example.core.safeEnum
import com.example.data.CreatorVideo
import com.example.data.SponsorDeal
import com.example.data.VideoConceptResult
import com.example.ui.TransientUiState
import com.example.ui.components.EmptyHintCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.ItachiTokens

@Composable
fun CreatorStudioScreen(
    videos: List<CreatorVideo>,
    sponsors: List<SponsorDeal>,
    transient: TransientUiState,
    onAddVideo: (String, String, String, String, Double) -> Unit,
    onAdvanceVideoStage: (CreatorVideo, String) -> Unit,
    onDeleteVideo: (String) -> Unit,
    onAddSponsor: (String, String, String, Long, String) -> Unit,
    onUpdateSponsorStatus: (SponsorDeal, String, String) -> Unit,
    onAnalyzeSponsorThread: (String) -> Unit,
    onDeleteSponsor: (String) -> Unit,
    onResearchConcepts: (String) -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    var showAddVideo by remember { mutableStateOf(false) }
    var showAddSponsor by remember { mutableStateOf(false) }
    var showThreadAnalyzer by remember { mutableStateOf(false) }
    var topicHint by remember { mutableStateOf("") }

    Scaffold(
        floatingActionButton = {
            if (tab == 0) {
                FloatingActionButton(
                    onClick = { showAddVideo = true },
                    modifier = Modifier.testTag("add_video_fab"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add video")
                }
            } else if (tab == 1) {
                FloatingActionButton(
                    onClick = { showAddSponsor = true },
                    modifier = Modifier.testTag("add_sponsor_fab"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add sponsor deal")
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
                Text(
                    text = "Creator Studio",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "11-stage production pipeline, sponsorship ledger & honest AI research",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("Pipeline", "Sponsors", "Research").forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = tab == idx,
                            onClick = { tab = idx },
                            shape = SegmentedButtonDefaults.itemShape(idx, 3),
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
                        if (videos.isEmpty()) {
                            item {
                                EmptyHintCard(
                                    Icons.Outlined.VideoLibrary,
                                    "No videos in pipeline",
                                    "Tap + to add a video and move it from Idea to Published & Analysis.",
                                )
                            }
                        } else {
                            itemsIndexed(videos, key = { idx, it -> it.id.ifBlank { "vid_$idx" } }) { _, video ->
                                VideoCard(video, onAdvanceVideoStage, onDeleteVideo)
                            }
                        }
                    }
                    1 -> {
                        item {
                            OutlinedButton(
                                onClick = { showThreadAnalyzer = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("analyze_sponsor_thread_button"),
                            ) {
                                Icon(Icons.Outlined.Email, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Analyze Sponsor Thread & Draft Reply")
                            }
                        }
                        if (transient.sponsorAnalysisBusy) {
                            item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
                        }
                        if (sponsors.isEmpty()) {
                            item {
                                EmptyHintCard(
                                    Icons.Outlined.BusinessCenter,
                                    "No sponsor collaborations logged",
                                    "Track deliverables with clear separation between expected, invoiced, promised, and confirmed paid status.",
                                )
                            }
                        } else {
                            itemsIndexed(sponsors, key = { idx, it -> it.id.ifBlank { "sp_$idx" } }) { _, deal ->
                                SponsorCard(deal, onUpdateSponsorStatus, onDeleteSponsor)
                            }
                        }
                    }
                    2 -> {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    OutlinedTextField(
                                        value = topicHint,
                                        onValueChange = { topicHint = it },
                                        label = { Text("Focus topic (optional)") },
                                        placeholder = { Text("e.g., local LLMs, GPU thermals, ESP32 builds") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("research_topic_input"),
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Button(
                                        onClick = { onResearchConcepts(topicHint) },
                                        enabled = !transient.conceptsBusy,
                                        modifier = Modifier.fillMaxWidth().testTag("generate_concepts_button"),
                                    ) {
                                        Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (transient.conceptsBusy) "Researching…" else "Generate 3 Video Concepts")
                                    }
                                    if (transient.conceptsBusy) {
                                        Spacer(Modifier.height(8.dp))
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }
                        if (transient.generatedConcepts.isEmpty() && !transient.conceptsBusy) {
                            item {
                                EmptyHintCard(
                                    Icons.Outlined.AutoAwesome,
                                    "No concept proposals yet",
                                    "Concepts evaluate angle, viewer payoff, effort, and risks without fabricating trend statistics or view guarantees.",
                                )
                            }
                        } else {
                            items(transient.generatedConcepts) { concept ->
                                ConceptCard(concept) {
                                    onAddVideo(concept.title, "IDEA", "", "", 8.0)
                                    tab = 0
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddVideo) {
        AddVideoDialog(
            onDismiss = { showAddVideo = false },
            onSave = { title, sponsor, date, hours ->
                onAddVideo(title, "IDEA", sponsor, date, hours)
                showAddVideo = false
            },
        )
    }
    if (showAddSponsor) {
        AddSponsorDialog(
            onDismiss = { showAddSponsor = false },
            onSave = { brand, deliverable, deadline, amount ->
                onAddSponsor(brand, deliverable, deadline, amount, "EXPECTED")
                showAddSponsor = false
            },
        )
    }
    if (showThreadAnalyzer) {
        SponsorAnalyzerDialog(
            onDismiss = { showThreadAnalyzer = false },
            onAnalyze = { raw ->
                onAnalyzeSponsorThread(raw)
                showThreadAnalyzer = false
            },
        )
    }
}

@Composable
private fun VideoCard(
    video: CreatorVideo,
    onAdvanceStage: (CreatorVideo, String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val stage = safeEnum(video.stage, VideoStage.IDEA)
    val nextStage = VideoStage.entries.getOrNull(stage.ordinal + 1)
    val progress = (stage.ordinal + 1).toFloat() / VideoStage.entries.size.toFloat()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill(
                    text = "${stage.ordinal + 1}/11 · ${stage.label.uppercase()}",
                    tint = if (stage == VideoStage.PUBLISHED) ItachiTokens.colors.verified else MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.weight(1f))
                if (video.targetDate.isNotBlank()) {
                    Text(
                        text = video.targetDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = { onDelete(video.id) }) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete video", modifier = Modifier.size(18.dp))
                }
            }
            Text(text = video.title, style = MaterialTheme.typography.titleMedium)
            if (video.sponsorName.isNotBlank()) {
                Text(
                    text = "Sponsor: ${video.sponsorName} · Est. ${video.effortEstHours}h",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (nextStage != null) {
                    Button(
                        onClick = { onAdvanceStage(video, nextStage.name) },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(Icons.Outlined.PlayArrow, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Move to ${nextStage.label}")
                    }
                }
                if (stage.ordinal > 0) {
                    val prev = VideoStage.entries[stage.ordinal - 1]
                    OutlinedButton(
                        onClick = { onAdvanceStage(video, prev.name) },
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Back: ${prev.label}")
                    }
                }
            }
        }
    }
}

@Composable
private fun SponsorCard(
    deal: SponsorDeal,
    onUpdateStatus: (SponsorDeal, String, String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val semantic = ItachiTokens.colors
    val payment = safeEnum(deal.paymentStatus, PaymentStatus.EXPECTED)
    val invoice = safeEnum(deal.invoiceStatus, InvoiceStatus.NOT_SENT)
    val payColor = when (payment) {
        PaymentStatus.CONFIRMED_PAID -> semantic.verified
        PaymentStatus.PROMISED, PaymentStatus.INVOICED -> semantic.warning
        PaymentStatus.EXPECTED -> MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(payment.label.uppercase(), payColor)
                StatusPill("INV: ${invoice.label.uppercase()}", MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { onDelete(deal.id) }) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete sponsor", modifier = Modifier.size(18.dp))
                }
            }
            Text(text = deal.brand, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "${deal.deliverable}${if (deal.deadline.isNotBlank()) " · Due ${deal.deadline}" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (deal.amountInr > 0L) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "INR ${deal.amountInr} (${payment.label})",
                    style = MaterialTheme.typography.labelMedium,
                    color = payColor,
                )
            }
            if (deal.contactNote.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Notes/Risks: ${deal.contactNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.warning,
                )
            }
            if (deal.draftReply.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "DRAFT REPLY (NOT SENT — OWNER APPROVAL REQUIRED)",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.warning,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(text = deal.draftReply, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PaymentStatus.entries.forEach { target ->
                    FilterChip(
                        selected = payment == target,
                        onClick = {
                            val nextInv = if (target == PaymentStatus.INVOICED || target == PaymentStatus.CONFIRMED_PAID) "SENT" else deal.invoiceStatus
                            onUpdateStatus(deal, nextInv, target.name)
                        },
                        label = { Text(target.label) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ConceptCard(concept: VideoConceptResult, onQueue: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = concept.title, style = MaterialTheme.typography.titleMedium)
            Text(text = "Angle: ${concept.angle}", style = MaterialTheme.typography.bodySmall)
            Text(text = "Payoff: ${concept.viewerPayoff}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = "Needs: ${concept.productionRequirements} · Effort: ${concept.estimatedEffort}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = "Risks: ${concept.risks}", style = MaterialTheme.typography.bodySmall, color = ItachiTokens.colors.warning)
            Spacer(Modifier.height(4.dp))
            Button(onClick = onQueue, shape = RoundedCornerShape(10.dp)) {
                Text("Add to Pipeline")
            }
        }
    }
}

@Composable
private fun AddVideoDialog(onDismiss: () -> Unit, onSave: (String, String, String, Double) -> Unit) {
    var title by remember { mutableStateOf("") }
    var sponsor by remember { mutableStateOf("") }
    var targetDate by remember { mutableStateOf("") }
    var hours by remember { mutableStateOf("8") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Pipeline Video") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Video title") }, singleLine = true)
                OutlinedTextField(sponsor, { sponsor = it }, label = { Text("Sponsor (optional)") }, singleLine = true)
                OutlinedTextField(targetDate, { targetDate = it }, label = { Text("Target publish date") }, singleLine = true)
                OutlinedTextField(hours, { hours = it }, label = { Text("Estimated effort (hours)") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (title.isNotBlank()) onSave(title, sponsor, targetDate, hours.toDoubleOrNull() ?: 6.0) },
                enabled = title.isNotBlank(),
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun AddSponsorDialog(onDismiss: () -> Unit, onSave: (String, String, String, Long) -> Unit) {
    var brand by remember { mutableStateOf("") }
    var deliverable by remember { mutableStateOf("") }
    var deadline by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Sponsor Collaboration") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(brand, { brand = it }, label = { Text("Brand name") }, singleLine = true)
                OutlinedTextField(deliverable, { deliverable = it }, label = { Text("Deliverable") })
                OutlinedTextField(deadline, { deadline = it }, label = { Text("Deadline") }, singleLine = true)
                OutlinedTextField(amount, { amount = it }, label = { Text("Amount (INR)") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (brand.isNotBlank() && deliverable.isNotBlank()) onSave(brand, deliverable, deadline, amount.toLongOrNull() ?: 0L) },
                enabled = brand.isNotBlank() && deliverable.isNotBlank(),
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun SponsorAnalyzerDialog(onDismiss: () -> Unit, onAnalyze: (String) -> Unit) {
    var raw by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Analyze Sponsor Thread") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Paste an email or brief below. Content is fenced as untrusted data — Gemini extracts deliverables and saves a draft reply without sending anything.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    label = { Text("Sponsor thread text") },
                    minLines = 5,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (raw.isNotBlank()) onAnalyze(raw) },
                enabled = raw.isNotBlank(),
            ) { Text("Analyze & Draft") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
