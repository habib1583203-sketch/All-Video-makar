package com.example.ui.state

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.MediaHelper
import com.example.data.ai.AiQuotaException
import com.example.data.ai.ChatStreamChunk
import com.example.data.ai.SocialAiProvider
import com.example.data.local.AppDatabase
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatThreadEntity
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessageItem
import com.example.data.model.ChatThreadItem
import com.example.data.model.EditableField
import com.example.data.model.PendingFieldChange
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "ChatViewModel"

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val chatDao = AppDatabase.getInstance(application).chatDao()
    private var aiProvider: SocialAiProvider? = null

    private val _threads = MutableStateFlow<List<ChatThreadItem>>(emptyList())
    val threads: StateFlow<List<ChatThreadItem>> = _threads.asStateFlow()

    private val _activeThreadId = MutableStateFlow<Long?>(null)
    val activeThreadId: StateFlow<Long?> = _activeThreadId.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessageItem>>(emptyList())
    val messages: StateFlow<List<ChatMessageItem>> = _messages.asStateFlow()

    private val _streamingText = MutableStateFlow<String?>(null)
    val streamingText: StateFlow<String?> = _streamingText.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _shareContextEnabled = MutableStateFlow(true)
    val shareContextEnabled: StateFlow<Boolean> = _shareContextEnabled.asStateFlow()

    private val _lastModelUsed = MutableStateFlow("")
    val lastModelUsed: StateFlow<String> = _lastModelUsed.asStateFlow()

    private var messagesJob: Job? = null
    private var sendJob: Job? = null

    init {
        viewModelScope.launch {
            chatDao.observeThreads().collect { entities ->
                val mapped = entities.map { ChatThreadItem(it.id, it.title, it.updatedAtMs) }
                _threads.value = mapped
                val active = _activeThreadId.value
                if (active == null && mapped.isNotEmpty()) {
                    selectThread(mapped.first().id)
                } else if (active != null && mapped.none { it.id == active }) {
                    _activeThreadId.value = mapped.firstOrNull()?.id
                    mapped.firstOrNull()?.id?.let { observeThreadMessages(it) } ?: run {
                        _messages.value = emptyList()
                    }
                }
            }
        }
    }

    fun attachProvider(provider: SocialAiProvider) {
        aiProvider = provider
    }

    fun toggleShareContext() {
        _shareContextEnabled.value = !_shareContextEnabled.value
    }

    fun startNewChat() {
        sendJob?.cancel()
        _isSending.value = false
        _streamingText.value = null
        _errorMessage.value = null
        _lastModelUsed.value = ""
        _activeThreadId.value = null
        messagesJob?.cancel()
        _messages.value = emptyList()
    }

    fun selectThread(threadId: Long) {
        _activeThreadId.value = threadId
        _errorMessage.value = null
        observeThreadMessages(threadId)
    }

    fun deleteThread(threadId: Long) {
        viewModelScope.launch {
            chatDao.deleteThread(threadId)
            if (_activeThreadId.value == threadId) {
                startNewChat()
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun sendMessage(
        text: String,
        screenContextLabel: String?,
        screenContextText: String?,
        preferredLanguage: AppLanguage
    ) {
        val clean = text.trim().take(4000)
        if (clean.isBlank() || _isSending.value) return
        val provider = aiProvider ?: return

        if (!MediaHelper.isNetworkAvailable(getApplication())) {
            _errorMessage.value = "You appear to be offline. Connect to the internet to chat with AI."
            return
        }

        _errorMessage.value = null
        _isSending.value = true
        _streamingText.value = ""

        sendJob = viewModelScope.launch {
            try {
                val now = System.currentTimeMillis()
                val threadId = _activeThreadId.value ?: run {
                    val title = clean.take(36).let { if (clean.length > 36) "$it…" else it }
                    val newId = chatDao.insertThread(
                        ChatThreadEntity(title = title, createdAtMs = now, updatedAtMs = now)
                    )
                    _activeThreadId.value = newId
                    observeThreadMessages(newId)
                    newId
                }

                val priorHistory = chatDao.getMessagesForThread(threadId).map { it.toDomain() }
                val attachCtx = _shareContextEnabled.value && !screenContextText.isNullOrBlank()

                chatDao.insertMessage(
                    ChatMessageEntity(
                        threadId = threadId,
                        isUser = true,
                        text = clean,
                        createdAtMs = now,
                        sharedContextLabel = if (attachCtx) screenContextLabel else null
                    )
                )
                chatDao.touchThread(threadId, now)

                var finalReply = ""
                var proposedChange: PendingFieldChange? = null
                var replyModelUsed = ""

                provider.streamChatReply(
                    history = priorHistory,
                    userMessage = clean,
                    screenContext = if (attachCtx) screenContextText else null,
                    preferredLanguage = preferredLanguage
                ).collect { chunk ->
                    when (chunk) {
                        is ChatStreamChunk.TextDelta -> _streamingText.value = chunk.text
                        is ChatStreamChunk.Complete -> {
                            finalReply = chunk.cleanText
                            proposedChange = chunk.proposedChange
                            if (chunk.modelUsed.isNotBlank()) {
                                replyModelUsed = chunk.modelUsed
                                _lastModelUsed.value = chunk.modelUsed
                            }
                        }
                    }
                }

                if (finalReply.isNotBlank()) {
                    val replyTime = System.currentTimeMillis()
                    chatDao.insertMessage(
                        ChatMessageEntity(
                            threadId = threadId,
                            isUser = false,
                            text = finalReply,
                            createdAtMs = replyTime,
                            pendingChangeField = proposedChange?.field?.key,
                            pendingChangeValue = proposedChange?.newValue,
                            pendingChangeReason = proposedChange?.reason,
                            modelUsed = replyModelUsed
                        )
                    )
                    chatDao.touchThread(threadId, replyTime)
                }

                _streamingText.value = null
                _isSending.value = false
            } catch (e: CancellationException) {
                _streamingText.value = null
                _isSending.value = false
                throw e
            } catch (e: AiQuotaException) {
                _streamingText.value = null
                _isSending.value = false
                _errorMessage.value = e.message
            } catch (e: Exception) {
                Log.e(TAG, "Chat message failed", e)
                _streamingText.value = null
                _isSending.value = false
                _errorMessage.value = e.localizedMessage ?: "Failed to get AI reply."
            }
        }
    }

    fun markChangeApplied(messageId: Long) {
        viewModelScope.launch {
            chatDao.updateMessageChangeStatus(messageId, applied = true, dismissed = false)
        }
    }

    fun markChangeDismissed(messageId: Long) {
        viewModelScope.launch {
            chatDao.updateMessageChangeStatus(messageId, applied = false, dismissed = true)
        }
    }

    private fun observeThreadMessages(threadId: Long) {
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            chatDao.observeMessagesForThread(threadId).collect { list ->
                _messages.value = list.map { it.toDomain() }
            }
        }
    }

    private fun ChatMessageEntity.toDomain(): ChatMessageItem {
        val pending = if (!pendingChangeField.isNullOrBlank() && !pendingChangeValue.isNullOrBlank()) {
            val field = EditableField.fromKey(pendingChangeField)
            if (field != null) {
                PendingFieldChange(
                    field = field,
                    newValue = pendingChangeValue,
                    reason = pendingChangeReason.orEmpty()
                )
            } else {
                null
            }
        } else {
            null
        }
        return ChatMessageItem(
            id = id,
            threadId = threadId,
            isUser = isUser,
            text = text,
            createdAtMs = createdAtMs,
            sharedContextLabel = sharedContextLabel,
            pendingChange = pending,
            changeApplied = changeApplied,
            changeDismissed = changeDismissed
        )
    }
}
