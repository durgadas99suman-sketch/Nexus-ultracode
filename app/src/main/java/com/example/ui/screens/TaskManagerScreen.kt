package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.NexusUiState
import com.example.data.TaskStepEntity
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonEmergency
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.NexusBorderSubtle
import com.example.ui.theme.NexusCarbon
import com.example.ui.theme.NexusObsidian
import com.example.ui.theme.NexusSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TaskManagerScreen(
    uiState: NexusUiState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onAbort: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTask = uiState.tasks.firstOrNull()
    val relevantSteps = if (activeTask != null) {
        uiState.steps.filter { it.taskId == activeTask.id }
    } else {
        emptyList()
    }
    val planned = relevantSteps.filter { it.status == "PLANNED" || it.status == "IN_PROGRESS" }
    val completed = relevantSteps.filter { it.status == "COMPLETED" || it.status == "RECOVERED" }
    val failed = relevantSteps.filter { it.status == "FAILED" }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .background(NexusObsidian)
            .testTag("task_manager_list")
    ) {
        item {
            Surface(
                color = NexusCarbon,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, NeonViolet.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text("ACTIVE TASK ORCHESTRATION", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    Text(
                        text = activeTask?.goalPrompt ?: "No task queued yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    if (activeTask != null) {
                        Text(
                            text = "Status: ${activeTask.status} • Provider: ${activeTask.providerName} (${activeTask.modelName})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (uiState.agentRuntime.isPaused) {
                            Button(
                                onClick = onResume,
                                enabled = !uiState.emergencyStop.isStopped,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified, contentColor = NexusObsidian),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("task_resume_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Resume")
                            }
                        } else {
                            Button(
                                onClick = onPause,
                                enabled = uiState.agentRuntime.isRunning,
                                colors = ButtonDefaults.buttonColors(containerColor = AmberWarning, contentColor = NexusObsidian),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("task_pause_button")
                            ) {
                                Icon(Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pause")
                            }
                        }

                        OutlinedButton(
                            onClick = onAbort,
                            enabled = uiState.agentRuntime.isRunning,
                            border = BorderStroke(1.dp, CrimsonEmergency),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("task_abort_button")
                        ) {
                            Text("Abort Task", color = CrimsonEmergency)
                        }
                    }
                }
            }
        }

        // Step counters summary
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StepStatPill("PLANNED", planned.size, ElectricCyan, Modifier.weight(1f))
                StepStatPill("COMPLETED", completed.size, EmeraldVerified, Modifier.weight(1f))
                StepStatPill("FAILED", failed.size, CrimsonEmergency, Modifier.weight(1f))
            }
        }

        if (relevantSteps.isEmpty()) {
            item {
                Surface(
                    color = NexusCarbon,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NexusBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Start an automation task from Home / Chat or Control Center to track Planned, Completed, and Failed steps in real time.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            if (planned.isNotEmpty()) {
                item { StepSectionTitle("PLANNED & IN-PROGRESS STEPS", ElectricCyan) }
                items(planned, key = { "p_${it.id}" }) { step -> StepCard(step) }
            }
            if (completed.isNotEmpty()) {
                item { StepSectionTitle("COMPLETED & RECOVERED STEPS", EmeraldVerified) }
                items(completed, key = { "c_${it.id}" }) { step -> StepCard(step) }
            }
            if (failed.isNotEmpty()) {
                item { StepSectionTitle("FAILED STEPS", CrimsonEmergency) }
                items(failed, key = { "f_${it.id}" }) { step -> StepCard(step) }
            }
        }

        item {
            Surface(
                color = NexusSurfaceVariant,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, NexusBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("MEMORY ENGINE PATTERNS", style = MaterialTheme.typography.labelSmall, color = NeonViolet)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${uiState.learnedPatterns.size} learned interface mappings stored locally for faster future navigation.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun StepStatPill(label: String, count: Int, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Surface(
        color = NexusCarbon,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 10.dp)
        ) {
            Text("$count", style = MaterialTheme.typography.headlineSmall, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}

@Composable
private fun StepSectionTitle(title: String, color: androidx.compose.ui.graphics.Color) {
    Text(text = title, style = MaterialTheme.typography.labelSmall, color = color)
}

@Composable
private fun StepCard(step: TaskStepEntity) {
    val (icon, color) = when (step.status) {
        "COMPLETED", "RECOVERED" -> Icons.Filled.CheckCircle to EmeraldVerified
        "FAILED" -> Icons.Filled.Error to CrimsonEmergency
        else -> Icons.Filled.Schedule to ElectricCyan
    }
    Surface(
        color = NexusCarbon,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(12.dp)
        ) {
            Icon(icon, contentDescription = step.status, tint = color, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(step.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    text = "Tool: ${step.toolName} • ${step.status}",
                    style = MaterialTheme.typography.labelSmall,
                    color = color
                )
                if (step.detail.isNotBlank()) {
                    Text(step.detail, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                if (!step.verificationNote.isNullOrBlank()) {
                    Text(
                        text = "Verify: ${step.verificationNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}
