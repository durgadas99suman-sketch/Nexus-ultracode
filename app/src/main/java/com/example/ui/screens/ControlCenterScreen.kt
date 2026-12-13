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
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Stop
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.NexusUiState
import com.example.data.ActionLogEntity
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
fun ControlCenterScreen(
    uiState: NexusUiState,
    onStartDemoAutomation: () -> Unit,
    onStopAutomation: () -> Unit,
    onTriggerEmergencyStop: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRequestScreenCapture: () -> Unit,
    onStopScreenCapture: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val status = uiState.deviceStatus
    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .background(NexusObsidian)
            .testTag("control_center_list")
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
                    Text("OPERATOR CONTROL DECK", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    Text(
                        text = uiState.agentRuntime.activeGoal ?: "No active automation task",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Phase: ${uiState.agentRuntime.phase.label} • Active App: ${status.activePackage}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = if (uiState.agentRuntime.isRunning) onStopAutomation else onStartDemoAutomation,
                            enabled = !uiState.emergencyStop.isStopped,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (uiState.agentRuntime.isRunning) AmberWarning else NeonViolet,
                                contentColor = NexusObsidian
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("control_start_stop_button")
                        ) {
                            Icon(
                                imageVector = if (uiState.agentRuntime.isRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (uiState.agentRuntime.isRunning) "Stop Task" else "Start Automation")
                        }

                        Button(
                            onClick = onTriggerEmergencyStop,
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonEmergency, contentColor = TextPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("control_emergency_stop_button")
                        ) {
                            Icon(Icons.Filled.Dangerous, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("EMERGENCY STOP", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Permission & Service Status Card
        item {
            Surface(
                color = NexusCarbon,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, NexusBorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text("DEVICE PERMISSIONS & SERVICES", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)

                    PermissionRow(
                        icon = Icons.Filled.AccessibilityNew,
                        title = "Accessibility Operator",
                        statusText = if (status.accessibilityConnected) "CONNECTED" else "NOT ENABLED",
                        granted = status.accessibilityConnected,
                        actionLabel = "Configure",
                        testTag = "perm_accessibility_button",
                        onAction = onOpenAccessibilitySettings
                    )
                    PermissionRow(
                        icon = Icons.Filled.ScreenShare,
                        title = "MediaProjection Screen Vision",
                        statusText = if (status.mediaProjectionActive) "CAPTURING" else "INACTIVE",
                        granted = status.mediaProjectionActive,
                        actionLabel = if (status.mediaProjectionActive) "Stop" else "Enable",
                        testTag = "perm_mediaprojection_button",
                        onAction = if (status.mediaProjectionActive) onStopScreenCapture else onRequestScreenCapture
                    )
                    PermissionRow(
                        icon = Icons.Filled.Layers,
                        title = "Floating Stop Overlay",
                        statusText = if (status.overlayPermissionGranted) "GRANTED" else "OPTIONAL",
                        granted = status.overlayPermissionGranted,
                        actionLabel = "Overlay",
                        testTag = "perm_overlay_button",
                        onAction = onRequestOverlayPermission
                    )
                    PermissionRow(
                        icon = Icons.Filled.NotificationsActive,
                        title = "Foreground Stop Notification",
                        statusText = if (status.notificationsGranted) "GRANTED" else "REQUIRED",
                        granted = status.notificationsGranted,
                        actionLabel = "Allow",
                        testTag = "perm_notifications_button",
                        onAction = onRequestNotificationPermission
                    )
                }
            }
        }

        // Live Vision Observation Snapshot
        uiState.agentRuntime.latestObservation?.let { obs ->
            item {
                Surface(
                    color = NexusSurfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text("VISION ENGINE SNAPSHOT", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        Text(
                            text = "${obs.packageName} • ${obs.activityHint}",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Observed ${obs.nodes.size} UI nodes (${if (obs.isDemoMode) "Demo Dry-Run" else "Live Device"})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Action History Stream
        item {
            Text(
                text = "ACTION HISTORY (${uiState.actionLogs.size})",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricCyan,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (uiState.actionLogs.isEmpty()) {
            item {
                Surface(
                    color = NexusCarbon,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NexusBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No actions executed yet. Start Demo Mode or live automation to inspect every Vision, Plan, Safety Gate, Action, and Recovery event.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(uiState.actionLogs, key = { it.id }) { log ->
                ActionHistoryRow(log)
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    statusText: String,
    granted: Boolean,
    actionLabel: String,
    testTag: String,
    onAction: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (granted) EmeraldVerified else AmberWarning,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (granted) EmeraldVerified else AmberWarning
                )
            }
        }
        OutlinedButton(
            onClick = onAction,
            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .height(48.dp)
                .testTag(testTag)
        ) {
            Text(actionLabel, style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
        }
    }
}

@Composable
private fun ActionHistoryRow(log: ActionLogEntity) {
    val outcomeColor = when (log.outcome) {
        "SUCCESS", "CONFIRMED" -> EmeraldVerified
        "BLOCKED", "FAILED", "CANCELLED" -> CrimsonEmergency
        else -> AmberWarning
    }
    Surface(
        color = NexusCarbon,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, NexusBorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${log.phase} • ${log.toolName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan
                )
                Text(
                    text = log.outcome,
                    style = MaterialTheme.typography.labelSmall,
                    color = outcomeColor
                )
            }
            Text(
                text = log.details,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
            Text(
                text = "Target: ${log.targetDescription}",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}
