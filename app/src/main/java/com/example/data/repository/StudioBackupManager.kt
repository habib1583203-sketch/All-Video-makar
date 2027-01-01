package com.example.data.repository

import androidx.room.withTransaction
import com.example.BuildConfig
import com.example.data.local.AppDatabase
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatThreadEntity
import com.example.data.local.LocalJsonCodec
import com.example.data.local.MediaAssetEntity
import com.example.data.local.SavedPostEntity
import com.example.data.local.UserProfileEntity
import com.example.data.local.VideoProjectEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackupRestoreResult(
    val restoredPosts: Int,
    val restoredProjects: Int,
    val restoredMediaAssets: Int,
    val restoredChatThreads: Int,
    val restoredChatMessages: Int
)

class StudioBackupManager(private val db: AppDatabase) {
    companion object {
        const val BACKUP_FORMAT_VERSION = 1
    }

    suspend fun exportSnapshotJson(): String = withContext(Dispatchers.IO) {
        val profile = db.userProfileDao().getProfileOnce()
        val projects = db.videoProjectDao().getAllProjectsOnce()
        val posts = db.savedPostDao().getAllPostsOnce()
        val assets = db.mediaAssetDao().getAllAssetsOnce()
        val threads = db.chatDao().getAllThreadsOnce()
        val messages = db.chatDao().getAllMessagesOnce()

        val payload = JSONObject().apply {
            put(
                "profile",
                profile?.let { p ->
                    JSONObject().apply {
                        put("id", p.id)
                        put("displayName", p.displayName)
                        put("creatorNiche", p.creatorNiche)
                        put("defaultPlatformId", p.defaultPlatformId)
                        put("defaultLanguageId", p.defaultLanguageId)
                        put("themeModeId", p.themeModeId)
                        put("accentColorId", p.accentColorId)
                        put("authProvider", p.authProvider)
                        put("createdAtMs", p.createdAtMs)
                        put("updatedAtMs", p.updatedAtMs)
                    }
                } ?: JSONObject.NULL
            )

            put(
                "projects",
                JSONArray().apply {
                    projects.forEach { proj ->
                        put(
                            JSONObject().apply {
                                put("id", proj.id)
                                put("title", proj.title)
                                put("nichePresetId", proj.nichePresetId ?: JSONObject.NULL)
                                put("primaryPlatformId", proj.primaryPlatformId)
                                put("targetPlatformIdsCsv", proj.targetPlatformIdsCsv)
                                put("languageId", proj.languageId)
                                put("ideaText", proj.ideaText)
                                put("status", proj.status)
                                put("latestPostId", proj.latestPostId ?: JSONObject.NULL)
                                put("createdAtMs", proj.createdAtMs)
                                put("updatedAtMs", proj.updatedAtMs)
                            }
                        )
                    }
                }
            )

            put(
                "posts",
                JSONArray().apply {
                    posts.forEach { post ->
                        put(
                            JSONObject().apply {
                                put("id", post.id)
                                put("createdAtMs", post.createdAtMs)
                                put("primaryPlatformId", post.primaryPlatformId)
                                put("languageId", post.languageId)
                                put("userIdea", post.userIdea)
                                put("mediaUriString", post.mediaUriString ?: JSONObject.NULL)
                                put("mediaDisplayName", post.mediaDisplayName ?: JSONObject.NULL)
                                put("isVideo", post.isVideo)
                                put("variantNumber", post.variantNumber)
                                put("postsJson", post.postsJson)
                                put("rulesJson", post.rulesJson ?: JSONObject.NULL)
                                put("projectId", post.projectId ?: JSONObject.NULL)
                                put("updatedAtMs", post.updatedAtMs)
                                put("contentChecksum", post.contentChecksum)
                            }
                        )
                    }
                }
            )

            put(
                "mediaAssets",
                JSONArray().apply {
                    assets.forEach { asset ->
                        put(
                            JSONObject().apply {
                                put("id", asset.id)
                                put("projectId", asset.projectId ?: JSONObject.NULL)
                                put("savedPostId", asset.savedPostId ?: JSONObject.NULL)
                                put("localUriString", asset.localUriString)
                                put("displayName", asset.displayName)
                                put("mimeType", asset.mimeType)
                                put("isVideo", asset.isVideo)
                                put("durationMs", asset.durationMs)
                                put("sizeBytes", asset.sizeBytes)
                                put("widthPx", asset.widthPx)
                                put("heightPx", asset.heightPx)
                                put("sampledFrameCount", asset.sampledFrameCount)
                                put("encodedPayloadBytes", asset.encodedPayloadBytes)
                                put("checksumSha256", asset.checksumSha256)
                                put("createdAtMs", asset.createdAtMs)
                            }
                        )
                    }
                }
            )

            put(
                "threads",
                JSONArray().apply {
                    threads.forEach { t ->
                        put(
                            JSONObject().apply {
                                put("id", t.id)
                                put("title", t.title)
                                put("createdAtMs", t.createdAtMs)
                                put("updatedAtMs", t.updatedAtMs)
                            }
                        )
                    }
                }
            )

            put(
                "messages",
                JSONArray().apply {
                    messages.forEach { m ->
                        put(
                            JSONObject().apply {
                                put("id", m.id)
                                put("threadId", m.threadId)
                                put("isUser", m.isUser)
                                put("text", m.text)
                                put("createdAtMs", m.createdAtMs)
                                put("sharedContextLabel", m.sharedContextLabel ?: JSONObject.NULL)
                                put("pendingChangeField", m.pendingChangeField ?: JSONObject.NULL)
                                put("pendingChangeValue", m.pendingChangeValue ?: JSONObject.NULL)
                                put("pendingChangeReason", m.pendingChangeReason ?: JSONObject.NULL)
                                put("changeApplied", m.changeApplied)
                                put("changeDismissed", m.changeDismissed)
                                put("modelUsed", m.modelUsed)
                            }
                        )
                    }
                }
            )
        }

        val payloadRaw = payload.toString()
        val checksum = LocalJsonCodec.sha256(payloadRaw)

        JSONObject().apply {
            put("formatVersion", BACKUP_FORMAT_VERSION)
            put("dbSchemaVersion", AppDatabase.SCHEMA_VERSION)
            put("appVersion", BuildConfig.VERSION_NAME)
            put("exportedAtMs", System.currentTimeMillis())
            put("checksumSha256", checksum)
            put("payloadString", payloadRaw)
        }.toString()
    }

    suspend fun restoreSnapshotJson(rawBackupJson: String): Result<BackupRestoreResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = JSONObject(rawBackupJson)
                val formatVersion = root.optInt("formatVersion", -1)
                require(formatVersion == BACKUP_FORMAT_VERSION) {
                    "Unsupported backup format version: $formatVersion"
                }
                val schemaVersion = root.optInt("dbSchemaVersion", -1)
                require(schemaVersion in 1..AppDatabase.SCHEMA_VERSION) {
                    "Incompatible database schema version: $schemaVersion"
                }
                val payloadString = root.optString("payloadString", "")
                require(payloadString.isNotBlank()) { "Backup payload is missing." }

                val expectedChecksum = root.optString("checksumSha256", "")
                val actualChecksum = LocalJsonCodec.sha256(payloadString)
                require(expectedChecksum.isNotBlank() && expectedChecksum.equals(actualChecksum, ignoreCase = true)) {
                    "Backup integrity checksum mismatch. Restore aborted."
                }

                val payload = JSONObject(payloadString)
                val profileObj = payload.optJSONObject("profile")
                val projectsArr = payload.optJSONArray("projects") ?: JSONArray()
                val postsArr = payload.optJSONArray("posts") ?: JSONArray()
                val assetsArr = payload.optJSONArray("mediaAssets") ?: JSONArray()
                val threadsArr = payload.optJSONArray("threads") ?: JSONArray()
                val messagesArr = payload.optJSONArray("messages") ?: JSONArray()

                val restoredProfile = profileObj?.let { p ->
                    UserProfileEntity(
                        id = p.optString("id", "local_default"),
                        displayName = p.optString("displayName", "Creator"),
                        creatorNiche = p.optString("creatorNiche", ""),
                        defaultPlatformId = p.optString("defaultPlatformId", "tiktok"),
                        defaultLanguageId = p.optString("defaultLanguageId", "english"),
                        themeModeId = p.optString("themeModeId", "dark"),
                        accentColorId = p.optString("accentColorId", "orange"),
                        authProvider = p.optString("authProvider", "local_only"),
                        createdAtMs = p.optLong("createdAtMs", System.currentTimeMillis()),
                        updatedAtMs = p.optLong("updatedAtMs", System.currentTimeMillis()),
                        schemaVersion = AppDatabase.SCHEMA_VERSION
                    )
                }

                val projectsList = (0 until projectsArr.length()).mapNotNull { i ->
                    val o = projectsArr.optJSONObject(i) ?: return@mapNotNull null
                    VideoProjectEntity(
                        id = o.optLong("id", 0L),
                        title = o.optString("title", "Untitled"),
                        nichePresetId = o.optNullableString("nichePresetId"),
                        primaryPlatformId = o.optString("primaryPlatformId", "tiktok"),
                        targetPlatformIdsCsv = o.optString("targetPlatformIdsCsv", "tiktok"),
                        languageId = o.optString("languageId", "english"),
                        ideaText = o.optString("ideaText", ""),
                        status = o.optString("status", "saved"),
                        latestPostId = if (o.isNull("latestPostId")) null else o.optLong("latestPostId"),
                        createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                        updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis()),
                        schemaVersion = AppDatabase.SCHEMA_VERSION
                    )
                }

                val postsList = (0 until postsArr.length()).mapNotNull { i ->
                    val o = postsArr.optJSONObject(i) ?: return@mapNotNull null
                    val postsJson = o.optString("postsJson", "{}")
                    require(LocalJsonCodec.decodePostsMap(postsJson).isNotEmpty()) {
                        "Backup contains invalid post payload at index $i."
                    }
                    SavedPostEntity(
                        id = o.optLong("id", 0L),
                        createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                        primaryPlatformId = o.optString("primaryPlatformId", "tiktok"),
                        languageId = o.optString("languageId", "english"),
                        userIdea = o.optString("userIdea", ""),
                        mediaUriString = o.optNullableString("mediaUriString"),
                        mediaDisplayName = o.optNullableString("mediaDisplayName"),
                        isVideo = o.optBoolean("isVideo", false),
                        variantNumber = o.optInt("variantNumber", 1).coerceAtLeast(1),
                        postsJson = postsJson,
                        rulesJson = o.optNullableString("rulesJson"),
                        projectId = if (o.isNull("projectId")) null else o.optLong("projectId"),
                        updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis()),
                        contentChecksum = o.optString("contentChecksum", ""),
                        syncStatus = "local_only",
                        schemaVersion = AppDatabase.SCHEMA_VERSION
                    )
                }

                val assetsList = (0 until assetsArr.length()).mapNotNull { i ->
                    val o = assetsArr.optJSONObject(i) ?: return@mapNotNull null
                    MediaAssetEntity(
                        id = o.optLong("id", 0L),
                        projectId = if (o.isNull("projectId")) null else o.optLong("projectId"),
                        savedPostId = if (o.isNull("savedPostId")) null else o.optLong("savedPostId"),
                        localUriString = o.optString("localUriString", ""),
                        displayName = o.optString("displayName", "Media"),
                        mimeType = o.optString("mimeType", "image/jpeg"),
                        isVideo = o.optBoolean("isVideo", false),
                        durationMs = o.optLong("durationMs", 0L),
                        sizeBytes = o.optLong("sizeBytes", 0L),
                        widthPx = o.optInt("widthPx", 0),
                        heightPx = o.optInt("heightPx", 0),
                        sampledFrameCount = o.optInt("sampledFrameCount", 0),
                        encodedPayloadBytes = o.optLong("encodedPayloadBytes", 0L),
                        checksumSha256 = o.optString("checksumSha256", ""),
                        createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                        schemaVersion = AppDatabase.SCHEMA_VERSION
                    )
                }

                val threadsList = (0 until threadsArr.length()).mapNotNull { i ->
                    val o = threadsArr.optJSONObject(i) ?: return@mapNotNull null
                    ChatThreadEntity(
                        id = o.optLong("id", 0L),
                        title = o.optString("title", "Chat"),
                        createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                        updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis()),
                        schemaVersion = AppDatabase.SCHEMA_VERSION
                    )
                }
                val validThreadIds = threadsList.map { it.id }.toSet()

                val messagesList = (0 until messagesArr.length()).mapNotNull { i ->
                    val o = messagesArr.optJSONObject(i) ?: return@mapNotNull null
                    val tid = o.optLong("threadId", -1L)
                    if (tid !in validThreadIds) return@mapNotNull null
                    ChatMessageEntity(
                        id = o.optLong("id", 0L),
                        threadId = tid,
                        isUser = o.optBoolean("isUser", true),
                        text = o.optString("text", ""),
                        createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                        sharedContextLabel = o.optNullableString("sharedContextLabel"),
                        pendingChangeField = o.optNullableString("pendingChangeField"),
                        pendingChangeValue = o.optNullableString("pendingChangeValue"),
                        pendingChangeReason = o.optNullableString("pendingChangeReason"),
                        changeApplied = o.optBoolean("changeApplied", false),
                        changeDismissed = o.optBoolean("changeDismissed", false),
                        modelUsed = o.optString("modelUsed", "")
                    )
                }

                db.withTransaction {
                    db.savedPostDao().deleteAllPosts()
                    db.videoProjectDao().deleteAllProjects()
                    db.mediaAssetDao().deleteAllAssets()
                    db.chatDao().deleteAllThreads()
                    db.userProfileDao().deleteAllProfiles()

                    restoredProfile?.let { db.userProfileDao().upsertProfile(it) }
                    projectsList.forEach { db.videoProjectDao().insertProject(it) }
                    if (postsList.isNotEmpty()) db.savedPostDao().insertAll(postsList)
                    assetsList.forEach { db.mediaAssetDao().insertAsset(it) }
                    threadsList.forEach { db.chatDao().insertThread(it) }
                    messagesList.forEach { db.chatDao().insertMessage(it) }
                }

                BackupRestoreResult(
                    restoredPosts = postsList.size,
                    restoredProjects = projectsList.size,
                    restoredMediaAssets = assetsList.size,
                    restoredChatThreads = threadsList.size,
                    restoredChatMessages = messagesList.size
                )
            }
        }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() && it != "null" }
    }
}
