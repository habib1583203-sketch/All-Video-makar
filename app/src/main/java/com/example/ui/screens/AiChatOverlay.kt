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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.automirrored.outlined.ScreenShare
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessageItem
import com.example.data.model.ChatThreadItem
import com.example.data.model.PendingFieldChange
import com.example.data.model.ScreenContextSnapshot
import com.example.ui.components.DirectionAwareText
import com.example.ui.components.ErrorBanner
import com.example.ui.theme.PlatformAccent
import com.example.ui.theme.PlatformBg
import com.example.ui.theme.PlatformDivider
import com.example.ui.theme.PlatformSurface
import com.example.ui.theme.PlatformTextMuted
import com.example.ui.theme.PlatformTextPrimary
import com.example.ui.theme.PlatformTextSecondary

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
    lastModelUsed: String = "",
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
    val haptic = LocalHapticFeedback.current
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
            .background(PlatformBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Flat Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PlatformBg)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = PlatformSurface,
                    border = BorderStroke(1.dp, PlatformDivider),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "AI",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = PlatformAccent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Assistant",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = PlatformTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = if (lastModelUsed.isNotBlank()) {
                            "$lastModelUsed • Memory on"
                        } else {
                            "Gemini free tier • Memory on"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = PlatformTextMuted
                        )
                    )
                }
                IconButton(
                    onClick = { showHistory = !showHistory },
                    modifier = Modifier.testTag("chat_history_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = "Chat history",
                        tint = if (showHistory) PlatformAccent else PlatformTextSecondary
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
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "New chat",
                        tint = PlatformTextPrimary
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("chat_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close chat",
                        tint = PlatformTextPrimary
                    )
                }
            }
            HorizontalDivider(thickness = 0.75.dp, color = PlatformDivider)

            // Optional history panel
            AnimatedVisibility(visible = showHistory) {
                Surface(
                    color = PlatformSurface,
                    border = BorderStroke(1.dp, PlatformDivider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Conversation history (${threads.size})",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = PlatformTextSecondary,
                                fontWeight = FontWeight.Medium
                            )
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        if (threads.isEmpty()) {
                            Text(
                                text = "No previous conversations yet. Send a message to start one.",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = PlatformTextMuted,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                            )
                        } else {
                            threads.take(6).forEachIndexed { index, thread ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable {
                                            onSelectThread(thread.id)
                                            showHistory = false
                                        }
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = thread.title,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = if (thread.id == activeThreadId) PlatformAccent else PlatformTextPrimary,
                                            fontWeight = if (thread.id == activeThreadId) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { onDeleteThread(thread.id) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Delete,
                                            contentDescription = "Delete chat",
                                            tint = PlatformTextMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                if (index < threads.take(6).lastIndex) {
                                    HorizontalDivider(thickness = 0.75.dp, color = PlatformDivider)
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
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleShareContext()
                    },
                    shape = RoundedCornerShape(8.dp),
                    color = if (shareContextEnabled) PlatformAccent.copy(alpha = 0.14f) else PlatformSurface,
                    border = BorderStroke(
                        1.dp,
                        if (shareContextEnabled) PlatformAccent else PlatformDivider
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
                            imageVector = Icons.AutoMirrored.Outlined.ScreenShare,
                            contentDescription = null,
                            tint = if (shareContextEnabled) PlatformAccent else PlatformTextMuted,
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
                                fontSize = 13.sp,
                                color = if (shareContextEnabled) PlatformTextPrimary else PlatformTextMuted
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
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = PlatformSurface,
                                border = BorderStroke(1.dp, PlatformDivider),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "AI",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = PlatformAccent,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Ask anything about your post",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = PlatformTextPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "I can see the current screen when enabled, rewrite your hook, translate into Urdu or Roman Urdu, or propose field updates you confirm before applying.",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = PlatformTextSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp
                                ),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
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
                            shape = RoundedCornerShape(12.dp),
                            color = PlatformSurface,
                            border = BorderStroke(1.dp, PlatformDivider),
                            modifier = Modifier.widthIn(max = 320.dp)
                        ) {
                            if (streamingText.isBlank()) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        color = PlatformAccent,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Thinking...",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = PlatformTextSecondary
                                        )
                                    )
                                }
                            } else {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    DirectionAwareText(
                                        text = streamingText,
                                        language = preferredLanguage,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = PlatformTextPrimary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(
                                            color = PlatformAccent,
                                            strokeWidth = 1.5.dp,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Streaming...",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = PlatformTextMuted,
                                                fontSize = 11.sp
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Flat keyboard-safe Input Bar
            HorizontalDivider(thickness = 0.75.dp, color = PlatformDivider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PlatformBg)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text("Ask AI or request an edit...", color = PlatformTextMuted)
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PlatformAccent,
                        unfocusedBorderColor = PlatformDivider,
                        focusedContainerColor = PlatformSurface,
                        unfocusedContainerColor = PlatformSurface,
                        focusedTextColor = PlatformTextPrimary,
                        unfocusedTextColor = PlatformTextPrimary,
                        cursorColor = PlatformAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field")
                )
                Spacer(modifier = Modifier.width(8.dp))
                val canSend = !isSending && inputText.isNotBlank()
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val toSend = inputText
                        inputText = ""
                        onSendMessage(toSend)
                    },
                    enabled = canSend,
                    shape = CircleShape,
                    color = if (canSend) PlatformAccent else PlatformSurface,
                    border = if (canSend) null else BorderStroke(1.dp, PlatformDivider),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send message",
                            tint = if (canSend) Color.White else PlatformTextMuted,
                            modifier = Modifier.size(19.dp)
                        )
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
                style = MaterialTheme.typography.labelSmall.copy(color = PlatformTextMuted),
                modifier = Modifier.padding(bottom = 3.dp, end = 6.dp)
            )
        }

        Surface(
            shape = RoundedCornerShape(
                topStart = 14.dp,
                topEnd = 14.dp,
                bottomStart = if (message.isUser) 14.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 14.dp
            ),
            color = if (message.isUser) PlatformAccent.copy(alpha = 0.16f) else PlatformSurface,
            border = BorderStroke(
                1.dp,
                if (message.isUser) PlatformAccent.copy(alpha = 0.45f) else PlatformDivider
            ),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            DirectionAwareText(
                text = message.text,
                language = preferredLanguage,
                style = MaterialTheme.typography.bodyMedium,
                color = PlatformTextPrimary,
                modifier = Modifier.padding(14.dp)
            )
        }

        // Confirmation block when AI proposes changing an app field
        val change = message.pendingChange
        if (change != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = PlatformSurface,
                border = BorderStroke(1.dp, PlatformDivider),
                modifier = Modifier.widthIn(max = 320.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Confirm change to ${change.field.label}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = PlatformAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = change.newValue,
                        style = MaterialTheme.typography.bodySmall.copy(color = PlatformTextPrimary)
                    )
                    if (change.reason.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = change.reason,
                            style = MaterialTheme.typography.labelSmall.copy(color = PlatformTextMuted)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    when {
                        message.changeApplied -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = PlatformAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Applied to app",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = PlatformAccent,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                            }
                        }
                        message.changeDismissed -> {
                            Text(
                                text = "Dismissed",
                                style = MaterialTheme.typography.labelSmall.copy(color = PlatformTextMuted)
                            )
                        }
                        else -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onApplyChange(change) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PlatformAccent,
                                        contentColor = Color.White
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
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
                                    border = BorderStroke(1.dp, PlatformDivider),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("Dismiss", color = PlatformTextSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
