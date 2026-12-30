package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessageItem
import com.example.data.model.ChatThreadItem
import com.example.data.model.PendingFieldChange
import com.example.data.model.ScreenContextSnapshot
import com.example.ui.components.DirectionAwareText
import com.example.ui.components.ErrorBanner
import com.example.ui.components.StudioCard
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentLavender
import com.example.ui.theme.BorderStroke
import com.example.ui.theme.BorderStrokeStrong
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryViolet
import com.example.ui.theme.StatusOk
import com.example.ui.theme.StudioBrushes
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceCardElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AiChatOverlay(
    threads: List<ChatThreadItem>,
    activeThreadId: Long?,
    messages: List<ChatMessageItem>,
    streamingText: String?,
    isSending: Boolean,
    errorMessage: String?,
    shareContextEnabled: Boolean,
    screenContext: ScreenContextSnapshot,
    preferredLanguage: AppLanguage,
    onClose: () -> Unit,
    onNewChat: () -> Unit,
    onSelectThread: (Long) -> Unit,
    onDeleteThread: (Long) -> Unit,
    onToggleShareContext: () -> Unit,
    onSendMessage: (String) -> Unit,
    onApplyPendingChange: (ChatMessageItem, PendingFieldChange) -> Unit,
    onDismissPendingChange: (ChatMessageItem) -> Unit,
    onClearError: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    var showHistory by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, streamingText) {
        val total = messages.size + (if (streamingText != null) 1 else 0)
        if (total > 0) {
            listState.animateScrollToItem((total - 1).coerceAtLeast(0))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioBrushes.backgroundGradient)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Surface(
                color = SurfaceCard.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, BorderStroke)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_ai_robot_avatar)
                    } else {
                        null
                    }
                    AsyncImage(
                        model = R.drawable.img_ai_robot_avatar,
                        contentDescription = "AI Assistant",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI Assistant",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Firebase AI Logic • Modular bridge ready",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentCyan
                        )
                    }
                    IconButton(
                        onClick = { showHistory = !showHistory },
                        modifier = Modifier.testTag("chat_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "Chat history",
                            tint = if (showHistory) AccentCyan else TextSecondary
                        )
                    }
                    IconButton(
                        onClick = {
                            showHistory = false
                            onNewChat()
                        },
                        modifier = Modifier.testTag("chat_new_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "New chat",
                            tint = AccentLavender
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("chat_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close chat",
                            tint = TextPrimary
                        )
                    }
                }
            }

            // Optional history panel
            AnimatedVisibility(visible = showHistory) {
                Surface(
                    color = SurfaceCardElevated,
                    border = BorderStroke(1.dp, BorderStroke),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Conversation history (${threads.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = AccentLavender
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        if (threads.isEmpty()) {
                            Text(
                                text = "No previous chats yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        } else {
                            threads.take(6).forEach { thread ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            onSelectThread(thread.id)
                                            showHistory = false
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = thread.title,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = if (thread.id == activeThreadId) AccentCyan else TextPrimary,
                                            fontWeight = if (thread.id == activeThreadId) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { onDeleteThread(thread.id) }) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete chat",
                                            tint = TextMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Screen context sharing chip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onToggleShareContext,
                    shape = RoundedCornerShape(10.dp),
                    color = if (shareContextEnabled) PrimaryBlue.copy(alpha = 0.24f) else SurfaceCard,
                    border = BorderStroke(
                        1.dp,
                        if (shareContextEnabled) AccentCyan.copy(alpha = 0.65f) else BorderStroke
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("chat_share_context_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.ScreenShare,
                            contentDescription = null,
                            tint = if (shareContextEnabled) AccentCyan else TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (shareContextEnabled) {
                                "Sharing: ${screenContext.screenName}"
                            } else {
                                "Screen context off"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (shareContextEnabled) TextPrimary else TextMuted
                            )
                        )
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                ErrorBanner(
                    message = errorMessage,
                    isQuota = errorMessage.contains("limit", ignoreCase = true),
                    onDismiss = onClearError,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            // Messages Thread
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (messages.isEmpty() && streamingText == null) {
                    item {
                        StudioCard(modifier = Modifier.padding(top = 12.dp)) {
                            Text(
                                text = "Ask anything about your post",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "I can see the current screen when enabled, rewrite your hook, translate into Urdu or Roman Urdu, or propose field updates you confirm before applying.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    ChatBubble(
                        message = msg,
                        preferredLanguage = preferredLanguage,
                        onApplyChange = { change -> onApplyPendingChange(msg, change) },
                        onDismissChange = { onDismissPendingChange(msg) }
                    )
                }

                if (streamingText != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SurfaceCardElevated,
                            border = BorderStroke(1.dp, BorderStrokeStrong),
                            modifier = Modifier.widthIn(max = 320.dp)
                        ) {
                            if (streamingText.isBlank()) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        color = AccentCyan,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Thinking...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            } else {
                                DirectionAwareText(
                                    text = streamingText,
                                    language = preferredLanguage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Keyboard-safe Input Bar
            Surface(
                color = SurfaceCard,
                border = BorderStroke(1.dp, BorderStroke)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text("Ask AI or request an edit...", color = TextMuted)
                        },
                        maxLines = 4,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryViolet,
                            unfocusedBorderColor = BorderStroke,
                            focusedContainerColor = SurfaceCardElevated,
                            unfocusedContainerColor = SurfaceCardElevated.copy(alpha = 0.6f),
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_input_field")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        onClick = {
                            val toSend = inputText
                            inputText = ""
                            onSendMessage(toSend)
                        },
                        enabled = !isSending && inputText.isNotBlank(),
                        shape = CircleShape,
                        color = if (!isSending && inputText.isNotBlank()) PrimaryViolet else SurfaceCardElevated,
                        modifier = Modifier
                            .size(50.dp)
                            .testTag("chat_send_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send message",
                                tint = if (!isSending && inputText.isNotBlank()) TextPrimary else TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessageItem,
    preferredLanguage: AppLanguage,
    onApplyChange: (PendingFieldChange) -> Unit,
    onDismissChange: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start
    ) {
        if (!message.sharedContextLabel.isNullOrBlank()) {
            Text(
                text = "Shared ${message.sharedContextLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = AccentCyan,
                modifier = Modifier.padding(bottom = 3.dp, end = 6.dp)
            )
        }

        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (message.isUser) 16.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 16.dp
            ),
            color = if (message.isUser) PrimaryViolet.copy(alpha = 0.36f) else SurfaceCardElevated,
            border = BorderStroke(
                1.dp,
                if (message.isUser) AccentLavender.copy(alpha = 0.55f) else BorderStroke
            ),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            DirectionAwareText(
                text = message.text,
                language = preferredLanguage,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                modifier = Modifier.padding(14.dp)
            )
        }

        // Confirmation card when AI proposes changing an app field
        val change = message.pendingChange
        if (change != null) {
            Spacer(modifier = Modifier.height(6.dp))
            StudioCard(
                containerColor = SurfaceCard,
                borderColor = AccentCyan.copy(alpha = 0.65f),
                modifier = Modifier.widthIn(max = 320.dp)
            ) {
                Text(
                    text = "Confirm change to ${change.field.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentCyan
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = change.newValue,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
                if (change.reason.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = change.reason,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                when {
                    message.changeApplied -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = StatusOk,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Applied to app",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusOk
                            )
                        }
                    }
                    message.changeDismissed -> {
                        Text(
                            text = "Dismissed",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    else -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onApplyChange(change) },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("confirm_ai_change_button")
                            ) {
                                Text("Apply")
                            }
                            OutlinedButton(
                                onClick = onDismissChange,
                                border = BorderStroke(1.dp, BorderStrokeStrong),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Dismiss", color = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}
