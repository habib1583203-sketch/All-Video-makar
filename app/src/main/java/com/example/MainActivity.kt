package com.example

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.configureAppCheck
import com.example.ui.components.AiPrivacyConsentDialog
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
import com.example.ui.theme.isResolvedDarkTheme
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

        val barColor = "#111214".toColorInt()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(barColor),
            navigationBarStyle = SystemBarStyle.dark(barColor)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            disableStatusBarContrastIfSupported()
        }

        setContent {
            val mainViewModel: MainViewModel = viewModel()
            val chatViewModel: ChatViewModel = viewModel()
            val settings by mainViewModel.settings.collectAsStateWithLifecycle()
            val isDark = isResolvedDarkTheme(settings.themeMode)

            SideEffect {
                val resolvedBarColor = (if (isDark) "#111214" else "#F7F8FA").toColorInt()
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(resolvedBarColor)
                    } else {
                        SystemBarStyle.light(resolvedBarColor, resolvedBarColor)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(resolvedBarColor)
                    } else {
                        SystemBarStyle.light(resolvedBarColor, resolvedBarColor)
                    }
                )
            }

            SocialPostMakerTheme(
                themeMode = settings.themeMode,
                accentColor = settings.accentColor
            ) {
                SocialPostMakerApp(
                    mainViewModel = mainViewModel,
                    chatViewModel = chatViewModel
                )
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun disableStatusBarContrastIfSupported() {
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.Q..Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            window.isStatusBarContrastEnforced = false
        }
    }
}

private fun NavHostController.navigateSingleTop(route: String) {
    navigate(route) {
        launchSingleTop = true
    }
}

@Composable
private fun SocialPostMakerApp(
    mainViewModel: MainViewModel,
    chatViewModel: ChatViewModel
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
    val selectedPlatforms by mainViewModel.selectedPlatforms.collectAsStateWithLifecycle()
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
    val lastChatModelUsed by chatViewModel.lastModelUsed.collectAsStateWithLifecycle()

    StudioBackground {
        val transitionSpec = tween<Float>(durationMillis = 210, easing = FastOutSlowInEasing)
        val slideSpec = tween<androidx.compose.ui.unit.IntOffset>(durationMillis = 210, easing = FastOutSlowInEasing)
        NavHost(
            navController = navController,
            startDestination = ROUTE_PLATFORM,
            enterTransition = { fadeIn(transitionSpec) + slideInHorizontally(slideSpec) { it / 14 } },
            exitTransition = { fadeOut(tween(170, easing = FastOutSlowInEasing)) + slideOutHorizontally(slideSpec) { -it / 18 } },
            popEnterTransition = { fadeIn(transitionSpec) + slideInHorizontally(slideSpec) { -it / 18 } },
            popExitTransition = { fadeOut(tween(170, easing = FastOutSlowInEasing)) + slideOutHorizontally(slideSpec) { it / 14 } }
        ) {
            composable(ROUTE_PLATFORM) {
                PlatformScreen(
                    selectedPlatforms = selectedPlatforms,
                    savedPostCount = savedPosts.size,
                    isOffline = isOffline,
                    updateInfo = updateInfo,
                    onTogglePlatform = mainViewModel::togglePlatformSelection,
                    onToggleSelectAll = mainViewModel::toggleSelectAllPlatforms,
                    onContinue = {
                        mainViewModel.refreshConnectivity()
                        navController.navigateSingleTop(ROUTE_UPLOAD)
                    },
                    onOpenMyPosts = {
                        mainViewModel.refreshConnectivity()
                        navController.navigateSingleTop(ROUTE_MY_POSTS)
                    },
                    onOpenUpdateDialog = {
                        showUpdateDialog = true
                    },
                    onOpenAiChat = {
                        mainViewModel.refreshConnectivity()
                        showAiChat = true
                    }
                )
            }

            composable(ROUTE_UPLOAD) {
                UploadScreen(
                    platform = selectedPlatform,
                    selectedPlatforms = selectedPlatforms,
                    selectedMedia = selectedMedia,
                    ideaText = ideaText,
                    selectedLanguage = selectedLanguage,
                    generationState = generationState,
                    isOffline = isOffline,
                    onBack = { navController.popBackStack() },
                    onMediaPicked = mainViewModel::onMediaPicked,
                    onOpenCamera = { navController.navigateSingleTop(ROUTE_CAMERA) },
                    onClearMedia = mainViewModel::clearMedia,
                    onIdeaChanged = mainViewModel::updateIdeaText,
                    onLanguageSelected = mainViewModel::selectLanguage,
                    onGenerate = {
                        mainViewModel.requestGenerate(variantNumber = 1) {
                            navController.navigateSingleTop(ROUTE_RESULT)
                        }
                    },
                    onCancelGeneration = mainViewModel::cancelGeneration,
                    onDismissError = mainViewModel::clearGenerationError,
                    onOpenAiChat = {
                        mainViewModel.refreshConnectivity()
                        showAiChat = true
                    }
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
                        navController.navigateSingleTop(ROUTE_RULES)
                    },
                    onDismissError = mainViewModel::clearGenerationError,
                    onCancelGeneration = mainViewModel::cancelGeneration,
                    onOpenAiChat = {
                        mainViewModel.refreshConnectivity()
                        showAiChat = true
                    },
                    onSelectHookOption = mainViewModel::selectHookOption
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
                    onFixAll = { mainViewModel.fixIssueWithAi(null) },
                    onDismissError = mainViewModel::clearRulesError,
                    onOpenAiChat = {
                        mainViewModel.refreshConnectivity()
                        showAiChat = true
                    }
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
                        navController.navigateSingleTop(ROUTE_RESULT)
                    },
                    onDeletePost = mainViewModel::deleteSavedPost,
                    onDefaultLanguageSelected = mainViewModel::updateDefaultLanguage,
                    onThemeModeSelected = mainViewModel::updateThemeMode,
                    onAccentColorSelected = mainViewModel::updateAccentColor,
                    onCheckUpdates = {
                        mainViewModel.checkForUpdates(
                            silent = false,
                            onUpdateFound = { showUpdateDialog = true }
                        )
                    },
                    onDeleteAllData = {
                        mainViewModel.deleteAllData {
                            navController.popBackStack(ROUTE_PLATFORM, inclusive = false)
                        }
                    },
                    onOpenAiChat = {
                        mainViewModel.refreshConnectivity()
                        showAiChat = true
                    }
                )
            }
        }

        // Full-Screen Modular AI Chat Overlay
        AnimatedVisibility(
            visible = showAiChat,
            enter = fadeIn(tween(200, easing = FastOutSlowInEasing)) +
                slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 10 },
            exit = fadeOut(tween(160, easing = FastOutSlowInEasing)) +
                slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { it / 10 }
        ) {
            BackHandler(enabled = showAiChat) {
                showAiChat = false
            }
            val contextSnapshot = remember(
                currentRoute,
                selectedPlatform,
                selectedPlatforms,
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
                lastModelUsed = lastChatModelUsed,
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
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            SnackbarHost(hostState = snackbarHostState)
        }
    }
}
