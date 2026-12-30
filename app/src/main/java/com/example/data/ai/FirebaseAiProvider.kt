package com.example.data.ai

import android.util.Log
import com.example.core.PreparedMediaPayload
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessageItem
import com.example.data.model.EditableField
import com.example.data.model.GeneratedPostBundle
import com.example.data.model.PendingFieldChange
import com.example.data.model.PlatformPostContent
import com.example.data.model.RuleIssue
import com.example.data.model.RuleStatus
import com.example.data.model.RulesCheckResult
import com.example.data.model.SocialPlatform
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "FirebaseAiProvider"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

private val CHANGE_TAG_REGEX = Regex(
    """<<<PROPOSE_CHANGE:([^|\n]+)\|([^|\n]+)\|([^>\n]+)>>>""",
    RegexOption.DOT_MATCHES_ALL
)

class FirebaseAiProvider : SocialAiProvider {
    override val providerId: String = "firebase_ai_logic"
    override val displayName: String = "Firebase AI Logic (Gemini)"

    private val platformPostSchema = Schema.obj(
        properties = mapOf(
            "platform" to Schema.string(description = "One of tiktok, youtube, instagram, facebook, whatsapp_status"),
            "hook" to Schema.string(description = "Attention-grabbing opening line for the first 3 seconds"),
            "script" to Schema.string(description = "Concise spoken/visual script tailored for the platform"),
            "titleOrCaption" to Schema.string(description = "Title and/or caption ready to post"),
            "hashtags" to Schema.array(items = Schema.string(), description = "Relevant hashtags without fluff"),
            "songMood" to Schema.string(description = "Audio mood only, e.g. upbeat lo-fi or calm acoustic"),
            "musicSearchWords" to Schema.array(
                items = Schema.string(),
                description = "Generic search keywords to use in the platform music library. Never invent real song titles or artists."
            )
        )
    )

    private val bundleSchema = Schema.obj(
        properties = mapOf(
            "posts" to Schema.array(
                items = platformPostSchema,
                description = "Generated posts for all 5 platforms: tiktok, youtube, instagram, facebook, whatsapp_status"
            )
        )
    )

    private val rulesSchema = Schema.obj(
        properties = mapOf(
            "status" to Schema.enumeration(
                values = listOf("looks_ok", "risky", "do_not_upload"),
                description = "Overall safety estimate"
            ),
            "summary" to Schema.string(description = "Short plain-language explanation of the estimate"),
            "issues" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "timestamp" to Schema.string(description = "e.g. 0:00-0:03, Caption, Hashtags, or Visual Frame 2"),
                        "reason" to Schema.string(description = "Clear reason why this may be flagged"),
                        "relatedRule" to Schema.string(description = "Platform guideline category, e.g. Misleading claims, Copyright audio, Spam tags"),
                        "suggestedFix" to Schema.string(description = "Concrete rewrite or edit to reduce risk"),
                        "severity" to Schema.enumeration(values = listOf("low", "medium", "high"))
                    )
                )
            )
        )
    )

    private val fixSchema = Schema.obj(
        properties = mapOf(
            "hook" to Schema.string(),
            "script" to Schema.string(),
            "titleOrCaption" to Schema.string(),
            "hashtags" to Schema.array(items = Schema.string()),
            "songMood" to Schema.string(),
            "musicSearchWords" to Schema.array(items = Schema.string())
        )
    )

    private val studioSystemInstruction = content("system") {
        text(
            """
            You are Social Post Maker AI, a careful and honest creator studio assistant.
            Strict rules:
            1. NEVER invent, guess, or fabricate trending song titles, artist names, or audio tracks. Only describe song mood and provide generic search keywords for the platform's own music library.
            2. NEVER promise virality, guaranteed views, monetization, or algorithmic success.
            3. Follow the requested language strictly:
               - English: natural clear English.
               - Urdu: proper Urdu script (اردو) suitable for RTL display.
               - Roman Urdu: natural conversational Urdu written in English letters (Latin script).
            4. Respect platform style: TikTok punchy, YouTube searchable, Instagram clean/visual, Facebook conversational, WhatsApp Status brief and personal.
            """.trimIndent()
        )
    }

    private val chatSystemInstruction = content("system") {
        text(
            """
            You are the helpful floating AI assistant inside Social Post Maker AI.
            Give concise, honest, actionable social media advice in plain language.
            Never invent trending song titles or promise virality.
            If the user explicitly asks to edit or update one of the app's fields (such as idea, language, hook, script, caption, or hashtags), include at the VERY END of your reply one line formatted exactly as:
            <<<PROPOSE_CHANGE:field|new_value|short_reason>>>
            Where field is one of: idea, language, hook, script, caption, hashtags.
            Do NOT put newlines inside new_value or short_reason; replace internal newlines with spaces. Only emit this tag when proposing a direct change the user should confirm before applying.
            """.trimIndent()
        )
    }

    private fun createStructuredModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
        systemInstruction = studioSystemInstruction
    )

    private val primaryBundleModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, bundleSchema, 8192)
    }
    private val fallbackBundleModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, bundleSchema, 8192)
    }

    private val primaryRulesModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, rulesSchema, 4096)
    }
    private val fallbackRulesModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, rulesSchema, 4096)
    }

    private val primaryFixModel by lazy {
        createStructuredModel(PRIMARY_MODEL, ThinkingLevel.LOW, fixSchema, 4096)
    }
    private val fallbackFixModel by lazy {
        createStructuredModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, fixSchema, 4096)
    }

    private val primaryChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            },
            systemInstruction = chatSystemInstruction
        )
    }
    private val fallbackChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            },
            systemInstruction = chatSystemInstruction
        )
    }

    override suspend fun generatePostBundle(
        media: PreparedMediaPayload?,
        mediaUriString: String?,
        primaryPlatform: SocialPlatform,
        language: AppLanguage,
        idea: String,
        variantNumber: Int,
        onStage: (String, Float) -> Unit
    ): GeneratedPostBundle {
        onStage("Preparing content for AI...", 0.2f)

        val languageInstruction = when (language) {
            AppLanguage.ENGLISH -> "English"
            AppLanguage.URDU -> "Urdu script (اردو, right-to-left)"
            AppLanguage.ROMAN_URDU -> "Roman Urdu (Urdu written in Latin/English letters)"
        }

        val mediaSummary = when {
            media == null -> "No media file attached. Generate from the idea text."
            media.isVideo -> "Video file (${media.displayName}), duration ~${media.durationMs / 1000}s. ${media.frames.size} keyframe image(s) attached."
            else -> "Photo file (${media.displayName}) attached."
        }

        val variationHint = if (variantNumber > 1) {
            "This is version #$variantNumber. Offer a fresh angle, new hook style, and distinct phrasing compared to earlier drafts."
        } else {
            "Create a strong first draft with clear pacing."
        }

        val promptContent = content {
            media?.frames?.forEach { bmp -> image(bmp) }
            text(
                """
                Create social media post packages for ALL FIVE platforms:
                tiktok, youtube, instagram, facebook, whatsapp_status.
                Focus extra polish on primary platform: ${primaryPlatform.id}.
                Language: $languageInstruction.
                Media info: $mediaSummary
                User idea: ${idea.ifBlank { "Infer a helpful, honest creator angle from the attached media." }}
                $variationHint

                Remember:
                - Include 4-8 concise hashtags per platform (fewer for WhatsApp Status, e.g., 0-3).
                - For songMood and musicSearchWords, give ONLY mood descriptions and generic library search terms (no invented song titles or artist names).
                - Never promise virality or guaranteed views.
                """.trimIndent()
            )
        }

        onStage("Generating platform drafts...", 0.48f)

        val rawJson = try {
            runWithFallback(primaryBundleModel, fallbackBundleModel) { model ->
                val sb = StringBuilder()
                var progress = 0.48f
                model.generateContentStream(promptContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        sb.append(delta)
                        progress = (progress + 0.03f).coerceAtMost(0.88f)
                        onStage("Writing hooks, scripts & captions...", progress)
                    }
                }
                sb.toString()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw mapFriendlyException(e)
        }

        if (rawJson.isBlank()) {
            error("The AI returned an empty response. Please try again.")
        }

        onStage("Finalizing all 5 platforms...", 0.94f)
        val parsedMap = parseBundleJson(rawJson)

        return GeneratedPostBundle(
            createdAtMs = System.currentTimeMillis(),
            primaryPlatform = primaryPlatform,
            language = language,
            userIdea = idea.trim(),
            mediaUriString = mediaUriString,
            mediaDisplayName = media?.displayName,
            isVideo = media?.isVideo ?: false,
            variantNumber = variantNumber,
            postsByPlatform = parsedMap
        )
    }

    override suspend fun checkRules(
        post: PlatformPostContent,
        language: AppLanguage,
        userIdea: String,
        media: PreparedMediaPayload?
    ): RulesCheckResult {
        val promptContent = content {
            media?.frames?.take(2)?.forEach { bmp -> image(bmp) }
            text(
                """
                Review this ${post.platform.displayName} post draft for potential platform guideline or community policy risks.
                Language of post: ${language.displayName}.
                Note: This is an estimate to help the creator avoid accidental policy problems, not legal advice.

                Original idea: $userIdea
                Hook: ${post.hook}
                Script: ${post.script}
                Title/Caption: ${post.titleOrCaption}
                Hashtags: ${post.hashtags.joinToString(" ")}
                Music mood: ${post.songMood}

                Return:
                - status: looks_ok, risky, or do_not_upload
                - summary: brief plain-language summary
                - issues: list of any concrete concerns (can be empty if looks_ok), each with timestamp (e.g. "0:00–0:03", "Caption", "Hashtags", "Visual Frame 1"), reason, relatedRule, suggestedFix, and severity (low/medium/high).
                """.trimIndent()
            )
        }

        val rawJson = try {
            runWithFallback(primaryRulesModel, fallbackRulesModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw mapFriendlyException(e)
        }

        val root = JSONObject(rawJson)
        val issuesArr = root.optJSONArray("issues") ?: JSONArray()
        val issues = (0 until issuesArr.length()).mapNotNull { i ->
            val obj = issuesArr.optJSONObject(i) ?: return@mapNotNull null
            RuleIssue(
                id = "issue_${i}_${System.currentTimeMillis()}",
                timestamp = obj.optString("timestamp", "General"),
                reason = obj.optString("reason", ""),
                relatedRule = obj.optString("relatedRule", "Community Guidelines"),
                suggestedFix = obj.optString("suggestedFix", ""),
                severity = obj.optString("severity", "medium")
            )
        }

        return RulesCheckResult(
            status = RuleStatus.fromId(root.optString("status", "risky")),
            summary = root.optString("summary", "Estimate completed."),
            issues = issues,
            disclaimer = "This is an AI estimate based on general platform rules, not a guarantee."
        )
    }

    override suspend fun fixIssuesWithAi(
        post: PlatformPostContent,
        language: AppLanguage,
        issuesToFix: List<RuleIssue>
    ): PlatformPostContent {
        val issuesText = issuesToFix.joinToString("\n") {
            "- [${it.timestamp}] ${it.reason} (Rule: ${it.relatedRule}) -> Fix: ${it.suggestedFix}"
        }

        val prompt = """
            Revise this ${post.platform.displayName} post so it resolves the guideline concerns below while keeping the creator's core message.
            Keep output language as ${language.displayName}.
            Never invent trending song titles or promise virality.

            Current Hook: ${post.hook}
            Current Script: ${post.script}
            Current Title/Caption: ${post.titleOrCaption}
            Current Hashtags: ${post.hashtags.joinToString(" ")}
            Current Song Mood: ${post.songMood}
            Current Music Search Words: ${post.musicSearchWords.joinToString(", ")}

            Concerns to fix:
            $issuesText
        """.trimIndent()

        val rawJson = try {
            runWithFallback(primaryFixModel, fallbackFixModel) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw mapFriendlyException(e)
        }

        val obj = JSONObject(rawJson)
        return post.copy(
            hook = obj.optString("hook", post.hook),
            script = obj.optString("script", post.script),
            titleOrCaption = obj.optString("titleOrCaption", post.titleOrCaption),
            hashtags = obj.optJSONArray("hashtags").toCleanList().ifEmpty { post.hashtags },
            songMood = obj.optString("songMood", post.songMood),
            musicSearchWords = obj.optJSONArray("musicSearchWords").toCleanList()
                .ifEmpty { post.musicSearchWords }
        )
    }

    override fun streamChatReply(
        history: List<ChatMessageItem>,
        userMessage: String,
        screenContext: String?,
        preferredLanguage: AppLanguage
    ): Flow<ChatStreamChunk> = flow {
        val chatHistory: List<Content> = history.takeLast(14).map { msg ->
            content(if (msg.isUser) "user" else "model") {
                text(msg.text)
            }
        }

        val fullPrompt = buildString {
            if (!screenContext.isNullOrBlank()) {
                appendLine("[Shared current screen context]")
                appendLine(screenContext)
                appendLine("[End screen context]")
                appendLine()
            }
            appendLine("(Preferred reply language if user doesn't specify otherwise: ${preferredLanguage.displayName})")
            append(userMessage)
        }

        val rawText = try {
            runWithFallback(primaryChatModel, fallbackChatModel) { model ->
                val chat = model.startChat(history = chatHistory)
                val sb = StringBuilder()
                chat.sendMessageStream(fullPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        sb.append(delta)
                        val display = sb.toString().substringBefore("<<<PROPOSE_CHANGE:")
                        emit(ChatStreamChunk.TextDelta(display))
                    }
                }
                sb.toString()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw mapFriendlyException(e)
        }

        val match = CHANGE_TAG_REGEX.find(rawText)
        val proposedChange = if (match != null) {
            val field = EditableField.fromKey(match.groupValues[1])
            val newValue = match.groupValues[2].trim()
            val reason = match.groupValues[3].trim()
            if (field != null && newValue.isNotBlank()) {
                PendingFieldChange(field = field, newValue = newValue, reason = reason)
            } else {
                null
            }
        } else {
            null
        }

        val cleanText = rawText.replace(CHANGE_TAG_REGEX, "").trim()
        emit(ChatStreamChunk.Complete(cleanText = cleanText, proposedChange = proposedChange))
    }

    private fun parseBundleJson(rawJson: String): Map<SocialPlatform, PlatformPostContent> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("posts") ?: JSONArray()
        val parsed = linkedMapOf<SocialPlatform, PlatformPostContent>()

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val platform = SocialPlatform.fromId(obj.optString("platform", "tiktok"))
            parsed[platform] = PlatformPostContent(
                platform = platform,
                hook = obj.optString("hook", ""),
                script = obj.optString("script", ""),
                titleOrCaption = obj.optString("titleOrCaption", ""),
                hashtags = obj.optJSONArray("hashtags").toCleanList(),
                songMood = obj.optString("songMood", ""),
                musicSearchWords = obj.optJSONArray("musicSearchWords").toCleanList()
            )
        }

        // Ensure all 5 tabs always have entries
        val fallbackContent = parsed.values.firstOrNull()
        SocialPlatform.entries.forEach { platform ->
            if (platform !in parsed && fallbackContent != null) {
                parsed[platform] = fallbackContent.copy(platform = platform)
            }
        }
        return parsed
    }

    private fun JSONArray?.toCleanList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { i ->
            optString(i)?.trim()?.takeIf { it.isNotBlank() }
        }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model $PRIMARY_MODEL timed out; falling back to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model $PRIMARY_MODEL transient error; falling back to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun mapFriendlyException(e: Exception): Exception {
        Log.e(TAG, "Firebase AI call failed", e)
        val msg = e.message.orEmpty().lowercase()
        return when {
            e is QuotaExceededException ||
                "quota" in msg ||
                "resource_exhausted" in msg ||
                "rate limit" in msg ||
                "429" in msg -> AiQuotaException(
                "You've reached the free Gemini limit for now. Wait a minute and try again — your draft is safe."
            )
            e is TimeoutCancellationException || e is RequestTimeoutException -> Exception(
                "The AI took too long to respond. Please check your connection and try again."
            )
            "app check" in msg || "403" in msg -> Exception(
                "App Check verification failed. Make sure this build is registered with Firebase App Check."
            )
            else -> Exception(e.localizedMessage ?: "Something went wrong while contacting Gemini AI.")
        }
    }
}
