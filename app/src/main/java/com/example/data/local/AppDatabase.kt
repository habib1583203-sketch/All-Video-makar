package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.AppLanguage
import com.example.data.model.GeneratedPostBundle
import com.example.data.model.PlatformPostContent
import com.example.data.model.RuleIssue
import com.example.data.model.RuleStatus
import com.example.data.model.RulesCheckResult
import com.example.data.model.SocialPlatform
import org.json.JSONArray
import org.json.JSONObject

@Database(
    entities = [
        SavedPostEntity::class,
        ChatThreadEntity::class,
        ChatMessageEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun savedPostDao(): SavedPostDao
    abstract fun chatDao(): ChatDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "social_post_maker_local.db"
                ).build().also { INSTANCE = it }
            }
    }
}

object LocalJsonCodec {
    fun encodePostsMap(posts: Map<SocialPlatform, PlatformPostContent>): String {
        val root = JSONObject()
        posts.forEach { (platform, content) ->
            val obj = JSONObject().apply {
                put("hook", content.hook)
                put("script", content.script)
                put("titleOrCaption", content.titleOrCaption)
                put("hashtags", JSONArray(content.hashtags))
                put("songMood", content.songMood)
                put("musicSearchWords", JSONArray(content.musicSearchWords))
                put("hookOptions", JSONArray(content.hookOptions))
                put("visualSummary", content.visualSummary)
            }
            root.put(platform.id, obj)
        }
        return root.toString()
    }

    fun decodePostsMap(raw: String): Map<SocialPlatform, PlatformPostContent> {
        val result = linkedMapOf<SocialPlatform, PlatformPostContent>()
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return result
        SocialPlatform.entries.forEach { platform ->
            val obj = root.optJSONObject(platform.id) ?: return@forEach
            result[platform] = PlatformPostContent(
                platform = platform,
                hook = obj.optString("hook", ""),
                script = obj.optString("script", ""),
                titleOrCaption = obj.optString("titleOrCaption", ""),
                hashtags = obj.optJSONArray("hashtags").toStringList(),
                songMood = obj.optString("songMood", ""),
                musicSearchWords = obj.optJSONArray("musicSearchWords").toStringList(),
                hookOptions = obj.optJSONArray("hookOptions").toStringList(),
                visualSummary = obj.optString("visualSummary", "")
            )
        }
        return result
    }

    fun encodeRulesResult(rules: RulesCheckResult?): String? {
        if (rules == null) return null
        val issuesArr = JSONArray()
        rules.issues.forEach { issue ->
            issuesArr.put(JSONObject().apply {
                put("id", issue.id)
                put("timestamp", issue.timestamp)
                put("reason", issue.reason)
                put("relatedRule", issue.relatedRule)
                put("suggestedFix", issue.suggestedFix)
                put("severity", issue.severity)
                put("isFixed", issue.isFixed)
            })
        }
        return JSONObject().apply {
            put("status", rules.status.id)
            put("summary", rules.summary)
            put("disclaimer", rules.disclaimer)
            put("checkedAtMs", rules.checkedAtMs)
            put("issues", issuesArr)
        }.toString()
    }

    fun decodeRulesResult(raw: String?): RulesCheckResult? {
        if (raw.isNullOrBlank()) return null
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val issuesArr = obj.optJSONArray("issues") ?: JSONArray()
        val issues = (0 until issuesArr.length()).mapNotNull { idx ->
            val item = issuesArr.optJSONObject(idx) ?: return@mapNotNull null
            RuleIssue(
                id = item.optString("id", "issue_$idx"),
                timestamp = item.optString("timestamp", "General"),
                reason = item.optString("reason", ""),
                relatedRule = item.optString("relatedRule", ""),
                suggestedFix = item.optString("suggestedFix", ""),
                severity = item.optString("severity", "medium"),
                isFixed = item.optBoolean("isFixed", false)
            )
        }
        return RulesCheckResult(
            status = RuleStatus.fromId(obj.optString("status", "risky")),
            summary = obj.optString("summary", ""),
            issues = issues,
            disclaimer = obj.optString("disclaimer", ""),
            checkedAtMs = obj.optLong("checkedAtMs", System.currentTimeMillis())
        )
    }

    fun SavedPostEntity.toDomain(): GeneratedPostBundle = GeneratedPostBundle(
        id = id,
        createdAtMs = createdAtMs,
        primaryPlatform = SocialPlatform.fromId(primaryPlatformId),
        language = AppLanguage.fromId(languageId),
        userIdea = userIdea,
        mediaUriString = mediaUriString,
        mediaDisplayName = mediaDisplayName,
        isVideo = isVideo,
        variantNumber = variantNumber,
        postsByPlatform = decodePostsMap(postsJson),
        rulesCheck = decodeRulesResult(rulesJson)
    )

    fun GeneratedPostBundle.toEntity(): SavedPostEntity = SavedPostEntity(
        id = id,
        createdAtMs = createdAtMs,
        primaryPlatformId = primaryPlatform.id,
        languageId = language.id,
        userIdea = userIdea,
        mediaUriString = mediaUriString,
        mediaDisplayName = mediaDisplayName,
        isVideo = isVideo,
        variantNumber = variantNumber,
        postsJson = encodePostsMap(postsByPlatform),
        rulesJson = encodeRulesResult(rulesCheck)
    )

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { i ->
            optString(i)?.takeIf { it.isNotBlank() }
        }
    }
}
