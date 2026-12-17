package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.MODEL_FALLBACK
import com.example.data.MODEL_PRIMARY
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.VoiceSettings
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.voice.WakeWordService
import java.util.Locale

@Composable
fun VoiceSettingsScreen(
    profileState: UiState<UserProfile?>,
    voiceSettingsState: UiState<VoiceSettings>,
    wakeServiceActive: Boolean,
    wakeHeardPreview: String,
    onSaveSettings: (VoiceSettings) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val profile = (profileState as? UiState.Success)?.data
    val settings = (voiceSettingsState as? UiState.Success)?.data ?: VoiceSettings()

    var wakeWordEnabled by remember(settings) { mutableStateOf(settings.wakeWordEnabled) }
    var wakePhrase by remember(settings) { mutableStateOf(settings.wakePhrase) }
    var autoListenLoop by remember(settings) { mutableStateOf(settings.autoListenLoop) }
    var voiceSpeed by remember(settings) { mutableFloatStateOf(settings.voiceSpeed.toFloat()) }
    var voicePitch by remember(settings) { mutableFloatStateOf(settings.voicePitch.toFloat()) }
    var personaPrompt by remember(settings) { mutableStateOf(settings.personaPrompt) }
    var preferredModel by remember(settings) { mutableStateOf(settings.preferredModel) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(settings) {
        wakeWordEnabled = settings.wakeWordEnabled
        wakePhrase = settings.wakePhrase
        autoListenLoop = settings.autoListenLoop
        voiceSpeed = settings.voiceSpeed.toFloat()
        voicePitch = settings.voicePitch.toFloat()
        personaPrompt = settings.personaPrompt
        preferredModel = settings.preferredModel
    }

    val wakePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val micGranted = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micGranted) {
            permissionMessage = null
            wakeWordEnabled = true
            WakeWordService.start(context)
            onSaveSettings(settings.copy(wakeWordEnabled = true))
        } else {
            wakeWordEnabled = false
            permissionMessage = "Microphone permission is required for hands-free wake-word detection."
        }
    }

    val toggleWakeWordService: (Boolean) -> Unit = { enable ->
        if (enable) {
            val missing = buildList {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    add(Manifest.permission.RECORD_AUDIO)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            if (missing.isEmpty()) {
                permissionMessage = null
                wakeWordEnabled = true
                WakeWordService.start(context)
                onSaveSettings(settings.copy(wakeWordEnabled = true))
            } else {
                wakePermissionLauncher.launch(missing.toTypedArray())
            }
        } else {
            wakeWordEnabled = false
            WakeWordService.stop(context)
            onSaveSettings(settings.copy(wakeWordEnabled = false))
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
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "VOICE & WAKE ENGINE",
                style = MaterialTheme.typography.headlineMedium,
            )

            // Account card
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
                    if (!profile?.photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = profile?.photoUrl,
                            contentDescription = "User avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(CyanPulse.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "User avatar",
                                tint = CyanPulse,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile?.displayName ?: "Authenticated User",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = profile?.email ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Wake-word Foreground Service section
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (wakeServiceActive) EmeraldLive.copy(alpha = 0.6f) else ObsidianBorder,
                        RoundedCornerShape(18.dp),
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Wake-Word Foreground Service", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (wakeServiceActive) "Listening in background for \"$wakePhrase\"" else "Background wake listener paused",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (wakeServiceActive) EmeraldLive else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = wakeWordEnabled || wakeServiceActive,
                            onCheckedChange = toggleWakeWordService,
                            modifier = Modifier.testTag("wake_word_service_switch"),
                        )
                    }

                    if (!permissionMessage.isNullOrBlank()) {
                        Text(
                            text = permissionMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CoralAlert,
                        )
                    }

                    if (wakeServiceActive && wakeHeardPreview.isNotBlank()) {
                        Text(
                            text = "Monitor buffer: \"$wakeHeardPreview\"",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanPulse,
                        )
                    }

                    OutlinedTextField(
                        value = wakePhrase,
                        onValueChange = { wakePhrase = it },
                        label = { Text("Wake Phrase") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanPulse,
                            unfocusedBorderColor = ObsidianBorder,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wake_phrase_input"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Continuous Hands-Free Loop", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Resume listening automatically after Aaiyra speaks",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = autoListenLoop,
                            onCheckedChange = { autoListenLoop = it },
                            modifier = Modifier.testTag("auto_listen_switch"),
                        )
                    }
                }
            }

            // Voice synthesis & AI model tuning
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "SYNTHESIS & MODEL ROUTING",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanPulse,
                    )

                    Text(
                        text = String.format(Locale.US, "Speech Rate: %.2fx", voiceSpeed),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Slider(
                        value = voiceSpeed,
                        onValueChange = { voiceSpeed = it },
                        valueRange = 0.6f..1.8f,
                        colors = SliderDefaults.colors(thumbColor = CyanPulse, activeTrackColor = CyanPulse),
                    )

                    Text(
                        text = String.format(Locale.US, "Voice Pitch: %.2fx", voicePitch),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Slider(
                        value = voicePitch,
                        onValueChange = { voicePitch = it },
                        valueRange = 0.7f..1.5f,
                        colors = SliderDefaults.colors(thumbColor = CyanPulse, activeTrackColor = CyanPulse),
                    )

                    Text("Preferred Gemini Model", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(MODEL_PRIMARY, MODEL_FALLBACK).forEach { model ->
                            FilterChip(
                                selected = preferredModel == model,
                                onClick = { preferredModel = model },
                                label = { Text(model, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = personaPrompt,
                        onValueChange = { personaPrompt = it },
                        label = { Text("Aaiyra Persona Instructions") },
                        minLines = 2,
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanPulse,
                            unfocusedBorderColor = ObsidianBorder,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("persona_prompt_input"),
                    )

                    Button(
                        onClick = {
                            onSaveSettings(
                                settings.copy(
                                    wakeWordEnabled = wakeWordEnabled,
                                    wakePhrase = wakePhrase,
                                    autoListenLoop = autoListenLoop,
                                    voiceSpeed = voiceSpeed.toDouble(),
                                    voicePitch = voicePitch.toDouble(),
                                    personaPrompt = personaPrompt,
                                    preferredModel = preferredModel,
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CyanPulse,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_voice_settings_button"),
                    ) {
                        Text("Save Voice Profile")
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    WakeWordService.stop(context)
                    onSignOut()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sign_out_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = null,
                    tint = CoralAlert,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out", color = CoralAlert)
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
