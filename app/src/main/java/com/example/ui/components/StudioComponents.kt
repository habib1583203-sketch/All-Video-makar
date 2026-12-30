package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentLavender
import com.example.ui.theme.BorderStroke
import com.example.ui.theme.BorderStrokeStrong
import com.example.ui.theme.FacebookAccent
import com.example.ui.theme.InstagramEnd
import com.example.ui.theme.InstagramMid
import com.example.ui.theme.InstagramStart
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryViolet
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusOk
import com.example.ui.theme.StatusRisky
import com.example.ui.theme.StatusRiskyBg
import com.example.ui.theme.StudioBrushes
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceCardElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TikTokAccent
import com.example.ui.theme.TikTokSecondary
import com.example.ui.theme.UrduFontFamily
import com.example.ui.theme.WhatsAppAccent
import com.example.ui.theme.YouTubeAccent

@Composable
fun StudioBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioBrushes.backgroundGradient)
    ) {
        content()
    }
}

@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    containerColor: Color = SurfaceCard,
    borderColor: Color = BorderStroke,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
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
    val shape = RoundedCornerShape(16.dp)
    val bgBrush = if (enabled) {
        StudioBrushes.primaryGradient
    } else {
        Brush.horizontalGradient(listOf(SurfaceCardElevated, SurfaceCardElevated))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(shape)
            .background(bgBrush)
            .border(
                width = 1.dp,
                color = if (enabled) Color.White.copy(alpha = 0.14f) else BorderStroke,
                shape = shape
            )
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) TextPrimary else TextMuted,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) TextPrimary else TextMuted
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StudioTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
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
                    tint = TextPrimary
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
        } else {
            Spacer(modifier = Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (actions != null) {
            actions()
        }
    }
}

@Composable
fun OfflineBanner(visible: Boolean, modifier: Modifier = Modifier) {
    if (!visible) return
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = StatusRiskyBg,
        border = BorderStroke(1.dp, StatusRisky.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CloudOff,
                contentDescription = "Offline",
                tint = StatusRisky,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.offline_message),
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary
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
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (isQuota) StatusRiskyBg else StatusDangerBg,
        border = BorderStroke(1.dp, if (isQuota) StatusRisky else StatusDanger)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary),
                modifier = Modifier.weight(1f)
            )
            if (onDismiss != null) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Dismiss", color = if (isQuota) StatusRisky else StatusDanger)
                }
            }
        }
    }
}

@Composable
fun ShimmerBlock(
    modifier: Modifier = Modifier,
    height: Dp = 18.dp,
    cornerRadius: Dp = 8.dp
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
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
            .background(SurfaceCardElevated)
    )
}

@Composable
fun SkeletonCard(modifier: Modifier = Modifier) {
    StudioCard(modifier = modifier) {
        ShimmerBlock(modifier = Modifier.fillMaxWidth(0.4f), height = 14.dp)
        Spacer(modifier = Modifier.height(12.dp))
        ShimmerBlock(height = 18.dp)
        Spacer(modifier = Modifier.height(8.dp))
        ShimmerBlock(modifier = Modifier.fillMaxWidth(0.85f), height = 16.dp)
        Spacer(modifier = Modifier.height(8.dp))
        ShimmerBlock(modifier = Modifier.fillMaxWidth(0.6f), height = 16.dp)
    }
}

@Composable
fun PlatformIconBadge(
    platform: SocialPlatform,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp
) {
    val (brush, icon) = when (platform) {
        SocialPlatform.TIKTOK -> Brush.linearGradient(
            listOf(TikTokSecondary, Color(0xFF1A1F33), TikTokAccent)
        ) to Icons.Default.MusicNote
        SocialPlatform.YOUTUBE -> Brush.linearGradient(
            listOf(YouTubeAccent, Color(0xFFB91C1C))
        ) to Icons.Default.PlayArrow
        SocialPlatform.INSTAGRAM -> Brush.linearGradient(
            listOf(InstagramStart, InstagramMid, InstagramEnd)
        ) to Icons.Rounded.PhotoCamera
        SocialPlatform.FACEBOOK -> Brush.linearGradient(
            listOf(FacebookAccent, PrimaryBlue)
        ) to Icons.Default.Public
        SocialPlatform.WHATSAPP_STATUS -> Brush.linearGradient(
            listOf(WhatsAppAccent, Color(0xFF16A34A))
        ) to Icons.Rounded.ChatBubble
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(brush),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = platform.displayName,
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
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
        containerColor = SurfaceCardElevated,
        icon = {
            Icon(
                imageVector = Icons.Default.VerifiedUser,
                contentDescription = null,
                tint = AccentLavender,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.upload_privacy_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = stringResource(R.string.upload_privacy_body),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet),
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
                Text("Cancel", color = TextSecondary)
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
        containerColor = SurfaceCardElevated,
        icon = {
            Icon(
                imageVector = Icons.Default.Download,
                contentDescription = null,
                tint = AccentCyan,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = "Update available (${update.versionName})",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = update.releaseNotes.take(400),
                    style = MaterialTheme.typography.bodyMedium
                )
                when (downloadState) {
                    is DownloadState.Downloading -> {
                        val fraction = (downloadState.progressPercent / 100f).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = AccentCyan,
                            trackColor = SurfaceCard
                        )
                        Text(
                            text = "Downloading... ${downloadState.progressPercent}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = AccentCyan
                        )
                    }
                    is DownloadState.ReadyToInstall -> {
                        Text(
                            text = "Download complete! Tap Install to open the Android installer.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusOk
                        )
                    }
                    is DownloadState.Error -> {
                        Text(
                            text = downloadState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusDanger
                        )
                    }
                    DownloadState.Idle -> Unit
                }
            }
        },
        confirmButton = {
            when (downloadState) {
                is DownloadState.Downloading -> {
                    Button(onClick = {}, enabled = false, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Downloading...")
                    }
                }
                is DownloadState.ReadyToInstall -> {
                    Button(
                        onClick = { onInstall(downloadState.filePath) },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusOk),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("install_update_button")
                    ) {
                        Text("Install APK", color = Color.Black)
                    }
                }
                else -> {
                    Button(
                        onClick = onDownload,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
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
                border = BorderStroke(1.dp, BorderStrokeStrong),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Later", color = TextSecondary)
            }
        }
    )
}
