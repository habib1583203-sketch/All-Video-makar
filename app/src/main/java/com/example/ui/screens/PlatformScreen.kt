package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.SocialPlatform
import com.example.data.model.UpdateInfo
import com.example.ui.theme.PlatformAccent
import com.example.ui.theme.PlatformBg
import com.example.ui.theme.PlatformDivider
import com.example.ui.theme.PlatformSurface
import com.example.ui.theme.PlatformTextMuted
import com.example.ui.theme.PlatformTextPrimary
import com.example.ui.theme.PlatformTextSecondary

@Composable
fun PlatformScreen(
    selectedPlatforms: Set<SocialPlatform>,
    savedPostCount: Int,
    isOffline: Boolean,
    updateInfo: UpdateInfo?,
    onTogglePlatform: (SocialPlatform) -> Unit,
    onToggleSelectAll: () -> Unit,
    onContinue: () -> Unit,
    onOpenMyPosts: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onOpenAiChat: () -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    val allSelected = selectedPlatforms.size == SocialPlatform.entries.size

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
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(top = 32.dp, bottom = 20.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.platform_screen_title),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontSize = 26.sp,
                                lineHeight = 32.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PlatformTextPrimary
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.platform_screen_subtitle),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                color = PlatformTextSecondary
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(28.dp))
                }

                if (isOffline) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PlatformSurface)
                                .padding(horizontal = 24.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WifiOff,
                                contentDescription = "Offline",
                                tint = PlatformTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "You're offline. Saved drafts still work.",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = PlatformTextSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                            )
                        }
                        HorizontalDivider(thickness = 0.75.dp, color = PlatformDivider)
                    }
                }

                if (updateInfo != null) {
                    item {
                        val bannerInteraction = remember { MutableInteractionSource() }
                        val bannerPressed by bannerInteraction.collectIsPressedAsState()
                        val bannerBg by animateColorAsState(
                            targetValue = if (bannerPressed) PlatformDivider.copy(alpha = 0.55f) else PlatformSurface,
                            animationSpec = tween(120),
                            label = "updateBannerBg"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(bannerBg)
                                .clickable(
                                    interactionSource = bannerInteraction,
                                    indication = ripple(color = PlatformTextPrimary.copy(alpha = 0.1f)),
                                    role = Role.Button
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onOpenUpdateDialog()
                                }
                                .heightIn(min = 64.dp)
                                .padding(horizontal = 24.dp, vertical = 14.dp)
                                .testTag("update_available_banner"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Update available",
                                tint = PlatformAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Update available • ${updateInfo.versionName}",
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = FontWeight.Medium,
                                        color = PlatformTextPrimary
                                    )
                                )
                                Text(
                                    text = "Download and install in-app",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = PlatformTextSecondary,
                                        fontSize = 13.sp
                                    )
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = PlatformAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        HorizontalDivider(thickness = 0.75.dp, color = PlatformDivider)
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 12.dp, top = 10.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Select platforms (${selectedPlatforms.size}/${SocialPlatform.entries.size})",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = PlatformTextSecondary,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp
                            )
                        )
                        TextButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleSelectAll()
                            },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = PlatformAccent
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("select_all_platforms_button")
                        ) {
                            Text(
                                text = if (allSelected) "Keep 1" else "Select all",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = PlatformAccent
                                )
                            )
                        }
                    }
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = PlatformDivider,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }

                itemsIndexed(SocialPlatform.entries) { index, platform ->
                    val isSelected = platform in selectedPlatforms
                    PlatformListRow(
                        platform = platform,
                        isSelected = isSelected,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onTogglePlatform(platform)
                        }
                    )
                    if (index < SocialPlatform.entries.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.75.dp,
                            color = PlatformDivider,
                            modifier = Modifier.padding(start = 80.dp, end = 24.dp)
                        )
                    }
                }

                item {
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = PlatformDivider,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    Spacer(modifier = Modifier.height(32.dp))
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = PlatformDivider,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    val myPostsInteraction = remember { MutableInteractionSource() }
                    val myPostsPressed by myPostsInteraction.collectIsPressedAsState()
                    val myPostsBg by animateColorAsState(
                        targetValue = if (myPostsPressed) PlatformSurface else Color.Transparent,
                        animationSpec = tween(120),
                        label = "myPostsBg"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(myPostsBg)
                            .clickable(
                                interactionSource = myPostsInteraction,
                                indication = ripple(color = PlatformTextPrimary.copy(alpha = 0.08f)),
                                role = Role.Button
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenMyPosts()
                            }
                            .heightIn(min = 84.dp)
                            .padding(horizontal = 24.dp, vertical = 20.dp)
                            .testTag("my_posts_settings_button"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(PlatformSurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Bookmarks,
                                contentDescription = null,
                                tint = PlatformTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.my_posts_and_settings),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = PlatformTextPrimary,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 16.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = if (savedPostCount == 0) {
                                    "Drafts, language & privacy"
                                } else {
                                    "$savedPostCount saved draft${if (savedPostCount == 1) "" else "s"} • Settings"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = PlatformTextSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open my posts and settings",
                            tint = PlatformTextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = PlatformDivider,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            }

            // Flat bottom bar with primary action, plain bottom-right AI button, and small version label
            HorizontalDivider(thickness = 0.75.dp, color = PlatformDivider)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PlatformBg)
                    .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val count = selectedPlatforms.size
                    val ctaText = when (count) {
                        0 -> "Select a platform"
                        1 -> "Continue with ${selectedPlatforms.first().displayName}"
                        SocialPlatform.entries.size -> "Continue with all $count"
                        else -> "Continue with $count platforms"
                    }

                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onContinue()
                        },
                        enabled = count > 0,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PlatformAccent,
                            contentColor = Color.White,
                            disabledContainerColor = PlatformSurface,
                            disabledContentColor = PlatformTextMuted
                        ),
                        border = if (count == 0) BorderStroke(1.dp, PlatformDivider) else null,
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 0.dp,
                            pressedElevation = 0.dp,
                            disabledElevation = 0.dp
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("platform_continue_button")
                    ) {
                        Text(
                            text = ctaText,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val aiInteraction = remember { MutableInteractionSource() }
                    val aiPressed by aiInteraction.collectIsPressedAsState()
                    val aiBg by animateColorAsState(
                        targetValue = if (aiPressed) PlatformDivider.copy(alpha = 0.65f) else PlatformSurface,
                        animationSpec = tween(120),
                        label = "platformAiBg"
                    )
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenAiChat()
                        },
                        interactionSource = aiInteraction,
                        shape = CircleShape,
                        color = aiBg,
                        border = BorderStroke(1.dp, PlatformDivider),
                        modifier = Modifier
                            .size(50.dp)
                            .semantics { contentDescription = "Open AI assistant" }
                            .testTag("platform_ai_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "AI",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = PlatformAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    letterSpacing = 0.5.sp
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.version_format, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = PlatformTextMuted,
                        fontSize = 13.sp
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun PlatformListRow(
    platform: SocialPlatform,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val logoRes = when (platform) {
        SocialPlatform.TIKTOK -> R.drawable.ic_brand_tiktok
        SocialPlatform.YOUTUBE -> R.drawable.ic_brand_youtube
        SocialPlatform.INSTAGRAM -> R.drawable.ic_brand_instagram
        SocialPlatform.FACEBOOK -> R.drawable.ic_brand_facebook
        SocialPlatform.WHATSAPP_STATUS -> R.drawable.ic_brand_whatsapp
    }
    val shortHint = when (platform) {
        SocialPlatform.TIKTOK -> "Short punchy vertical hooks"
        SocialPlatform.YOUTUBE -> "Searchable titles and Shorts"
        SocialPlatform.INSTAGRAM -> "Reels and clean captions"
        SocialPlatform.FACEBOOK -> "Stories and group posts"
        SocialPlatform.WHATSAPP_STATUS -> "Quick personal daily updates"
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val rowBg by animateColorAsState(
        targetValue = if (isPressed) PlatformSurface else Color.Transparent,
        animationSpec = tween(120, easing = FastOutSlowInEasing),
        label = "platformRowBg"
    )
    val checkFill by animateColorAsState(
        targetValue = if (isSelected) PlatformAccent else Color.Transparent,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "checkboxFill"
    )
    val checkBorder by animateColorAsState(
        targetValue = if (isSelected) PlatformAccent else PlatformTextMuted,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "checkboxBorder"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .semantics {
                stateDescription = if (isSelected) "Selected" else "Not selected"
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = PlatformTextPrimary.copy(alpha = 0.08f)),
                role = Role.Checkbox,
                onClick = onClick
            )
            .heightIn(min = 88.dp)
            .padding(horizontal = 24.dp, vertical = 20.dp)
            .testTag("platform_card_${platform.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(id = logoRes),
            contentDescription = "${platform.displayName} logo",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = platform.displayName,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = PlatformTextPrimary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = shortHint,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = PlatformTextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(checkFill)
                .border(
                    width = 1.5.dp,
                    color = checkBorder,
                    shape = RoundedCornerShape(6.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = isSelected,
                enter = fadeIn(tween(140)) + scaleIn(tween(160, easing = FastOutSlowInEasing), initialScale = 0.6f),
                exit = fadeOut(tween(100)) + scaleOut(tween(120), targetScale = 0.6f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "${platform.displayName} selected",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}
