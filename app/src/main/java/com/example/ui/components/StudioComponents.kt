package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.DownloadState
import com.example.data.model.SocialPlatform
import com.example.data.model.UpdateInfo
import com.example.ui.theme.PlatformAccent
import com.example.ui.theme.PlatformBg
import com.example.ui.theme.PlatformDivider
import com.example.ui.theme.PlatformSurface
import com.example.ui.theme.PlatformTextMuted
import com.example.ui.theme.PlatformTextPrimary
import com.example.ui.theme.PlatformTextSecondary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusOk
import com.example.ui.theme.StatusRisky
import com.example.ui.theme.UrduFontFamily

@Composable
fun StudioBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PlatformBg)
    ) {
        content()
    }
}

@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    containerColor: Color = PlatformSurface,
    borderColor: Color = PlatformDivider,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            ),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun PrimaryGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    testTag: String? = null
) {
    val haptic = LocalHapticFeedback.current
    Button(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = PlatformAccent,
            contentColor = Color.White,
            disabledContainerColor = PlatformDivider,
            disabledContentColor = PlatformTextMuted
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StudioTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable (() -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth().background(PlatformBg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("top_bar_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = PlatformTextPrimary
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            } else {
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PlatformTextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = PlatformTextSecondary,
                            fontSize = 13.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (actions != null) {
                actions()
            }
        }
        HorizontalDivider(thickness = 0.75.dp, color = PlatformDivider)
    }
}

@Composable
fun TopBarAiButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "top_bar_ai_button"
) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .semantics { contentDescription = "Open AI assistant" }
            .clickable(
                role = androidx.compose.ui.semantics.Role.Button,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = androidx.compose.foundation.shape.CircleShape,
            color = PlatformSurface,
            border = BorderStroke(1.dp, PlatformDivider),
            modifier = Modifier.size(36.dp)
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
}

@Composable
fun OfflineBanner(visible: Boolean, modifier: Modifier = Modifier) {
    if (!visible) return
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = PlatformSurface,
        border = BorderStroke(1.dp, PlatformDivider)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.CloudOff,
                contentDescription = "Offline",
                tint = PlatformTextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.offline_message),
                style = MaterialTheme.typography.bodySmall.copy(color = PlatformTextSecondary)
            )
        }
    }
}

@Composable
fun ErrorBanner(
    message: String,
    isQuota: Boolean = false,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accent = if (isQuota) StatusRisky else StatusDanger
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = PlatformSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall.copy(color = PlatformTextPrimary),
                modifier = Modifier.weight(1f)
            )
            if (onDismiss != null) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Dismiss", color = accent)
                }
            }
        }
    }
}

@Composable
fun ShimmerBlock(
    modifier: Modifier = Modifier,
    height: Dp = 16.dp,
    cornerRadius: Dp = 6.dp
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmerAlpha"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .alpha(alpha)
            .clip(RoundedCornerShape(cornerRadius))
            .background(PlatformDivider)
    )
}

@Composable
fun SkeletonCard(modifier: Modifier = Modifier) {
    StudioCard(
        modifier = modifier,
        containerColor = PlatformSurface,
        borderColor = PlatformDivider
    ) {
        ShimmerBlock(modifier = Modifier.fillMaxWidth(0.4f), height = 14.dp)
        Spacer(modifier = Modifier.height(12.dp))
        ShimmerBlock(height = 16.dp)
        Spacer(modifier = Modifier.height(8.dp))
        ShimmerBlock(modifier = Modifier.fillMaxWidth(0.85f), height = 14.dp)
        Spacer(modifier = Modifier.height(8.dp))
        ShimmerBlock(modifier = Modifier.fillMaxWidth(0.6f), height = 14.dp)
    }
}

@Composable
fun PlatformIconBadge(
    platform: SocialPlatform,
    size: Dp = 38.dp,
    iconSize: Dp = 20.dp
) {
    val logoRes = when (platform) {
        SocialPlatform.TIKTOK -> R.drawable.ic_brand_tiktok
        SocialPlatform.YOUTUBE -> R.drawable.ic_brand_youtube
        SocialPlatform.INSTAGRAM -> R.drawable.ic_brand_instagram
        SocialPlatform.FACEBOOK -> R.drawable.ic_brand_facebook
        SocialPlatform.WHATSAPP_STATUS -> R.drawable.ic_brand_whatsapp
    }
    Image(
        painter = painterResource(id = logoRes),
        contentDescription = platform.displayName,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
    )
}

@Composable
fun DirectionAwareText(
    text: String,
    language: AppLanguage,
    style: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified
) {
    val isRtl = language.isRtl || text.any { it in '\u0600'..'\u06FF' }
    val effectiveStyle = if (isRtl) {
        style.copy(fontFamily = UrduFontFamily, lineHeight = (style.lineHeight.value + 6).sp)
    } else {
        style
    }
    CompositionLocalProvider(
        LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Text(
            text = text,
            style = effectiveStyle,
            color = color,
            modifier = modifier.fillMaxWidth()
        )
    }
}

@Composable
fun AiPrivacyConsentDialog(
    onAccept: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PlatformSurface,
        icon = {
            Icon(
                imageVector = Icons.Outlined.VerifiedUser,
                contentDescription = null,
                tint = PlatformAccent,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.upload_privacy_title),
                style = MaterialTheme.typography.titleLarge.copy(color = PlatformTextPrimary)
            )
        },
        text = {
            Text(
                text = stringResource(R.string.upload_privacy_body),
                style = MaterialTheme.typography.bodyMedium.copy(color = PlatformTextSecondary)
            )
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PlatformAccent,
                    contentColor = Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("consent_accept_button")
            ) {
                Text("I understand, continue")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel", color = PlatformTextSecondary)
            }
        }
    )
}

@Composable
fun UpdateAvailableDialog(
    update: UpdateInfo,
    downloadState: DownloadState,
    onDownload: () -> Unit,
    onInstall: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PlatformSurface,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Download,
                contentDescription = null,
                tint = PlatformAccent,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "Update available (${update.versionName})",
                style = MaterialTheme.typography.titleLarge.copy(color = PlatformTextPrimary)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = update.releaseNotes.take(400),
                    style = MaterialTheme.typography.bodyMedium.copy(color = PlatformTextSecondary)
                )
                when (downloadState) {
                    is DownloadState.Downloading -> {
                        val fraction = (downloadState.progressPercent / 100f).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = PlatformAccent,
                            trackColor = PlatformDivider
                        )
                        Text(
                            text = "Downloading... ${downloadState.progressPercent}%",
                            style = MaterialTheme.typography.bodySmall.copy(color = PlatformTextSecondary)
                        )
                    }
                    is DownloadState.ReadyToInstall -> {
                        Text(
                            text = "Download complete! Tap Install to open the Android installer.",
                            style = MaterialTheme.typography.bodySmall.copy(color = StatusOk)
                        )
                    }
                    is DownloadState.Error -> {
                        Text(
                            text = downloadState.message,
                            style = MaterialTheme.typography.bodySmall.copy(color = StatusDanger)
                        )
                    }
                    DownloadState.Idle -> Unit
                }
            }
        },
        confirmButton = {
            when (downloadState) {
                is DownloadState.Downloading -> {
                    Button(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Downloading...")
                    }
                }
                is DownloadState.ReadyToInstall -> {
                    Button(
                        onClick = { onInstall(downloadState.filePath) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PlatformAccent,
                            contentColor = Color.White
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("install_update_button")
                    ) {
                        Text("Install APK")
                    }
                }
                else -> {
                    Button(
                        onClick = onDownload,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PlatformAccent,
                            contentColor = Color.White
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("download_update_button")
                    ) {
                        Text("Download")
                    }
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, PlatformDivider),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Later", color = PlatformTextSecondary)
            }
        }
    )
}
