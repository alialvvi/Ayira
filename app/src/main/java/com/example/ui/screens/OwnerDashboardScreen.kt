package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.MODEL_FALLBACK
import com.example.data.MODEL_PRIMARY
import com.example.model.AssistantSession
import com.example.model.AuditLog
import com.example.model.OwnerConfig
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.VioletAurora

@Composable
fun OwnerDashboardScreen(
    isOwner: Boolean,
    profileState: UiState<UserProfile?>,
    sessionsState: UiState<List<AssistantSession>>,
    auditLogsState: UiState<List<AuditLog>>,
    ownerConfigState: UiState<OwnerConfig>,
    wakeServiceActive: Boolean,
    onSaveOwnerConfig: (OwnerConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    val profile = (profileState as? UiState.Success)?.data
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val auditLogs = (auditLogsState as? UiState.Success)?.data.orEmpty()
    val ownerConfig = (ownerConfigState as? UiState.Success)?.data ?: OwnerConfig()

    var maintenanceMode by remember(ownerConfig) { mutableStateOf(ownerConfig.maintenanceMode) }
    var wakeGlobalEnabled by remember(ownerConfig) { mutableStateOf(ownerConfig.wakeWordGlobalEnabled) }
    var defaultPrimaryModel by remember(ownerConfig) { mutableStateOf(ownerConfig.defaultPrimaryModel) }
    var maxDailyQuota by remember(ownerConfig) { mutableFloatStateOf(ownerConfig.maxDailyRequestsPerUser.toFloat()) }
    var systemNotice by remember(ownerConfig) { mutableStateOf(ownerConfig.systemNotice) }

    LaunchedEffect(ownerConfig) {
        maintenanceMode = ownerConfig.maintenanceMode
        wakeGlobalEnabled = ownerConfig.wakeWordGlobalEnabled
        defaultPrimaryModel = ownerConfig.defaultPrimaryModel
        maxDailyQuota = ownerConfig.maxDailyRequestsPerUser.toFloat()
        systemNotice = ownerConfig.systemNotice
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = if (isOwner) "SUPER OWNER" else "TELEMETRY",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = profile?.email ?: "Authenticated Workspace",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanPulse,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isOwner) VioletAurora.copy(alpha = 0.2f) else ObsidianSurfaceElevated,
                    modifier = Modifier.border(
                        1.dp,
                        if (isOwner) VioletAurora else ObsidianBorder,
                        RoundedCornerShape(50),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (isOwner) Icons.Rounded.AdminPanelSettings else Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = if (isOwner) VioletAurora else CyanPulse,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isOwner) "OWNER VERIFIED" else "MEMBER",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOwner) VioletAurora else CyanPulse,
                        )
                    }
                }
            }

            // Telemetry cards grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TelemetryCard(
                    title = "PRIMARY AI",
                    value = ownerConfig.defaultPrimaryModel,
                    icon = Icons.Rounded.Memory,
                    accent = CyanPulse,
                    modifier = Modifier.weight(1f),
                )
                TelemetryCard(
                    title = "SESSIONS",
                    value = "${sessions.size} Active",
                    icon = Icons.Rounded.Speed,
                    accent = VioletAurora,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TelemetryCard(
                    title = "APP CHECK",
                    value = "Attested",
                    icon = Icons.Rounded.Security,
                    accent = EmeraldLive,
                    modifier = Modifier.weight(1f),
                )
                TelemetryCard(
                    title = "WAKE DAEMON",
                    value = if (wakeServiceActive) "Listening" else "Standby",
                    icon = Icons.Rounded.CheckCircle,
                    accent = if (wakeServiceActive) EmeraldLive else AmberWarm,
                    modifier = Modifier.weight(1f),
                )
            }

            // Super Owner Governance Control Plane
            if (isOwner) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = ObsidianSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, VioletAurora.copy(alpha = 0.55f), RoundedCornerShape(20.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = "OWNER GOVERNANCE CONTROL PLANE",
                            style = MaterialTheme.typography.labelMedium,
                            color = VioletAurora,
                        )

                        if (ownerConfigState is UiState.Loading) {
                            CircularProgressIndicator(color = CyanPulse, modifier = Modifier.size(24.dp))
                        } else if (ownerConfigState is UiState.Error) {
                            Text(
                                text = ownerConfigState.message,
                                color = CoralAlert,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Global Wake-Word Policy", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Allow hands-free wake-word service",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = wakeGlobalEnabled,
                                onCheckedChange = { wakeGlobalEnabled = it },
                                modifier = Modifier.testTag("owner_wake_policy_switch"),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Maintenance Mode", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Flag workspace maintenance banner",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = maintenanceMode,
                                onCheckedChange = { maintenanceMode = it },
                                modifier = Modifier.testTag("owner_maintenance_switch"),
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Default Primary Model", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(MODEL_PRIMARY, "gemini-3.8-flash", MODEL_FALLBACK).forEach { model ->
                                    FilterChip(
                                        selected = defaultPrimaryModel == model,
                                        onClick = { defaultPrimaryModel = model },
                                        label = { Text(model, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                        }

                        Column {
                            Text(
                                text = "Daily User Request Quota: ${maxDailyQuota.toInt()}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Slider(
                                value = maxDailyQuota,
                                onValueChange = { maxDailyQuota = it },
                                valueRange = 25f..1000f,
                                colors = SliderDefaults.colors(
                                    thumbColor = CyanPulse,
                                    activeTrackColor = CyanPulse,
                                ),
                            )
                        }

                        OutlinedTextField(
                            value = systemNotice,
                            onValueChange = { systemNotice = it },
                            label = { Text("System Status Notice") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = VioletAurora,
                                unfocusedBorderColor = ObsidianBorder,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("owner_notice_input"),
                        )

                        Button(
                            onClick = {
                                onSaveOwnerConfig(
                                    ownerConfig.copy(
                                        maintenanceMode = maintenanceMode,
                                        wakeWordGlobalEnabled = wakeGlobalEnabled,
                                        defaultPrimaryModel = defaultPrimaryModel,
                                        maxDailyRequestsPerUser = maxDailyQuota.toLong(),
                                        systemNotice = systemNotice,
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VioletAurora,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("owner_save_button"),
                        ) {
                            Text("Publish Owner Policy")
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp)),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "ZERO-TRUST ROLE ISOLATION",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanPulse,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Global governance controls are restricted to the verified Super Owner account. Your personal sessions, voice settings, and audit logs remain securely isolated.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Audit Trail
            Text(
                text = "REAL-TIME AUDIT LOG",
                style = MaterialTheme.typography.labelMedium,
                color = CyanPulse,
            )

            when (auditLogsState) {
                is UiState.Loading -> CircularProgressIndicator(color = CyanPulse)
                is UiState.Error -> Text(auditLogsState.message, color = CoralAlert)
                is UiState.Success -> {
                    val logs = auditLogsState.data
                    if (logs.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ObsidianSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp)),
                        ) {
                            Text(
                                text = "No telemetry events recorded yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    } else {
                        logs.take(15).forEach { log ->
                            val statusColor = when (log.status) {
                                "error" -> CoralAlert
                                "warning" -> AmberWarm
                                else -> EmeraldLive
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ObsidianSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (log.status == "error") Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                                        contentDescription = log.status,
                                        tint = statusColor,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = log.action,
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Text(
                                            text = log.detail,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = log.status.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun TelemetryCard(
    title: String,
    value: String,
    icon: ImageVector,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        modifier = modifier.border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp)),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
