package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Weekend
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.MediaHelper
import com.example.data.model.AppLanguage
import com.example.data.model.GenerationState
import com.example.data.model.MediaSelection
import com.example.data.model.SocialPlatform
import com.example.data.model.VideoNichePreset
import com.example.ui.components.ErrorBanner
import com.example.ui.components.OfflineBanner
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
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.UrduFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UploadScreen(
    platform: SocialPlatform,
    selectedPlatforms: Set<SocialPlatform>,
    selectedMedia: MediaSelection?,
    ideaText: String,
    selectedLanguage: AppLanguage,
    generationState: GenerationState,
    isOffline: Boolean,
    onBack: () -> Unit,
    onMediaPicked: (android.net.Uri) -> Unit,
    onOpenCamera: () -> Unit,
    onClearMedia: () -> Unit,
    onIdeaChanged: (String) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onGenerate: () -> Unit,
    onCancelGeneration: () -> Unit,
    onDismissError: () -> Unit,
    onOpenAiChat: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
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
    val effectivePlatforms = selectedPlatforms.ifEmpty { setOf(platform) }
    val targetCount = effectivePlatforms.size
    val topTitle = when (targetCount) {
        1 -> "Create for ${effectivePlatforms.first().displayName}"
        SocialPlatform.entries.size -> "Create for all 5 platforms"
        else -> "Create for $targetCount platforms"
    }
    val topSubtitle = if (targetCount > 1) {
        effectivePlatforms.joinToString(", ") { it.shortLabel }
    } else {
        "Add media and optional idea"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PlatformBg)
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
                title = topTitle,
                subtitle = topSubtitle,
                onBack = onBack,
                actions = {
                    TopBarAiButton(
                        onClick = onOpenAiChat,
                        testTag = "upload_ai_button"
                    )
                }
            )

            // Main content fits on a normal phone without scrolling; scrolls only on very small screens or when keyboard is open
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OfflineBanner(
                    visible = isOffline,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 2.dp)
                )

                // Media Picker Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "Media",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = PlatformTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (selectedMedia == null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PlatformSurface,
                            border = BorderStroke(1.dp, PlatformDivider),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = "Choose photo or video",
                                    tint = PlatformTextSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Take a photo or pick from gallery",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = PlatformTextPrimary,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Optional if you describe an idea below",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = PlatformTextMuted,
                                        fontSize = 13.sp
                                    )
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                PrimaryGradientButton(
                                    text = "Take Photo with Camera",
                                    icon = Icons.Outlined.PhotoCamera,
                                    enabled = !isGenerating,
                                    onClick = onOpenCamera,
                                    testTag = "open_camera_button"
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            mediaPicker.launch(
                                                PickVisualMediaRequest(
                                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                                )
                                            )
                                        },
                                        enabled = !isGenerating,
                                        border = BorderStroke(1.dp, PlatformDivider),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = PlatformBg,
                                            contentColor = PlatformTextPrimary,
                                            disabledContainerColor = PlatformSurface,
                                            disabledContentColor = PlatformTextMuted
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("pick_photo_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AddPhotoAlternate,
                                            contentDescription = null,
                                            tint = if (!isGenerating) PlatformTextSecondary else PlatformTextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Photo")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            mediaPicker.launch(
                                                PickVisualMediaRequest(
                                                    ActivityResultContracts.PickVisualMedia.VideoOnly
                                                )
                                            )
                                        },
                                        enabled = !isGenerating,
                                        border = BorderStroke(1.dp, PlatformDivider),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = PlatformBg,
                                            contentColor = PlatformTextPrimary,
                                            disabledContainerColor = PlatformSurface,
                                            disabledContentColor = PlatformTextMuted
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("pick_video_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Videocam,
                                            contentDescription = null,
                                            tint = if (!isGenerating) PlatformTextSecondary else PlatformTextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Video")
                                    }
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = PlatformSurface,
                            border = BorderStroke(1.dp, PlatformDivider),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(PlatformBg),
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
                                                imageVector = Icons.Outlined.VideoFile,
                                                contentDescription = "Video selected",
                                                tint = PlatformTextSecondary,
                                                modifier = Modifier.size(26.dp)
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
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            color = PlatformTextPrimary,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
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
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = PlatformTextSecondary,
                                            fontSize = 13.sp
                                        )
                                    )
                                    if (selectedMedia.isVideo) {
                                        Text(
                                            text = "Key frames sampled under 20 MB",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = PlatformTextMuted
                                            )
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onOpenCamera,
                                    enabled = !isGenerating,
                                    modifier = Modifier.testTag("retake_camera_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PhotoCamera,
                                        contentDescription = "Retake photo with camera",
                                        tint = if (!isGenerating) PlatformTextPrimary else PlatformTextMuted
                                    )
                                }
                                IconButton(
                                    onClick = onClearMedia,
                                    enabled = !isGenerating,
                                    modifier = Modifier.testTag("clear_media_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Remove media",
                                        tint = if (!isGenerating) PlatformTextSecondary else PlatformTextMuted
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

                // Idea Input & Quick Niche Presets Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "Your idea (optional)",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = PlatformTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VideoNichePreset.entries.forEach { preset ->
                            val selected = preset.matchesText(ideaText)
                            val icon = when (preset) {
                                VideoNichePreset.TECH -> Icons.Outlined.Devices
                                VideoNichePreset.LIFESTYLE -> Icons.Outlined.Weekend
                                VideoNichePreset.FITNESS -> Icons.Outlined.FitnessCenter
                                VideoNichePreset.TRAVEL -> Icons.Outlined.FlightTakeoff
                            }
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onIdeaChanged(preset.promptFor(selectedLanguage))
                                },
                                enabled = !isGenerating,
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected && !isGenerating) PlatformAccent.copy(alpha = 0.14f) else PlatformSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected && !isGenerating) PlatformAccent else PlatformDivider
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("niche_preset_${preset.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = when {
                                            isGenerating -> PlatformTextMuted
                                            selected -> PlatformAccent
                                            else -> PlatformTextSecondary
                                        },
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = when {
                                                isGenerating -> PlatformTextMuted
                                                selected -> PlatformTextPrimary
                                                else -> PlatformTextSecondary
                                            }
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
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
                                        AppLanguage.ENGLISH -> "Describe your topic, goal, or audience..."
                                    },
                                    color = PlatformTextMuted,
                                    fontFamily = if (isRtl) UrduFontFamily else MaterialTheme.typography.bodyMedium.fontFamily
                                )
                            },
                            textStyle = if (isRtl) {
                                MaterialTheme.typography.bodyLarge.copy(fontFamily = UrduFontFamily)
                            } else {
                                MaterialTheme.typography.bodyLarge
                            },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PlatformAccent,
                                unfocusedBorderColor = PlatformDivider,
                                disabledBorderColor = PlatformDivider,
                                focusedContainerColor = PlatformSurface,
                                unfocusedContainerColor = PlatformSurface,
                                disabledContainerColor = PlatformSurface,
                                focusedTextColor = PlatformTextPrimary,
                                unfocusedTextColor = PlatformTextPrimary,
                                disabledTextColor = PlatformTextMuted,
                                cursorColor = PlatformAccent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("idea_input_field")
                        )
                    }
                }

                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = PlatformDivider,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                // Output Language Selector Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "Output language",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = PlatformTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val selected = lang == selectedLanguage
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onLanguageSelected(lang)
                                },
                                enabled = !isGenerating,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("lang_chip_${lang.id}"),
                                color = if (selected && !isGenerating) PlatformAccent.copy(alpha = 0.14f) else PlatformSurface,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (selected && !isGenerating) PlatformAccent else PlatformDivider
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = lang.nativeLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            fontFamily = if (lang.isRtl) UrduFontFamily else MaterialTheme.typography.labelMedium.fontFamily,
                                            color = when {
                                                isGenerating -> PlatformTextMuted
                                                selected -> PlatformTextPrimary
                                                else -> PlatformTextSecondary
                                            }
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Error State
                if (generationState is GenerationState.Error) {
                    ErrorBanner(
                        message = generationState.message,
                        isQuota = generationState.isQuotaError,
                        onDismiss = onDismissError,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                    )
                }

                // Active generation skeleton inside scroll body
                AnimatedVisibility(visible = isGenerating) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 8.dp)
                    ) {
                        SkeletonCard()
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            // Pinned bottom bar — always fully visible above the system navigation bar (and keyboard)
            HorizontalDivider(thickness = 0.75.dp, color = PlatformDivider)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PlatformBg)
                    .padding(horizontal = 24.dp, vertical = 12.dp)
            ) {
                if (isGenerating) {
                    val running = generationState as? GenerationState.Running
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = running?.stepLabel ?: "Working...",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = PlatformTextPrimary,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${((running?.progress ?: 0f) * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = PlatformAccent,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (running?.progress ?: 0f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = PlatformAccent,
                        trackColor = PlatformDivider
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onCancelGeneration,
                        border = BorderStroke(1.dp, PlatformDivider),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = PlatformSurface,
                            contentColor = StatusDanger
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("cancel_generation_button")
                    ) {
                        Text("Cancel")
                    }
                } else {
                    val count = selectedPlatforms.size
                    val generateLabel = when (count) {
                        0 -> "Select a platform to generate"
                        1 -> "Generate for ${selectedPlatforms.first().displayName}"
                        SocialPlatform.entries.size -> "Generate for all 5 platforms"
                        else -> "Generate for $count platforms"
                    }
                    PrimaryGradientButton(
                        text = generateLabel,
                        onClick = onGenerate,
                        enabled = count > 0 && (selectedMedia != null || ideaText.isNotBlank()),
                        testTag = "generate_post_button"
                    )
                }
            }
        }
    }
}
