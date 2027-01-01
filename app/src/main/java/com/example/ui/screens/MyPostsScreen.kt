package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.BuildConfig
import com.example.R
import com.example.core.ShareHelper
import com.example.data.ai.ExternalAiConnectorRegistry
import com.example.data.local.UserSettings
import com.example.data.model.AccentColorOption
import com.example.data.model.AppLanguage
import com.example.data.model.GeneratedPostBundle
import com.example.data.model.ThemeMode
import com.example.ui.components.DirectionAwareText
import com.example.ui.components.PlatformIconBadge
import com.example.ui.components.StudioTopBar
import com.example.ui.components.TopBarAiButton
import com.example.ui.theme.LocalStudioPalette
import com.example.ui.theme.PlatformAccent
import com.example.ui.theme.PlatformBg
import com.example.ui.theme.PlatformDivider
import com.example.ui.theme.PlatformSurface
import com.example.ui.theme.PlatformTextMuted
import com.example.ui.theme.PlatformTextPrimary
import com.example.ui.theme.PlatformTextSecondary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.UrduFontFamily
import com.example.ui.theme.resolveAccentColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MyPostsScreen(
    savedPosts: List<GeneratedPostBundle>,
    settings: UserSettings,
    isCheckingUpdates: Boolean,
    updateStatusMessage: String?,
    onBack: () -> Unit,
    onOpenPost: (GeneratedPostBundle) -> Unit,
    onDeletePost: (Long) -> Unit,
    onDefaultLanguageSelected: (AppLanguage) -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit = {},
    onAccentColorSelected: (AccentColorOption) -> Unit = {},
    onCheckUpdates: () -> Unit,
    onDeleteAllData: () -> Unit,
    onOpenAiChat: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }

    val dateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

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
            StudioTopBar(
                title = "My posts & settings",
                subtitle = "Local storage • ${BuildConfig.VERSION_NAME}",
                onBack = onBack,
                actions = {
                    TopBarAiButton(
                        onClick = onOpenAiChat,
                        testTag = "my_posts_ai_button"
                    )
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Saved posts (${savedPosts.size})",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = PlatformTextSecondary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp
                    ),
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 10.dp)
                )

                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = PlatformDivider,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                if (savedPosts.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 20.dp)
                    ) {
                        val previewPainter = if (LocalInspectionMode.current) {
                            painterResource(R.drawable.img_empty_posts)
                        } else {
                            null
                        }
                        AsyncImage(
                            model = R.drawable.img_empty_posts,
                            contentDescription = "No saved posts yet",
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No saved posts yet",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = PlatformTextPrimary,
                                fontWeight = FontWeight.Medium
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Generated posts you tap Save on stay stored privately on this device.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = PlatformTextSecondary
                            )
                        )
                    }
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = PlatformDivider,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                } else {
                    savedPosts.forEachIndexed { index, post ->
                        val preview = post.postsByPlatform[post.primaryPlatform]
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPost(post) }
                                .padding(start = 24.dp, end = 12.dp, top = 14.dp, bottom = 14.dp)
                                .testTag("saved_post_card_${post.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlatformIconBadge(
                                    platform = post.primaryPlatform,
                                    size = 36.dp,
                                    iconSize = 18.dp
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${post.primaryPlatform.displayName} • ${post.language.displayName}",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = PlatformTextPrimary,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 15.sp
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = dateFormatter.format(Date(post.createdAtMs)),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = PlatformTextMuted
                                        )
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        preview?.let {
                                            ShareHelper.shareText(
                                                context,
                                                post.primaryPlatform.displayName,
                                                it.formatForSharing()
                                            )
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = "Share saved post",
                                        tint = PlatformTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(onClick = { onDeletePost(post.id) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "Delete saved post",
                                        tint = StatusDanger.copy(alpha = 0.85f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (preview != null && preview.hook.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                DirectionAwareText(
                                    text = preview.hook,
                                    language = post.language,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = PlatformTextSecondary,
                                    modifier = Modifier.padding(end = 12.dp)
                                )
                            }
                        }
                        if (index < savedPosts.lastIndex) {
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = PlatformDivider,
                                modifier = Modifier.padding(start = 74.dp, end = 24.dp)
                            )
                        }
                    }
                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = PlatformDivider,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = PlatformTextSecondary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp
                    ),
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 10.dp)
                )

                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = PlatformDivider,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                // Appearance (Theme & Accent Color)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Palette,
                            contentDescription = null,
                            tint = PlatformTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Appearance",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = PlatformTextPrimary,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = settings.themeMode == mode
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onThemeModeSelected(mode)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) PlatformAccent.copy(alpha = 0.14f) else PlatformSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) PlatformAccent else PlatformDivider
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("theme_mode_${mode.id}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (selected) PlatformTextPrimary else PlatformTextSecondary
                                        )
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Accent color",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = PlatformTextSecondary,
                            fontSize = 13.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val isDark = LocalStudioPalette.current.isDark
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AccentColorOption.entries.chunked(2).forEach { rowOptions ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowOptions.forEach { option ->
                                    val selected = settings.accentColor == option
                                    val swatch = resolveAccentColor(option, isDark)
                                    Surface(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onAccentColorSelected(option)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) swatch.copy(alpha = 0.14f) else PlatformSurface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) swatch else PlatformDivider
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("accent_color_${option.id}")
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clip(CircleShape)
                                                    .background(swatch),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (selected) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Check,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(11.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = option.label,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 13.sp,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = if (selected) PlatformTextPrimary else PlatformTextSecondary
                                                ),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = PlatformDivider,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                // Default Language
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Language,
                            contentDescription = null,
                            tint = PlatformTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Default language",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = PlatformTextPrimary,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = settings.defaultLanguage == lang
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onDefaultLanguageSelected(lang)
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) PlatformAccent.copy(alpha = 0.14f) else PlatformSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) PlatformAccent else PlatformDivider
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("default_lang_${lang.id}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = lang.nativeLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 13.sp,
                                            fontFamily = if (lang.isRtl) UrduFontFamily else MaterialTheme.typography.labelMedium.fontFamily,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (selected) PlatformTextPrimary else PlatformTextSecondary
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = PlatformDivider,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                // Automatic App Updates
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.SystemUpdate,
                            contentDescription = null,
                            tint = PlatformTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "App updates",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = PlatformTextPrimary,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 15.sp
                                )
                            )
                            Text(
                                text = "Version ${BuildConfig.VERSION_NAME} • Automatic check on launch",
                                style = MaterialTheme.typography.bodySmall.copy(color = PlatformTextMuted)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onCheckUpdates()
                        },
                        enabled = !isCheckingUpdates,
                        border = BorderStroke(1.dp, PlatformDivider),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = PlatformSurface,
                            contentColor = PlatformTextPrimary,
                            disabledContainerColor = PlatformBg,
                            disabledContentColor = PlatformTextMuted
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("check_updates_button")
                    ) {
                        if (isCheckingUpdates) {
                            CircularProgressIndicator(
                                color = PlatformAccent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Checking for updates...")
                        } else {
                            Text("Check for updates")
                        }
                    }
                    if (!updateStatusMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = updateStatusMessage,
                            style = MaterialTheme.typography.bodySmall.copy(color = PlatformTextSecondary)
                        )
                    }
                }

                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = PlatformDivider,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                // Modular Future Connector Row
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 18.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Extension,
                            contentDescription = null,
                            tint = PlatformTextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.connect_ai_coming_later),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = PlatformTextPrimary,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 15.sp
                                )
                            )
                            Text(
                                text = ExternalAiConnectorRegistry.plannedConnector.statusLabel,
                                style = MaterialTheme.typography.bodySmall.copy(color = PlatformTextMuted)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.connect_ai_coming_later_desc),
                        style = MaterialTheme.typography.bodySmall.copy(color = PlatformTextSecondary)
                    )
                }

                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = PlatformDivider,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                // Privacy Policy Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { showPrivacyDialog = true }
                        .heightIn(min = 68.dp)
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                        .testTag("privacy_policy_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Policy,
                        contentDescription = null,
                        tint = PlatformTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Privacy policy",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = PlatformTextPrimary,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp
                            )
                        )
                        Text(
                            text = "How media is sent to Google AI & stored locally",
                            style = MaterialTheme.typography.bodySmall.copy(color = PlatformTextMuted)
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = PlatformTextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }

                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = PlatformDivider,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                // Delete All Data Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { showDeleteAllDialog = true }
                        .heightIn(min = 68.dp)
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                        .testTag("delete_all_data_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteForever,
                        contentDescription = null,
                        tint = StatusDanger,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Delete all local data",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = StatusDanger,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp
                            )
                        )
                        Text(
                            text = "Removes saved posts, chat history & preferences",
                            style = MaterialTheme.typography.bodySmall.copy(color = PlatformTextMuted)
                        )
                    }
                }

                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = PlatformDivider,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = PlatformSurface,
            title = {
                Text(
                    "Privacy Policy",
                    style = MaterialTheme.typography.titleLarge.copy(color = PlatformTextPrimary)
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.privacy_policy_content),
                    style = MaterialTheme.typography.bodyMedium.copy(color = PlatformTextSecondary)
                )
            },
            confirmButton = {
                Button(
                    onClick = { showPrivacyDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PlatformAccent,
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Close")
                }
            }
        )
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            containerColor = PlatformSurface,
            title = {
                Text(
                    "Delete all local data?",
                    style = MaterialTheme.typography.titleLarge.copy(color = PlatformTextPrimary)
                )
            },
            text = {
                Text(
                    text = "This permanently removes every saved post, chat conversation, and saved preference from this device.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = PlatformTextSecondary)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAllDialog = false
                        onDeleteAllData()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusDanger,
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_delete_all_button")
                ) {
                    Text("Delete all")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteAllDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = PlatformTextSecondary)
                }
            }
        )
    }
}
