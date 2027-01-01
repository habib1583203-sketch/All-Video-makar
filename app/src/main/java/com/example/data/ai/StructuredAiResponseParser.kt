package com.example.data.ai

import com.example.data.model.PlatformPostContent
import com.example.data.model.RuleIssue
import com.example.data.model.RuleStatus
import com.example.data.model.RulesCheckResult
import com.example.data.model.SocialPlatform
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Direct structured JSON parser for Firebase AI Logic (`responseMimeType = "application/json"` + `responseSchema`)
 * outputs covering hooks, scripts, captions, hashtags, music search terms, and policy risk estimates.
 */
internal object StructuredAiResponseParser {

    private const val DEFAULT_RULES_DISCLAIMER =
        "This is an AI estimate based on general platform rules, not a guarantee."
    private const val MAX_HOOK_OPTIONS = 3
    private const val MAX_HASHTAGS = 15
    private const val MAX_MUSIC_SEARCH_WORDS = 10

    fun parseBundleJson(rawJson: String): MutableMap<SocialPlatform, PlatformPostContent> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) throw JSONException("Empty structured bundle JSON.")
        val root = JSONObject(trimmed)
        val visualSummary = root.optString("visualSummary", "").trim()
        val postsArr = root.optJSONArray("posts") ?: JSONArray()
        val parsedAll = linkedMapOf<SocialPlatform, PlatformPostContent>()

        for (i in 0 until postsArr.length()) {
            val obj = postsArr.optJSONObject(i) ?: continue
            val platform = parsePlatformIdStrict(obj.optString("platform", "")) ?: continue
            val (effectiveHook, hookOptions) = normalizeHooks(
                primaryHook = obj.optString("hook", ""),
                optionsArray = obj.optJSONArray("hookOptions")
            )
            val hashtags = normalizeHashtags(obj.optJSONArray("hashtags"))
            val musicSearchWords = normalizeMusicSearchWords(obj.optJSONArray("musicSearchWords"))

            parsedAll[platform] = PlatformPostContent(
                platform = platform,
                hook = effectiveHook,
                script = obj.optString("script", "").trim(),
                titleOrCaption = obj.optString("titleOrCaption", "").trim(),
                hashtags = hashtags,
                songMood = obj.optString("songMood", "").trim(),
                musicSearchWords = musicSearchWords,
                hookOptions = hookOptions,
                visualSummary = visualSummary
            )
        }
        return parsedAll
    }

    fun parseRulesCheckJson(
        rawJson: String,
        disclaimer: String = DEFAULT_RULES_DISCLAIMER
    ): RulesCheckResult {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) throw JSONException("Empty structured rules check JSON.")
        val root = JSONObject(trimmed)
        val status = RuleStatus.fromId(root.optString("status", "risky"))
        val summary = root.optString("summary", "").trim().ifBlank { status.summary }
        val issuesArr = root.optJSONArray("issues") ?: JSONArray()

        val issues = (0 until issuesArr.length()).mapNotNull { i ->
            val obj = issuesArr.optJSONObject(i) ?: return@mapNotNull null
            val reason = obj.optString("reason", "").trim()
            val rawSuggestedFix = obj.optString("suggestedFix", "").trim()
            if (reason.isBlank() && rawSuggestedFix.isBlank()) return@mapNotNull null

            val timestamp = obj.optString("timestamp", "").trim().ifBlank { "General" }
            val relatedRule = obj.optString("relatedRule", "").trim().ifBlank { "Community Guidelines" }
            val suggestedFix = rawSuggestedFix.ifBlank { "Review and soften wording before posting." }
            val severity = normalizeSeverity(obj.optString("severity", "medium"))
            val stableHash = (timestamp + "|" + reason + "|" + relatedRule).hashCode().toUInt()

            RuleIssue(
                id = "issue_${i}_$stableHash",
                timestamp = timestamp,
                reason = reason.ifBlank { suggestedFix },
                relatedRule = relatedRule,
                suggestedFix = suggestedFix,
                severity = severity
            )
        }

        return RulesCheckResult(
            status = status,
            summary = summary,
            issues = issues,
            disclaimer = disclaimer
        )
    }

    fun parseFixedPostJson(
        rawJson: String,
        existing: PlatformPostContent
    ): PlatformPostContent {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) throw JSONException("Empty structured fix JSON.")
        val obj = JSONObject(trimmed)

        val (parsedHook, parsedHookOptions) = normalizeHooks(
            primaryHook = obj.optString("hook", ""),
            optionsArray = obj.optJSONArray("hookOptions")
        )
        val finalHook = parsedHook.ifBlank { existing.hook }
        val finalHookOptions = when {
            parsedHookOptions.size >= 2 -> parsedHookOptions
            existing.hookOptions.isNotEmpty() -> {
                val merged = mutableListOf<String>()
                val seen = hashSetOf<String>()
                if (finalHook.isNotBlank()) {
                    merged.add(finalHook)
                    seen.add(finalHook.lowercase())
                }
                existing.hookOptions.drop(1).forEach { opt ->
                    val clean = opt.trim()
                    if (clean.isNotBlank() && seen.add(clean.lowercase()) && merged.size < MAX_HOOK_OPTIONS) {
                        merged.add(clean)
                    }
                }
                merged
            }
            parsedHookOptions.isNotEmpty() -> parsedHookOptions
            finalHook.isNotBlank() -> listOf(finalHook)
            else -> emptyList()
        }

        val parsedScript = obj.optString("script", "").trim().ifBlank { existing.script }
        val parsedCaption = obj.optString("titleOrCaption", "").trim().ifBlank { existing.titleOrCaption }
        val parsedHashtags = normalizeHashtags(obj.optJSONArray("hashtags")).ifEmpty { existing.hashtags }
        val parsedSongMood = obj.optString("songMood", "").trim().ifBlank { existing.songMood }
        val parsedMusicWords = normalizeMusicSearchWords(obj.optJSONArray("musicSearchWords"))
            .ifEmpty { existing.musicSearchWords }

        return existing.copy(
            hook = finalHook,
            hookOptions = finalHookOptions,
            script = parsedScript,
            titleOrCaption = parsedCaption,
            hashtags = parsedHashtags,
            songMood = parsedSongMood,
            musicSearchWords = parsedMusicWords
        )
    }

    fun parsePlatformIdStrict(raw: String): SocialPlatform? {
        return when (raw.trim().lowercase().replace('-', '_').replace(' ', '_')) {
            "tiktok", "tik_tok" -> SocialPlatform.TIKTOK
            "youtube", "you_tube", "yt", "youtube_shorts" -> SocialPlatform.YOUTUBE
            "instagram", "ig", "insta", "instagram_reels" -> SocialPlatform.INSTAGRAM
            "facebook", "fb", "face_book" -> SocialPlatform.FACEBOOK
            "whatsapp_status", "whatsapp", "wa_status", "status" -> SocialPlatform.WHATSAPP_STATUS
            else -> null
        }
    }

    internal fun normalizeHooks(
        primaryHook: String,
        optionsArray: JSONArray?
    ): Pair<String, List<String>> {
        val cleanPrimary = primaryHook.trim()
        val seenLower = hashSetOf<String>()
        val dedupedOptions = mutableListOf<String>()

        if (optionsArray != null) {
            for (i in 0 until optionsArray.length()) {
                val item = optionsArray.optString(i)?.trim().orEmpty()
                if (item.isNotBlank() && seenLower.add(item.lowercase())) {
                    dedupedOptions.add(item)
                    if (dedupedOptions.size >= MAX_HOOK_OPTIONS) break
                }
            }
        }

        val effectiveHook = cleanPrimary.ifBlank { dedupedOptions.firstOrNull().orEmpty() }
        if (effectiveHook.isNotBlank() && seenLower.add(effectiveHook.lowercase())) {
            dedupedOptions.add(0, effectiveHook)
        }
        return effectiveHook to dedupedOptions.take(MAX_HOOK_OPTIONS)
    }

    internal fun normalizeHashtags(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val seenLower = hashSetOf<String>()
        val result = mutableListOf<String>()
        for (i in 0 until array.length()) {
            val rawEntry = array.optString(i)?.trim().orEmpty()
            if (rawEntry.isBlank()) continue
            val tokens = rawEntry.split(Regex("""[\s,]+""")).filter { it.isNotBlank() }
            for (token in tokens) {
                val strippedBody = token.trimStart('#').trim()
                if (strippedBody.isBlank()) continue
                val normalized = "#$strippedBody"
                if (seenLower.add(normalized.lowercase())) {
                    result.add(normalized)
                    if (result.size >= MAX_HASHTAGS) return result
                }
            }
        }
        return result
    }

    internal fun normalizeMusicSearchWords(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val seenLower = hashSetOf<String>()
        val result = mutableListOf<String>()
        for (i in 0 until array.length()) {
            val term = array.optString(i)?.trim().orEmpty()
            if (term.isNotBlank() && seenLower.add(term.lowercase())) {
                result.add(term)
                if (result.size >= MAX_MUSIC_SEARCH_WORDS) break
            }
        }
        return result
    }

    internal fun normalizeSeverity(raw: String): String {
        return when (raw.trim().lowercase()) {
            "low", "minor", "info" -> "low"
            "high", "critical", "severe" -> "high"
            else -> "medium"
        }
    }
}
