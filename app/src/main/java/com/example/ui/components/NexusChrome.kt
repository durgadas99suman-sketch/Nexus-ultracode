package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.ListAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.agent.AgentPhase
import com.example.agent.PendingConfirmationRequest
import com.example.security.EmergencyStopState
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonEmergency
import com.example.ui.theme.CrimsonEmergencyDark
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldVerified
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.NexusBorderSubtle
import com.example.ui.theme.NexusCarbon
import com.example.ui.theme.NexusObsidian
import com.example.ui.theme.NexusSurfaceVariant
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class NexusDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("home", "Chat", Icons.Filled.Chat, Icons.Outlined.Chat, "nav_home"),
    CONTROL("control", "Control", Icons.Filled.Shield, Icons.Outlined.Shield, "nav_control"),
    MODELS("models", "Models", Icons.Filled.Hub, Icons.Outlined.Hub, "nav_models"),
    TASKS("tasks", "Tasks", Icons.Filled.ListAlt, Icons.Outlined.ListAlt, "nav_tasks"),
    SETTINGS("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
}

@Composable
fun NexusCommandHeader(
    phase: AgentPhase,
    emergencyStop: EmergencyStopState,
    demoModeEnabled: Boolean,
    neonGlowIntensity: Float,
    onEmergencyStop: () -> Unit,
    onResetEmergencyStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "nexus_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val phaseColor by animateColorAsState(
        targetValue = when {
            emergencyStop.isStopped -> CrimsonEmergency
            phase == AgentPhase.AWAITING_CONFIRMATION || phase == AgentPhase.PAUSED -> AmberWarning
            phase != AgentPhase.IDLE -> ElectricCyan
            else -> EmeraldVerified
        },
        label = "phase_color"
    )

    val borderBrush = Brush.horizontalGradient(
        colors = listOf(
            NeonViolet.copy(alpha = 0.65f * neonGlowIntensity),
            ElectricCyan.copy(alpha = 0.65f * neonGlowIntensity)
        )
    )

    Surface(
        color = NexusCarbon.copy(alpha = 0.96f),
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .border(width = 1.dp, brush = borderBrush, shape = RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.nexus_logo),
                        contentDescription = "Nexus Ultra Code logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, borderBrush, RoundedCornerShape(10.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "NEXUS ULTRA CODE",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (phase != AgentPhase.IDLE || emergencyStop.isStopped) {
                                            phaseColor.copy(alpha = pulseAlpha)
                                        } else {
                                            phaseColor
                                        }
                                    )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = buildString {
                                    append(if (emergencyStop.isStopped) "E-STOPPED" else phase.label)
                                    if (demoModeEnabled) append(" • DEMO")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = phaseColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                if (emergencyStop.isStopped) {
                    Button(
                        onClick = onResetEmergencyStop,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberWarning,
                            contentColor = NexusObsidian
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("reset_emergency_stop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PowerSettingsNew,
                            contentDescription = "Reset Emergency Stop",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "RESET STOP",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Button(
                        onClick = onEmergencyStop,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrimsonEmergency,
                            contentColor = TextPrimary
                        ),
                        border = BorderStroke(1.5.dp, Color(0xFFFF8FA3)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("emergency_stop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Dangerous,
                            contentDescription = "Emergency Stop",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "EMERGENCY STOP",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (emergencyStop.isStopped && !emergencyStop.reason.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = CrimsonEmergencyDark.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CrimsonEmergency),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "HALTED: ${emergencyStop.reason}. Tap RESET STOP when ready to resume manual control.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun NexusBottomNavigationBar(
    currentRoute: String,
    onNavigate: (NexusDestination) -> Unit
) {
    NavigationBar(
        containerColor = NexusCarbon,
        contentColor = TextPrimary,
        modifier = Modifier
            .navigationBarsPadding()
            .border(width = 1.dp, color = NexusBorderSubtle, shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
    ) {
        NexusDestination.entries.forEach { dest ->
            val selected = currentRoute == dest.route
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(dest) },
                icon = {
                    Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = dest.label
                    )
                },
                label = {
                    Text(
                        text = dest.label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = ElectricCyan,
                    selectedTextColor = ElectricCyan,
                    indicatorColor = NeonViolet.copy(alpha = 0.24f),
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary
                ),
                modifier = Modifier.testTag(dest.testTag)
            )
        }
    }
}

@Composable
fun NexusNavigationRail(
    currentRoute: String,
    onNavigate: (NexusDestination) -> Unit
) {
    NavigationRail(
        containerColor = NexusCarbon,
        contentColor = TextPrimary,
        modifier = Modifier.navigationBarsPadding()
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        NexusDestination.entries.forEach { dest ->
            val selected = currentRoute == dest.route
            NavigationRailItem(
                selected = selected,
                onClick = { onNavigate(dest) },
                icon = {
                    Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = dest.label
                    )
                },
                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = ElectricCyan,
                    selectedTextColor = ElectricCyan,
                    indicatorColor = NeonViolet.copy(alpha = 0.24f),
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary
                ),
                modifier = Modifier.testTag(dest.testTag)
            )
        }
    }
}

@Composable
fun SensitiveConfirmationDialog(
    request: PendingConfirmationRequest,
    onApprove: () -> Unit,
    onDeny: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDeny,
        containerColor = NexusSurfaceVariant,
        titleContentColor = AmberWarning,
        textContentColor = TextPrimary,
        icon = {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = "Sensitive action confirmation",
                tint = AmberWarning,
                modifier = Modifier.size(34.dp)
            )
        },
        title = {
            Text(
                text = "Safety Gate: ${request.category.title}",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Automation is paused. Confirm whether NEXUS ULTRA CODE may execute this sensitive action:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Surface(
                    color = NexusObsidian,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.6f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Target: ${request.targetLabel}",
                            style = MaterialTheme.typography.labelLarge,
                            color = ElectricCyan
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = request.actionSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onApprove,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldVerified, contentColor = NexusObsidian),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_sensitive_approve_button")
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Approve & Continue")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDeny,
                border = BorderStroke(1.dp, CrimsonEmergency),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_sensitive_deny_button")
            ) {
                Text("Deny & Pause", color = CrimsonEmergency)
            }
        }
    )
}

@Composable
fun AutomationConsentDialog(
    goal: String,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDecline,
        containerColor = NexusSurfaceVariant,
        titleContentColor = ElectricCyan,
        textContentColor = TextPrimary,
        icon = {
            Icon(
                imageVector = Icons.Filled.Security,
                contentDescription = "Automation consent",
                tint = ElectricCyan,
                modifier = Modifier.size(34.dp)
            )
        },
        title = {
            Text("Explicit Device Control Consent", style = MaterialTheme.typography.headlineSmall)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "You are starting live automation for:\n\"$goal\"",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary
                )
                Text(
                    text = "• Active service remains visible in your notification shade.\n" +
                        "• Passwords, OTPs, payment fields, and lock screens are never captured or bypassed.\n" +
                        "• Sensitive actions pause for your explicit confirmation.\n" +
                        "• Tap EMERGENCY STOP at any moment for instant manual takeover.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = NeonViolet, contentColor = TextPrimary),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("accept_automation_consent_button")
            ) {
                Text("I Consent & Start")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDecline,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("decline_automation_consent_button")
            ) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
