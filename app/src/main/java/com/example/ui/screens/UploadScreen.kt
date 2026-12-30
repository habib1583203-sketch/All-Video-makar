package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.MediaHelper
import com.example.data.model.AppLanguage
import com.example.data.model.GenerationState
import com.example.data.model.MediaSelection
import com.example.data.model.SocialPlatform
import com.example.ui.components.ErrorBanner
import com.example.ui.components.OfflineBanner
import com.example.ui.components.PlatformIconBadge
import com.example.ui.components.PrimaryGradientButton
import com.example.ui.components.SkeletonCard
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioTopBar
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentLavender
import com.example.ui.theme.BorderStroke
import com.example.ui.theme.BorderStrokeStrong
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryViolet
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceCardElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UrduFontFamily

@Composable
fun UploadScreen(
    platform: SocialPlatform,
    selectedMedia: MediaSelection?,
    ideaText: String,
    selectedLanguage: AppLanguage,
    generationState: GenerationState,
    consentAccepted: Boolean,
    isOffline: Boolean,
    onBack: () -> Unit,
    onMediaPicked: (android.net.Uri) -> Unit,
    onOpenCamera: () -> Unit,
    onClearMedia: () -> Unit,
    onIdeaChanged: (String) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onGenerate: () -> Unit,
    onCancelGeneration: () -> Unit,
    onDismissError: () -> Unit
) {
    val context = LocalContext.current
    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onMediaPicked(uri)
    }

    var videoThumb by remember(selectedMedia?.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(selectedMedia?.uri, selectedMedia?.isVideo) {
        if (selectedMedia != null && selectedMedia.isVideo) {
            videoThumb = MediaHelper.loadVideoThumbnail(context, selectedMedia.uri)
        } else {
            videoThumb = null
        }
    }

    val isGenerating = generationState is GenerationState.Running

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            StudioTopBar(
                title = "Create for ${platform.displayName}",
                subtitle = "Add a photo or video and optional idea",
                onBack = onBack,
                actions = {
                    PlatformIconBadge(platform = platform, size = 38.dp, iconSize = 20.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OfflineBanner(visible = isOffline)

                // Zero-permission Photo Picker Card
                StudioCard(
                    containerColor = SurfaceCard,
                    borderColor = if (selectedMedia != null) PrimaryViolet.copy(alpha = 0.7f) else BorderStroke
                ) {
                    if (selectedMedia == null) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(PrimaryViolet.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = "Choose photo or video",
                                    tint = AccentLavender,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Choose a photo or video",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Capture a photo directly or pick from your gallery",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            PrimaryGradientButton(
                                text = "Take Photo with Camera",
                                icon = Icons.Default.PhotoCamera,
                                enabled = !isGenerating,
                                onClick = onOpenCamera,
                                testTag = "open_camera_button"
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        mediaPicker.launch(
                                            PickVisualMediaRequest(
                                                ActivityResultContracts.PickVisualMedia.ImageOnly
                                            )
                                        )
                                    },
                                    enabled = !isGenerating,
                                    border = BorderStroke(1.dp, BorderStrokeStrong),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("pick_photo_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AddPhotoAlternate,
                                        contentDescription = null,
                                        tint = AccentLavender,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Photo", color = TextPrimary)
                                }
                                OutlinedButton(
                                    onClick = {
                                        mediaPicker.launch(
                                            PickVisualMediaRequest(
                                                ActivityResultContracts.PickVisualMedia.VideoOnly
                                            )
                                        )
                                    },
                                    enabled = !isGenerating,
                                    border = BorderStroke(1.dp, BorderStrokeStrong),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("pick_video_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Videocam,
                                        contentDescription = null,
                                        tint = AccentCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Video", color = TextPrimary)
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SurfaceCardElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selectedMedia.isVideo) {
                                    val thumb = videoThumb
                                    if (thumb != null) {
                                        Image(
                                            bitmap = thumb.asImageBitmap(),
                                            contentDescription = "Video preview",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.VideoFile,
                                            contentDescription = "Video selected",
                                            tint = AccentCyan,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                } else {
                                    AsyncImage(
                                        model = selectedMedia.uri,
                                        contentDescription = "Selected photo preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedMedia.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                val meta = buildList {
                                    add(if (selectedMedia.isVideo) "Video" else "Photo")
                                    if (selectedMedia.durationMs > 0L) {
                                        add(MediaHelper.formatDuration(selectedMedia.durationMs))
                                    }
                                    val sizeLabel = MediaHelper.formatSize(selectedMedia.sizeBytes)
                                    if (sizeLabel.isNotBlank()) add(sizeLabel)
                                }.joinToString(" • ")
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                if (selectedMedia.isVideo) {
                                    Text(
                                        text = "Key frames sampled automatically under 20 MB",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AccentCyan
                                    )
                                }
                            }
                            IconButton(
                                onClick = onOpenCamera,
                                enabled = !isGenerating,
                                modifier = Modifier.testTag("retake_camera_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoCamera,
                                    contentDescription = "Retake photo with camera",
                                    tint = AccentCyan
                                )
                            }
                            IconButton(
                                onClick = onClearMedia,
                                enabled = !isGenerating,
                                modifier = Modifier.testTag("clear_media_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove media",
                                    tint = TextSecondary
                                )
                            }
                        }
                    }
                }

                // Idea Input Card
                StudioCard {
                    Text(
                        text = "Your idea (optional)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tell the AI what this post is about, your goal, or audience.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val isRtl = selectedLanguage.isRtl
                    CompositionLocalProvider(
                        LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    ) {
                        OutlinedTextField(
                            value = ideaText,
                            onValueChange = onIdeaChanged,
                            enabled = !isGenerating,
                            placeholder = {
                                Text(
                                    text = when (selectedLanguage) {
                                        AppLanguage.URDU -> "مثال: گھر پر 5 منٹ میں چائے بنانے کا آسان طریقہ..."
                                        AppLanguage.ROMAN_URDU -> "Misal: 5 minute mein ghar par chai banane ka asaan tareeqa..."
                                        AppLanguage.ENGLISH -> "e.g. Quick behind-the-scenes clip showing my morning coffee setup"
                                    },
                                    color = TextMuted,
                                    fontFamily = if (isRtl) UrduFontFamily else MaterialTheme.typography.bodyMedium.fontFamily
                                )
                            },
                            textStyle = if (isRtl) {
                                MaterialTheme.typography.bodyLarge.copy(fontFamily = UrduFontFamily)
                            } else {
                                MaterialTheme.typography.bodyLarge
                            },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PrimaryViolet,
                                unfocusedBorderColor = BorderStroke,
                                focusedContainerColor = SurfaceCardElevated.copy(alpha = 0.45f),
                                unfocusedContainerColor = SurfaceCardElevated.copy(alpha = 0.25f),
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("idea_input_field")
                        )
                    }
                }

                // Language Selector Card
                StudioCard {
                    Text(
                        text = "Output language",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = lang == selectedLanguage
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) AccentLavender else BorderStroke,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable(enabled = !isGenerating) { onLanguageSelected(lang) }
                                    .testTag("lang_chip_${lang.id}"),
                                color = if (selected) PrimaryViolet.copy(alpha = 0.28f) else SurfaceCardElevated.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = lang.nativeLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            fontFamily = if (lang.isRtl) UrduFontFamily else MaterialTheme.typography.labelMedium.fontFamily,
                                            color = if (selected) TextPrimary else TextSecondary
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Privacy Disclosure
                if (!consentAccepted) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = PrimaryBlue.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = AccentCyan,
                                modifier = Modifier
                                    .size(18.dp)
                                    .padding(top = 2.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Before your first upload, we'll confirm that your media is sent to Google's AI (free tier may use it to improve services).",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                // Error State
                if (generationState is GenerationState.Error) {
                    ErrorBanner(
                        message = generationState.message,
                        isQuota = generationState.isQuotaError,
                        onDismiss = onDismissError
                    )
                }

                // Generate Button or Active Progress Card
                AnimatedVisibility(visible = generationState is GenerationState.Running) {
                    val running = generationState as? GenerationState.Running
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        StudioCard(
                            containerColor = SurfaceCardElevated,
                            borderColor = PrimaryViolet.copy(alpha = 0.7f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = running?.stepLabel ?: "Working...",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${((running?.progress ?: 0f) * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AccentCyan
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { (running?.progress ?: 0f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = AccentCyan,
                                trackColor = SurfaceCard
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = onCancelGeneration,
                                border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusDanger),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("cancel_generation_button")
                            ) {
                                Text("Cancel")
                            }
                        }
                        SkeletonCard()
                    }
                }

                if (!isGenerating) {
                    PrimaryGradientButton(
                        text = "Generate post for all 5 platforms",
                        icon = Icons.Rounded.AutoAwesome,
                        onClick = onGenerate,
                        enabled = selectedMedia != null || ideaText.isNotBlank(),
                        testTag = "generate_post_button"
                    )
                }

                Spacer(modifier = Modifier.height(84.dp))
            }
        }
    }
}
