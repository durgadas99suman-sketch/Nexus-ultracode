package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.NexusUiState
import com.example.ai.AiProviderType
import com.example.ai.ProviderConfig
import com.example.ai.ProviderModelCatalog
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
fun ModelHubScreen(
    uiState: NexusUiState,
    onSelectProvider: (AiProviderType) -> Unit,
    onSaveProviderConfig: (AiProviderType, String, String, Boolean, String?) -> Unit,
    onDeleteApiKey: (AiProviderType) -> Unit,
    onTestConnection: (AiProviderType, String, String, Boolean, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val selected = uiState.settings.selectedProvider
    val activeConfig = uiState.providerConfigs[selected] ?: ProviderConfig(selected)

    var baseUrl by remember(selected) { mutableStateOf(activeConfig.baseUrl) }
    var model by remember(selected) { mutableStateOf(activeConfig.model) }
    var streaming by remember(selected) { mutableStateOf(activeConfig.streamingEnabled) }
    var apiKeyInput by remember(selected) { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }

    LaunchedEffect(activeConfig) {
        baseUrl = activeConfig.baseUrl
        model = activeConfig.model
        streaming = activeConfig.streamingEnabled
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .background(NexusObsidian)
            .testTag("model_hub_list")
    ) {
        item {
            Text("BYOK AI PROVIDER HUB", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Keys are encrypted locally via Android Keystore AES-256-GCM and never leave your device except to call your selected endpoint.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }

        // Provider Selector Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AiProviderType.entries.forEach { providerType ->
                    val cfg = uiState.providerConfigs[providerType]
                    val isSelected = providerType == selected
                    Surface(
                        color = if (isSelected) NeonViolet.copy(alpha = 0.16f) else NexusCarbon,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) ElectricCyan else NexusBorderSubtle
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectProvider(providerType) }
                            .testTag("provider_card_${providerType.name.lowercase()}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = providerType.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    if (providerType.supportsVision) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "VISION",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ElectricCyan
                                        )
                                    }
                                }
                                Text(
                                    text = providerType.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (cfg?.hasApiKey == true) "KEY SET" else "NO KEY",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (cfg?.hasApiKey == true) EmeraldVerified else TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Active Provider Configuration Card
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
                    Text(
                        text = "CONFIGURE ${selected.displayName.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan
                    )

                    if (activeConfig.hasApiKey && activeConfig.maskedKey != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Key, contentDescription = null, tint = EmeraldVerified, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Stored Key: ${activeConfig.maskedKey}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldVerified
                                )
                            }
                            IconButton(
                                onClick = { onDeleteApiKey(selected) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("delete_api_key_button")
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete API Key", tint = CrimsonEmergency)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        label = { Text("API Key (${selected.displayName})") },
                        placeholder = {
                            Text(
                                if (activeConfig.hasApiKey) "Enter new key to replace stored key" else "Paste your BYOK API key"
                            )
                        },
                        visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKey = !showKey }) {
                                Icon(
                                    imageVector = if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = "Toggle API key visibility"
                                )
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = NexusBorderSubtle,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("api_key_input")
                    )

                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("Endpoint Base URL") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = NexusBorderSubtle,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("base_url_input")
                    )

                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text("Model ID") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ElectricCyan,
                            unfocusedBorderColor = NexusBorderSubtle,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("model_id_input")
                    )

                    // Suggested model chips
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ProviderModelCatalog.modelsFor(selected).forEach { preset ->
                            AssistChip(
                                onClick = { model = preset },
                                label = {
                                    Text(
                                        text = preset.substringAfterLast('/'),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (model == preset) ElectricCyan else TextSecondary
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(containerColor = NexusSurfaceVariant),
                                border = BorderStroke(
                                    1.dp,
                                    if (model == preset) ElectricCyan else NexusBorderSubtle
                                )
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Streaming SSE Responses", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                        Switch(
                            checked = streaming,
                            onCheckedChange = { streaming = it },
                            modifier = Modifier.testTag("streaming_toggle")
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                onSaveProviderConfig(
                                    selected,
                                    baseUrl,
                                    model,
                                    streaming,
                                    apiKeyInput.takeIf { it.isNotBlank() }
                                )
                                apiKeyInput = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonViolet, contentColor = TextPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_provider_button")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Config")
                        }

                        OutlinedButton(
                            onClick = {
                                onTestConnection(
                                    selected,
                                    baseUrl,
                                    model,
                                    streaming,
                                    apiKeyInput.takeIf { it.isNotBlank() }
                                )
                            },
                            enabled = uiState.testingProvider != selected,
                            border = BorderStroke(1.dp, ElectricCyan),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("test_connection_button")
                        ) {
                            if (uiState.testingProvider == selected) {
                                CircularProgressIndicator(
                                    color = ElectricCyan,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(Icons.Filled.NetworkCheck, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Test API", color = ElectricCyan)
                            }
                        }
                    }

                    val diagnostic = uiState.providerDiagnostics[selected]
                    if (diagnostic?.second != null) {
                        val ok = diagnostic.first == true
                        Surface(
                            color = NexusObsidian,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (ok) EmeraldVerified else CrimsonEmergency),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = if (ok) EmeraldVerified else CrimsonEmergency,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = diagnostic.second.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (ok) EmeraldVerified else CrimsonEmergency
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
