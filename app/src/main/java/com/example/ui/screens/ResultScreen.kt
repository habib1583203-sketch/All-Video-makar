package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.ShareHelper
import com.example.data.model.AppLanguage
import com.example.data.model.GeneratedPostBundle
import com.example.data.model.GenerationState
import com.example.data.model.SocialPlatform
import com.example.ui.components.DirectionAwareText
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.SkeletonCard
import com.example.ui.components.StudioTopBar
import com.example.ui.components.TopBarAiButton
import com.example.ui.theme.PlatformAccent
import com.example.ui.theme.PlatformBg
import com.example.ui.theme.PlatformDivider
import com.example.ui.theme.PlatformSurface
import com.example.ui.theme.PlatformTextMuted
import com.example.ui.theme.PlatformTextPrimary
import com.example.ui.theme.PlatformTextSecondary
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResultScreen(
    bundle: GeneratedPostBundle?,
    selectedTab: SocialPlatform,
    generationState: GenerationState,
    onSelectTab: (SocialPlatform) -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onTryAnotherVersion: () -> Unit,
    onOpenRulesCheck: () -> Unit,
    onDismissError: () -> Unit,
    onCancelGeneration: () -> Unit = {},
    onOpenAiChat: () -> Unit = {},
    onSelectHookOption: (SocialPlatform, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current

    var copiedToastLabel by remember { mutableStateOf<String?>(null) }
    var copiedBlockKey by remember { mutableStateOf<String?>(null) }
    var copyTick by remember { mutableIntStateOf(0) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        val activeBundle = bundle ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val documentText = ShareHelper.formatExportDocument(activeBundle)
            ShareHelper.writeTextToUri(context, uri, documentText)
                .onSuccess {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    copiedToastLabel = "Text file saved"
                    copyTick++
                }
                .onFailure {
                    copiedToastLabel = "Could not save text file"
                    copyTick++
                }
        }
    }

    LaunchedEffect(copyTick) {
        if (copyTick > 0) {
            delay(1800)
            copiedToastLabel = null
            copiedBlockKey = null
        }
    }

    val performCopy: (key: String, label: String, text: String) -> Unit = { key, label, text ->
        ShareHelper.copyToClipboard(context, label, text, view)
        copiedBlockKey = key
        copiedToastLabel = "$label copied to clipboard"
        copyTick++
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PlatformBg)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            val availablePlatforms = remember(bundle) {
                bundle?.let { b ->
                    SocialPlatform.entries.filter { it in b.postsByPlatform }.ifEmpty {
                        listOf(b.primaryPlatform)
                    }
                } ?: emptyList()
            }
            val selectedContent = bundle?.postsByPlatform?.get(selectedTab)
            val cleanSelectedShareText = remember(selectedContent) {
                selectedContent?.let { post ->
                    post.copy(
                        titleOrCaption = stripHashtagsForDisplay(post.titleOrCaption, post.hashtags)
                    ).formatForSharing()
                }.orEmpty()
            }
            val isMultiPlatform = availablePlatforms.size > 1
            val copyAllText = remember(bundle, availablePlatforms, cleanSelectedShareText) {
                if (bundle == null) {
                    ""
                } else if (isMultiPlatform) {
                    bundle.copy(
                        postsByPlatform = bundle.postsByPlatform.mapValues { (_, post) ->
                            post.copy(
                                titleOrCaption = stripHashtagsForDisplay(post.titleOrCaption, post.hashtags)
                            )
                        }
                    ).formatAllPlatformsForSharing()
                } else {
                    cleanSelectedShareText
                }
            }
            val copyAllToastLabel = if (isMultiPlatform) {
                "All ${availablePlatforms.size} platforms"
            } else {
                "${selectedTab.displayName} post"
            }

            StudioTopBar(
                title = "Your Post",
                subtitle = bundle?.let {
                    buildString {
                        append("v${it.variantNumber} • ${availablePlatforms.size} platform${if (availablePlatforms.size == 1) "" else "s"} • ${it.language.displayName}")
                        if (it.modelUsed.isNotBlank()) {
                            append(" • ${it.modelUsed}")
                        }
                    }
                },
                onBack = onBack,
                actions = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TopBarAiButton(
                            onClick = onOpenAiChat,
                            testTag = "result_ai_button"
                        )
                        if (bundle != null) {
                            Box {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showMoreMenu = true
                                    },
                                    modifier = Modifier.testTag("result_more_menu_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "More options",
                                        tint = PlatformTextPrimary
                                    )
                                }
                                DropdownMenu(
                                    expanded = showMoreMenu,
                                    onDismissRequest = { showMoreMenu = false },
                                    containerColor = PlatformSurface
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (isMultiPlatform) {
                                                    "Copy All (${availablePlatforms.size} platforms)"
                                                } else {
                                                    "Copy All"
                                                },
                                                color = PlatformTextPrimary
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.ContentCopy,
                                                contentDescription = null,
                                                tint = PlatformTextSecondary
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            performCopy(
                                                "all_platforms",
                                                copyAllToastLabel,
                                                copyAllText
                                            )
                                        },
                                        modifier = Modifier.testTag("result_copy_all_platforms_button")
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "Export .txt file",
                                                color = PlatformTextPrimary
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Outlined.Description,
                                                contentDescription = null,
                                                tint = PlatformTextSecondary
                                            )
                                        },
                                        onClick = {
                                            showMoreMenu = false
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            showExportDialog = true
                                        },
                                        modifier = Modifier.testTag("result_export_txt_button")
                                    )
                                }
                            }
                        }
                    }
                }
            )

            if (bundle == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.widthIn(max = 320.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = null,
                            tint = PlatformTextSecondary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "No draft yet",
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = PlatformTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Head back to Upload to add a photo, video, or idea and generate your first post.",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = PlatformTextSecondary,
                                fontSize = 14.sp,
                                lineHeight = 20.sp
                            ),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        PrimaryGradientButton(
                            text = "Back to Upload",
                            onClick = onBack
                        )
                    }
                }
                return@Column
            }

            // Minimal underline platform tabs (only platforms generated in this bundle)
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    availablePlatforms.forEach { platform ->
                        val isSelected = platform == selectedTab
                        Column(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(platform)
                                }
                                .padding(horizontal = 12.dp)
                                .testTag("result_tab_${platform.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = platform.shortLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) PlatformTextPrimary else PlatformTextSecondary
                                )
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .width(32.dp)
                                    .height(2.dp)
                                    .background(if (isSelected) PlatformAccent else Color.Transparent)
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.75.dp, color = PlatformDivider)
            }

            val content = bundle.postsByPlatform[selectedTab]
            val displayCaption = remember(content?.titleOrCaption, content?.hashtags) {
                content?.let { stripHashtagsForDisplay(it.titleOrCaption, it.hashtags) }.orEmpty()
            }
            val captionWithHashtagsForCopy = remember(displayCaption, content?.hashtags) {
                combineCaptionAndHashtags(displayCaption, content?.hashtags.orEmpty())
            }
            val formattedShareText = cleanSelectedShareText
            val bundleKey = Triple(bundle.id, bundle.variantNumber, bundle.createdAtMs)
            val revealKey = ResultRevealKey(
                bundleId = bundle.id,
                variantNumber = bundle.variantNumber,
                createdAtMs = bundle.createdAtMs,
                tab = selectedTab
            )
            var lastAnimatedBundleKey by remember { mutableStateOf<Triple<Long, Int, Long>?>(null) }
            val isFullEntrance = remember(revealKey) { lastAnimatedBundleKey != bundleKey }
            LaunchedEffect(bundleKey) {
                lastAnimatedBundleKey = bundleKey
            }
            val entranceDurationMs = if (isFullEntrance) 340 else 220
            val staggerStepMs = if (isFullEntrance) 45 else 20
            val entranceSlideDp = if (isFullEntrance) 18.dp else 10.dp

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                if (generationState is GenerationState.Error) {
                    ErrorBanner(
                        message = generationState.message,
                        isQuota = generationState.isQuotaError,
                        onDismiss = onDismissError,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                    )
                }

                if (generationState is GenerationState.Running) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PlatformSurface,
                            border = BorderStroke(1.dp, PlatformDivider),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = generationState.stepLabel,
                                    style = MaterialTheme.typography.titleMedium.copy(color = PlatformTextPrimary)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                androidx.compose.material3.LinearProgressIndicator(
                                    progress = { generationState.progress.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = PlatformAccent,
                                    trackColor = PlatformDivider
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(
                                    onClick = onCancelGeneration,
                                    border = BorderStroke(1.dp, PlatformDivider),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("result_cancel_generation_button")
                                ) {
                                    Text("Cancel", color = PlatformTextPrimary)
                                }
                            }
                        }
                        SkeletonCard()
                        SkeletonCard()
                    }
                } else if (content != null) {
                    // Compact Quick Actions Row (keeps Hook near the top)
                    ResultEntranceItem(
                        triggerKey = revealKey,
                        delayMillis = 0,
                        durationMillis = entranceDurationMs,
                        slideDistance = entranceSlideDp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ActionChipButton(
                                label = if (copiedBlockKey == "all") "Copied" else "Copy",
                                icon = if (copiedBlockKey == "all") Icons.Outlined.CheckCircle else Icons.Outlined.ContentCopy,
                                tint = if (copiedBlockKey == "all") PlatformAccent else PlatformTextPrimary,
                                onClick = {
                                    performCopy("all", "${selectedTab.displayName} post", formattedShareText)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("result_copy_button")
                            )
                            ActionChipButton(
                                label = "Save",
                                icon = Icons.Outlined.BookmarkBorder,
                                onClick = onSave,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("result_save_button")
                            )
                            ActionChipButton(
                                label = "WhatsApp",
                                icon = Icons.Outlined.ChatBubbleOutline,
                                onClick = { ShareHelper.shareToWhatsApp(context, formattedShareText) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("result_whatsapp_button")
                            )
                            ActionChipButton(
                                label = "Share",
                                icon = Icons.Outlined.Share,
                                onClick = {
                                    ShareHelper.shareText(context, selectedTab.displayName, formattedShareText)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("result_share_button")
                            )
                        }
                    }

                    // Hook Section right below compact actions (3 selectable options when available)
                    ResultEntranceItem(
                        triggerKey = revealKey,
                        delayMillis = staggerStepMs / 2,
                        durationMillis = entranceDurationMs,
                        slideDistance = entranceSlideDp
                    ) {
                        val hookOptions = content.resolvedHookOptions()
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = PlatformDivider,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                            if (hookOptions.size <= 1) {
                                CopyableSectionRow(
                                    title = "Hook (first 3 seconds)",
                                    body = content.hook,
                                    language = bundle.language,
                                    isCopied = copiedBlockKey == "hook",
                                    onCopy = { performCopy("hook", "Hook", content.hook) }
                                )
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Hook options (${hookOptions.size}) • tap to pick",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                color = PlatformTextSecondary,
                                                fontWeight = FontWeight.Medium
                                            )
                                        )
                                        IconButton(
                                            onClick = { performCopy("hook", "Hook", content.hook) }
                                        ) {
                                            Icon(
                                                imageVector = if (copiedBlockKey == "hook") {
                                                    Icons.Outlined.CheckCircle
                                                } else {
                                                    Icons.Outlined.ContentCopy
                                                },
                                                contentDescription = "Copy selected hook",
                                                tint = if (copiedBlockKey == "hook") PlatformAccent else PlatformTextMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        hookOptions.forEachIndexed { idx, option ->
                                            val isSelected = option.trim() == content.hook.trim()
                                            val copyKey = "hook_opt_$idx"
                                            Surface(
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onSelectHookOption(selectedTab, option)
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (isSelected) PlatformAccent.copy(alpha = 0.12f) else PlatformSurface,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isSelected) PlatformAccent else PlatformDivider
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("hook_option_$idx")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = if (isSelected) "Option ${idx + 1} • Active" else "Option ${idx + 1}",
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                color = if (isSelected) PlatformAccent else PlatformTextMuted,
                                                                fontWeight = FontWeight.Medium,
                                                                fontSize = 12.sp
                                                            )
                                                        )
                                                        Spacer(modifier = Modifier.height(3.dp))
                                                        DirectionAwareText(
                                                            text = option,
                                                            language = bundle.language,
                                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                                fontSize = 14.sp,
                                                                lineHeight = 21.sp
                                                            ),
                                                            color = PlatformTextPrimary
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            performCopy(copyKey, "Hook ${idx + 1}", option)
                                                        }
                                                    ) {
                                                        Icon(
                                                            imageVector = if (copiedBlockKey == copyKey) {
                                                                Icons.Outlined.CheckCircle
                                                            } else {
                                                                Icons.Outlined.ContentCopy
                                                            },
                                                            contentDescription = "Copy hook option ${idx + 1}",
                                                            tint = if (copiedBlockKey == copyKey) PlatformAccent else PlatformTextMuted,
                                                            modifier = Modifier.size(17.dp)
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

                    // Visual Analysis Summary (when media was analyzed)
                    if (content.visualSummary.isNotBlank()) {
                        ResultEntranceItem(
                            triggerKey = revealKey,
                            delayMillis = staggerStepMs,
                            durationMillis = entranceDurationMs,
                            slideDistance = entranceSlideDp
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                HorizontalDivider(
                                    thickness = 0.75.dp,
                                    color = PlatformDivider,
                                    modifier = Modifier.padding(horizontal = 24.dp)
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 14.dp)
                                ) {
                                    Text(
                                        text = "What AI saw",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = PlatformTextSecondary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = content.visualSummary,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = PlatformTextPrimary,
                                            fontSize = 14.sp,
                                            lineHeight = 20.sp
                                        ),
                                        modifier = Modifier.testTag("result_visual_summary")
                                    )
                                }
                            }
                        }
                    }

                    // Script Section
                    ResultEntranceItem(
                        triggerKey = revealKey,
                        delayMillis = staggerStepMs * 2,
                        durationMillis = entranceDurationMs,
                        slideDistance = entranceSlideDp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = PlatformDivider,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                            CopyableSectionRow(
                                title = "Script",
                                body = content.script,
                                language = bundle.language,
                                isCopied = copiedBlockKey == "script",
                                onCopy = { performCopy("script", "Script", content.script) }
                            )
                        }
                    }

                    // Title / Caption Section (hashtags stripped from display; Copy copies caption + hashtags)
                    ResultEntranceItem(
                        triggerKey = revealKey,
                        delayMillis = staggerStepMs * 3,
                        durationMillis = entranceDurationMs,
                        slideDistance = entranceSlideDp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = PlatformDivider,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                            CopyableSectionRow(
                                title = if (selectedTab == SocialPlatform.YOUTUBE) "Title & description" else "Caption",
                                body = displayCaption,
                                language = bundle.language,
                                isCopied = copiedBlockKey == "caption",
                                bodyTestTag = "result_caption_text",
                                copyButtonTestTag = "result_copy_caption_button",
                                onCopy = {
                                    performCopy("caption", "Caption", captionWithHashtagsForCopy)
                                }
                            )
                        }
                    }

                    // Hashtags Section
                    if (content.hashtags.isNotEmpty()) {
                        ResultEntranceItem(
                            triggerKey = revealKey,
                            delayMillis = staggerStepMs * 4,
                            durationMillis = entranceDurationMs,
                            slideDistance = entranceSlideDp
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                HorizontalDivider(
                                    thickness = 0.75.dp,
                                    color = PlatformDivider,
                                    modifier = Modifier.padding(horizontal = 24.dp)
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Hashtags",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                color = PlatformTextSecondary,
                                                fontWeight = FontWeight.Medium
                                            )
                                        )
                                        IconButton(
                                            onClick = {
                                                val tags = content.hashtags.joinToString(" ") {
                                                    if (it.startsWith("#")) it else "#$it"
                                                }
                                                performCopy("hashtags", "Hashtags", tags)
                                            },
                                            modifier = Modifier.testTag("copy_hashtags_button")
                                        ) {
                                            Icon(
                                                imageVector = if (copiedBlockKey == "hashtags") {
                                                    Icons.Outlined.CheckCircle
                                                } else {
                                                    Icons.Outlined.ContentCopy
                                                },
                                                contentDescription = "Copy hashtags",
                                                tint = if (copiedBlockKey == "hashtags") PlatformAccent else PlatformTextMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        content.hashtags.forEach { rawTag ->
                                            val tag = if (rawTag.startsWith("#")) rawTag else "#$rawTag"
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = PlatformSurface,
                                                border = BorderStroke(1.dp, PlatformDivider)
                                            ) {
                                                Text(
                                                    text = tag,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        color = PlatformTextPrimary,
                                                        fontWeight = FontWeight.Normal
                                                    ),
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Music Mood & Search Words Section
                    ResultEntranceItem(
                        triggerKey = revealKey,
                        delayMillis = staggerStepMs * if (content.hashtags.isNotEmpty()) 5 else 4,
                        durationMillis = entranceDurationMs,
                        slideDistance = entranceSlideDp
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = PlatformDivider,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 18.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.LibraryMusic,
                                        contentDescription = null,
                                        tint = PlatformTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Song mood & library search words",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = PlatformTextSecondary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                if (content.songMood.isNotBlank()) {
                                    Text(
                                        text = "Mood: ${content.songMood}",
                                        style = MaterialTheme.typography.bodyLarge.copy(color = PlatformTextPrimary)
                                    )
                                }
                                if (content.musicSearchWords.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        content.musicSearchWords.forEach { keyword ->
                                            val chipKey = "music_$keyword"
                                            val isChipCopied = copiedBlockKey == chipKey
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (isChipCopied) PlatformAccent.copy(alpha = 0.14f) else PlatformSurface,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isChipCopied) PlatformAccent else PlatformDivider
                                                ),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        performCopy(chipKey, "Search term", keyword)
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = if (isChipCopied) "Copied: $keyword" else keyword,
                                                        style = MaterialTheme.typography.bodySmall.copy(
                                                            color = if (isChipCopied) PlatformAccent else PlatformTextPrimary
                                                        ),
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = PlatformSurface,
                                    border = BorderStroke(1.dp, PlatformDivider),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("music_honesty_note_card")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Info,
                                            contentDescription = null,
                                            tint = PlatformTextSecondary,
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.music_honesty_note),
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                color = PlatformTextPrimary,
                                                fontSize = 14.sp,
                                                lineHeight = 20.sp
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Spacing at bottom of scroll area
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            if (generationState !is GenerationState.Running && content != null) {
                ResultEntranceItem(
                    triggerKey = bundleKey,
                    delayMillis = 110,
                    durationMillis = 320,
                    slideDistance = 14.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(thickness = 0.75.dp, color = PlatformDivider)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PlatformBg)
                                .padding(horizontal = 24.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTryAnotherVersion()
                                },
                                border = BorderStroke(1.dp, PlatformDivider),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = PlatformSurface,
                                    contentColor = PlatformTextPrimary
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 50.dp)
                                    .testTag("try_another_version_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = null,
                                    tint = PlatformTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Try another",
                                    maxLines = 1
                                )
                            }

                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenRulesCheck()
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PlatformAccent,
                                    contentColor = Color.White
                                ),
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                                modifier = Modifier
                                    .weight(1.15f)
                                    .heightIn(min = 50.dp)
                                    .testTag("open_rules_check_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Shield,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Check Rules",
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Flat top-anchored copy toast pill (never blocks bottom buttons)
        AnimatedVisibility(
            visible = copiedToastLabel != null,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 72.dp, start = 24.dp, end = 24.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = PlatformSurface,
                border = BorderStroke(1.dp, PlatformDivider),
                modifier = Modifier.testTag("copy_toast_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = PlatformAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = copiedToastLabel.orEmpty(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = PlatformTextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }
        }
    }

    if (showExportDialog && bundle != null) {
        val fileName = remember(bundle) { ShareHelper.buildExportFileName(bundle) }
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            containerColor = PlatformSurface,
            title = {
                Text(
                    text = "Export as .txt file",
                    style = MaterialTheme.typography.titleLarge.copy(color = PlatformTextPrimary)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Choose how to export $fileName (${availablePlatformCount(bundle)} platform${if (availablePlatformCount(bundle) == 1) "" else "s"}).",
                        style = MaterialTheme.typography.bodyMedium.copy(color = PlatformTextSecondary)
                    )
                    Button(
                        onClick = {
                            showExportDialog = false
                            saveDocumentLauncher.launch(fileName)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PlatformAccent,
                            contentColor = Color.White
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("export_save_file_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save .txt file")
                    }
                    OutlinedButton(
                        onClick = {
                            showExportDialog = false
                            val documentText = ShareHelper.formatExportDocument(bundle)
                            ShareHelper.shareTextFile(context, fileName, documentText)
                                .onFailure {
                                    copiedToastLabel = "Could not share text file"
                                    copyTick++
                                }
                        },
                        border = BorderStroke(1.dp, PlatformDivider),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = PlatformBg,
                            contentColor = PlatformTextPrimary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("export_share_file_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = null,
                            tint = PlatformTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Share .txt file")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { showExportDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = PlatformTextSecondary)
                }
            }
        )
    }
}

private data class ResultRevealKey(
    val bundleId: Long,
    val variantNumber: Int,
    val createdAtMs: Long,
    val tab: SocialPlatform
)

@Composable
private fun ResultEntranceItem(
    triggerKey: Any,
    delayMillis: Int,
    durationMillis: Int,
    slideDistance: Dp,
    content: @Composable () -> Unit
) {
    val progress = remember { Animatable(0f) }
    val slidePx = with(LocalDensity.current) { slideDistance.toPx() }

    LaunchedEffect(triggerKey) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMillis,
                delayMillis = delayMillis,
                easing = FastOutSlowInEasing
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val p = progress.value
                alpha = p
                translationY = (1f - p) * slidePx
            }
    ) {
        content()
    }
}

private fun availablePlatformCount(bundle: GeneratedPostBundle): Int =
    bundle.postsByPlatform.size.coerceAtLeast(1)

@Composable
private fun CopyableSectionRow(
    title: String,
    body: String,
    language: AppLanguage,
    isCopied: Boolean = false,
    bodyTestTag: String? = null,
    copyButtonTestTag: String? = null,
    onCopy: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = if (isCopied) PlatformAccent else PlatformTextSecondary,
                    fontWeight = FontWeight.Medium
                )
            )
            IconButton(
                onClick = onCopy,
                modifier = Modifier.let { mod ->
                    if (copyButtonTestTag != null) mod.testTag(copyButtonTestTag) else mod
                }
            ) {
                Icon(
                    imageVector = if (isCopied) Icons.Outlined.CheckCircle else Icons.Outlined.ContentCopy,
                    contentDescription = "Copy $title",
                    tint = if (isCopied) PlatformAccent else PlatformTextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        DirectionAwareText(
            text = body.ifBlank { "—" },
            language = language,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 15.sp,
                lineHeight = 23.sp
            ),
            color = PlatformTextPrimary,
            modifier = Modifier
                .padding(end = 12.dp)
                .let { mod -> if (bodyTestTag != null) mod.testTag(bodyTestTag) else mod }
        )
    }
}

@Composable
private fun ActionChipButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = PlatformTextPrimary
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 50.dp),
        shape = RoundedCornerShape(10.dp),
        color = PlatformSurface,
        border = BorderStroke(1.dp, PlatformDivider)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 7.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = PlatformTextPrimary,
                    fontSize = 13.sp
                ),
                maxLines = 1
            )
        }
    }
}

internal fun stripHashtagsForDisplay(
    caption: String,
    hashtags: List<String> = emptyList()
): String {
    if (caption.isBlank()) return ""
    val normalizedKnownTags = hashtags
        .map { it.trim().removePrefix("#").lowercase() }
        .filter { it.isNotBlank() }
        .toSet()

    val hashtagTokenRegex = Regex("""(^|\s)(#[\p{L}\p{N}_]+)""")
    val cleanedLines = caption.lines().map { line ->
        hashtagTokenRegex.replace(line) { match ->
            val leadingSpace = match.groupValues[1]
            val bare = match.groupValues[2].removePrefix("#")
            val isKnownTag = bare.lowercase() in normalizedKnownTags
            val looksLikeHashtagWord = bare.isNotEmpty() &&
                (bare.first().isLetter() || bare.any { it.isLetter() })
            if (isKnownTag || looksLikeHashtagWord) {
                leadingSpace
            } else {
                match.value
            }
        }
            .replace(Regex("""[ \t]{2,}"""), " ")
            .trim()
    }

    val collapsed = mutableListOf<String>()
    for (line in cleanedLines) {
        if (line.isBlank()) {
            if (collapsed.isNotEmpty() && collapsed.last().isNotBlank()) {
                collapsed += ""
            }
        } else {
            collapsed += line
        }
    }
    while (collapsed.lastOrNull()?.isBlank() == true) {
        collapsed.removeAt(collapsed.lastIndex)
    }
    return collapsed.joinToString("\n").trim()
}

internal fun combineCaptionAndHashtags(
    cleanCaption: String,
    hashtags: List<String>
): String {
    val normalizedTags = hashtags
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .map { if (it.startsWith("#")) it else "#$it" }
        .distinct()
    return when {
        cleanCaption.isNotBlank() && normalizedTags.isNotEmpty() ->
            "$cleanCaption\n\n${normalizedTags.joinToString(" ")}"
        cleanCaption.isNotBlank() -> cleanCaption
        normalizedTags.isNotEmpty() -> normalizedTags.joinToString(" ")
        else -> ""
    }
}
