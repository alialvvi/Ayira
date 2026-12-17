package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.AssistantMessage
import com.example.model.DEFAULT_ASSISTANT_NAME
import com.example.model.PendingNativeAction
import com.example.model.UiState
import com.example.model.VoiceOrbPhase
import com.example.model.VoiceSettings
import com.example.model.buildPersonalizedGreeting
import com.example.ui.components.NeuralOrb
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
fun LiveVoiceScreen(
    orbPhase: VoiceOrbPhase,
    audioLevel: Float,
    partialTranscript: String,
    streamingReply: String,
    messagesState: UiState<List<AssistantMessage>>,
    voiceSettingsState: UiState<VoiceSettings>,
    wakeServiceActive: Boolean,
    isOnline: Boolean,
    pendingAction: PendingNativeAction?,
    statusBanner: String?,
    onStartVoiceTurn: () -> Unit,
    onStopVoiceActivity: () -> Unit,
    onSendTextPrompt: (String) -> Unit,
    onConfirmNativeAction: () -> Unit,
    onDismissNativeAction: () -> Unit,
    onNewSession: () -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var textDraft by remember { mutableStateOf("") }
    var micPermissionMissing by remember { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionMissing = false
            onStartVoiceTurn()
        } else {
            micPermissionMissing = true
        }
    }

    val launchVoiceWithPermission = {
        if (orbPhase == VoiceOrbPhase.LISTENING ||
            orbPhase == VoiceOrbPhase.SPEAKING ||
            orbPhase == VoiceOrbPhase.THINKING
        ) {
            onStopVoiceActivity()
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                micPermissionMissing = false
                onStartVoiceTurn()
            } else {
                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val settings = (voiceSettingsState as? UiState.Success)?.data
    val assistantName = settings?.effectiveAssistantName() ?: DEFAULT_ASSISTANT_NAME
    val userPreferredName = settings?.effectiveUserName().orEmpty()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val latestTurns = messages.takeLast(4)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_aaiyra_hero_1797526993616),
            contentDescription = null,
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .alpha(0.32f),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(ObsidianVoid.copy(alpha = 0.25f), ObsidianVoid)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "${assistantName.uppercase()} LIVE",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("live_header_title"),
                    )
                    val userTag = if (userPreferredName.isNotEmpty()) " · Calling you $userPreferredName" else ""
                    Text(
                        text = "${settings?.preferredModel ?: "gemini-4-hydrogen"} · ${settings?.languageMode?.uppercase() ?: "AUTO"}$userTag",
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanPulse,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (wakeServiceActive) EmeraldLive.copy(alpha = 0.16f) else ObsidianSurfaceElevated,
                        modifier = Modifier.border(
                            1.dp,
                            if (wakeServiceActive) EmeraldLive.copy(alpha = 0.6f) else ObsidianBorder,
                            RoundedCornerShape(50),
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Hearing,
                                contentDescription = null,
                                tint = if (wakeServiceActive) EmeraldLive else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (wakeServiceActive) "WAKE ON" else "WAKE OFF",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (wakeServiceActive) EmeraldLive else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    IconButton(
                        onClick = onNewSession,
                        modifier = Modifier.testTag("new_session_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Start new voice session",
                            tint = CyanPulse,
                        )
                    }
                }
            }

            AnimatedVisibility(visible = !isOnline) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AmberWarm.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .border(1.dp, AmberWarm.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = AmberWarm,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Offline — waiting for network reconnection",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AmberWarm,
                        )
                    }
                }
            }

            AnimatedVisibility(visible = pendingAction != null) {
                pendingAction?.let { action ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianSurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                            .border(1.dp, CyanPulse.copy(alpha = 0.65f), RoundedCornerShape(16.dp)),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = action.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = CyanPulse,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = action.summary,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onConfirmNativeAction,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CyanPulse,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier.testTag("confirm_native_action_button"),
                                ) {
                                    Text("Confirm & Open")
                                }
                                OutlinedButton(
                                    onClick = onDismissNativeAction,
                                    modifier = Modifier.testTag("cancel_native_action_button"),
                                ) {
                                    Text("Cancel")
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = !statusBanner.isNullOrBlank() || micPermissionMissing) {
                val bannerText = if (micPermissionMissing) {
                    stringResource(R.string.mic_permission_rationale)
                } else {
                    statusBanner.orEmpty()
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .border(1.dp, CyanPulse.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = bannerText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = {
                                micPermissionMissing = false
                                onDismissBanner()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss message",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Center stage
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Spacer(modifier = Modifier.height(10.dp))

                NeuralOrb(
                    phase = orbPhase,
                    audioLevel = audioLevel,
                    onClick = launchVoiceWithPermission,
                    assistantName = assistantName,
                )

                Spacer(modifier = Modifier.height(16.dp))

                AnimatedVisibility(visible = partialTranscript.isNotBlank() || streamingReply.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ObsidianSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .border(1.dp, VioletAurora.copy(alpha = 0.45f), RoundedCornerShape(18.dp)),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            if (partialTranscript.isNotBlank()) {
                                Text(
                                    text = "HEARD",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldLive,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = partialTranscript,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            if (streamingReply.isNotBlank()) {
                                if (partialTranscript.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                }
                                Text(
                                    text = "${assistantName.uppercase()} STREAMING",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanPulse,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = streamingReply,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                if (latestTurns.isNotEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        latestTurns.forEach { msg ->
                            val isAssistant = msg.sender == "aaiyra"
                            val speakerLabel = if (isAssistant) {
                                assistantName.uppercase()
                            } else if (userPreferredName.isNotEmpty()) {
                                userPreferredName.uppercase()
                            } else {
                                "YOU"
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isAssistant) ObsidianSurface else ObsidianSurfaceElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (isAssistant) CyanPulse.copy(alpha = 0.28f) else ObsidianBorder,
                                        RoundedCornerShape(16.dp),
                                    ),
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = speakerLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isAssistant) CyanPulse else VioletAurora,
                                        )
                                        if (isAssistant && msg.latencyMs > 0L) {
                                            Text(
                                                text = "${msg.modelUsed ?: "gemini"} · ${msg.latencyMs}ms",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                } else if (partialTranscript.isBlank() && streamingReply.isBlank()) {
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
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = CyanPulse,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = buildPersonalizedGreeting(
                                        assistantName = assistantName,
                                        userPreferredName = userPreferredName,
                                        languageMode = settings?.languageMode ?: "auto",
                                    ),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Speak in English, Urdu, or Roman Urdu, or try \"Open YouTube\" or \"WhatsApp hello\".",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val quickPrompts = listOf(
                    "Brief me on priorities",
                    "Urdu mein baat karein",
                    "Open YouTube",
                    "Open Settings",
                )
                quickPrompts.forEach { suggestion ->
                    AssistChip(
                        onClick = { onSendTextPrompt(suggestion) },
                        label = {
                            Text(
                                text = suggestion,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = ObsidianSurfaceElevated,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = textDraft,
                    onValueChange = { textDraft = it },
                    placeholder = { Text("Ask $assistantName or give a command...") },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CyanPulse,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedContainerColor = ObsidianSurface,
                        unfocusedContainerColor = ObsidianSurface,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("prompt_text_field"),
                )

                FilledIconButton(
                    onClick = {
                        val trimmed = textDraft.trim()
                        if (trimmed.isNotEmpty()) {
                            textDraft = ""
                            onSendTextPrompt(trimmed)
                        } else {
                            launchVoiceWithPermission()
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = CyanPulse,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .testTag("send_or_mic_button"),
                ) {
                    Icon(
                        imageVector = if (textDraft.isNotBlank()) Icons.AutoMirrored.Rounded.Send else Icons.Rounded.Mic,
                        contentDescription = if (textDraft.isNotBlank()) "Send prompt" else "Start voice capture",
                    )
                }
            }
        }
    }
}
