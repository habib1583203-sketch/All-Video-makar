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
import com.example.data.model.RulesCheckResult
import com.example.data.model.SocialPlatform
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.UnknownServiceException

private const val TAG = "FirebaseAiProvider"

private data class FreeModelSpec(
    val modelName: String,
    val thinkingLevel: ThinkingLevel,
    val timeoutMs: Long
)

// Verified free-tier Spark-plan Gemini Developer API models (no Cloud Billing required), ordered best first.
internal val FREE_TIER_MODEL_NAMES: List<String> = listOf(
    "gemini-4-hydrogen",
    "gemini-3.8-flash",
    "gemini-3.5-flash-lite"
)

private val FREE_MODEL_CHAIN: List<FreeModelSpec> = listOf(
    FreeModelSpec(modelName = "gemini-4-hydrogen", thinkingLevel = ThinkingLevel.LOW, timeoutMs = 11_000L),
    FreeModelSpec(modelName = "gemini-3.8-flash", thinkingLevel = ThinkingLevel.LOW, timeoutMs = 11_000L),
    FreeModelSpec(modelName = "gemini-3.5-flash-lite", thinkingLevel = ThinkingLevel.MINIMAL, timeoutMs = 15_000L)
)

private const val MAX_CHAT_HISTORY_MESSAGES = 24
private const val MAX_INPUT_TEXT_CHARS = 4000
private const val TRANSIENT_RETRY_DELAY_MS = 350L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val QUOTA_PHRASES = listOf("quota", "resource_exhausted", "resource exhausted", "rate limit", "too many requests")
private class EmptyAiResponseException(message: String) : IllegalStateException(message)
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

class FirebaseAiProvider(
    private val modelOrderProvider: () -> List<String> = { FREE_TIER_MODEL_NAMES },
    private val onTelemetry: (
        operation: String,
        modelUsed: String,
        fallbackCount: Int,
        inputChars: Int,
        outputChars: Int,
        latencyMs: Long
    ) -> Unit = { _, _, _, _, _, _ -> }
) : SocialAiProvider {
    override val providerId: String = "firebase_ai_logic"
    override val displayName: String = "Firebase AI Logic (Gemini)"

    private val studioSystemInstruction = content("system") {
        text(
            """
            You are Social Post Maker AI, a careful, grounded creator studio assistant.
            Strict rules:
            1. Write like a real, thoughtful human creator — conversational, specific, and clear. Never use robotic AI clichés ("unleash", "elevate", "game-changer", "dive in", "unlock the secret", "you won't believe").
            2. When photos or video frames are attached, inspect them carefully and base hooks, scripts, captions, and hashtags on what is actually visible (subject, setting, lighting, movement, on-screen text). Never invent details that aren't shown.
            3. NEVER invent, guess, or fabricate trending song titles, artist names, or audio tracks. Only describe song mood and provide generic search keywords for the platform's own music library.
            4. NEVER promise virality, guaranteed views, monetization, or algorithmic success.
            5. Follow the requested language strictly:
               - English: natural everyday English.
               - Urdu: proper Urdu script (اردو) suitable for RTL display.
               - Roman Urdu: natural conversational Urdu written in English letters (Latin script).
            6. Adapt structure & tone sharply per platform:
               - TikTok: punchy spoken opening, fast visual beat, casual caption, 4-6 focused tags.
               - YouTube: searchable keyword-forward title + short 2-line human description, 3-5 topic tags.
               - Instagram: scannable caption with clean line breaks and visual framing, 5-8 niche tags.
               - Facebook: warm, story-driven caption that invites natural comments, 2-4 light tags.
               - WhatsApp Status: brief, personal 1-2 sentence update, 0-2 light tags.
            """.trimIndent()
        )
    }

    private val chatSystemInstruction = content("system") {
        text(
            """
            You are the helpful AI assistant inside Social Post Maker AI.
            Remember earlier turns in the conversation and build naturally on them.
            Give concise, honest, human-sounding social media advice in plain language.
            Never invent trending song titles or promise virality.
            If the user explicitly asks to edit or update one of the app's fields (such as idea, language, hook, script, caption, or hashtags), include at the VERY END of your reply one line formatted exactly as:
            <<<PROPOSE_CHANGE:field|new_value|short_reason>>>
            Where field is one of: idea, language, hook, script, caption, hashtags.
            Do NOT put newlines inside new_value or short_reason; replace internal newlines with spaces. Only emit this tag when proposing a direct change the user should confirm before applying.
            """.trimIndent()
        )
    }

    // Explicitly target the Gemini Developer API backend (no API key stored in code; auth via Firebase AI Logic + App Check).
    private val aiBackend by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
    }

    private fun createStructuredModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int
    ): GenerativeModel = aiBackend.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
        systemInstruction = studioSystemInstruction
    )

    private val bundleModelChain by lazy {
        FREE_MODEL_CHAIN.map { spec ->
            spec to createStructuredModel(
                spec.modelName,
                spec.thinkingLevel,
                StructuredAiSchemas.bundleSchema,
                8192
            )
        }
    }

    private val rulesModelChain by lazy {
        FREE_MODEL_CHAIN.map { spec ->
            spec to createStructuredModel(
                spec.modelName,
                spec.thinkingLevel,
                StructuredAiSchemas.rulesSchema,
                4096
            )
        }
    }

    private val fixModelChain by lazy {
        FREE_MODEL_CHAIN.map { spec ->
            spec to createStructuredModel(
                spec.modelName,
                spec.thinkingLevel,
                StructuredAiSchemas.fixSchema,
                4096
            )
        }
    }

    private val chatModelChain by lazy {
        FREE_MODEL_CHAIN.map { spec ->
            spec to aiBackend.generativeModel(
                modelName = spec.modelName,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = spec.thinkingLevel }
                },
                systemInstruction = chatSystemInstruction
            )
        }
    }

    override suspend fun generatePostBundle(
        media: PreparedMediaPayload?,
        mediaUriString: String?,
        primaryPlatform: SocialPlatform,
        targetPlatforms: List<SocialPlatform>,
        language: AppLanguage,
        idea: String,
        variantNumber: Int,
        onStage: (String, Float) -> Unit
    ): GeneratedPostBundle {
        val requestedPlatforms = targetPlatforms
            .distinct()
            .sortedBy { it.ordinal }
            .ifEmpty { listOf(primaryPlatform) }
        val platformIdsCsv = requestedPlatforms.joinToString(", ") { it.id }
        val count = requestedPlatforms.size

        onStage(
            if (count == 1) "Preparing ${requestedPlatforms.first().displayName} draft..."
            else "Preparing $count platforms simultaneously...",
            0.2f
        )

        val languageInstruction = when (language) {
            AppLanguage.ENGLISH -> "English"
            AppLanguage.URDU -> "Urdu script (اردو, right-to-left)"
            AppLanguage.ROMAN_URDU -> "Roman Urdu (Urdu written in Latin/English letters)"
        }

        val mediaSummary = when {
            media == null -> "No media file attached. Generate a video-ready post from the idea text."
            media.isVideo -> "Video file (${media.displayName}), duration ~${media.durationMs / 1000}s. ${media.frames.size} keyframe image(s) attached."
            else -> "Photo file (${media.displayName}) attached — build BOTH photo-friendly caption AND video/Reel/Shorts script (motion zoom, on-screen text timing, and voiceover beat cues so it can also be posted as a video)."
        }

        val variationHint = if (variantNumber > 1) {
            "This is version #$variantNumber. Offer a fresh angle, new hook style, and distinct phrasing compared to earlier drafts."
        } else {
            "Create a strong, fast, high-clarity first draft."
        }

        val boundedIdea = idea.trim().take(MAX_INPUT_TEXT_CHARS)
        val promptText = """
                Create tailored social media post packages simultaneously for EXACTLY these $count platform(s):
                $platformIdsCsv.
                Use each exact platform id string in the "platform" field of the JSON array.
                Do not skip any requested platform and do not include platforms outside this list.
                Focus extra polish on primary platform: ${primaryPlatform.id}.
                Language: $languageInstruction.
                Media info: $mediaSummary
                User idea: ${boundedIdea.ifBlank { "Analyze the attached media closely and suggest an honest, relatable creator video/post angle." }}
                $variationHint

                Quality requirements:
                - Fill "visualSummary" with a grounded 1-2 sentence description of what is visible in the photo/video frames (empty string if no media).
                - Provide EXACTLY 3 distinct, natural opening lines in "hookOptions" per platform: (1) relatable question, (2) bold direct takeaway, (3) specific story/moment from the media. Set "hook" to the strongest option.
                - Always write a concise, video-ready "script" (timed 0:00–0:03 / 0:03–0:10 / 0:10–0:15 visual + spoken beats, even if the user only uploaded a photo so they can turn it into a Reel/Short/TikTok video).
                - Make each platform's caption and hashtag count distinct and native to that platform (never copy-paste the same caption across platforms).
                - Sound like a real human creator — no AI buzzwords or clickbait.
                - For songMood and musicSearchWords, give ONLY mood descriptions and generic library search terms (no invented song titles or artist names).
                - Never promise virality or guaranteed views.
                """.trimIndent()
        val promptContent = content {
            media?.frames?.forEach { bmp -> image(bmp) }
            text(promptText)
        }

        onStage(
            if (count == 1) "Generating ${requestedPlatforms.first().displayName} draft..."
            else "Generating $count platform drafts together...",
            0.48f
        )

        val startTime = System.currentTimeMillis()
        var fallbackSwitches = 0
        val (usedModelName, rawJson) = try {
            runWithFallbackChain(
                chain = orderedChain(bundleModelChain),
                onSwitchModel = { fallbackName ->
                    fallbackSwitches++
                    onStage("Rate limit hit — switching to $fallbackName...", 0.52f)
                }
            ) { model ->
                val sb = StringBuilder()
                var progress = 0.48f
                model.generateContentStream(promptContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        sb.append(delta)
                        progress = (progress + 0.03f).coerceAtMost(0.88f)
                        onStage(
                            if (count == 1) "Writing 3 hooks, script & caption..."
                            else "Writing hooks & captions for $count platforms...",
                            progress
                        )
                    }
                }
                sb.toString().also {
                    if (it.isBlank()) throw EmptyAiResponseException("Empty AI response received.")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw mapFriendlyException(e)
        }
        onTelemetry(
            "generatePostBundle",
            usedModelName,
            fallbackSwitches,
            promptText.length,
            rawJson.length,
            System.currentTimeMillis() - startTime
        )

        if (rawJson.isBlank()) {
            error("The AI returned an empty response. Please try again.")
        }

        onStage(
            if (count == 1) "Finalizing draft..." else "Finalizing all $count platforms...",
            0.94f
        )
        val parsedMap = try {
            val initialMap = parseBundleJson(rawJson)
            val missingPlatforms = requestedPlatforms.filter { it !in initialMap }
            if (missingPlatforms.isNotEmpty()) {
                val missingIdsCsv = missingPlatforms.joinToString(", ") { it.id }
                onStage("Completing ${missingPlatforms.size} remaining platform(s)...", 0.96f)
                val retryPrompt = content {
                    media?.frames?.forEach { bmp -> image(bmp) }
                    text(
                        """
                        Generate tailored social media post packages for EXACTLY these missing platform(s):
                        $missingIdsCsv.
                        Use each exact platform id string in the "platform" field of the JSON array.
                        Include 3 distinct hookOptions per platform, natural human wording, and platform-specific captions & hashtags.
                        Language: $languageInstruction.
                        Media info: $mediaSummary
                        User idea: ${idea.ifBlank { "Analyze the attached media closely and suggest an honest, relatable creator angle." }}
                        $variationHint
                        Remember: no invented trending song titles and no promises of virality.
                        """.trimIndent()
                    )
                }
                val retryRaw = try {
                    runWithFallbackChain(chain = orderedChain(bundleModelChain)) { model ->
                        val sb = StringBuilder()
                        model.generateContentStream(retryPrompt).collect { chunk ->
                            sb.append(chunk.text.orEmpty())
                        }
                        sb.toString().also {
                            if (it.isBlank()) throw EmptyAiResponseException("Empty retry AI response.")
                        }
                    }.second
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    ""
                }
                if (retryRaw.isNotBlank()) {
                    initialMap.putAll(parseBundleJson(retryRaw))
                }
            }

            val orderedResult = linkedMapOf<SocialPlatform, PlatformPostContent>()
            requestedPlatforms.forEach { platform ->
                initialMap[platform]?.let { orderedResult[platform] = it }
            }
            if (orderedResult.isEmpty()) {
                error("The AI did not return any post drafts for the selected platforms. Please try again.")
            }
            val stillMissing = requestedPlatforms.filter { it !in orderedResult }
            if (stillMissing.isNotEmpty()) {
                val missingNames = stillMissing.joinToString(", ") { it.displayName }
                error("Missing drafts for: $missingNames. Please try generating again.")
            }
            orderedResult
        } catch (e: JSONException) {
            throw mapFriendlyException(e)
        }

        return GeneratedPostBundle(
            createdAtMs = System.currentTimeMillis(),
            primaryPlatform = if (primaryPlatform in requestedPlatforms) primaryPlatform else requestedPlatforms.first(),
            language = language,
            userIdea = idea.trim(),
            mediaUriString = mediaUriString,
            mediaDisplayName = media?.displayName,
            isVideo = media?.isVideo ?: false,
            variantNumber = variantNumber,
            postsByPlatform = parsedMap,
            modelUsed = usedModelName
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
                Music search terms: ${post.musicSearchWords.joinToString(", ")}

                Return:
                - status: looks_ok, risky, or do_not_upload
                - summary: brief plain-language summary
                - issues: list of any concrete concerns (can be empty if looks_ok), each with timestamp (e.g. "0:00–0:03", "Caption", "Hashtags", "Visual Frame 1"), reason, relatedRule, suggestedFix, and severity (low/medium/high).
                """.trimIndent()
            )
        }

        val rulesStartMs = System.currentTimeMillis()
        var rulesFallbacks = 0
        val (rulesModelUsed, rawJson) = try {
            runWithFallbackChain(
                chain = orderedChain(rulesModelChain),
                onSwitchModel = { rulesFallbacks++ }
            ) { model ->
                val sb = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString().also {
                    if (it.isBlank()) throw EmptyAiResponseException("Empty AI rules response.")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw mapFriendlyException(e)
        }
        onTelemetry(
            "checkRules",
            rulesModelUsed,
            rulesFallbacks,
            post.script.length + post.titleOrCaption.length,
            rawJson.length,
            System.currentTimeMillis() - rulesStartMs
        )

        return try {
            StructuredAiResponseParser.parseRulesCheckJson(rawJson)
        } catch (e: JSONException) {
            throw mapFriendlyException(e)
        }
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
            Provide up to 3 policy-safe opening hooks in hookOptions matching the revised hook.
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

        val fixStartMs = System.currentTimeMillis()
        var fixFallbacks = 0
        val (fixModelUsed, rawJson) = try {
            runWithFallbackChain(
                chain = orderedChain(fixModelChain),
                onSwitchModel = { fixFallbacks++ }
            ) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString().also {
                    if (it.isBlank()) throw EmptyAiResponseException("Empty AI fix response.")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw mapFriendlyException(e)
        }
        onTelemetry(
            "fixIssuesWithAi",
            fixModelUsed,
            fixFallbacks,
            prompt.length,
            rawJson.length,
            System.currentTimeMillis() - fixStartMs
        )

        return try {
            StructuredAiResponseParser.parseFixedPostJson(rawJson, post)
        } catch (e: JSONException) {
            throw mapFriendlyException(e)
        }
    }

    override fun streamChatReply(
        history: List<ChatMessageItem>,
        userMessage: String,
        screenContext: String?,
        preferredLanguage: AppLanguage
    ): Flow<ChatStreamChunk> = flow {
        val chatHistory: List<Content> = buildSanitizedChatHistory(history, MAX_CHAT_HISTORY_MESSAGES)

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

        val startMs = System.currentTimeMillis()
        var fallbackSwitches = 0
        val boundedPrompt = fullPrompt.take(MAX_INPUT_TEXT_CHARS + 1500)
        val (usedModel, rawText) = try {
            runWithFallbackChain(
                chain = orderedChain(chatModelChain),
                onSwitchModel = { fallbackSwitches++ }
            ) { model ->
                val chat = model.startChat(history = chatHistory)
                val sb = StringBuilder()
                chat.sendMessageStream(boundedPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        sb.append(delta)
                        val display = stripPartialChangeTag(sb.toString())
                        emit(ChatStreamChunk.TextDelta(display))
                    }
                }
                sb.toString().also {
                    if (it.isBlank()) throw EmptyAiResponseException("Empty AI chat reply.")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw mapFriendlyException(e)
        }
        onTelemetry(
            "streamChatReply",
            usedModel,
            fallbackSwitches,
            boundedPrompt.length,
            rawText.length,
            System.currentTimeMillis() - startMs
        )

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
        emit(
            ChatStreamChunk.Complete(
                cleanText = cleanText,
                proposedChange = proposedChange,
                modelUsed = usedModel
            )
        )
    }

    internal fun parseBundleJson(
        rawJson: String
    ): MutableMap<SocialPlatform, PlatformPostContent> =
        StructuredAiResponseParser.parseBundleJson(rawJson)

    internal fun parsePlatformIdStrict(raw: String): SocialPlatform? =
        StructuredAiResponseParser.parsePlatformIdStrict(raw)

    private fun orderedChain(
        baseChain: List<Pair<FreeModelSpec, GenerativeModel>>
    ): List<Pair<FreeModelSpec, GenerativeModel>> {
        val allowed = FREE_TIER_MODEL_NAMES.toSet()
        val requested = modelOrderProvider().map { it.trim() }.filter { it in allowed }.distinct()
        if (requested.isEmpty()) return baseChain
        val byName = baseChain.associateBy { it.first.modelName }
        val prioritized = requested.mapNotNull { byName[it] }.toMutableList()
        baseChain.forEach { entry ->
            if (prioritized.none { it.first.modelName == entry.first.modelName }) {
                prioritized.add(entry)
            }
        }
        return prioritized
    }

    private fun isQuotaFailure(e: Exception): Boolean {
        if (e is QuotaExceededException) return true
        val msg = e.message.orEmpty().lowercase()
        return Regex("\\b429\\b").containsMatchIn(msg) || QUOTA_PHRASES.any { it in msg }
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException || e is EmptyAiResponseException) return true
        if (e is SocketTimeoutException || e is InterruptedIOException) return true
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

    private suspend fun <T> runWithFallbackChain(
        chain: List<Pair<FreeModelSpec, GenerativeModel>>,
        onSwitchModel: (String) -> Unit = {},
        block: suspend (GenerativeModel) -> T
    ): Pair<String, T> {
        var lastError: Exception? = null
        for ((index, entry) in chain.withIndex()) {
            val (spec, model) = entry
            val hasNext = index < chain.lastIndex
            if (index > 0) {
                onSwitchModel(spec.modelName)
            }

            // Retry transient 5xx/hiccups at most once; switch immediately on timeout or quota limit
            for (attempt in 0..1) {
                try {
                    val result = withTimeout(spec.timeoutMs) { block(model) }
                    return spec.modelName to result
                } catch (e: TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    lastError = e
                    if (!hasNext) throw e
                    Log.w(TAG, "Model ${spec.modelName} timed out; switching immediately to next free model", e)
                    break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    val isQuota = isQuotaFailure(e)
                    if (!isQuota && attempt == 0 && isTransientFailure(e)) {
                        delay(TRANSIENT_RETRY_DELAY_MS)
                        continue
                    }
                    if (!isTransientFailure(e) || !hasNext) throw e
                    Log.w(TAG, "Model ${spec.modelName} hit limit/transient error; trying next free-tier model", e)
                    break
                }
            }
        }
        throw lastError ?: IllegalStateException("All free-tier Gemini models failed.")
    }

    private fun mapFriendlyException(e: Exception): Exception {
        Log.e(TAG, "Firebase AI call failed", e)
        return mapFriendlyAiException(e)
    }
}

internal fun stripPartialChangeTag(raw: String): String {
    val idx = raw.indexOf("<<<")
    return if (idx >= 0) raw.substring(0, idx).trimEnd() else raw
}

internal fun buildSanitizedChatHistory(
    history: List<ChatMessageItem>,
    maxMessages: Int = MAX_CHAT_HISTORY_MESSAGES
): List<Content> {
    val trimmed = history
        .filter { it.text.isNotBlank() }
        .takeLast(maxMessages)
    if (trimmed.isEmpty()) return emptyList()

    // Merge consecutive same-role messages and ensure history starts with "user" and ends with "model"
    val merged = mutableListOf<Pair<Boolean, String>>()
    for (msg in trimmed) {
        val last = merged.lastOrNull()
        if (last != null && last.first == msg.isUser) {
            merged[merged.lastIndex] = msg.isUser to "${last.second}\n\n${msg.text.trim()}"
        } else {
            merged.add(msg.isUser to msg.text.trim())
        }
    }
    while (merged.isNotEmpty() && !merged.first().first) {
        merged.removeAt(0)
    }
    while (merged.isNotEmpty() && merged.last().first) {
        merged.removeAt(merged.lastIndex)
    }
    return merged.map { (isUser, text) ->
        content(if (isUser) "user" else "model") {
            text(text)
        }
    }
}

internal fun mapFriendlyAiException(e: Throwable): Exception {
    val msg = buildString {
        append(e.message.orEmpty())
        e.cause?.message?.let { append(" ").append(it) }
    }.lowercase()

    val isNetworkCause = e is UnknownHostException ||
        e is ConnectException ||
        e is NoRouteToHostException ||
        e is SocketTimeoutException ||
        e is SocketException ||
        e is UnknownServiceException ||
        e is InterruptedIOException ||
        e.cause is UnknownHostException ||
        e.cause is ConnectException ||
        e.cause is NoRouteToHostException ||
        e.cause is SocketTimeoutException ||
        "unable to resolve host" in msg ||
        "failed to connect" in msg ||
        "no address associated" in msg ||
        "network is unreachable" in msg ||
        "connection reset" in msg ||
        "connection refused" in msg ||
        "software caused connection abort" in msg

    val isInvalidApiKey = "api key not valid" in msg ||
        "api_key_invalid" in msg ||
        "invalid api key" in msg ||
        "api key expired" in msg ||
        "api_key_expired" in msg ||
        "api_key_service_blocked" in msg ||
        "api_key_android_app_blocked" in msg ||
        "api_key_http_referrer_blocked" in msg ||
        ("api key" in msg && (
            "invalid" in msg ||
                "not valid" in msg ||
                "blocked" in msg ||
                "restricted" in msg ||
                "expired" in msg ||
                "missing" in msg
            ))

    val isServiceDisabled = "has not been used in project" in msg ||
        "service_disabled" in msg ||
        "api has not been enabled" in msg ||
        ("firebase ai" in msg && ("disabled" in msg || "not enabled" in msg)) ||
        ("firebasevertexai" in msg && ("disabled" in msg || "not enabled" in msg))

    val isAppCheckError = "app check" in msg || "attestation" in msg || "recaptcha" in msg
    val isAuthOrPermissionError = "permission_denied" in msg ||
        "unauthenticated" in msg ||
        Regex("\\b(?:401|403)\\b").containsMatchIn(msg)

    val rawMessage = e.localizedMessage?.trim().orEmpty()
    val looksTechnical = rawMessage.isBlank() ||
        "http" in msg ||
        "googleapis" in msg ||
        "exception" in msg ||
        "api key" in msg ||
        "status_" in msg ||
        rawMessage.length > 160

    return when {
        e is QuotaExceededException ||
            "quota" in msg ||
            "resource_exhausted" in msg ||
            "rate limit" in msg ||
            "too many requests" in msg ||
            Regex("\\b429\\b").containsMatchIn(msg) -> AiQuotaException(
            "You've reached the free AI limit for now. Wait a minute and try again — your draft is safe."
        )
        isNetworkCause -> Exception(
            "You appear to be offline or have a weak connection. Check your internet and try again — your draft is safe."
        )
        e is TimeoutCancellationException || e is RequestTimeoutException || "deadline exceeded" in msg -> Exception(
            "The AI took too long to respond. Please check your connection and try again."
        )
        e is ResponseStoppedException -> Exception(
            "The AI response was cut short before finishing. Try again with a shorter idea or draft."
        )
        e is JSONException -> Exception(
            "The AI returned an unexpected format. Please try again."
        )
        isInvalidApiKey -> Exception(
            "AI service isn't available right now because the app's Firebase setup needs to be refreshed. Your draft is safe — please try again later."
        )
        isServiceDisabled -> Exception(
            "AI features aren't turned on for this app yet. Your draft is safe — please try again later."
        )
        isAppCheckError -> Exception(
            "App Check couldn't verify this app build right now. Make sure you're using the latest release — your draft is safe."
        )
        isAuthOrPermissionError -> Exception(
            "AI access is blocked right now. Your draft is safe — please try again later."
        )
        !looksTechnical -> Exception(rawMessage)
        else -> Exception(
            "Couldn't reach the AI right now. Please try again in a moment — your draft is safe."
        )
    }
}
