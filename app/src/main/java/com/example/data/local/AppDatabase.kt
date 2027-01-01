package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.AppLanguage
import com.example.data.model.GeneratedPostBundle
import com.example.data.model.PlatformPostContent
import com.example.data.model.RuleIssue
import com.example.data.model.RuleStatus
import com.example.data.model.RulesCheckResult
import com.example.data.model.SocialPlatform
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

@Database(
    entities = [
        SavedPostEntity::class,
        ChatThreadEntity::class,
        ChatMessageEntity::class,
        UserProfileEntity::class,
        VideoProjectEntity::class,
        MediaAssetEntity::class,
        AppConfigEntity::class,
        ActivityLogEntity::class
    ],
    version = AppDatabase.SCHEMA_VERSION,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun savedPostDao(): SavedPostDao
    abstract fun chatDao(): ChatDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun videoProjectDao(): VideoProjectDao
    abstract fun mediaAssetDao(): MediaAssetDao
    abstract fun appConfigDao(): AppConfigDao
    abstract fun activityLogDao(): ActivityLogDao

    companion object {
        const val SCHEMA_VERSION = 2
        const val DATABASE_NAME = "social_post_maker_local.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Preserve existing saved_posts rows and add backward-compatible metadata columns
                db.execSQL("ALTER TABLE saved_posts ADD COLUMN projectId INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE saved_posts ADD COLUMN updatedAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE saved_posts ADD COLUMN contentChecksum TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE saved_posts ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'local_only'")
                db.execSQL("ALTER TABLE saved_posts ADD COLUMN cloudDocId TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE saved_posts ADD COLUMN schemaVersion INTEGER NOT NULL DEFAULT 2")
                db.execSQL("UPDATE saved_posts SET updatedAtMs = createdAtMs WHERE updatedAtMs = 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_saved_posts_createdAtMs ON saved_posts(createdAtMs)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_saved_posts_projectId ON saved_posts(projectId)")

                // Preserve existing chat_threads & chat_messages rows
                db.execSQL("ALTER TABLE chat_threads ADD COLUMN schemaVersion INTEGER NOT NULL DEFAULT 2")
                db.execSQL("ALTER TABLE chat_messages ADD COLUMN modelUsed TEXT NOT NULL DEFAULT ''")

                // Create normalized v2 tables
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS user_profiles (
                        id TEXT NOT NULL PRIMARY KEY,
                        displayName TEXT NOT NULL,
                        creatorNiche TEXT NOT NULL,
                        defaultPlatformId TEXT NOT NULL,
                        defaultLanguageId TEXT NOT NULL,
                        themeModeId TEXT NOT NULL,
                        accentColorId TEXT NOT NULL,
                        authProvider TEXT NOT NULL,
                        cloudUid TEXT,
                        syncEnabled INTEGER NOT NULL,
                        createdAtMs INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL,
                        schemaVersion INTEGER NOT NULL DEFAULT 2
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS video_projects (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        nichePresetId TEXT,
                        primaryPlatformId TEXT NOT NULL,
                        targetPlatformIdsCsv TEXT NOT NULL,
                        languageId TEXT NOT NULL,
                        ideaText TEXT NOT NULL,
                        status TEXT NOT NULL,
                        latestPostId INTEGER,
                        createdAtMs INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL,
                        syncStatus TEXT NOT NULL DEFAULT 'local_only',
                        cloudDocId TEXT DEFAULT NULL,
                        schemaVersion INTEGER NOT NULL DEFAULT 2
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_video_projects_updatedAtMs ON video_projects(updatedAtMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS media_assets (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        projectId INTEGER,
                        savedPostId INTEGER,
                        localUriString TEXT NOT NULL,
                        displayName TEXT NOT NULL,
                        mimeType TEXT NOT NULL,
                        isVideo INTEGER NOT NULL,
                        durationMs INTEGER NOT NULL,
                        sizeBytes INTEGER NOT NULL,
                        widthPx INTEGER NOT NULL,
                        heightPx INTEGER NOT NULL,
                        sampledFrameCount INTEGER NOT NULL,
                        encodedPayloadBytes INTEGER NOT NULL,
                        cloudStoragePath TEXT,
                        checksumSha256 TEXT NOT NULL,
                        createdAtMs INTEGER NOT NULL,
                        schemaVersion INTEGER NOT NULL DEFAULT 2
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_media_assets_projectId ON media_assets(projectId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_media_assets_savedPostId ON media_assets(savedPostId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_media_assets_createdAtMs ON media_assets(createdAtMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS app_config (
                        configKey TEXT NOT NULL PRIMARY KEY,
                        configVersion INTEGER NOT NULL,
                        minSupportedAppVersion TEXT NOT NULL,
                        minSupportedDbSchema INTEGER NOT NULL,
                        featureFlagsJson TEXT NOT NULL,
                        modelOrderCsv TEXT NOT NULL,
                        maintenanceBanner TEXT NOT NULL,
                        source TEXT NOT NULL,
                        fetchedAtMs INTEGER NOT NULL,
                        checksumSha256 TEXT NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS activity_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        eventType TEXT NOT NULL,
                        category TEXT NOT NULL,
                        severity TEXT NOT NULL,
                        message TEXT NOT NULL,
                        metadataJson TEXT NOT NULL,
                        appVersion TEXT NOT NULL,
                        createdAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_activity_logs_createdAtMs ON activity_logs(createdAtMs)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_activity_logs_category ON activity_logs(category)")
            }
        }

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}

object LocalJsonCodec {
    fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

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

    fun GeneratedPostBundle.toEntity(projectId: Long? = null): SavedPostEntity {
        val encodedPosts = encodePostsMap(postsByPlatform)
        val encodedRules = encodeRulesResult(rulesCheck)
        val checksum = sha256("$primaryPlatform|$language|$userIdea|$variantNumber|$encodedPosts|${encodedRules.orEmpty()}")
        return SavedPostEntity(
            id = id,
            createdAtMs = createdAtMs,
            primaryPlatformId = primaryPlatform.id,
            languageId = language.id,
            userIdea = userIdea,
            mediaUriString = mediaUriString,
            mediaDisplayName = mediaDisplayName,
            isVideo = isVideo,
            variantNumber = variantNumber,
            postsJson = encodedPosts,
            rulesJson = encodedRules,
            projectId = projectId,
            updatedAtMs = System.currentTimeMillis(),
            contentChecksum = checksum,
            syncStatus = "local_only",
            schemaVersion = AppDatabase.SCHEMA_VERSION
        )
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { i ->
            optString(i)?.takeIf { it.isNotBlank() }
        }
    }
}
