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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.NexusUiState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonEmergency
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.NexusBorderSubtle
import com.example.ui.theme.NexusCarbon
import com.example.ui.theme.NexusObsidian
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    uiState: NexusUiState,
    onDemoModeChanged: (Boolean) -> Unit,
    onMemoryChanged: (Boolean) -> Unit,
    onVisionScreenshotsChanged: (Boolean) -> Unit,
    onConfirmSensitiveChanged: (Boolean) -> Unit,
    onRedactSensitiveChanged: (Boolean) -> Unit,
    onFloatingOverlayChanged: (Boolean) -> Unit,
    onNeonGlowChanged: (Float) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenModelHub: () -> Unit,
    onClearMemory: () -> Unit,
    onWipeAllApiKeys: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = uiState.settings
    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .background(NexusObsidian)
            .testTag("settings_list")
    ) {
        // Theme & Experience
        item {
            SettingsSectionCard(title = "THEME & EXECUTION MODE") {
                SettingSwitchRow(
                    title = "Interactive Demo Mode",
                    subtitle = "Test 3D game engine dry-runs, recovery & safety gates without API keys",
                    checked = s.demoModeEnabled,
                    testTag = "setting_demo_mode_switch",
                    onCheckedChange = onDemoModeChanged
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Neon Accent Glow Intensity (${(s.neonGlowIntensity * 100).toInt()}%)",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary
                )
                Slider(
                    value = s.neonGlowIntensity,
                    onValueChange = onNeonGlowChanged,
                    valueRange = 0.25f..1.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = ElectricCyan,
                        activeTrackColor = NeonViolet
                    ),
                    modifier = Modifier.testTag("setting_glow_slider")
                )
            }
        }

        // Privacy & Safety Controls
        item {
            SettingsSectionCard(title = "PRIVACY & SAFETY CONTROLS") {
                SettingSwitchRow(
                    title = "Confirm Sensitive Actions",
                    subtitle = "Pause and require explicit dialog approval for messages, deletions, purchases & system settings",
                    checked = s.confirmSensitiveActions,
                    testTag = "setting_confirm_sensitive_switch",
                    onCheckedChange = onConfirmSensitiveChanged
                )
                SettingSwitchRow(
                    title = "Redact Passwords, OTPs & Payment Data",
                    subtitle = "Strip sensitive credentials before UI trees leave the device",
                    checked = s.redactSensitiveData,
                    testTag = "setting_redact_switch",
                    onCheckedChange = onRedactSensitiveChanged
                )
                SettingSwitchRow(
                    title = "Floating Emergency Stop Overlay",
                    subtitle = "Show draggable red STOP button over other apps when overlay permission is granted",
                    checked = s.floatingStopOverlayEnabled,
                    testTag = "setting_floating_overlay_switch",
                    onCheckedChange = onFloatingOverlayChanged
                )
                SettingSwitchRow(
                    title = "Include MediaProjection Screenshots",
                    subtitle = "Attach user-approved screen frames for multimodal models",
                    checked = s.visionScreenshotsEnabled,
                    testTag = "setting_screenshots_switch",
                    onCheckedChange = onVisionScreenshotsChanged
                )
            }
        }

        // Memory Settings
        item {
            SettingsSectionCard(title = "MEMORY ENGINE") {
                SettingSwitchRow(
                    title = "Learn Interface Patterns",
                    subtitle = "Remember verified buttons and screen layouts locally in Room",
                    checked = s.memoryEnabled,
                    testTag = "setting_memory_switch",
                    onCheckedChange = onMemoryChanged
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onClearMemory,
                    border = BorderStroke(1.dp, AmberWarning),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("clear_memory_button")
                ) {
                    Text("Clear Task History & Learned Memory", color = AmberWarning)
                }
            }
        }

        // Automation Permissions & API Management
        item {
            SettingsSectionCard(title = "AUTOMATION PERMISSIONS & API MANAGEMENT") {
                OutlinedButton(
                    onClick = onOpenAccessibilitySettings,
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_accessibility_button")
                ) {
                    Text("Open Android Accessibility Settings", color = ElectricCyan)
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenOverlaySettings,
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_overlay_button")
                ) {
                    Text("Manage Draw Over Other Apps Permission", color = ElectricCyan)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onOpenModelHub,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonViolet, contentColor = TextPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_api_hub_button")
                ) {
                    Text("Manage AI Providers & API Keys")
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onWipeAllApiKeys,
                    border = BorderStroke(1.dp, CrimsonEmergency),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("wipe_api_keys_button")
                ) {
                    Text("Wipe All Stored API Credentials", color = CrimsonEmergency)
                }
            }
        }

        item {
            Text(
                text = "NEXUS ULTRA CODE v0.1 Alpha • com.nexusultracode.operator",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = NexusCarbon,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, NexusBorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
            content()
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
