package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.BuildConfig
import com.example.core.PreparedMediaPayload
import com.example.data.local.ActivityLogEntity
import com.example.data.local.AppDatabase
import com.example.data.local.LocalJsonCodec
import com.example.data.local.LocalJsonCodec.toEntity
import com.example.data.local.MediaAssetEntity
import com.example.data.local.UserProfileEntity
import com.example.data.local.UserSettings
import com.example.data.local.VideoProjectEntity
import com.example.data.model.AppLanguage
import com.example.data.model.GeneratedPostBundle
import com.example.data.model.MediaSelection
import com.example.data.model.SocialPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Clean extension boundary for optional future Firebase Firestore / Storage synchronization.
 * Local Room remains the authoritative offline source of truth.
 */
interface CloudSyncPort {
    val isCloudConfigured: Boolean
    val modeLabel: String

    suspend fun pushPostBundle(bundle: GeneratedPostBundle, project: VideoProjectEntity): CloudSyncOutcome
    suspend fun pushUserProfile(profile: UserProfileEntity): CloudSyncOutcome
}

data class CloudSyncOutcome(
    val synced: Boolean,
    val remoteDocId: String? = null,
    val statusCode: String,
    val message: String
)

class LocalOnlyCloudSyncAdapter : CloudSyncPort {
    override val isCloudConfigured: Boolean = false
    override val modeLabel: String = "Local-only offline mode (Firestore & Auth not provisioned on Spark)"

    override suspend fun pushPostBundle(
        bundle: GeneratedPostBundle,
        project: VideoProjectEntity
    ): CloudSyncOutcome = CloudSyncOutcome(
        synced = false,
        statusCode = "local_only",
        message = "Stored locally in Room v${AppDatabase.SCHEMA_VERSION}; cloud sync requires Firestore + Google Sign-In."
    )

    override suspend fun pushUserProfile(profile: UserProfileEntity): CloudSyncOutcome = CloudSyncOutcome(
        synced = false,
        statusCode = "local_only",
        message = "Profile stored locally in Room."
    )
}

data class ValidationResult(
    val isValid: Boolean,
    val errors: List<String> = emptyList()
)

class StudioRepository(
    private val db: AppDatabase,
    val cloudSync: CloudSyncPort = LocalOnlyCloudSyncAdapter()
) {
    private val postDao = db.savedPostDao()
    private val projectDao = db.videoProjectDao()
    private val mediaDao = db.mediaAssetDao()
    private val profileDao = db.userProfileDao()
    private val chatDao = db.chatDao()
    private val logDao = db.activityLogDao()

    fun validatePostBundle(bundle: GeneratedPostBundle): ValidationResult {
        val errors = mutableListOf<String>()
        if (bundle.postsByPlatform.isEmpty()) {
            errors.add("Post bundle must include at least one platform draft.")
        }
        bundle.postsByPlatform.forEach { (platform, content) ->
            if (content.hook.isBlank() && content.script.isBlank() && content.titleOrCaption.isBlank()) {
                errors.add("${platform.displayName} draft is completely empty.")
            }
        }
        return ValidationResult(isValid = errors.isEmpty(), errors = errors)
    }

    suspend fun ensureDefaultProfile(settings: UserSettings): UserProfileEntity = withContext(Dispatchers.IO) {
        val existing = profileDao.getProfileOnce()
        val now = System.currentTimeMillis()
        if (existing != null) return@withContext existing
        val initial = UserProfileEntity(
            id = "local_default",
            displayName = "Creator",
            creatorNiche = "",
            defaultPlatformId = SocialPlatform.TIKTOK.id,
            defaultLanguageId = settings.defaultLanguage.id,
            themeModeId = settings.themeMode.id,
            accentColorId = settings.accentColor.id,
            authProvider = "local_only",
            cloudUid = null,
            syncEnabled = false,
            createdAtMs = now,
            updatedAtMs = now,
            schemaVersion = AppDatabase.SCHEMA_VERSION
        )
        profileDao.upsertProfile(initial)
        initial
    }

    suspend fun syncProfileSettings(
        settings: UserSettings,
        preferredPlatform: SocialPlatform? = null,
        creatorNiche: String? = null
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val current = ensureDefaultProfile(settings)
        val updated = current.copy(
            defaultLanguageId = settings.defaultLanguage.id,
            themeModeId = settings.themeMode.id,
            accentColorId = settings.accentColor.id,
            defaultPlatformId = preferredPlatform?.id ?: current.defaultPlatformId,
            creatorNiche = creatorNiche ?: current.creatorNiche,
            updatedAtMs = now,
            schemaVersion = AppDatabase.SCHEMA_VERSION
        )
        profileDao.upsertProfile(updated)
    }

    suspend fun recordMediaSelection(
        selection: MediaSelection,
        mimeType: String,
        prepared: PreparedMediaPayload? = null,
        projectId: Long? = null,
        savedPostId: Long? = null
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val checksum = LocalJsonCodec.sha256(
            "${selection.uri}|${selection.displayName}|${selection.sizeBytes}|${selection.durationMs}"
        )
        mediaDao.insertAsset(
            MediaAssetEntity(
                projectId = projectId,
                savedPostId = savedPostId,
                localUriString = selection.uri.toString(),
                displayName = selection.displayName.take(200),
                mimeType = mimeType.ifBlank { if (selection.isVideo) "video/mp4" else "image/jpeg" },
                isVideo = selection.isVideo,
                durationMs = prepared?.durationMs ?: selection.durationMs,
                sizeBytes = prepared?.sizeBytes ?: selection.sizeBytes,
                widthPx = prepared?.widthPx ?: 0,
                heightPx = prepared?.heightPx ?: 0,
                sampledFrameCount = prepared?.frames?.size ?: 0,
                encodedPayloadBytes = prepared?.encodedPayloadBytes ?: 0L,
                cloudStoragePath = null,
                checksumSha256 = checksum,
                createdAtMs = now,
                schemaVersion = AppDatabase.SCHEMA_VERSION
            )
        )
    }

    suspend fun saveGeneratedBundleAtomic(
        bundle: GeneratedPostBundle,
        targetPlatforms: List<SocialPlatform>,
        nichePresetId: String? = null,
        mediaSelection: MediaSelection? = null,
        preparedMedia: PreparedMediaPayload? = null
    ): GeneratedPostBundle = withContext(Dispatchers.IO) {
        val validation = validatePostBundle(bundle)
        require(validation.isValid) { validation.errors.joinToString(" ") }

        val now = System.currentTimeMillis()
        val title = bundle.userIdea.trim()
            .ifBlank { bundle.mediaDisplayName ?: "${bundle.primaryPlatform.displayName} Draft" }
            .take(80)

        db.withTransaction {
            val projectId = projectDao.insertProject(
                VideoProjectEntity(
                    title = title,
                    nichePresetId = nichePresetId,
                    primaryPlatformId = bundle.primaryPlatform.id,
                    targetPlatformIdsCsv = targetPlatforms.distinct().joinToString(",") { it.id },
                    languageId = bundle.language.id,
                    ideaText = bundle.userIdea.trim(),
                    status = "saved",
                    latestPostId = null,
                    createdAtMs = bundle.createdAtMs,
                    updatedAtMs = now,
                    syncStatus = "local_only",
                    schemaVersion = AppDatabase.SCHEMA_VERSION
                )
            )
            val savedId = postDao.insertPost(bundle.toEntity(projectId = projectId))
            projectDao.updateProjectResult(
                projectId = projectId,
                status = "saved",
                latestPostId = savedId,
                updatedAtMs = now
            )
            if (mediaSelection != null || bundle.mediaUriString != null) {
                val uriStr = mediaSelection?.uri?.toString() ?: bundle.mediaUriString.orEmpty()
                val name = mediaSelection?.displayName ?: bundle.mediaDisplayName ?: "Media"
                val mime = preparedMedia?.mimeType
                    ?: if (bundle.isVideo) "video/mp4" else "image/jpeg"
                if (uriStr.isNotBlank()) {
                    mediaDao.insertAsset(
                        MediaAssetEntity(
                            projectId = projectId,
                            savedPostId = savedId,
                            localUriString = uriStr,
                            displayName = name.take(200),
                            mimeType = mime,
                            isVideo = preparedMedia?.isVideo ?: bundle.isVideo,
                            durationMs = preparedMedia?.durationMs ?: mediaSelection?.durationMs ?: 0L,
                            sizeBytes = preparedMedia?.sizeBytes ?: mediaSelection?.sizeBytes ?: 0L,
                            widthPx = preparedMedia?.widthPx ?: 0,
                            heightPx = preparedMedia?.heightPx ?: 0,
                            sampledFrameCount = preparedMedia?.frames?.size ?: 0,
                            encodedPayloadBytes = preparedMedia?.encodedPayloadBytes ?: 0L,
                            checksumSha256 = LocalJsonCodec.sha256("$uriStr|$name|$mime"),
                            createdAtMs = now,
                            schemaVersion = AppDatabase.SCHEMA_VERSION
                        )
                    )
                }
            }
            logDao.insertLog(
                ActivityLogEntity(
                    eventType = "POST_SAVED",
                    category = "storage",
                    severity = "info",
                    message = "Saved ${bundle.postsByPlatform.size} platform draft(s) for project #$projectId",
                    appVersion = BuildConfig.VERSION_NAME,
                    createdAtMs = now
                )
            )
            bundle.copy(id = savedId)
        }
    }

    suspend fun updateSavedPostAtomic(bundle: GeneratedPostBundle) = withContext(Dispatchers.IO) {
        if (bundle.id <= 0L) return@withContext
        val validation = validatePostBundle(bundle)
        require(validation.isValid) { validation.errors.joinToString(" ") }

        val encodedPosts = LocalJsonCodec.encodePostsMap(bundle.postsByPlatform)
        val encodedRules = LocalJsonCodec.encodeRulesResult(bundle.rulesCheck)
        val checksum = LocalJsonCodec.sha256(
            "${bundle.primaryPlatform}|${bundle.language}|${bundle.userIdea}|${bundle.variantNumber}|$encodedPosts|${encodedRules.orEmpty()}"
        )
        postDao.updatePostContentAndRules(
            id = bundle.id,
            postsJson = encodedPosts,
            rulesJson = encodedRules,
            updatedAtMs = System.currentTimeMillis(),
            checksum = checksum
        )
    }

    suspend fun recordGenerationProject(
        bundle: GeneratedPostBundle,
        targetPlatforms: List<SocialPlatform>,
        nichePresetId: String?,
        mediaSelection: MediaSelection?,
        preparedMedia: PreparedMediaPayload?
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val title = bundle.userIdea.trim()
            .ifBlank { bundle.mediaDisplayName ?: "${bundle.primaryPlatform.displayName} Draft" }
            .take(80)
        db.withTransaction {
            val projectId = projectDao.insertProject(
                VideoProjectEntity(
                    title = title,
                    nichePresetId = nichePresetId,
                    primaryPlatformId = bundle.primaryPlatform.id,
                    targetPlatformIdsCsv = targetPlatforms.distinct().joinToString(",") { it.id },
                    languageId = bundle.language.id,
                    ideaText = bundle.userIdea.trim(),
                    status = "generated",
                    latestPostId = null,
                    createdAtMs = now,
                    updatedAtMs = now,
                    syncStatus = "local_only",
                    schemaVersion = AppDatabase.SCHEMA_VERSION
                )
            )
            if (mediaSelection != null) {
                recordMediaSelection(
                    selection = mediaSelection,
                    mimeType = preparedMedia?.mimeType
                        ?: if (mediaSelection.isVideo) "video/mp4" else "image/jpeg",
                    prepared = preparedMedia,
                    projectId = projectId,
                    savedPostId = null
                )
            }
            projectId
        }
    }

    suspend fun deleteSavedPost(id: Long) = withContext(Dispatchers.IO) {
        postDao.deletePostById(id)
    }

    suspend fun deleteAllUserDataAtomic() = withContext(Dispatchers.IO) {
        db.withTransaction {
            postDao.deleteAllPosts()
            projectDao.deleteAllProjects()
            mediaDao.deleteAllAssets()
            chatDao.deleteAllThreads()
            profileDao.deleteAllProfiles()
            logDao.deleteAllLogs()
        }
    }

    companion object {
        fun inferMimeType(context: Context, uri: Uri, isVideo: Boolean): String =
            context.contentResolver.getType(uri)
                ?.takeIf { it.isNotBlank() }
                ?: if (isVideo) "video/mp4" else "image/jpeg"
    }
}
