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
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.MODEL_FALLBACK
import com.example.data.MODEL_PRIMARY
import com.example.model.AssistantSession
import com.example.model.AuditLog
import com.example.model.GeminiHealthResult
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

private enum class SensitiveOwnerActionType {
    TOGGLE_SUSPEND,
    REVOKE_SESSION,
    TOGGLE_MAINTENANCE,
}

private data class OwnerConfirmDialogState(
    val type: SensitiveOwnerActionType,
    val title: String,
    val message: String,
    val targetUser: UserProfile? = null,
)

@Composable
fun OwnerDashboardScreen(
    isOwner: Boolean,
    profileState: UiState<UserProfile?>,
    allUsersState: UiState<List<UserProfile>>,
    sessionsState: UiState<List<AssistantSession>>,
    auditLogsState: UiState<List<AuditLog>>,
    ownerConfigState: UiState<OwnerConfig>,
    geminiHealth: GeminiHealthResult?,
    testingGemini: Boolean,
    wakeServiceActive: Boolean,
    onTestGeminiConnection: () -> Unit,
    onToggleUserSuspension: (UserProfile) -> Unit,
    onRevokeUserSession: (UserProfile) -> Unit,
    onSaveOwnerConfig: (OwnerConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    val profile = (profileState as? UiState.Success)?.data
    val allUsers = (allUsersState as? UiState.Success)?.data.orEmpty()
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val auditLogs = (auditLogsState as? UiState.Success)?.data.orEmpty()
    val ownerConfig = (ownerConfigState as? UiState.Success)?.data ?: OwnerConfig()

    var userSearchQuery by remember { mutableStateOf("") }
    var confirmDialog by remember { mutableStateOf<OwnerConfirmDialogState?>(null) }

    var maintenanceMode by remember(ownerConfig) { mutableStateOf(ownerConfig.maintenanceMode) }
    var wakeGlobalEnabled by remember(ownerConfig) { mutableStateOf(ownerConfig.wakeWordGlobalEnabled) }
    var defaultPrimaryModel by remember(ownerConfig) { mutableStateOf(ownerConfig.defaultPrimaryModel) }
    var defaultVoiceProfile by remember(ownerConfig) { mutableStateOf(ownerConfig.defaultVoiceProfile) }
    var defaultSpeakingStyle by remember(ownerConfig) { mutableStateOf(ownerConfig.defaultSpeakingStyle) }
    var maxDailyQuota by remember(ownerConfig) { mutableFloatStateOf(ownerConfig.maxDailyRequestsPerUser.toFloat()) }
    var minSupportedVersion by remember(ownerConfig) { mutableStateOf(ownerConfig.minimumSupportedVersion) }
    var latestReleaseTag by remember(ownerConfig) { mutableStateOf(ownerConfig.latestReleaseTag) }
    var releaseNotes by remember(ownerConfig) { mutableStateOf(ownerConfig.releaseNotes) }
    var systemNotice by remember(ownerConfig) { mutableStateOf(ownerConfig.systemNotice) }

    LaunchedEffect(ownerConfig) {
        maintenanceMode = ownerConfig.maintenanceMode
        wakeGlobalEnabled = ownerConfig.wakeWordGlobalEnabled
        defaultPrimaryModel = ownerConfig.defaultPrimaryModel
        defaultVoiceProfile = ownerConfig.defaultVoiceProfile
        defaultSpeakingStyle = ownerConfig.defaultSpeakingStyle
        maxDailyQuota = ownerConfig.maxDailyRequestsPerUser.toFloat()
        minSupportedVersion = ownerConfig.minimumSupportedVersion
        latestReleaseTag = ownerConfig.latestReleaseTag
        releaseNotes = ownerConfig.releaseNotes
        systemNotice = ownerConfig.systemNotice
    }

    if (isOwner) {
        confirmDialog?.let { dialog ->
            AlertDialog(
                onDismissRequest = { confirmDialog = null },
                title = { Text(dialog.title) },
                text = { Text(dialog.message) },
                confirmButton = {
                    Button(
                        onClick = {
                            when (dialog.type) {
                                SensitiveOwnerActionType.TOGGLE_SUSPEND -> {
                                    dialog.targetUser?.let(onToggleUserSuspension)
                                }
                                SensitiveOwnerActionType.REVOKE_SESSION -> {
                                    dialog.targetUser?.let(onRevokeUserSession)
                                }
                                SensitiveOwnerActionType.TOGGLE_MAINTENANCE -> {
                                    maintenanceMode = !maintenanceMode
                                }
                            }
                            confirmDialog = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CoralAlert),
                    ) {
                        Text("Confirm")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDialog = null }) {
                        Text("Cancel")
                    }
                },
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 780.dp)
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
                        text = if (isOwner) "SUPER OWNER" else "SYSTEM STATUS",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = if (isOwner) "Verified Backend Workspace" else "Direct Local Mode",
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
                            text = if (isOwner) "OWNER VERIFIED" else "ASSISTANT READY",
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
                val activeCount = allUsers.count { it.accountStatus == "active" }
                TelemetryCard(
                    title = if (isOwner) "USERS" else "PRIMARY AI",
                    value = if (isOwner) "${allUsers.size} Total · $activeCount Active" else ownerConfig.defaultPrimaryModel,
                    icon = if (isOwner) Icons.Rounded.Group else Icons.Rounded.Memory,
                    accent = CyanPulse,
                    modifier = Modifier.weight(1f),
                )
                TelemetryCard(
                    title = "SESSIONS",
                    value = "${sessions.size} Saved",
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

            if (isOwner) {
                // Gemini API Connection Test Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CyanPulse.copy(alpha = 0.45f), RoundedCornerShape(18.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "GEMINI API CONNECTION TEST",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CyanPulse,
                                )
                                Text(
                                    text = "Test live Firebase AI Logic + App Check round-trip",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(
                                onClick = onTestGeminiConnection,
                                enabled = !testingGemini,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CyanPulse,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier.testTag("owner_test_gemini_button"),
                            ) {
                                if (testingGemini) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.NetworkCheck,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Ping")
                                }
                            }
                        }

                        geminiHealth?.let { health ->
                            val healthColor = if (health.healthy) EmeraldLive else CoralAlert
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = healthColor.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, healthColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "${health.modelUsed} · ${health.latencyMs}ms · ${if (health.healthy) "HEALTHY" else "FAILED"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = healthColor,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = health.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                    }
                }

                // User Search & Management
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "USER SEARCH & ACCESS CONTROL",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanPulse,
                        )
                        OutlinedTextField(
                            value = userSearchQuery,
                            onValueChange = { userSearchQuery = it },
                            placeholder = { Text("Search users by name, email, or UID...") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyanPulse,
                                unfocusedBorderColor = ObsidianBorder,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("owner_user_search"),
                        )

                        val filteredUsers = allUsers.filter { u ->
                            val q = userSearchQuery.trim()
                            q.isEmpty() ||
                                u.displayName.contains(q, ignoreCase = true) ||
                                u.email.contains(q, ignoreCase = true) ||
                                u.userId.contains(q, ignoreCase = true)
                        }

                        if (filteredUsers.isEmpty()) {
                            Text(
                                text = "No matching user accounts found.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            filteredUsers.take(15).forEach { target ->
                                val isSuspended = target.accountStatus == "suspended"
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = ObsidianSurfaceElevated,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp)),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(target.displayName, style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    target.email,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Text(
                                                    "Role: ${target.role.uppercase()} · v${target.sessionVersion}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = CyanPulse,
                                                )
                                            }
                                            Text(
                                                text = target.accountStatus.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isSuspended) CoralAlert else EmeraldLive,
                                            )
                                        }
                                        if (target.userId != profile?.userId) {
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(
                                                    onClick = {
                                                        confirmDialog = OwnerConfirmDialogState(
                                                            type = SensitiveOwnerActionType.TOGGLE_SUSPEND,
                                                            title = if (isSuspended) "Activate Account?" else "Suspend Account?",
                                                            message = "Change status for ${target.email}?",
                                                            targetUser = target,
                                                        )
                                                    },
                                                ) {
                                                    Text(
                                                        text = if (isSuspended) "Activate" else "Suspend",
                                                        color = if (isSuspended) EmeraldLive else CoralAlert,
                                                    )
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        confirmDialog = OwnerConfirmDialogState(
                                                            type = SensitiveOwnerActionType.REVOKE_SESSION,
                                                            title = "Revoke Active Sessions?",
                                                            message = "Increment session version for ${target.email} to invalidate active client sessions?",
                                                            targetUser = target,
                                                        )
                                                    },
                                                ) {
                                                    Text("Revoke Session")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Super Owner Governance & Release Management Control Plane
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
                            text = "OWNER GOVERNANCE & RELEASE MANAGEMENT",
                            style = MaterialTheme.typography.labelMedium,
                            color = VioletAurora,
                        )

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
                                    "Requires confirmation before toggling",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = maintenanceMode,
                                onCheckedChange = {
                                    confirmDialog = OwnerConfirmDialogState(
                                        type = SensitiveOwnerActionType.TOGGLE_MAINTENANCE,
                                        title = if (!maintenanceMode) "Enable Maintenance Mode?" else "Disable Maintenance Mode?",
                                        message = "Confirm updating workspace maintenance mode.",
                                    )
                                },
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

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Default Expressive Female Voice & Style", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("female_warm" to "Warm", "female_crisp" to "Crisp", "female_calm" to "Calm").forEach { (id, label) ->
                                    FilterChip(
                                        selected = defaultVoiceProfile == id,
                                        onClick = { defaultVoiceProfile = id },
                                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("warm", "professional", "energetic", "calm").forEach { style ->
                                    FilterChip(
                                        selected = defaultSpeakingStyle == style,
                                        onClick = { defaultSpeakingStyle = style },
                                        label = { Text(style.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall) },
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

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = minSupportedVersion,
                                onValueChange = { minSupportedVersion = it },
                                label = { Text("Min Version") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = latestReleaseTag,
                                onValueChange = { latestReleaseTag = it },
                                label = { Text("Release Tag") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        OutlinedTextField(
                            value = releaseNotes,
                            onValueChange = { releaseNotes = it },
                            label = { Text("Release Notes") },
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                        )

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
                                        defaultVoiceProfile = defaultVoiceProfile,
                                        defaultSpeakingStyle = defaultSpeakingStyle,
                                        maxDailyRequestsPerUser = maxDailyQuota.toLong(),
                                        minimumSupportedVersion = minSupportedVersion,
                                        latestReleaseTag = latestReleaseTag,
                                        releaseNotes = releaseNotes,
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
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = CyanPulse,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "OWNER CONTROLS PROTECTED",
                                style = MaterialTheme.typography.labelMedium,
                                color = CyanPulse,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Administrative Owner actions are disabled when running in unauthenticated direct-access mode without verified backend authorization.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Activity & Audit Trail
            Text(
                text = "ACTIVITY & DIAGNOSTIC LOG",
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
                                text = "No activity or telemetry events recorded yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    } else {
                        logs.take(20).forEach { log ->
                            val statusColor = when (log.status) {
                                "error" -> CoralAlert
                                "warning" -> AmberWarm
                                "security" -> VioletAurora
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
    accent: Color,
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
