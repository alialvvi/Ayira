package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AssistantMessage
import com.example.model.AssistantSession
import com.example.model.DEFAULT_ASSISTANT_NAME
import com.example.model.UiState
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.VioletAurora

@Composable
fun SessionsScreen(
    sessionsState: UiState<List<AssistantSession>>,
    messagesState: UiState<List<AssistantMessage>>,
    activeSessionId: String?,
    assistantName: String = DEFAULT_ASSISTANT_NAME,
    userPreferredName: String = "",
    onSelectSession: (String) -> Unit,
    onNewSession: () -> Unit,
    onDeleteSession: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showingDetailOnCompact by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        val isWide = maxWidth >= 700.dp

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SessionListPane(
                    sessionsState = sessionsState,
                    activeSessionId = activeSessionId,
                    onSelectSession = onSelectSession,
                    onNewSession = onNewSession,
                    onDeleteSession = onDeleteSession,
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight(),
                )
                SessionDetailPane(
                    messagesState = messagesState,
                    assistantName = assistantName,
                    userPreferredName = userPreferredName,
                    showBackButton = false,
                    onBack = {},
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight(),
                )
            }
        } else {
            if (showingDetailOnCompact && activeSessionId != null) {
                BackHandler { showingDetailOnCompact = false }
                SessionDetailPane(
                    messagesState = messagesState,
                    assistantName = assistantName,
                    userPreferredName = userPreferredName,
                    showBackButton = true,
                    onBack = { showingDetailOnCompact = false },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                SessionListPane(
                    sessionsState = sessionsState,
                    activeSessionId = activeSessionId,
                    onSelectSession = { id ->
                        onSelectSession(id)
                        showingDetailOnCompact = true
                    },
                    onNewSession = onNewSession,
                    onDeleteSession = onDeleteSession,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun SessionListPane(
    sessionsState: UiState<List<AssistantSession>>,
    activeSessionId: String?,
    onSelectSession: (String) -> Unit,
    onNewSession: () -> Unit,
    onDeleteSession: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "SESSIONS",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            IconButton(onClick = onNewSession, modifier = Modifier.testTag("sessions_add_button")) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "New session",
                    tint = CyanPulse,
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        when (sessionsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = CyanPulse)
                }
            }
            is UiState.Error -> {
                Text(
                    text = sessionsState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            is UiState.Success -> {
                val sessions = sessionsState.data
                if (sessions.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ObsidianSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ObsidianBorder, RoundedCornerShape(18.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubbleOutline,
                                contentDescription = null,
                                tint = CyanPulse,
                                modifier = Modifier.size(32.dp),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No saved sessions yet",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Start a Live Voice turn or type a prompt to sync your first session.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(sessions, key = { it.id }) { session ->
                            val selected = session.id == activeSessionId
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) ObsidianSurfaceElevated else ObsidianSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (selected) CyanPulse.copy(alpha = 0.65f) else ObsidianBorder,
                                        RoundedCornerShape(16.dp),
                                    )
                                    .clickable { onSelectSession(session.id) }
                                    .testTag("session_card_${session.id}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (session.mode == "voice") Icons.Rounded.GraphicEq else Icons.Rounded.ChatBubbleOutline,
                                        contentDescription = null,
                                        tint = if (session.mode == "voice") CyanPulse else VioletAurora,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = session.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (session.lastMessagePreview.isNotBlank()) {
                                            Text(
                                                text = session.lastMessagePreview,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Text(
                                            text = "${session.messageCount} turns · ${session.mode.uppercase()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyanPulse,
                                        )
                                    }
                                    IconButton(onClick = { onDeleteSession(session.id) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete session",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionDetailPane(
    messagesState: UiState<List<AssistantMessage>>,
    assistantName: String,
    userPreferredName: String,
    showBackButton: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (showBackButton) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to sessions",
                        tint = CyanPulse,
                    )
                }
            }
            Text(
                text = "TRANSCRIPT",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        when (messagesState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = CyanPulse)
                }
            }
            is UiState.Error -> {
                Text(
                    text = messagesState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            is UiState.Success -> {
                val msgs = messagesState.data
                if (msgs.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No messages in this session yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(msgs, key = { it.id }) { msg ->
                            val isAssistant = msg.sender == "aaiyra"
                            val safeAssistant = assistantName.trim().ifBlank { DEFAULT_ASSISTANT_NAME }
                            val safeUser = userPreferredName.trim()
                            val badgeText = if (isAssistant) {
                                "${safeAssistant.uppercase()} · ${msg.modelUsed ?: "gemini"}"
                            } else {
                                "${if (safeUser.isNotEmpty()) safeUser.uppercase() else "YOU"}${if (msg.voiceInput) " · VOICE" else ""}"
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isAssistant) ObsidianSurface else ObsidianSurfaceElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, ObsidianBorder, RoundedCornerShape(16.dp)),
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isAssistant) CyanPulse else VioletAurora,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
