package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.signOutWithCleanup
import com.example.data.AaiyraRepository
import com.example.data.AiRepository
import com.example.data.OWNER_BOOTSTRAP_EMAILS
import com.example.model.UiState
import com.example.ui.screens.LiveVoiceScreen
import com.example.ui.screens.OwnerDashboardScreen
import com.example.ui.screens.SessionsScreen
import com.example.ui.screens.VoiceSettingsScreen
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.viewmodel.AaiyraViewModel
import com.example.voice.NetworkMonitor
import com.example.voice.VoiceEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_LIVE_VOICE = "live_voice"
const val ROUTE_SESSIONS = "sessions"
const val ROUTE_OWNER_DASHBOARD = "owner_dashboard"
const val ROUTE_VOICE_SETTINGS = "voice_settings"

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = auth.currentUser })
    } else {
        val uid = user.uid
        val isBootstrapOwner = user.isEmailVerified &&
            (user.email?.lowercase() in OWNER_BOOTSTRAP_EMAILS)
        key(uid) {
            AuthenticatedAaiyraShell(
                currentUserId = uid,
                isOwner = isBootstrapOwner,
            )
        }
    }
}

@Composable
private fun AuthenticatedAaiyraShell(
    currentUserId: String,
    isOwner: Boolean,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: AaiyraViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AaiyraViewModel(
                    repository = AaiyraRepository(db),
                    aiRepository = AiRepository(),
                    voiceEngine = VoiceEngine(app),
                    networkMonitor = NetworkMonitor(app),
                    currentUserId = currentUserId,
                    isOwner = isOwner,
                )
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_LIVE_VOICE

    val destinations = remember(isOwner) {
        listOf(
            NavDestination(
                route = ROUTE_LIVE_VOICE,
                label = "Live",
                selectedIcon = Icons.Rounded.GraphicEq,
                unselectedIcon = Icons.Outlined.GraphicEq,
                testTag = "nav_live_voice",
            ),
            NavDestination(
                route = ROUTE_SESSIONS,
                label = "Sessions",
                selectedIcon = Icons.Rounded.Forum,
                unselectedIcon = Icons.Outlined.Forum,
                testTag = "nav_sessions",
            ),
            NavDestination(
                route = ROUTE_OWNER_DASHBOARD,
                label = if (isOwner) "Owner" else "Status",
                selectedIcon = Icons.Rounded.AdminPanelSettings,
                unselectedIcon = Icons.Outlined.AdminPanelSettings,
                testTag = "nav_owner_dashboard",
            ),
            NavDestination(
                route = ROUTE_VOICE_SETTINGS,
                label = "Settings",
                selectedIcon = Icons.Rounded.Tune,
                unselectedIcon = Icons.Outlined.Tune,
                testTag = "nav_voice_settings",
            ),
        )
    }

    val navigateTo: (String) -> Unit = { route ->
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(ROUTE_LIVE_VOICE) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val orbPhase by viewModel.orbPhase.collectAsStateWithLifecycle()
    val audioLevel by viewModel.audioLevel.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val pendingAction by viewModel.pendingAction.collectAsStateWithLifecycle()
    val wakeServiceActive by viewModel.wakeServiceActive.collectAsStateWithLifecycle()
    val wakeHeardPreview by viewModel.wakeHeardPreview.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val activeSessionId by viewModel.activeSessionId.collectAsStateWithLifecycle()

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val allUsersState by viewModel.allUsersState.collectAsStateWithLifecycle()
    val voiceSettingsState by viewModel.voiceSettingsState.collectAsStateWithLifecycle()
    val sessionsState by viewModel.sessionsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val ownerConfigState by viewModel.ownerConfigState.collectAsStateWithLifecycle()
    val geminiHealth by viewModel.geminiHealth.collectAsStateWithLifecycle()
    val testingGemini by viewModel.testingGemini.collectAsStateWithLifecycle()

    val currentProfile = (profileState as? UiState.Success)?.data
    if (currentProfile?.accountStatus == "suspended" && !isOwner) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianVoid)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Block,
                    contentDescription = "Account suspended",
                    tint = CoralAlert,
                    modifier = Modifier.size(56.dp),
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Account Suspended",
                    style = MaterialTheme.typography.headlineMedium,
                    color = CoralAlert,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Access to Aaiyra has been suspended by the workspace Owner.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = { signOutWithCleanup(credentialManager, scope) },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralAlert),
                ) {
                    Text("Sign Out")
                }
            }
        }
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                        tint = if (selected) CyanPulse else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = ObsidianSurface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                        tint = if (selected) CyanPulse else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_LIVE_VOICE,
                    ) {
                        composable(ROUTE_LIVE_VOICE) {
                            LiveVoiceScreen(
                                orbPhase = orbPhase,
                                audioLevel = audioLevel,
                                partialTranscript = partialTranscript,
                                streamingReply = streamingReply,
                                messagesState = messagesState,
                                voiceSettingsState = voiceSettingsState,
                                wakeServiceActive = wakeServiceActive,
                                isOnline = isOnline,
                                pendingAction = pendingAction,
                                statusBanner = statusBanner,
                                onStartVoiceTurn = viewModel::startVoiceTurn,
                                onStopVoiceActivity = viewModel::stopVoiceActivity,
                                onSendTextPrompt = { prompt ->
                                    viewModel.sendPrompt(prompt, voiceInput = false)
                                },
                                onConfirmNativeAction = { viewModel.confirmPendingAction(context) },
                                onDismissNativeAction = viewModel::dismissPendingAction,
                                onNewSession = { viewModel.startNewSession("voice") },
                                onDismissBanner = viewModel::clearBanner,
                            )
                        }

                        composable(ROUTE_SESSIONS) {
                            SessionsScreen(
                                sessionsState = sessionsState,
                                messagesState = messagesState,
                                activeSessionId = activeSessionId,
                                onSelectSession = viewModel::selectSession,
                                onNewSession = { viewModel.startNewSession("chat") },
                                onDeleteSession = viewModel::deleteSession,
                            )
                        }

                        composable(ROUTE_OWNER_DASHBOARD) {
                            OwnerDashboardScreen(
                                isOwner = viewModel.isOwner,
                                profileState = profileState,
                                allUsersState = allUsersState,
                                sessionsState = sessionsState,
                                auditLogsState = auditLogsState,
                                ownerConfigState = ownerConfigState,
                                geminiHealth = geminiHealth,
                                testingGemini = testingGemini,
                                wakeServiceActive = wakeServiceActive,
                                onTestGeminiConnection = viewModel::testGeminiConnection,
                                onToggleUserSuspension = viewModel::toggleUserSuspension,
                                onRevokeUserSession = viewModel::revokeUserSession,
                                onSaveOwnerConfig = viewModel::saveOwnerConfig,
                            )
                        }

                        composable(ROUTE_VOICE_SETTINGS) {
                            VoiceSettingsScreen(
                                profileState = profileState,
                                voiceSettingsState = voiceSettingsState,
                                wakeServiceActive = wakeServiceActive,
                                wakeHeardPreview = wakeHeardPreview,
                                onSaveSettings = viewModel::saveVoiceSettings,
                                onSignOut = {
                                    signOutWithCleanup(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
