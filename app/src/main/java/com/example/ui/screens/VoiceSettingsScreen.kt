package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.MODEL_FALLBACK
import com.example.data.MODEL_PRIMARY
import com.example.model.DEFAULT_ASSISTANT_NAME
import com.example.model.UiState
import com.example.model.VoiceSettings
import com.example.model.buildPersonalizedGreeting
import com.example.ui.theme.AmberWarm
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.voice.FloatingCompanionService
import com.example.voice.WakeWordService
import java.util.Locale

@Composable
fun VoiceSettingsScreen(
    voiceSettingsState: UiState<VoiceSettings>,
    wakeServiceActive: Boolean,
    wakeHeardPreview: String,
    greetingPreview: String?,
    onSaveSettings: (VoiceSettings) -> Unit,
    onPreviewGreeting: (VoiceSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val settings = (voiceSettingsState as? UiState.Success)?.data ?: VoiceSettings()

    var assistantName by remember(settings) { mutableStateOf(settings.assistantName) }
    var userPreferredName by remember(settings) { mutableStateOf(settings.userPreferredName) }
    var wakeWordEnabled by remember(settings) { mutableStateOf(settings.wakeWordEnabled) }
    var wakePhrase by remember(settings) { mutableStateOf(settings.wakePhrase) }
    var autoListenLoop by remember(settings) { mutableStateOf(settings.autoListenLoop) }
    var voiceSpeed by remember(settings) { mutableFloatStateOf(settings.voiceSpeed.toFloat()) }
    var voicePitch by remember(settings) { mutableFloatStateOf(settings.voicePitch.toFloat()) }
    var voiceProfile by remember(settings) { mutableStateOf(settings.voiceProfile) }
    var speakingStyle by remember(settings) { mutableStateOf(settings.speakingStyle) }
    var languageMode by remember(settings) { mutableStateOf(settings.languageMode) }
    var personaPrompt by remember(settings) { mutableStateOf(settings.personaPrompt) }
    var preferredModel by remember(settings) { mutableStateOf(settings.preferredModel) }
    var floatingCompanionActive by remember { mutableStateOf(false) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }
    var localGreetingPreview by remember(greetingPreview) { mutableStateOf(greetingPreview) }
    var saveFeedbackMessage by remember { mutableStateOf<String?>(null) }

    val buildDraftSettings: () -> VoiceSettings = {
        settings.copy(
            assistantName = assistantName,
            userPreferredName = userPreferredName,
            wakeWordEnabled = wakeWordEnabled,
            wakePhrase = wakePhrase,
            autoListenLoop = autoListenLoop,
            voiceSpeed = voiceSpeed.toDouble(),
            voicePitch = voicePitch.toDouble(),
            voiceProfile = voiceProfile,
            speakingStyle = speakingStyle,
            languageMode = languageMode,
            personaPrompt = personaPrompt,
            preferredModel = preferredModel,
        )
    }

    val draftAssistantLabel = assistantName.trim().ifBlank { DEFAULT_ASSISTANT_NAME }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasNotifPermission by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }
    val hasOverlayPermission = Settings.canDrawOverlays(context)

    LaunchedEffect(settings) {
        assistantName = settings.assistantName
        userPreferredName = settings.userPreferredName
        wakeWordEnabled = settings.wakeWordEnabled
        wakePhrase = settings.wakePhrase
        autoListenLoop = settings.autoListenLoop
        voiceSpeed = settings.voiceSpeed.toFloat()
        voicePitch = settings.voicePitch.toFloat()
        voiceProfile = settings.voiceProfile
        speakingStyle = settings.speakingStyle
        languageMode = settings.languageMode
        personaPrompt = settings.personaPrompt
        preferredModel = settings.preferredModel
    }

    val permissionCenterLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasMicPermission = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        hasNotifPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            grants[Manifest.permission.POST_NOTIFICATIONS] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    val wakePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val micGranted = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        hasMicPermission = micGranted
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
                text = "IDENTITY, VOICE & PERMISSIONS",
                style = MaterialTheme.typography.headlineMedium,
            )

            // Personalized Identity (Two-Way Naming & Separate Wake Word)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CyanPulse.copy(alpha = 0.45f), RoundedCornerShape(18.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "PERSONALIZED IDENTITY",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanPulse,
                    )

                    OutlinedTextField(
                        value = assistantName,
                        onValueChange = {
                            assistantName = it
                            saveFeedbackMessage = null
                        },
                        label = { Text("Assistant Name") },
                        placeholder = { Text("e.g. Aaiyra, Friday, Noor") },
                        supportingText = {
                            Text("Updates assistant headers, greetings, voice intro, and Gemini identity immediately.")
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanPulse,
                            unfocusedBorderColor = ObsidianBorder,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("assistant_name_input"),
                    )

                    OutlinedTextField(
                        value = userPreferredName,
                        onValueChange = {
                            userPreferredName = it
                            saveFeedbackMessage = null
                        },
                        label = { Text("What should I call you?") },
                        placeholder = { Text("e.g. Ali, Boss, Sir, Friend") },
                        supportingText = {
                            Text("Used naturally in greetings and conversations without over-repeating.")
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanPulse,
                            unfocusedBorderColor = ObsidianBorder,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_name_input"),
                    )

                    OutlinedTextField(
                        value = wakePhrase,
                        onValueChange = {
                            wakePhrase = it
                            saveFeedbackMessage = null
                        },
                        label = { Text("Wake Word (Separate from Assistant Name)") },
                        placeholder = { Text("e.g. Hey Aaiyra, Hey Friday") },
                        supportingText = {
                            Text("Kept independent from Assistant Name so you can customize your voice trigger separately.")
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanPulse,
                            unfocusedBorderColor = ObsidianBorder,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wake_phrase_input"),
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianSurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ObsidianBorder, RoundedCornerShape(12.dp)),
                    ) {
                        Text(
                            text = "Wake-word engine note: Uses Android's continuous SpeechRecognizer microphone loop while the foreground listener is turned on. Detection accuracy depends on mic quality, quiet surroundings, speech service support, and Android battery optimization rules (not an always-on DSP chip).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                val draft = buildDraftSettings()
                                onSaveSettings(draft)
                                val savedName = draft.effectiveAssistantName()
                                val savedUser = draft.effectiveUserName()
                                localGreetingPreview = buildPersonalizedGreeting(
                                    assistantName = savedName,
                                    userPreferredName = savedUser,
                                    languageMode = draft.languageMode,
                                )
                                saveFeedbackMessage = if (savedUser.isNotEmpty()) {
                                    "Saved! $savedName will address you as $savedUser."
                                } else {
                                    "Saved! Assistant name is now $savedName."
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanPulse,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("save_identity_button"),
                        ) {
                            Text("Save Changes")
                        }

                        OutlinedButton(
                            onClick = {
                                val draft = buildDraftSettings()
                                localGreetingPreview = buildPersonalizedGreeting(
                                    assistantName = draft.effectiveAssistantName(),
                                    userPreferredName = draft.effectiveUserName(),
                                    languageMode = draft.languageMode,
                                )
                                onPreviewGreeting(draft)
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("preview_greeting_button"),
                        ) {
                            Text("Preview Greeting")
                        }
                    }

                    if (!saveFeedbackMessage.isNullOrBlank()) {
                        Text(
                            text = saveFeedbackMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldLive,
                            modifier = Modifier.testTag("identity_saved_message"),
                        )
                    }

                    val previewText = localGreetingPreview
                    if (!previewText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianSurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, CyanPulse.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "${draftAssistantLabel.uppercase()} GREETING PREVIEW",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CyanPulse,
                                )
                                Text(
                                    text = previewText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.testTag("personalized_greeting_preview"),
                                )
                            }
                        }
                    }
                }
            }

            // Permissions Center & Floating Companion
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
                        text = "PERMISSIONS CENTER",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanPulse,
                    )

                    PermissionRow(
                        label = "Microphone (Live Voice & Wake-Word)",
                        granted = hasMicPermission,
                        onGrant = { permissionCenterLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO)) },
                    )
                    PermissionRow(
                        label = "Notifications (Foreground Companion)",
                        granted = hasNotifPermission,
                        onGrant = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissionCenterLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
                            }
                        },
                    )
                    PermissionRow(
                        label = "Display Over Apps (Floating Companion)",
                        granted = hasOverlayPermission,
                        onGrant = {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        },
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Floating Companion Orb", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (hasOverlayPermission) "Show draggable $draftAssistantLabel companion over apps" else "Grant overlay permission above to enable",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = floatingCompanionActive,
                            enabled = hasOverlayPermission,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    floatingCompanionActive = FloatingCompanionService.startIfPermitted(context)
                                } else {
                                    FloatingCompanionService.stop(context)
                                    floatingCompanionActive = false
                                }
                            },
                            modifier = Modifier.testTag("floating_companion_switch"),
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Continuous Hands-Free Loop", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Resume listening automatically after $draftAssistantLabel speaks",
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

            // Expressive Female Voice, Language & Model Routing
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
                        text = "EXPRESSIVE FEMALE VOICE & LANGUAGE",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanPulse,
                    )

                    Text("Language Mode (English / Urdu / Roman Urdu)", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            "auto" to "Auto",
                            "english" to "English",
                            "urdu" to "Urdu",
                            "roman_urdu" to "Roman Urdu",
                        ).forEach { (id, label) ->
                            FilterChip(
                                selected = languageMode == id,
                                onClick = { languageMode = id },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }

                    Text("Female Voice Personality", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            "female_warm" to "Warm Female",
                            "female_crisp" to "Crisp Female",
                            "female_calm" to "Calm Female",
                        ).forEach { (id, label) ->
                            FilterChip(
                                selected = voiceProfile == id,
                                onClick = { voiceProfile = id },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }

                    Text("Emotion & Speaking Style", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("warm", "professional", "energetic", "calm").forEach { style ->
                            FilterChip(
                                selected = speakingStyle == style,
                                onClick = { speakingStyle = style },
                                label = { Text(style.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }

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
                        label = { Text("$draftAssistantLabel Persona Instructions") },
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
                            onSaveSettings(buildDraftSettings())
                            saveFeedbackMessage = "Voice and identity settings saved."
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

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    onGrant: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = if (granted) "Granted" else "Permission needed",
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) EmeraldLive else AmberWarm,
            )
        }
        if (!granted) {
            OutlinedButton(onClick = onGrant) {
                Text("Grant")
            }
        }
    }
}
