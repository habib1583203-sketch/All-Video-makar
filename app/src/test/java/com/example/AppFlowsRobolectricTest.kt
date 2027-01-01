package com.example

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiQuotaException
import com.example.data.ai.mapFriendlyAiException
import com.example.data.local.AppDatabase
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatThreadEntity
import com.example.data.local.LocalJsonCodec.toDomain
import com.example.data.local.LocalJsonCodec.toEntity
import com.example.data.local.UserSettings
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessageItem
import com.example.data.model.ChatThreadItem
import com.example.data.model.EditableField
import com.example.data.model.GeneratedPostBundle
import com.example.data.model.GenerationState
import com.example.data.model.PendingFieldChange
import com.example.data.model.PlatformPostContent
import com.example.data.model.RuleIssue
import com.example.data.model.RuleStatus
import com.example.data.model.RulesCheckResult
import com.example.data.model.RulesCheckState
import com.example.data.model.ScreenContextSnapshot
import com.example.data.model.SocialPlatform
import com.example.data.model.UpdateInfo
import com.example.ui.components.FloatingAiRobot
import com.example.ui.screens.AiChatOverlay
import com.example.ui.screens.MyPostsScreen
import com.example.ui.screens.PlatformScreen
import com.example.ui.screens.ResultScreen
import com.example.ui.screens.RulesCheckScreen
import com.example.ui.screens.UploadScreen
import com.example.ui.theme.SocialPostMakerTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppFlowsRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleBundle(id: Long = 0L, rules: RulesCheckResult? = null): GeneratedPostBundle {
        val posts = SocialPlatform.entries.associateWith { platform ->
            PlatformPostContent(
                platform = platform,
                hook = "${platform.displayName} hook line",
                script = "${platform.displayName} short script",
                titleOrCaption = "${platform.displayName} caption",
                hashtags = listOf("#creator", "#tips"),
                songMood = "Warm acoustic",
                musicSearchWords = listOf("calm acoustic guitar")
            )
        }
        return GeneratedPostBundle(
            id = id,
            createdAtMs = 1_700_000_000_000L,
            primaryPlatform = SocialPlatform.TIKTOK,
            language = AppLanguage.ENGLISH,
            userIdea = "Morning coffee routine",
            mediaUriString = null,
            mediaDisplayName = null,
            isVideo = false,
            variantNumber = 1,
            postsByPlatform = posts,
            rulesCheck = rules
        )
    }

    @Test
    fun platformScreen_selectsAllPlatformsAndButtons() {
        val toggled = mutableListOf<SocialPlatform>()
        var toggledAll = false
        var continued = false
        var openedMyPosts = false
        var openedUpdate = false
        var openedAiChat = false
        val update = UpdateInfo("H1.1", "Release H1.1", "Fixes", "https://example.com/a.apk", 1024L, "https://example.com")

        composeTestRule.setContent {
            SocialPostMakerTheme {
                PlatformScreen(
                    selectedPlatforms = setOf(SocialPlatform.TIKTOK, SocialPlatform.INSTAGRAM),
                    savedPostCount = 2,
                    isOffline = true,
                    updateInfo = update,
                    onTogglePlatform = { toggled.add(it) },
                    onToggleSelectAll = { toggledAll = true },
                    onContinue = { continued = true },
                    onOpenMyPosts = { openedMyPosts = true },
                    onOpenUpdateDialog = { openedUpdate = true },
                    onOpenAiChat = { openedAiChat = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("update_available_banner"))
        composeTestRule.onNodeWithTag("update_available_banner").performClick()
        assertTrue(openedUpdate)

        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("select_all_platforms_button"))
        composeTestRule.onNodeWithTag("select_all_platforms_button").performClick()
        assertTrue(toggledAll)

        SocialPlatform.entries.forEach { platform ->
            composeTestRule.onNode(hasScrollToNodeAction())
                .performScrollToNode(hasTestTag("platform_card_${platform.id}"))
            composeTestRule.onNodeWithTag("platform_card_${platform.id}").performClick()
        }
        assertEquals(SocialPlatform.entries.toList(), toggled)

        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("my_posts_settings_button"))
        composeTestRule.onNodeWithTag("my_posts_settings_button").performClick()
        assertTrue(openedMyPosts)

        composeTestRule.onNodeWithTag("platform_continue_button").performClick()
        assertTrue(continued)

        composeTestRule.onNodeWithTag("platform_ai_button").performClick()
        assertTrue(openedAiChat)
    }

    @Test
    fun uploadScreen_buttonsLanguageIdeaGenerateAndCancelWork() {
        var idea by mutableStateOf("")
        var lang by mutableStateOf(AppLanguage.ENGLISH)
        val targetPlatforms = setOf(SocialPlatform.INSTAGRAM, SocialPlatform.TIKTOK)
        var genState by mutableStateOf<GenerationState>(GenerationState.Idle)
        var generateClicked = false
        var cancelClicked = false
        var cameraOpened = false
        var aiOpened = false

        composeTestRule.setContent {
            SocialPostMakerTheme {
                UploadScreen(
                    platform = SocialPlatform.INSTAGRAM,
                    selectedPlatforms = targetPlatforms,
                    selectedMedia = null,
                    ideaText = idea,
                    selectedLanguage = lang,
                    generationState = genState,
                    isOffline = true,
                    onBack = {},
                    onMediaPicked = {},
                    onOpenCamera = { cameraOpened = true },
                    onClearMedia = {},
                    onIdeaChanged = { idea = it },
                    onLanguageSelected = { lang = it },
                    onGenerate = { generateClicked = true },
                    onCancelGeneration = { cancelClicked = true },
                    onDismissError = { genState = GenerationState.Idle },
                    onOpenAiChat = { aiOpened = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        // AI button is in the top bar
        composeTestRule.onNodeWithTag("upload_ai_button").assertIsDisplayed().performClick()
        assertTrue(aiOpened)

        // Target platforms section and inline privacy note are removed from UploadScreen
        composeTestRule.onNodeWithTag("upload_platform_chip_youtube").assertDoesNotExist()
        composeTestRule.onNodeWithTag("upload_toggle_all_platforms").assertDoesNotExist()
        composeTestRule.onNodeWithText("Before your first upload", substring = true).assertDoesNotExist()

        composeTestRule.onNodeWithTag("open_camera_button").performScrollTo().performClick()
        assertTrue(cameraOpened)
        composeTestRule.onNodeWithTag("pick_photo_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("pick_video_button").performScrollTo().assertIsDisplayed()

        // Generate button is pinned & visible without scrolling, disabled when empty
        composeTestRule.onNodeWithTag("generate_post_button").assertIsDisplayed().assertIsNotEnabled()

        // Language switch & idea entry enable Generate
        composeTestRule.onNodeWithTag("lang_chip_urdu").performScrollTo().performClick()
        assertEquals(AppLanguage.URDU, lang)
        composeTestRule.onNodeWithTag("idea_input_field").performScrollTo().performTextInput("چائے کی ویڈیو")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("generate_post_button").assertIsDisplayed().assertIsEnabled().performClick()
        assertTrue(generateClicked)

        // Running state shows pinned Cancel button
        composeTestRule.runOnUiThread {
            genState = GenerationState.Running("Generating 2 platform drafts together...", 0.5f)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cancel_generation_button").assertIsDisplayed().performClick()
        assertTrue(cancelClicked)
    }

    @Test
    @Config(qualifiers = "w390dp-h844dp-xxhdpi")
    fun uploadScreen_fitsAllControlsOnNormalPhoneWithoutScrolling() {
        composeTestRule.setContent {
            SocialPostMakerTheme {
                UploadScreen(
                    platform = SocialPlatform.INSTAGRAM,
                    selectedPlatforms = setOf(SocialPlatform.INSTAGRAM, SocialPlatform.TIKTOK),
                    selectedMedia = null,
                    ideaText = "",
                    selectedLanguage = AppLanguage.ENGLISH,
                    generationState = GenerationState.Idle,
                    isOffline = false,
                    onBack = {},
                    onMediaPicked = {},
                    onOpenCamera = {},
                    onClearMedia = {},
                    onIdeaChanged = {},
                    onLanguageSelected = {},
                    onGenerate = {},
                    onCancelGeneration = {},
                    onDismissError = {},
                    onOpenAiChat = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Every control fits on one normal phone screen without scrolling
        composeTestRule.onNodeWithTag("upload_ai_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("open_camera_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pick_photo_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pick_video_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("niche_preset_tech").assertIsDisplayed()
        composeTestRule.onNodeWithTag("niche_preset_lifestyle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("niche_preset_fitness").assertIsDisplayed()
        composeTestRule.onNodeWithTag("niche_preset_travel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("idea_input_field").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lang_chip_english").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lang_chip_urdu").assertIsDisplayed()
        composeTestRule.onNodeWithTag("generate_post_button").assertIsDisplayed()
    }

    @Test
    fun uploadScreen_nichePresetsPopulateIdeaAndEnableGenerate() {
        var idea by mutableStateOf("")
        var lang by mutableStateOf(AppLanguage.ENGLISH)

        composeTestRule.setContent {
            SocialPostMakerTheme {
                UploadScreen(
                    platform = SocialPlatform.TIKTOK,
                    selectedPlatforms = setOf(SocialPlatform.TIKTOK),
                    selectedMedia = null,
                    ideaText = idea,
                    selectedLanguage = lang,
                    generationState = GenerationState.Idle,
                    isOffline = false,
                    onBack = {},
                    onMediaPicked = {},
                    onOpenCamera = {},
                    onClearMedia = {},
                    onIdeaChanged = { idea = it },
                    onLanguageSelected = { lang = it },
                    onGenerate = {},
                    onCancelGeneration = {},
                    onDismissError = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("generate_post_button").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("niche_preset_tech").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(com.example.data.model.VideoNichePreset.TECH.promptFor(AppLanguage.ENGLISH), idea)
        composeTestRule.onNodeWithTag("generate_post_button").assertIsEnabled()

        composeTestRule.onNodeWithTag("niche_preset_fitness").performScrollTo().performClick()
        assertEquals(com.example.data.model.VideoNichePreset.FITNESS.promptFor(AppLanguage.ENGLISH), idea)

        composeTestRule.onNodeWithTag("niche_preset_travel").performScrollTo().performClick()
        assertEquals(com.example.data.model.VideoNichePreset.TRAVEL.promptFor(AppLanguage.ENGLISH), idea)

        composeTestRule.onNodeWithTag("lang_chip_urdu").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("niche_preset_lifestyle").performScrollTo().performClick()
        assertEquals(com.example.data.model.VideoNichePreset.LIFESTYLE.promptFor(AppLanguage.URDU), idea)
    }

    @Test
    fun resultScreen_tabsCopySaveRulesTryAgainAndCancelWork() {
        var tab by mutableStateOf(SocialPlatform.TIKTOK)
        var genState by mutableStateOf<GenerationState>(GenerationState.Idle)
        var saved = false
        var tryAgain = false
        var openedRules = false
        var cancelled = false
        val threePlatformBundle = sampleBundle().let { base ->
            base.copy(
                postsByPlatform = base.postsByPlatform.filterKeys {
                    it in setOf(SocialPlatform.TIKTOK, SocialPlatform.YOUTUBE, SocialPlatform.INSTAGRAM)
                }
            )
        }

        composeTestRule.setContent {
            SocialPostMakerTheme {
                ResultScreen(
                    bundle = threePlatformBundle,
                    selectedTab = tab,
                    generationState = genState,
                    onSelectTab = { tab = it },
                    onBack = {},
                    onSave = { saved = true },
                    onTryAnotherVersion = { tryAgain = true },
                    onOpenRulesCheck = { openedRules = true },
                    onDismissError = {},
                    onCancelGeneration = { cancelled = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Unselected platform tab is hidden
        composeTestRule.onNodeWithTag("result_tab_facebook").assertDoesNotExist()

        composeTestRule.onNodeWithTag("result_tab_youtube").performClick()
        assertEquals(SocialPlatform.YOUTUBE, tab)

        composeTestRule.onNodeWithTag("result_more_menu_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("result_copy_all_platforms_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("copy_toast_pill").assertIsDisplayed()

        composeTestRule.onNodeWithTag("result_copy_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("copy_toast_pill").assertIsDisplayed()

        composeTestRule.onNodeWithTag("result_save_button").performScrollTo().performClick()
        assertTrue(saved)

        composeTestRule.onNodeWithTag("open_rules_check_button").assertIsDisplayed().performClick()
        assertTrue(openedRules)

        composeTestRule.onNodeWithTag("try_another_version_button").assertIsDisplayed().performClick()
        assertTrue(tryAgain)

        composeTestRule.runOnUiThread {
            genState = GenerationState.Running("Writing a fresh version...", 0.4f)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("result_cancel_generation_button").performScrollTo().performClick()
        assertTrue(cancelled)
    }

    @Test
    fun rulesCheckScreen_runFixAllFixSingleAndDismissErrorWork() {
        val issue = RuleIssue(
            id = "i1",
            timestamp = "0:00-0:03",
            reason = "Possible exaggerated claim",
            relatedRule = "Misleading content",
            suggestedFix = "Use softer wording",
            severity = "medium"
        )
        var bundle by mutableStateOf<GeneratedPostBundle?>(sampleBundle(rules = null))
        var rulesState by mutableStateOf<RulesCheckState>(RulesCheckState.Idle)
        var ranCheck = false
        var fixedIssue: RuleIssue? = null
        var fixedAll = false
        var dismissedError = false

        composeTestRule.setContent {
            SocialPostMakerTheme {
                RulesCheckScreen(
                    bundle = bundle,
                    platform = SocialPlatform.TIKTOK,
                    rulesState = rulesState,
                    onBack = {},
                    onRunCheck = { ranCheck = true },
                    onFixIssue = { fixedIssue = it },
                    onFixAll = { fixedAll = true },
                    onDismissError = { dismissedError = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Run Rules Check when no check exists yet (pinned bottom bar)
        composeTestRule.onNodeWithTag("run_rules_check_button").assertIsDisplayed().performClick()
        assertTrue(ranCheck)

        // Show estimate results with issue & error dismiss
        composeTestRule.runOnUiThread {
            bundle = sampleBundle(
                rules = RulesCheckResult(
                    status = RuleStatus.RISKY,
                    summary = "Review opening line",
                    issues = listOf(issue),
                    disclaimer = "Estimate only"
                )
            )
            rulesState = RulesCheckState.Error("You appear to be offline.", isQuotaError = false)
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Dismiss").performClick()
        assertTrue(dismissedError)
        composeTestRule.onNodeWithTag("fix_all_with_ai_button").assertIsDisplayed().performClick()
        assertTrue(fixedAll)
        composeTestRule.onNodeWithTag("fix_issue_button_i1").performScrollTo().performClick()
        assertEquals("i1", fixedIssue?.id)
    }

    @Test
    fun myPostsScreen_openDeleteLanguageUpdatePrivacyAndDeleteAllWork() {
        val post = sampleBundle(id = 42L)
        var openedId = -1L
        var deletedId = -1L
        var selectedLang: AppLanguage? = null
        var checkedUpdates = false
        var deletedAll = false

        composeTestRule.setContent {
            SocialPostMakerTheme {
                MyPostsScreen(
                    savedPosts = listOf(post),
                    settings = UserSettings(defaultLanguage = AppLanguage.ENGLISH),
                    isCheckingUpdates = false,
                    updateStatusMessage = "You're on the latest published version (H1.0).",
                    onBack = {},
                    onOpenPost = { openedId = it.id },
                    onDeletePost = { deletedId = it },
                    onDefaultLanguageSelected = { selectedLang = it },
                    onCheckUpdates = { checkedUpdates = true },
                    onDeleteAllData = { deletedAll = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("saved_post_card_42").performScrollTo().performClick()
        assertEquals(42L, openedId)

        composeTestRule.onNodeWithContentDescription("Delete saved post").performScrollTo().performClick()
        assertEquals(42L, deletedId)

        composeTestRule.onNodeWithTag("default_lang_roman_urdu").performScrollTo().performClick()
        assertEquals(AppLanguage.ROMAN_URDU, selectedLang)

        composeTestRule.onNodeWithTag("check_updates_button").performScrollTo().performClick()
        assertTrue(checkedUpdates)

        composeTestRule.onNodeWithTag("privacy_policy_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Privacy Policy").assertIsDisplayed()
        composeTestRule.onNodeWithText("Close").performClick()

        composeTestRule.onNodeWithTag("delete_all_data_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_delete_all_button").performClick()
        assertTrue(deletedAll)
    }

    @Test
    fun floatingAiRobot_clicksAndDragsWithinSafeBounds() {
        var draggedCoords: Pair<Float, Float>? = null
        var robotClicked = false

        composeTestRule.setContent {
            SocialPostMakerTheme {
                FloatingAiRobot(
                    savedXFraction = 0.8f,
                    savedYFraction = 0.7f,
                    onPositionChanged = { x, y -> draggedCoords = x to y },
                    onClick = { robotClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("floating_ai_robot").assertIsDisplayed().performClick()
        assertTrue(robotClicked)

        composeTestRule.onNodeWithTag("floating_ai_robot").performTouchInput {
            swipe(
                start = center,
                end = Offset(center.x - 160f, center.y - 160f),
                durationMillis = 250
            )
        }
        composeTestRule.waitForIdle()
        val coords = draggedCoords
        assertNotNull(coords)
        assertTrue(coords!!.first in 0.05f..0.95f)
        assertTrue(coords.second in 0.10f..0.90f)
    }

    @Test
    fun aiChatOverlay_historyContextNewChatApplyAndSendWork() {
        var sentMessage: String? = null
        var appliedChange = false
        var toggledContext = false
        var startedNewChat = false

        val pendingChange = PendingFieldChange(
            field = EditableField.HOOK,
            newValue = "New sharper hook",
            reason = "Clearer opening"
        )
        val message = ChatMessageItem(
            id = 7L,
            threadId = 1L,
            isUser = false,
            text = "Here is a sharper hook.",
            pendingChange = pendingChange
        )

        composeTestRule.setContent {
            SocialPostMakerTheme {
                AiChatOverlay(
                    threads = listOf(ChatThreadItem(1L, "Hook ideas", 100L)),
                    activeThreadId = 1L,
                    messages = listOf(message),
                    streamingText = null,
                    isSending = false,
                    errorMessage = "You've reached the free Gemini limit for now.",
                    shareContextEnabled = true,
                    screenContext = ScreenContextSnapshot("Upload", "Platform: TikTok"),
                    preferredLanguage = AppLanguage.ENGLISH,
                    onClose = {},
                    onNewChat = { startedNewChat = true },
                    onSelectThread = {},
                    onDeleteThread = {},
                    onToggleShareContext = { toggledContext = true },
                    onSendMessage = { sentMessage = it },
                    onApplyPendingChange = { _, _ -> appliedChange = true },
                    onDismissPendingChange = {},
                    onClearError = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("chat_history_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Hook ideas").assertIsDisplayed()

        composeTestRule.onNodeWithTag("chat_share_context_toggle").performClick()
        assertTrue(toggledContext)

        composeTestRule.onNodeWithTag("chat_new_button").performClick()
        assertTrue(startedNewChat)

        composeTestRule.onNodeWithTag("confirm_ai_change_button").performScrollTo().performClick()
        assertTrue(appliedChange)

        composeTestRule.onNodeWithTag("chat_input_field").performTextInput("Rewrite my caption")
        composeTestRule.onNodeWithTag("chat_send_button").performClick()
        assertEquals("Rewrite my caption", sentMessage)
    }

    @Test
    fun friendlyAiErrorMapping_coversOfflineQuotaAppCheckTimeoutAndJson() {
        val offlineUnknownHost = mapFriendlyAiException(UnknownHostException("firebasevertexai.googleapis.com"))
        assertTrue(offlineUnknownHost.message!!.contains("offline", ignoreCase = true))

        val offlineConnect = mapFriendlyAiException(ConnectException("Failed to connect"))
        assertTrue(offlineConnect.message!!.contains("offline", ignoreCase = true))

        val quota = mapFriendlyAiException(IllegalStateException("HTTP 429 RESOURCE_EXHAUSTED quota"))
        assertTrue(quota is AiQuotaException)
        assertTrue(quota.message!!.contains("limit", ignoreCase = true))

        val appCheck = mapFriendlyAiException(IllegalStateException("HTTP 403 App Check attestation failed"))
        assertTrue(appCheck.message!!.contains("App Check", ignoreCase = true))

        val badJson = mapFriendlyAiException(JSONException("End of input at char 0"))
        assertTrue(badJson.message!!.contains("unexpected format", ignoreCase = true))

        val socketTimeout = mapFriendlyAiException(SocketTimeoutException("Read timed out"))
        assertTrue(socketTimeout.message!!.contains("offline", ignoreCase = true))

        val invalidKey = mapFriendlyAiException(IllegalStateException("API key not valid. Please pass a valid API key."))
        assertTrue(!invalidKey.message!!.contains("API key", ignoreCase = true))
        assertTrue(invalidKey.message!!.contains("Firebase setup", ignoreCase = true))

        val blockedKey = mapFriendlyAiException(IllegalStateException("API_KEY_ANDROID_APP_BLOCKED: Requests from this Android client application are blocked."))
        assertTrue(!blockedKey.message!!.contains("API_KEY", ignoreCase = true))

        val serviceDisabled = mapFriendlyAiException(IllegalStateException("Firebase AI Logic API has not been used in project 357860242935 before or it is disabled."))
        assertTrue(!serviceDisabled.message!!.contains("357860242935"))
        assertTrue(serviceDisabled.message!!.contains("aren't turned on", ignoreCase = true))
    }

    @Test
    fun localRoomDatabase_savesDeletesAndClearsPostsAndChats() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val subsetBundle = sampleBundle().let { base ->
                base.copy(
                    postsByPlatform = base.postsByPlatform.filterKeys {
                        it in setOf(SocialPlatform.TIKTOK, SocialPlatform.INSTAGRAM, SocialPlatform.WHATSAPP_STATUS)
                    }
                )
            }
            val formattedAll = subsetBundle.formatAllPlatformsForSharing()
            assertTrue(formattedAll.contains("=== TIKTOK ==="))
            assertTrue(formattedAll.contains("=== INSTAGRAM ==="))
            assertTrue(formattedAll.contains("=== WHATSAPP STATUS ==="))
            assertTrue(!formattedAll.contains("=== FACEBOOK ==="))

            val postId = db.savedPostDao().insertPost(subsetBundle.toEntity())
            val saved = db.savedPostDao().observeAllPosts().first()
            assertEquals(1, saved.size)
            val restored = saved.first().toDomain()
            assertEquals(3, restored.postsByPlatform.size)
            assertEquals("TikTok hook line", restored.postsByPlatform[SocialPlatform.TIKTOK]?.hook)

            val threadId = db.chatDao().insertThread(
                ChatThreadEntity(title = "Test chat", createdAtMs = 1L, updatedAtMs = 1L)
            )
            db.chatDao().insertMessage(
                ChatMessageEntity(threadId = threadId, isUser = true, text = "Hello", createdAtMs = 2L)
            )
            assertEquals(1, db.chatDao().getMessagesForThread(threadId).size)

            db.savedPostDao().deletePostById(postId)
            assertTrue(db.savedPostDao().observeAllPosts().first().isEmpty())

            db.chatDao().deleteAllThreads()
            assertTrue(db.chatDao().observeThreads().first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun multiPlatform_strictIdParsingHandlesAllAliases() {
        val provider = com.example.data.ai.FirebaseAiProvider()
        assertEquals(SocialPlatform.TIKTOK, provider.parsePlatformIdStrict("tiktok"))
        assertEquals(SocialPlatform.TIKTOK, provider.parsePlatformIdStrict("Tik Tok"))
        assertEquals(SocialPlatform.YOUTUBE, provider.parsePlatformIdStrict("youtube"))
        assertEquals(SocialPlatform.YOUTUBE, provider.parsePlatformIdStrict("YT"))
        assertEquals(SocialPlatform.INSTAGRAM, provider.parsePlatformIdStrict("instagram"))
        assertEquals(SocialPlatform.INSTAGRAM, provider.parsePlatformIdStrict("ig"))
        assertEquals(SocialPlatform.FACEBOOK, provider.parsePlatformIdStrict("facebook"))
        assertEquals(SocialPlatform.FACEBOOK, provider.parsePlatformIdStrict("fb"))
        assertEquals(SocialPlatform.WHATSAPP_STATUS, provider.parsePlatformIdStrict("whatsapp_status"))
        assertEquals(SocialPlatform.WHATSAPP_STATUS, provider.parsePlatformIdStrict("whatsapp"))
        assertEquals(SocialPlatform.WHATSAPP_STATUS, provider.parsePlatformIdStrict("Status"))
        assertEquals(null, provider.parsePlatformIdStrict("unknown_platform"))
    }

    @Test
    fun resultScreen_singlePlatformShowsCopyAllButtonAndCopies() {
        val singleBundle = sampleBundle().let { base ->
            base.copy(
                postsByPlatform = base.postsByPlatform.filterKeys { it == SocialPlatform.TIKTOK }
            )
        }
        composeTestRule.setContent {
            SocialPostMakerTheme {
                ResultScreen(
                    bundle = singleBundle,
                    selectedTab = SocialPlatform.TIKTOK,
                    generationState = GenerationState.Idle,
                    onSelectTab = {},
                    onBack = {},
                    onSave = {},
                    onTryAnotherVersion = {},
                    onOpenRulesCheck = {},
                    onDismissError = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("result_more_menu_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Copy All").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("copy_toast_pill").assertIsDisplayed()
    }

    @Test
    fun resultScreen_exportTxtDialogAndFormattingWork() {
        val multiBundle = sampleBundle().let { base ->
            base.copy(
                postsByPlatform = base.postsByPlatform.filterKeys {
                    it in setOf(SocialPlatform.TIKTOK, SocialPlatform.YOUTUBE)
                }
            )
        }
        val fileName = com.example.core.ShareHelper.buildExportFileName(multiBundle)
        assertTrue(fileName.startsWith("social_posts_") && fileName.endsWith("_v1.txt"))

        val doc = com.example.core.ShareHelper.formatExportDocument(multiBundle)
        assertTrue(doc.contains("Social Post Maker AI"))
        assertTrue(doc.contains("=== TIKTOK ==="))
        assertTrue(doc.contains("=== YOUTUBE ==="))
        assertTrue(!doc.contains("=== FACEBOOK ==="))

        composeTestRule.setContent {
            SocialPostMakerTheme {
                ResultScreen(
                    bundle = multiBundle,
                    selectedTab = SocialPlatform.TIKTOK,
                    generationState = GenerationState.Idle,
                    onSelectTab = {},
                    onBack = {},
                    onSave = {},
                    onTryAnotherVersion = {},
                    onOpenRulesCheck = {},
                    onDismissError = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("result_more_menu_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("result_export_txt_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("export_save_file_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("export_share_file_button").assertIsDisplayed()
    }

    @Test
    fun resultScreen_captionHidesHashtagsWhileCopyIncludesHashtagsAndMusicNoteReadable() {
        val base = sampleBundle()
        val withDupHashtags = base.copy(
            postsByPlatform = mapOf(
                SocialPlatform.TIKTOK to base.postsByPlatform[SocialPlatform.TIKTOK]!!.copy(
                    titleOrCaption = "Slow morning pour-over in golden light #coffee #morning",
                    hashtags = listOf("#coffee", "#morning")
                )
            )
        )

        composeTestRule.setContent {
            SocialPostMakerTheme {
                ResultScreen(
                    bundle = withDupHashtags,
                    selectedTab = SocialPlatform.TIKTOK,
                    generationState = GenerationState.Idle,
                    onSelectTab = {},
                    onBack = {},
                    onSave = {},
                    onTryAnotherVersion = {},
                    onOpenRulesCheck = {},
                    onDismissError = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Overflow actions should stay inside top bar menu until opened
        composeTestRule.onNodeWithTag("result_copy_all_platforms_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("result_export_txt_button").assertDoesNotExist()

        // Caption hides repeated hashtags while Copy button copies caption + hashtags
        composeTestRule.onNodeWithTag("result_caption_text").performScrollTo()
        composeTestRule.onNodeWithText("Slow morning pour-over in golden light").assertIsDisplayed()

        composeTestRule.onNodeWithTag("result_copy_caption_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        val appContext = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val clipboard = appContext.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val copied = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        assertTrue(copied.contains("Slow morning pour-over in golden light"))
        assertTrue(copied.contains("#coffee"))
        assertTrue(copied.contains("#morning"))

        // Readable music note callout is visible when scrolled
        composeTestRule.onNodeWithTag("music_honesty_note_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun freeTierModelChain_usesOnlySparkFreeModelsBestFirst() {
        val models = com.example.data.ai.FREE_TIER_MODEL_NAMES
        assertEquals(
            listOf("gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.5-flash-lite"),
            models
        )
        assertTrue(models.none { it.contains("1.5") || it.contains("2.0") || it.contains("2.5") })
    }

    @Test
    fun chatMemorySanitizer_alternatesTurnsMergesAndStripsPartialTags() {
        val raw = listOf(
            com.example.data.model.ChatMessageItem(id = 1, threadId = 1, isUser = false, text = "Leading model reply"),
            com.example.data.model.ChatMessageItem(id = 2, threadId = 1, isUser = true, text = "First question"),
            com.example.data.model.ChatMessageItem(id = 3, threadId = 1, isUser = true, text = "Follow-up detail"),
            com.example.data.model.ChatMessageItem(id = 4, threadId = 1, isUser = false, text = "Answer one"),
            com.example.data.model.ChatMessageItem(id = 5, threadId = 1, isUser = true, text = "Dangling unanswered prompt")
        )
        val sanitized = com.example.data.ai.buildSanitizedChatHistory(raw, maxMessages = 24)
        assertEquals(2, sanitized.size)
        assertEquals("user", sanitized[0].role)
        assertEquals("model", sanitized[1].role)

        assertEquals(
            "Here is a sharper opening line.",
            com.example.data.ai.stripPartialChangeTag("Here is a sharper opening line. <<<PROPOSE_CHANGE:hook|New")
        )
        assertEquals(
            "Plain reply",
            com.example.data.ai.stripPartialChangeTag("Plain reply")
        )
    }

    @Test
    fun parseBundleJson_andCodecRoundTripVisualSummaryAndThreeHookOptions() {
        val provider = com.example.data.ai.FirebaseAiProvider()
        val json = """
            {
              "visualSummary": "Close-up of steaming masala chai poured into clay cups on a wooden table in warm morning light.",
              "posts": [
                {
                  "platform": "tiktok",
                  "hook": "Stop boiling chai with cold milk.",
                  "hookOptions": [
                    "Stop boiling chai with cold milk.",
                    "Why does café chai always taste thicker?",
                    "One small step changed my morning cup."
                  ],
                  "script": "Start with ginger and cardamom in water first.",
                  "titleOrCaption": "Morning chai routine in 30 seconds",
                  "hashtags": ["#chai", "#morningroutine"],
                  "songMood": "warm acoustic",
                  "musicSearchWords": ["morning acoustic"]
                }
              ]
            }
        """.trimIndent()
        val parsed = provider.parseBundleJson(json)
        val tiktok = parsed[SocialPlatform.TIKTOK]!!
        assertEquals(3, tiktok.hookOptions.size)
        assertTrue(tiktok.visualSummary.contains("masala chai"))

        val encoded = com.example.data.local.LocalJsonCodec.encodePostsMap(parsed)
        val decoded = com.example.data.local.LocalJsonCodec.decodePostsMap(encoded)
        assertEquals(3, decoded[SocialPlatform.TIKTOK]?.hookOptions?.size)
        assertEquals(tiktok.visualSummary, decoded[SocialPlatform.TIKTOK]?.visualSummary)
    }

    @Test
    fun resultScreen_displaysVisualSummaryAndSelectsHookOptions() {
        var pickedHook = ""
        val base = sampleBundle()
        val enriched = base.copy(
            modelUsed = "gemini-4-hydrogen",
            postsByPlatform = mapOf(
                SocialPlatform.TIKTOK to base.postsByPlatform[SocialPlatform.TIKTOK]!!.copy(
                    hook = "Hook one",
                    hookOptions = listOf("Hook one", "Hook two", "Hook three"),
                    visualSummary = "Outdoor sunlit coffee cart scene."
                )
            )
        )
        composeTestRule.setContent {
            SocialPostMakerTheme {
                ResultScreen(
                    bundle = enriched,
                    selectedTab = SocialPlatform.TIKTOK,
                    generationState = GenerationState.Idle,
                    onSelectTab = {},
                    onBack = {},
                    onSave = {},
                    onTryAnotherVersion = {},
                    onOpenRulesCheck = {},
                    onDismissError = {},
                    onSelectHookOption = { _, hook -> pickedHook = hook }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("result_visual_summary").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("hook_option_1").performScrollTo().performClick()
        assertEquals("Hook two", pickedHook)
    }

    @Test
    fun myPostsScreen_themeAndAccentSelectorsWorkInLightAndDarkModes() {
        var selectedTheme = com.example.data.model.ThemeMode.DARK
        var selectedAccent = com.example.data.model.AccentColorOption.ORANGE

        composeTestRule.setContent {
            SocialPostMakerTheme(themeMode = selectedTheme, accentColor = selectedAccent) {
                MyPostsScreen(
                    savedPosts = emptyList(),
                    settings = UserSettings(themeMode = selectedTheme, accentColor = selectedAccent),
                    isCheckingUpdates = false,
                    updateStatusMessage = null,
                    onBack = {},
                    onOpenPost = {},
                    onDeletePost = {},
                    onDefaultLanguageSelected = {},
                    onThemeModeSelected = { selectedTheme = it },
                    onAccentColorSelected = { selectedAccent = it },
                    onCheckUpdates = {},
                    onDeleteAllData = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("theme_mode_light").performScrollTo().performClick()
        assertEquals(com.example.data.model.ThemeMode.LIGHT, selectedTheme)
        composeTestRule.onNodeWithTag("accent_color_blue").performScrollTo().performClick()
        assertEquals(com.example.data.model.AccentColorOption.BLUE, selectedAccent)
        composeTestRule.onNodeWithTag("accent_color_green").performScrollTo().performClick()
        assertEquals(com.example.data.model.AccentColorOption.GREEN, selectedAccent)
        composeTestRule.onNodeWithTag("accent_color_rose").performScrollTo().performClick()
        assertEquals(com.example.data.model.AccentColorOption.ROSE, selectedAccent)
        composeTestRule.onNodeWithTag("theme_mode_system").performScrollTo().performClick()
        assertEquals(com.example.data.model.ThemeMode.SYSTEM, selectedTheme)
    }
}
