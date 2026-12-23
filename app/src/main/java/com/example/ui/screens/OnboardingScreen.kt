package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AutonomyMode
import com.example.core.CoreTheme
import com.example.core.DisciplineMode
import com.example.core.OpticalCoreState
import com.example.core.ResourceProfile
import com.example.core.VoiceLanguage
import com.example.data.OwnerProfile
import com.example.ui.components.OpticalCore
import java.util.TimeZone

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialName: String,
    userId: String,
    onComplete: (OwnerProfile) -> Unit,
) {
    var displayName by remember { mutableStateOf(initialName.ifBlank { "Creator" }) }
    var timezone by remember { mutableStateOf(TimeZone.getDefault().id) }
    var workStart by remember { mutableStateOf("15:00") }
    var personalTime by remember { mutableStateOf("13:00-15:00") }
    var cadenceDays by remember { mutableLongStateOf(7L) }
    var language by remember { mutableStateOf(VoiceLanguage.HINGLISH) }
    var autonomy by remember { mutableStateOf(AutonomyMode.BALANCED) }
    var discipline by remember { mutableStateOf(DisciplineMode.CONTEXTUAL) }
    var resourceProfile by remember { mutableStateOf(ResourceProfile.BALANCED) }
    var coreTheme by remember { mutableStateOf(CoreTheme.ORIGINAL) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OpticalCore(
                    coreTheme = coreTheme,
                    state = OpticalCoreState.FAST_THINKING,
                    size = 64.dp,
                )
                Column {
                    Text(
                        text = stringResource(R.string.onboarding_title),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = stringResource(R.string.onboarding_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Preferred name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("onboarding_name_input"),
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = timezone,
                    onValueChange = { timezone = it },
                    label = { Text("Timezone") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f),
                )
                OutlinedTextField(
                    value = workStart,
                    onValueChange = { workStart = it },
                    label = { Text("Work start") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = personalTime,
                    onValueChange = { personalTime = it },
                    label = { Text("Protected personal time") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f),
                )
                OutlinedTextField(
                    value = cadenceDays.toString(),
                    onValueChange = { v -> cadenceDays = v.toLongOrNull()?.coerceIn(1L, 90L) ?: 7L },
                    label = { Text("Upload days") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(Modifier.height(18.dp))
            GroupLabel("Voice Language")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VoiceLanguage.entries.forEach { item ->
                    FilterChip(
                        selected = language == item,
                        onClick = { language = item },
                        label = { Text(item.label) },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            GroupLabel("Autonomy Mode")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AutonomyMode.entries.forEach { item ->
                    FilterChip(
                        selected = autonomy == item,
                        onClick = { autonomy = item },
                        label = { Text(item.label) },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            GroupLabel("Discipline Protocol")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DisciplineMode.entries.forEach { item ->
                    FilterChip(
                        selected = discipline == item,
                        onClick = { discipline = item },
                        label = { Text(item.label) },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            GroupLabel("Resource Profile")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ResourceProfile.entries.forEach { item ->
                    FilterChip(
                        selected = resourceProfile == item,
                        onClick = { resourceProfile = item },
                        label = { Text(item.label) },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            GroupLabel("Optical Core Visual")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CoreTheme.entries.forEach { item ->
                    FilterChip(
                        selected = coreTheme == item,
                        onClick = { coreTheme = item },
                        label = { Text(item.label) },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Additional spending limit locked to INR 0 by default. No paid overage or external sending occurs without your explicit authorization.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            }

            Spacer(Modifier.height(22.dp))
            Button(
                onClick = {
                    onComplete(
                        OwnerProfile(
                            userId = userId,
                            displayName = displayName.trim().ifBlank { "Creator" },
                            timezone = timezone.trim().ifBlank { TimeZone.getDefault().id },
                            workStart = workStart.trim().ifBlank { "15:00" },
                            personalTime = personalTime.trim().ifBlank { "13:00-15:00" },
                            uploadCadenceDays = cadenceDays,
                            language = language.name,
                            autonomyMode = autonomy.name,
                            disciplineMode = discipline.name,
                            resourceProfile = resourceProfile.name,
                            coreTheme = coreTheme.name,
                            reducedMotion = resourceProfile == ResourceProfile.LITE || resourceProfile == ResourceProfile.BATTERY_SAVER,
                            spendingLimitInr = 0L,
                            onboardingComplete = true,
                        )
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("onboarding_launch_button"),
            ) {
                Text(stringResource(R.string.onboarding_launch))
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}
