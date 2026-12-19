package com.example

import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.signOutUser
import com.example.core.InstalledVoiceOption
import com.example.core.JarvisAiEngine
import com.example.core.JarvisPreferences
import com.example.core.PreferencesManager
import com.example.core.VoiceProfile
import com.example.core.configureAppCheck
import com.example.core.containsDevanagari
import com.example.core.formatVoiceDisplayName
import com.example.core.listInstalledVoiceOptions
import com.example.core.selectBestVoice
import com.example.data.BrainMode
import com.example.data.FeatureLaunchTarget
import com.example.data.JarvisRepository
import com.example.ui.DataUiState
import com.example.ui.JarvisViewModel
import com.example.ui.LabsSubTab
import com.example.ui.NavTab
import com.example.ui.screens.CommandScreen
import com.example.ui.screens.EngineScreen
import com.example.ui.screens.LabsScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.ModulesScreen
import com.example.ui.screens.SettingsSheet
import com.example.ui.theme.JarvisTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or ViewModels.
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val prefsManager = PreferencesManager(applicationContext)

        setContent {
            val prefs by prefsManager.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = JarvisPreferences()
            )
            JarvisTheme(
                themeMode = prefs.themeMode,
                accentPreset = prefs.accentPreset,
                largeText = prefs.largeText,
            ) {
                JarvisRoot(preferencesManager = prefsManager)
            }
        }
    }
}

private data class NavDestination(
    val tab: NavTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val navDestinations = listOf(
    NavDestination(NavTab.COMMAND, R.string.nav_command, Icons.Rounded.Terminal, Icons.Outlined.Terminal),
    NavDestination(NavTab.MODULES, R.string.nav_modules, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    NavDestination(NavTab.LABS, R.string.nav_labs, Icons.Rounded.Science, Icons.Outlined.Science),
    NavDestination(NavTab.MEMORY, R.string.nav_memory, Icons.Rounded.Memory, Icons.Outlined.Memory),
    NavDestination(NavTab.ENGINE, R.string.nav_engine, Icons.Rounded.Bolt, Icons.Outlined.Bolt),
)

@Composable
private fun JarvisRoot(preferencesManager: PreferencesManager) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedJarvisShell(
                uid = user.uid,
                userEmail = user.email,
                userName = user.displayName,
                preferencesManager = preferencesManager,
            )
        }
    }
}

@Composable
private fun AuthenticatedJarvisShell(
    uid: String,
    userEmail: String?,
    userName: String?,
    preferencesManager: PreferencesManager,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    var showSettings by remember { mutableStateOf(false) }

    val viewModel: JarvisViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                JarvisViewModel(
                    repository = JarvisRepository(db),
                    aiEngine = JarvisAiEngine(),
                    preferencesManager = preferencesManager,
                    currentUserId = uid,
                )
            }
        },
    )

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedLabsSubTab by viewModel.selectedLabsSubTab.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val memoriesState by viewModel.memoriesState.collectAsStateWithLifecycle()
    val workflowsState by viewModel.workflowsState.collectAsStateWithLifecycle()
    val overridesState by viewModel.featureOverridesState.collectAsStateWithLifecycle()
    val voiceCommandsState by viewModel.voiceCommandsState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val capabilities by viewModel.resolvedCapabilities.collectAsStateWithLifecycle()
    val capabilitySummary by viewModel.capabilitySummary.collectAsStateWithLifecycle()
    val brainMode by viewModel.brainMode.collectAsStateWithLifecycle()
    val temporaryChat by viewModel.temporaryChatMode.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val brainStreamState by viewModel.brainStreamState.collectAsStateWithLifecycle()
    val pendingSpeakText by viewModel.pendingSpeakText.collectAsStateWithLifecycle()
    val visionMode by viewModel.visionMode.collectAsStateWithLifecycle()
    val visionState by viewModel.visionState.collectAsStateWithLifecycle()
    val voiceHistory by viewModel.voiceHistory.collectAsStateWithLifecycle()
    val semanticSearchState by viewModel.semanticSearchState.collectAsStateWithLifecycle()
    val workflowBuilderState by viewModel.workflowBuilderState.collectAsStateWithLifecycle()
    val simulationState by viewModel.simulationState.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val permissions by viewModel.permissionsAudit.collectAsStateWithLifecycle()
    val duplicateTitles by viewModel.duplicateMemoryTitles.collectAsStateWithLifecycle()
    val checksum by viewModel.memoryIntegrityChecksum.collectAsStateWithLifecycle()
    val studioSection by viewModel.studioSection.collectAsStateWithLifecycle()
    val studioTemplate by viewModel.studioTemplate.collectAsStateWithLifecycle()
    val studioState by viewModel.studioState.collectAsStateWithLifecycle()
    val flashcardsState by viewModel.flashcardsState.collectAsStateWithLifecycle()
    val focusPreset by viewModel.focusPreset.collectAsStateWithLifecycle()
    val focusRemainingSeconds by viewModel.focusRemainingSeconds.collectAsStateWithLifecycle()
    val focusRunning by viewModel.focusRunning.collectAsStateWithLifecycle()
    val focusCompletedSessions by viewModel.focusCompletedSessions.collectAsStateWithLifecycle()

    // Real TextToSpeech lifecycle manager with male-voice priority and Hindi/English auto-routing
    var ttsReady by remember { mutableStateOf(false) }
    var availableVoices by remember { mutableStateOf<List<InstalledVoiceOption>>(emptyList()) }
    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.let { engine ->
                    engine.language = Locale.getDefault()
                    availableVoices = listInstalledVoiceOptions(engine)
                    val initialVoice = selectBestVoice(
                        tts = engine,
                        profile = preferences.voiceProfile,
                        preferredVoiceName = preferences.selectedVoiceName,
                        targetLocale = Locale.getDefault(),
                    )
                    if (initialVoice != null) {
                        engine.voice = initialVoice
                    }
                }
                ttsReady = true
            }
        }
        instance
    }
    DisposableEffect(tts) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val activeVoiceLabel = remember(ttsReady, availableVoices, preferences.voiceProfile, preferences.selectedVoiceName) {
        if (!ttsReady) {
            "Initializing voice engine..."
        } else {
            val resolved = selectBestVoice(
                tts = tts,
                profile = preferences.voiceProfile,
                preferredVoiceName = preferences.selectedVoiceName,
                targetLocale = Locale.getDefault(),
            )
            resolved?.let(::formatVoiceDisplayName) ?: "${preferences.voiceProfile.label} (Pitch-tuned)"
        }
    }

    LaunchedEffect(ttsReady, preferences.voiceProfile, preferences.selectedVoiceName) {
        if (!ttsReady) return@LaunchedEffect
        val resolved = selectBestVoice(
            tts = tts,
            profile = preferences.voiceProfile,
            preferredVoiceName = preferences.selectedVoiceName,
            targetLocale = Locale.getDefault(),
        )
        if (resolved != null) {
            tts.voice = resolved
        }
    }

    fun speak(text: String) {
        if (!ttsReady) return
        val targetLocale = if (containsDevanagari(text)) {
            Locale.forLanguageTag("hi-IN")
        } else {
            Locale.getDefault()
        }
        val bestVoice = selectBestVoice(
            tts = tts,
            profile = preferences.voiceProfile,
            preferredVoiceName = preferences.selectedVoiceName,
            targetLocale = targetLocale,
        )
        if (bestVoice != null) {
            tts.voice = bestVoice
        } else {
            tts.language = targetLocale
        }
        tts.setPitch(preferences.voicePitch)
        tts.setSpeechRate(preferences.voiceRate)
        tts.speak(text.take(800), TextToSpeech.QUEUE_FLUSH, null, "jarvis_tts")
    }

    LaunchedEffect(Unit) {
        viewModel.refreshDiagnostics(context)
    }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
    }

    LaunchedEffect(pendingSpeakText) {
        val text = pendingSpeakText ?: return@LaunchedEffect
        speak(text)
        viewModel.consumePendingSpeakText()
    }

    // Back handler returns secondary tabs to Command Center
    BackHandler(enabled = selectedTab != NavTab.COMMAND) {
        viewModel.selectTab(NavTab.COMMAND)
    }

    fun handleLaunchTarget(target: FeatureLaunchTarget) {
        when (target) {
            FeatureLaunchTarget.BRAIN_GENERAL -> { viewModel.setBrainMode(BrainMode.GENERAL); viewModel.selectTab(NavTab.COMMAND) }
            FeatureLaunchTarget.BRAIN_PLANNER -> { viewModel.setBrainMode(BrainMode.PLANNER); viewModel.selectTab(NavTab.COMMAND) }
            FeatureLaunchTarget.BRAIN_DEBATE -> { viewModel.setBrainMode(BrainMode.DEBATE); viewModel.selectTab(NavTab.COMMAND) }
            FeatureLaunchTarget.BRAIN_DECOMPOSER -> { viewModel.setBrainMode(BrainMode.DECOMPOSER); viewModel.selectTab(NavTab.COMMAND) }
            FeatureLaunchTarget.BRAIN_DECISION -> { viewModel.setBrainMode(BrainMode.DECISION); viewModel.selectTab(NavTab.COMMAND) }
            FeatureLaunchTarget.BRAIN_WRITING -> { viewModel.setBrainMode(BrainMode.WRITING); viewModel.selectTab(NavTab.COMMAND) }
            FeatureLaunchTarget.BRAIN_LEARNING -> { viewModel.setBrainMode(BrainMode.LEARNING); viewModel.selectTab(NavTab.COMMAND) }
            FeatureLaunchTarget.BRAIN_DEVELOPER -> { viewModel.setBrainMode(BrainMode.DEVELOPER); viewModel.selectTab(NavTab.COMMAND) }
            FeatureLaunchTarget.BRAIN_BRIEFING -> viewModel.triggerSmartBriefing()
            FeatureLaunchTarget.VISION_LAB -> { viewModel.selectLabsSubTab(LabsSubTab.VISION); viewModel.selectTab(NavTab.LABS) }
            FeatureLaunchTarget.VOICE_LAB -> { viewModel.selectLabsSubTab(LabsSubTab.VOICE); viewModel.selectTab(NavTab.LABS) }
            FeatureLaunchTarget.DIAGNOSTICS_LAB, FeatureLaunchTarget.PERMISSIONS_LAB -> {
                viewModel.refreshDiagnostics(context)
                viewModel.selectLabsSubTab(LabsSubTab.DIAGNOSTICS)
                viewModel.selectTab(NavTab.LABS)
            }
            FeatureLaunchTarget.MEMORY_HUB -> viewModel.selectTab(NavTab.MEMORY)
            FeatureLaunchTarget.AUTOMATION_ENGINE -> viewModel.selectTab(NavTab.ENGINE)
            FeatureLaunchTarget.SETTINGS_THEME -> showSettings = true
            FeatureLaunchTarget.NONE -> Unit
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        navDestinations.forEach { dest ->
                            val selected = selectedTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(id = dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(id = dest.labelRes)) },
                                modifier = Modifier.testTag("nav_${dest.tab.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        navDestinations.forEach { dest ->
                            val selected = selectedTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(id = dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(id = dest.labelRes)) },
                                modifier = Modifier.testTag("nav_rail_${dest.tab.route}"),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    when (selectedTab) {
                        NavTab.COMMAND -> CommandScreen(
                            messages = chatMessages,
                            streamState = brainStreamState,
                            brainMode = brainMode,
                            temporaryChatMode = temporaryChat,
                            preferences = preferences,
                            telemetry = telemetry,
                            capabilitySummary = capabilitySummary,
                            onSelectMode = viewModel::setBrainMode,
                            onToggleTemporaryMode = viewModel::setTemporaryChatMode,
                            onSendPrompt = viewModel::sendBrainPrompt,
                            onClearChat = viewModel::clearChat,
                            onSaveToMemory = { title, content, cat ->
                                viewModel.addMemory(title = title, content = content, category = cat, sourceRef = "CORE-BRAIN")
                            },
                            onSpeakText = ::speak,
                            onQuickBriefing = viewModel::triggerSmartBriefing,
                            onNavigateTab = viewModel::selectTab,
                            onNavigateLabs = { sub ->
                                viewModel.selectLabsSubTab(sub)
                                viewModel.selectTab(NavTab.LABS)
                            },
                            onOpenSettings = { showSettings = true },
                            onShowToast = viewModel::showToast,
                        )
                        NavTab.MODULES -> ModulesScreen(
                            capabilities = capabilities,
                            overrides = (overridesState as? DataUiState.Success)?.data.orEmpty(),
                            onSaveOverride = viewModel::saveFeatureOverride,
                            onLaunchTarget = ::handleLaunchTarget,
                        )
                        NavTab.LABS -> LabsScreen(
                            selectedSubTab = selectedLabsSubTab,
                            onSelectSubTab = viewModel::selectLabsSubTab,
                            visionMode = visionMode,
                            visionState = visionState,
                            onSelectVisionMode = viewModel::setVisionMode,
                            onAnalyzeImage = viewModel::analyzeImage,
                            onResetVision = viewModel::resetVisionState,
                            onSaveToMemory = { title, content, cat ->
                                viewModel.addMemory(title = title, content = content, category = cat, sourceRef = "VISION-LAB")
                            },
                            preferences = preferences,
                            availableVoices = availableVoices,
                            activeVoiceLabel = activeVoiceLabel,
                            voiceCommands = (voiceCommandsState as? DataUiState.Success)?.data.orEmpty(),
                            voiceHistory = voiceHistory,
                            onVoiceResult = viewModel::handleRecognizedVoice,
                            onAddVoiceCommand = viewModel::addVoiceCommand,
                            onDeleteVoiceCommand = viewModel::deleteVoiceCommand,
                            onUpdateVoiceSettings = viewModel::updateVoiceSettings,
                            onUpdateVoiceProfile = viewModel::updateVoiceProfile,
                            onSelectVoiceName = viewModel::updateSelectedVoiceName,
                            onToggleAutoSpeak = viewModel::updateAutoSpeak,
                            onSpeakSample = ::speak,
                            onStopSpeaking = { tts.stop() },
                            telemetry = telemetry,
                            permissions = permissions,
                            auditLogs = (auditLogsState as? DataUiState.Success)?.data.orEmpty(),
                            onRefreshDiagnostics = { viewModel.refreshDiagnostics(context) },
                            onLogPermissionAudit = viewModel::logPermissionCheck,
                            onSaveClipboardToMemory = { text ->
                                viewModel.addMemory(
                                    title = "Clipboard Snippet",
                                    content = text,
                                    category = "Personal",
                                    sourceRef = "CLIPBOARD",
                                )
                            },
                            onAskBrainAboutText = { prompt ->
                                viewModel.selectTab(NavTab.COMMAND)
                                viewModel.sendBrainPrompt(prompt)
                            },
                            studioSection = studioSection,
                            studioTemplate = studioTemplate,
                            studioState = studioState,
                            flashcardsState = flashcardsState,
                            focusPreset = focusPreset,
                            focusRemainingSeconds = focusRemainingSeconds,
                            focusRunning = focusRunning,
                            focusCompletedSessions = focusCompletedSessions,
                            onSelectStudioSection = viewModel::selectStudioSection,
                            onSelectStudioTemplate = viewModel::selectStudioTemplate,
                            onGenerateStudio = viewModel::runStudioGeneration,
                            onTranslate = viewModel::runTranslation,
                            onResetStudio = viewModel::resetStudioState,
                            onGenerateFlashcards = viewModel::generateFlashcards,
                            onSelectFocusPreset = viewModel::selectFocusPreset,
                            onToggleFocusTimer = viewModel::toggleFocusTimer,
                            onResetFocusTimer = viewModel::resetFocusTimer,
                            onShowToast = viewModel::showToast,
                        )
                        NavTab.MEMORY -> MemoryScreen(
                            memoriesState = memoriesState,
                            duplicateTitles = duplicateTitles,
                            integrityChecksum = checksum,
                            semanticSearchState = semanticSearchState,
                            onAddMemory = viewModel::addMemory,
                            onUpdateMemory = viewModel::updateMemory,
                            onDeleteMemory = viewModel::deleteMemory,
                            onSemanticSearch = viewModel::runSemanticMemorySearch,
                            onBuildExport = viewModel::buildMemoriesExport,
                        )
                        NavTab.ENGINE -> EngineScreen(
                            workflowsState = workflowsState,
                            builderState = workflowBuilderState,
                            simulationState = simulationState,
                            onAddWorkflow = viewModel::addWorkflow,
                            onGenerateWorkflow = viewModel::generateWorkflowWithAi,
                            onResetBuilder = viewModel::resetWorkflowBuilderState,
                            onToggleStatus = viewModel::toggleWorkflowStatus,
                            onDeleteWorkflow = viewModel::deleteWorkflow,
                            onSimulate = viewModel::startWorkflowSimulation,
                            onApproveSimulation = viewModel::approveAndRunSimulation,
                            onEmergencyStop = viewModel::emergencyStopSimulation,
                            onDismissSimulation = viewModel::dismissSimulation,
                            onOpenSettings = { showSettings = true },
                        )
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsSheet(
            userEmail = userEmail,
            userName = userName,
            preferences = preferences,
            onUpdateTheme = viewModel::updateTheme,
            onUpdateAccent = viewModel::updateAccent,
            onUpdateLargeText = viewModel::updateLargeText,
            onUpdatePersonality = viewModel::updatePersonality,
            onUpdateDepth = viewModel::updateExplanationDepth,
            onUpdatePrivacyFirst = viewModel::updatePrivacyFirst,
            onSignOut = {
                showSettings = false
                tts.stop()
                signOutUser(credentialManager, scope)
            },
            onDismiss = { showSettings = false },
        )
    }
}
