package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.NexusUiState
import com.example.data.ChatMessageEntity
import com.example.ui.theme.CrimsonEmergency
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.NexusBorderSubtle
import com.example.ui.theme.NexusCarbon
import com.example.ui.theme.NexusObsidian
import com.example.ui.theme.NexusSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HomeChatScreen(
    uiState: NexusUiState,
    onSendChat: (String) -> Unit,
    onRunAutomation: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onOpenModelHub: () -> Unit,
    modifier: Modifier = Modifier
) {
    var promptText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val activeProvider = uiState.settings.selectedProvider
    val activeConfig = uiState.providerConfigs[activeProvider]
    val activeModelLabel = if (uiState.settings.demoModeEnabled) {
        "Demo Mode • Prism3D Dry-Run"
    } else {
        "${activeProvider.displayName} • ${activeConfig?.model ?: activeProvider.defaultModel}"
    }

    LaunchedEffect(uiState.chatMessages.size) {
        if (uiState.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.chatMessages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NexusObsidian)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // Model selector + quick scenario chips
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            AssistChip(
                onClick = onOpenModelHub,
                label = {
                    Text(
                        text = activeModelLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "Select AI Model",
                        tint = NeonViolet,
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = AssistChipDefaults.assistChipColors(containerColor = NexusSurfaceVariant),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                modifier = Modifier.testTag("home_model_selector_chip")
            )

            Text(
                text = "AI • CONTROL • CREATE",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            val scenarios = listOf(
                "Create a 3D horror game using this game engine.",
                "Inspect active screen and list clickable tools.",
                "Open Notes and summarize today's tasks."
            )
            scenarios.forEachIndexed { idx, sample ->
                AssistChip(
                    onClick = { promptText = sample },
                    label = {
                        Text(
                            text = sample,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            maxLines = 1
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(containerColor = NexusCarbon),
                    border = BorderStroke(1.dp, NexusBorderSubtle),
                    modifier = Modifier.testTag("scenario_chip_$idx")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Message History
        Box(modifier = Modifier.weight(1f)) {
            if (uiState.chatMessages.isEmpty()) {
                HeroEmptyChatCard(
                    demoModeEnabled = uiState.settings.demoModeEnabled,
                    onRunFeaturedDemo = {
                        onRunAutomation("Create a 3D horror game using this game engine.")
                    }
                )
            } else {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("chat_message_list")
                ) {
                    items(uiState.chatMessages, key = { it.id }) { msg ->
                        ChatBubble(msg)
                    }
                }
            }
        }

        // Active telemetry banner while running
        if (uiState.agentRuntime.isRunning) {
            Surface(
                color = NexusSurfaceVariant,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = uiState.agentRuntime.statusBanner,
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onStopGeneration,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrimsonEmergency.copy(alpha = 0.22f),
                            contentColor = CrimsonEmergency
                        ),
                        border = BorderStroke(1.dp, CrimsonEmergency),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("stop_generation_button")
                    ) {
                        Icon(Icons.Filled.StopCircle, contentDescription = "Stop generation", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("STOP GEN", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Prompt Input Bar
        Surface(
            color = NexusCarbon,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(
                1.dp,
                Brush.horizontalGradient(listOf(NeonViolet.copy(alpha = 0.65f), ElectricCyan.copy(alpha = 0.65f)))
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    placeholder = {
                        Text(
                            "Command NEXUS (e.g., Create a 3D horror game using this game engine)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = NexusBorderSubtle,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_prompt_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            val p = promptText.ifBlank { "Create a 3D horror game using this game engine." }
                            promptText = ""
                            onRunAutomation(p)
                        },
                        enabled = !uiState.emergencyStop.isStopped,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonViolet,
                            contentColor = TextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("run_automation_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Run Automation", style = MaterialTheme.typography.labelLarge)
                    }

                    IconButton(
                        onClick = {
                            val p = promptText.trim()
                            if (p.isNotEmpty()) {
                                promptText = ""
                                onSendChat(p)
                            }
                        },
                        enabled = promptText.isNotBlank() && !uiState.emergencyStop.isStopped,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = ElectricCyan,
                            contentColor = NexusObsidian
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("send_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send Chat Prompt"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroEmptyChatCard(
    demoModeEnabled: Boolean,
    onRunFeaturedDemo: () -> Unit
) {
    Surface(
        color = NexusCarbon,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            1.dp,
            Brush.linearGradient(listOf(NeonViolet.copy(alpha = 0.7f), ElectricCyan.copy(alpha = 0.7f)))
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(18.dp)
        ) {
            Text(
                text = "AUTONOMOUS PHONE OPERATOR",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricCyan
            )
            Text(
                text = "Observe. Plan. Act. Verify. Recover.",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary
            )
            Text(
                text = if (demoModeEnabled) {
                    "Demo Mode is active (no API key required). Launch the interactive 3D horror game engine dry-run to test the 6-module Agent Engine, unexpected modal recovery, blocking safety confirmation gate, and Emergency Stop."
                } else {
                    "Live BYOK mode is ready. Select a configured provider in Model Hub and verify Accessibility + optional Screen Capture permissions in Control Center."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Button(
                onClick = onRunFeaturedDemo,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = NexusObsidian),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("hero_demo_run_button")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Try: \"Create a 3D horror game using this game engine\"", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessageEntity) {
    val isUser = message.role == "USER"
    val borderColor = when {
        message.isError -> CrimsonEmergency
        isUser -> NeonViolet.copy(alpha = 0.75f)
        else -> ElectricCyan.copy(alpha = 0.55f)
    }
    Row(
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            color = if (isUser) NeonViolet.copy(alpha = 0.16f) else NexusSurfaceVariant,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isUser) "OPERATOR" else (message.providerName ?: "NEXUS"),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) NeonViolet else ElectricCyan
                    )
                    if (!message.modelName.isNullOrBlank()) {
                        Text(
                            text = message.modelName,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message.content.ifBlank { "Thinking..." },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (message.isError) CrimsonEmergency else TextPrimary
                )
                if (!message.toolCallSummary.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = NexusObsidian,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, NexusBorderSubtle)
                    ) {
                        Text(
                            text = "TOOL: ${message.toolCallSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}
