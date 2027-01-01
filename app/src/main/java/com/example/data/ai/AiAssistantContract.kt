package com.example.data.ai

import com.example.core.PreparedMediaPayload
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessageItem
import com.example.data.model.GeneratedPostBundle
import com.example.data.model.PendingFieldChange
import com.example.data.model.PlatformPostContent
import com.example.data.model.RuleIssue
import com.example.data.model.RulesCheckResult
import com.example.data.model.SocialPlatform
import kotlinx.coroutines.flow.Flow

/**
 * Modular contract so either the built-in Firebase AI Logic provider OR a future standalone
 * AI companion app connector can power generation, rules checks, and assistant chat.
 */
interface SocialAiProvider {
    val providerId: String
    val displayName: String

    suspend fun generatePostBundle(
        media: PreparedMediaPayload?,
        mediaUriString: String?,
        primaryPlatform: SocialPlatform,
        targetPlatforms: List<SocialPlatform> = SocialPlatform.entries,
        language: AppLanguage,
        idea: String,
        variantNumber: Int,
        onStage: (String, Float) -> Unit
    ): GeneratedPostBundle

    suspend fun checkRules(
        post: PlatformPostContent,
        language: AppLanguage,
        userIdea: String,
        media: PreparedMediaPayload?
    ): RulesCheckResult

    suspend fun fixIssuesWithAi(
        post: PlatformPostContent,
        language: AppLanguage,
        issuesToFix: List<RuleIssue>
    ): PlatformPostContent

    fun streamChatReply(
        history: List<ChatMessageItem>,
        userMessage: String,
        screenContext: String?,
        preferredLanguage: AppLanguage
    ): Flow<ChatStreamChunk>
}

sealed interface ChatStreamChunk {
    data class TextDelta(val text: String) : ChatStreamChunk
    data class Complete(
        val cleanText: String,
        val proposedChange: PendingFieldChange?,
        val modelUsed: String = ""
    ) : ChatStreamChunk
}

data class AiQuotaException(
    override val message: String
) : Exception(message)

/**
 * Future modular bridge metadata for connecting an external AI companion app over Android IPC/Intents.
 */
data class ExternalConnectorDescriptor(
    val id: String,
    val title: String,
    val statusLabel: String,
    val isAvailable: Boolean = false
)

object ExternalAiConnectorRegistry {
    val plannedConnector = ExternalConnectorDescriptor(
        id = "external_companion_v1",
        title = "Connect AI app (coming later)",
        statusLabel = "Free-tier Gemini active (no 3rd-party key embedded)",
        isAvailable = false
    )
}
