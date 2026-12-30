package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.configureAppCheck
import com.example.ui.components.AiPrivacyConsentDialog
import com.example.ui.components.FloatingAiRobot
import com.example.ui.components.StudioBackground
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.screens.AiChatOverlay
import com.example.ui.screens.CameraCaptureScreen
import com.example.ui.screens.MyPostsScreen
import com.example.ui.screens.PlatformScreen
import com.example.ui.screens.ResultScreen
import com.example.ui.screens.RulesCheckScreen
import com.example.ui.screens.UploadScreen
import com.example.ui.state.ChatViewModel
import com.example.ui.state.MainViewModel
import com.example.ui.theme.SocialPostMakerTheme
import kotlinx.coroutines.launch

private const val ROUTE_PLATFORM = "platform"
private const val ROUTE_UPLOAD = "upload"
private const val ROUTE_CAMERA = "camera"
private const val ROUTE_RESULT = "result"
private const val ROUTE_RULES = "rules"
private const val ROUTE_MY_POSTS = "my_posts"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            SocialPostMakerTheme {
                SocialPostMakerApp()
            }
        }
    }
}

@Composable
private fun SocialPostMakerApp(
    mainViewModel: MainViewModel = viewModel(),
    chatViewModel: ChatViewModel = viewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_PLATFORM

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var showAiChat by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(mainViewModel.aiProvider) {
        chatViewModel.attachProvider(mainViewModel.aiProvider)
    }

    LaunchedEffect(Unit) {
        mainViewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val settings by mainViewModel.settings.collectAsStateWithLifecycle()
    val savedPosts by mainViewModel.savedPosts.collectAsStateWithLifecycle()
    val selectedPlatform by mainViewModel.selectedPlatform.collectAsStateWithLifecycle()
    val selectedLanguage by mainViewModel.selectedLanguage.collectAsStateWithLifecycle()
    val ideaText by mainViewModel.ideaText.collectAsStateWithLifecycle()
    val selectedMedia by mainViewModel.selectedMedia.collectAsStateWithLifecycle()
    val activeBundle by mainViewModel.activeBundle.collectAsStateWithLifecycle()
    val resultTabPlatform by mainViewModel.resultTabPlatform.collectAsStateWithLifecycle()
    val generationState by mainViewModel.generationState.collectAsStateWithLifecycle()
    val rulesCheckState by mainViewModel.rulesCheckState.collectAsStateWithLifecycle()
    val showConsentDialog by mainViewModel.showConsentDialog.collectAsStateWithLifecycle()
    val isOffline by mainViewModel.isOffline.collectAsStateWithLifecycle()
    val updateInfo by mainViewModel.updateInfo.collectAsStateWithLifecycle()
    val updateStatusMessage by mainViewModel.updateStatusMessage.collectAsStateWithLifecycle()
    val isCheckingUpdates by mainViewModel.isCheckingUpdates.collectAsStateWithLifecycle()
    val downloadState by mainViewModel.downloadState.collectAsStateWithLifecycle()

    val chatThreads by chatViewModel.threads.collectAsStateWithLifecycle()
    val activeThreadId by chatViewModel.activeThreadId.collectAsStateWithLifecycle()
    val chatMessages by chatViewModel.messages.collectAsStateWithLifecycle()
    val streamingText by chatViewModel.streamingText.collectAsStateWithLifecycle()
    val isSendingChat by chatViewModel.isSending.collectAsStateWithLifecycle()
    val chatError by chatViewModel.errorMessage.collectAsStateWithLifecycle()
    val shareContextEnabled by chatViewModel.shareContextEnabled.collectAsStateWithLifecycle()

    // Open update dialog automatically when user manually checks and finds a newer release
    LaunchedEffect(updateInfo) {
        if (updateInfo != null && currentRoute == ROUTE_MY_POSTS) {
            showUpdateDialog = true
        }
    }

    StudioBackground {
        NavHost(
            navController = navController,
            startDestination = ROUTE_PLATFORM,
            enterTransition = { fadeIn() + slideInHorizontally { it / 6 } },
            exitTransition = { fadeOut() + slideOutHorizontally { -it / 8 } },
            popEnterTransition = { fadeIn() + slideInHorizontally { -it / 8 } },
            popExitTransition = { fadeOut() + slideOutHorizontally { it / 6 } }
        ) {
            composable(ROUTE_PLATFORM) {
                PlatformScreen(
                    selectedPlatform = selectedPlatform,
                    savedPostCount = savedPosts.size,
                    isOffline = isOffline,
                    updateInfo = updateInfo,
                    onPlatformSelected = { platform ->
                        mainViewModel.selectPlatform(platform)
                        mainViewModel.refreshConnectivity()
                        navController.navigate(ROUTE_UPLOAD)
                    },
                    onOpenMyPosts = {
                        navController.navigate(ROUTE_MY_POSTS)
                    },
                    onOpenUpdateDialog = {
                        showUpdateDialog = true
                    }
                )
            }

            composable(ROUTE_UPLOAD) {
                UploadScreen(
                    platform = selectedPlatform,
                    selectedMedia = selectedMedia,
                    ideaText = ideaText,
                    selectedLanguage = selectedLanguage,
                    generationState = generationState,
                    consentAccepted = settings.aiConsentAccepted,
                    isOffline = isOffline,
                    onBack = { navController.popBackStack() },
                    onMediaPicked = mainViewModel::onMediaPicked,
                    onOpenCamera = { navController.navigate(ROUTE_CAMERA) },
                    onClearMedia = mainViewModel::clearMedia,
                    onIdeaChanged = mainViewModel::updateIdeaText,
                    onLanguageSelected = mainViewModel::selectLanguage,
                    onGenerate = {
                        mainViewModel.requestGenerate(variantNumber = 1) {
                            navController.navigate(ROUTE_RESULT)
                        }
                    },
                    onCancelGeneration = mainViewModel::cancelGeneration,
                    onDismissError = mainViewModel::clearGenerationError
                )
            }

            composable(ROUTE_CAMERA) {
                CameraCaptureScreen(
                    platform = selectedPlatform,
                    onBack = { navController.popBackStack() },
                    onPhotoCaptured = { uri ->
                        mainViewModel.onMediaPicked(uri)
                        navController.popBackStack()
                    }
                )
            }

            composable(ROUTE_RESULT) {
                ResultScreen(
                    bundle = activeBundle,
                    selectedTab = resultTabPlatform,
                    generationState = generationState,
                    onSelectTab = mainViewModel::selectResultTab,
                    onBack = { navController.popBackStack() },
                    onSave = mainViewModel::saveActivePost,
                    onTryAnotherVersion = {
                        mainViewModel.tryAnotherVersion()
                    },
                    onOpenRulesCheck = {
                        navController.navigate(ROUTE_RULES)
                    },
                    onDismissError = mainViewModel::clearGenerationError
                )
            }

            composable(ROUTE_RULES) {
                RulesCheckScreen(
                    bundle = activeBundle,
                    platform = resultTabPlatform,
                    rulesState = rulesCheckState,
                    onBack = { navController.popBackStack() },
                    onRunCheck = mainViewModel::runRulesCheck,
                    onFixIssue = { issue -> mainViewModel.fixIssueWithAi(issue) },
                    onFixAll = { mainViewModel.fixIssueWithAi(null) }
                )
            }

            composable(ROUTE_MY_POSTS) {
                MyPostsScreen(
                    savedPosts = savedPosts,
                    settings = settings,
                    isCheckingUpdates = isCheckingUpdates,
                    updateStatusMessage = updateStatusMessage,
                    onBack = { navController.popBackStack() },
                    onOpenPost = { bundle ->
                        mainViewModel.openSavedPost(bundle)
                        navController.navigate(ROUTE_RESULT)
                    },
                    onDeletePost = mainViewModel::deleteSavedPost,
                    onDefaultLanguageSelected = mainViewModel::updateDefaultLanguage,
                    onCheckUpdates = { mainViewModel.checkForUpdates(silent = false) },
                    onDeleteAllData = {
                        mainViewModel.deleteAllData {
                            navController.popBackStack(ROUTE_PLATFORM, inclusive = false)
                        }
                    }
                )
            }
        }

        // Draggable Floating AI Robot shown on every screen except inside camera viewfinder & chat
        if (!showAiChat && currentRoute != ROUTE_CAMERA) {
            FloatingAiRobot(
                savedXFraction = settings.robotOffsetXFraction,
                savedYFraction = settings.robotOffsetYFraction,
                onPositionChanged = mainViewModel::saveRobotPosition,
                onClick = { showAiChat = true }
            )
        }

        // Full-Screen Modular AI Chat Overlay
        AnimatedVisibility(
            visible = showAiChat,
            enter = fadeIn() + slideInVertically { it / 5 },
            exit = fadeOut() + slideOutVertically { it / 5 }
        ) {
            BackHandler(enabled = showAiChat) {
                showAiChat = false
            }
            val contextSnapshot = remember(
                currentRoute,
                selectedPlatform,
                selectedLanguage,
                ideaText,
                selectedMedia,
                activeBundle,
                resultTabPlatform,
                savedPosts.size
            ) {
                mainViewModel.buildScreenContext(currentRoute)
            }

            AiChatOverlay(
                threads = chatThreads,
                activeThreadId = activeThreadId,
                messages = chatMessages,
                streamingText = streamingText,
                isSending = isSendingChat,
                errorMessage = chatError,
                shareContextEnabled = shareContextEnabled,
                screenContext = contextSnapshot,
                preferredLanguage = selectedLanguage,
                onClose = { showAiChat = false },
                onNewChat = chatViewModel::startNewChat,
                onSelectThread = chatViewModel::selectThread,
                onDeleteThread = chatViewModel::deleteThread,
                onToggleShareContext = chatViewModel::toggleShareContext,
                onSendMessage = { msg ->
                    chatViewModel.sendMessage(
                        text = msg,
                        screenContextLabel = contextSnapshot.screenName,
                        screenContextText = contextSnapshot.summary,
                        preferredLanguage = selectedLanguage
                    )
                },
                onApplyPendingChange = { message, change ->
                    val statusMsg = mainViewModel.applyConfirmedAiFieldChange(change)
                    chatViewModel.markChangeApplied(message.id)
                    coroutineScope.launch { snackbarHostState.showSnackbar(statusMsg) }
                },
                onDismissPendingChange = { message ->
                    chatViewModel.markChangeDismissed(message.id)
                },
                onClearError = chatViewModel::clearError
            )
        }

        // First-upload AI privacy consent dialog
        if (showConsentDialog) {
            AiPrivacyConsentDialog(
                onAccept = mainViewModel::acceptConsentAndContinue,
                onDismiss = mainViewModel::dismissConsentDialog
            )
        }

        // GitHub Release Update Dialog
        val currentUpdate = updateInfo
        if (showUpdateDialog && currentUpdate != null) {
            UpdateAvailableDialog(
                update = currentUpdate,
                downloadState = downloadState,
                onDownload = mainViewModel::startUpdateDownload,
                onInstall = mainViewModel::installDownloadedUpdate,
                onDismiss = { showUpdateDialog = false }
            )
        }

        // Global Snackbar
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            SnackbarHost(hostState = snackbarHostState)
        }
    }
}
