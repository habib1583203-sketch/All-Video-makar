package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentLavender
import com.example.ui.theme.BorderStroke
import com.example.ui.theme.BorderStrokeStrong
import com.example.ui.theme.PrimaryViolet
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceCardElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WhatsAppAccent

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
    onDismissError: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            StudioTopBar(
                title = "Your Post Studio",
                subtitle = bundle?.let { "Version ${it.variantNumber} • ${it.language.displayName}" },
                onBack = onBack
            )

            if (bundle == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    StudioCard {
                        Text(
                            text = "No generated draft yet",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Go back to Upload to create your first post bundle.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                return@Column
            }

            // Platform Horizontal Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SocialPlatform.entries.forEach { platform ->
                    val isSelected = platform == selectedTab
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTab(platform)
                            }
                            .testTag("result_tab_${platform.id}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) PrimaryViolet.copy(alpha = 0.30f) else SurfaceCard,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) AccentLavender else BorderStroke
                        )
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = platform.shortLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) TextPrimary else TextSecondary
                                )
                            )
                        }
                    }
                }
            }

            val content = bundle.postsByPlatform[selectedTab]
            val formattedShareText = content?.formatForSharing().orEmpty()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (generationState is GenerationState.Error) {
                    ErrorBanner(
                        message = generationState.message,
                        isQuota = generationState.isQuotaError,
                        onDismiss = onDismissError
                    )
                }

                if (generationState is GenerationState.Running) {
                    StudioCard(
                        containerColor = SurfaceCardElevated,
                        borderColor = PrimaryViolet.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = generationState.stepLabel,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    SkeletonCard()
                    SkeletonCard()
                } else if (content != null) {
                    // Quick Actions Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ActionChipButton(
                            label = "Copy",
                            icon = Icons.Default.ContentCopy,
                            onClick = {
                                ShareHelper.copyToClipboard(context, "${selectedTab.displayName} post", formattedShareText)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("result_copy_button")
                        )
                        ActionChipButton(
                            label = "Save",
                            icon = Icons.Default.Bookmark,
                            onClick = onSave,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("result_save_button")
                        )
                        ActionChipButton(
                            label = "WhatsApp",
                            icon = Icons.Rounded.ChatBubble,
                            tint = WhatsAppAccent,
                            onClick = { ShareHelper.shareToWhatsApp(context, formattedShareText) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("result_whatsapp_button")
                        )
                        ActionChipButton(
                            label = "Share",
                            icon = Icons.Default.Share,
                            onClick = {
                                ShareHelper.shareText(context, selectedTab.displayName, formattedShareText)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("result_share_button")
                        )
                    }

                    // Hook Card
                    CopyableSectionCard(
                        title = "Hook (first 3 seconds)",
                        body = content.hook,
                        language = bundle.language,
                        onCopy = { ShareHelper.copyToClipboard(context, "Hook", content.hook) }
                    )

                    // Script Card
                    CopyableSectionCard(
                        title = "Script",
                        body = content.script,
                        language = bundle.language,
                        onCopy = { ShareHelper.copyToClipboard(context, "Script", content.script) }
                    )

                    // Title / Caption Card
                    CopyableSectionCard(
                        title = if (selectedTab == SocialPlatform.YOUTUBE) "Title & description" else "Caption",
                        body = content.titleOrCaption,
                        language = bundle.language,
                        onCopy = { ShareHelper.copyToClipboard(context, "Caption", content.titleOrCaption) }
                    )

                    // Hashtags Card
                    if (content.hashtags.isNotEmpty()) {
                        StudioCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Hashtags",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                IconButton(
                                    onClick = {
                                        val tags = content.hashtags.joinToString(" ") {
                                            if (it.startsWith("#")) it else "#$it"
                                        }
                                        ShareHelper.copyToClipboard(context, "Hashtags", tags)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy hashtags",
                                        tint = TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                content.hashtags.forEach { rawTag ->
                                    val tag = if (rawTag.startsWith("#")) rawTag else "#$rawTag"
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = PrimaryViolet.copy(alpha = 0.2f),
                                        border = BorderStroke(1.dp, BorderStrokeStrong)
                                    ) {
                                        Text(
                                            text = tag,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = AccentLavender,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Music Mood & Search Words Card (Honest, no invented trending songs)
                    StudioCard(borderColor = AccentCyan.copy(alpha = 0.45f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.LibraryMusic,
                                contentDescription = null,
                                tint = AccentCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Song mood & library search words",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (content.songMood.isNotBlank()) {
                            Text(
                                text = "Mood: ${content.songMood}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextPrimary
                            )
                        }
                        if (content.musicSearchWords.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                content.musicSearchWords.forEach { keyword ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = AccentCyan.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, AccentCyan.copy(alpha = 0.4f)),
                                        modifier = Modifier.clickable {
                                            ShareHelper.copyToClipboard(context, "Search term", keyword)
                                        }
                                    ) {
                                        Text(
                                            text = keyword,
                                            style = MaterialTheme.typography.bodySmall.copy(color = AccentCyan),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.music_honesty_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }

                    // Check Rules Button (navigates to Screen 4)
                    PrimaryGradientButton(
                        text = "Check Rules (AI Estimate)",
                        icon = Icons.Default.Shield,
                        onClick = onOpenRulesCheck,
                        testTag = "open_rules_check_button"
                    )

                    // Try Another Version
                    OutlinedButton(
                        onClick = onTryAnotherVersion,
                        border = BorderStroke(1.dp, BorderStrokeStrong),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("try_another_version_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = AccentLavender,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Try another version")
                    }
                }

                Spacer(modifier = Modifier.height(84.dp))
            }
        }
    }
}

@Composable
private fun CopyableSectionCard(
    title: String,
    body: String,
    language: AppLanguage,
    onCopy: () -> Unit
) {
    StudioCard(contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = AccentLavender
            )
            IconButton(onClick = onCopy) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy $title",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        DirectionAwareText(
            text = body.ifBlank { "—" },
            language = language,
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary
        )
    }
}

@Composable
private fun ActionChipButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = TextPrimary
) {
    Surface(
        modifier = modifier
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = SurfaceCardElevated,
        border = BorderStroke(1.dp, BorderStroke)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary),
                maxLines = 1
            )
        }
    }
}
