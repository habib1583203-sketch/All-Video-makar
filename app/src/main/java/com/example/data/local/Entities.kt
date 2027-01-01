package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "saved_posts",
    indices = [
        Index(value = ["createdAtMs"]),
        Index(value = ["projectId"])
    ]
)
data class SavedPostEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val createdAtMs: Long,
    val primaryPlatformId: String,
    val languageId: String,
    val userIdea: String,
    val mediaUriString: String?,
    val mediaDisplayName: String?,
    val isVideo: Boolean,
    val variantNumber: Int,
    val postsJson: String,
    val rulesJson: String?,
    @ColumnInfo(defaultValue = "NULL") val projectId: Long? = null,
    @ColumnInfo(defaultValue = "0") val updatedAtMs: Long = createdAtMs,
    @ColumnInfo(defaultValue = "") val contentChecksum: String = "",
    @ColumnInfo(defaultValue = "local_only") val syncStatus: String = "local_only",
    @ColumnInfo(defaultValue = "NULL") val cloudDocId: String? = null,
    @ColumnInfo(defaultValue = "2") val schemaVersion: Int = 2
)

@Entity(tableName = "chat_threads")
data class ChatThreadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    @ColumnInfo(defaultValue = "2") val schemaVersion: Int = 2
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatThreadEntity::class,
            parentColumns = ["id"],
            childColumns = ["threadId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("threadId")]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val threadId: Long,
    val isUser: Boolean,
    val text: String,
    val createdAtMs: Long,
    val sharedContextLabel: String? = null,
    val pendingChangeField: String? = null,
    val pendingChangeValue: String? = null,
    val pendingChangeReason: String? = null,
    val changeApplied: Boolean = false,
    val changeDismissed: Boolean = false,
    @ColumnInfo(defaultValue = "") val modelUsed: String = ""
)

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val id: String = "local_default",
    val displayName: String = "Creator",
    val creatorNiche: String = "",
    val defaultPlatformId: String = "tiktok",
    val defaultLanguageId: String = "english",
    val themeModeId: String = "dark",
    val accentColorId: String = "orange",
    val authProvider: String = "local_only",
    val cloudUid: String? = null,
    val syncEnabled: Boolean = false,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    @ColumnInfo(defaultValue = "2") val schemaVersion: Int = 2
)

@Entity(
    tableName = "video_projects",
    indices = [Index(value = ["updatedAtMs"])]
)
data class VideoProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val nichePresetId: String? = null,
    val primaryPlatformId: String,
    val targetPlatformIdsCsv: String,
    val languageId: String,
    val ideaText: String,
    val status: String = "generated",
    val latestPostId: Long? = null,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    @ColumnInfo(defaultValue = "local_only") val syncStatus: String = "local_only",
    @ColumnInfo(defaultValue = "NULL") val cloudDocId: String? = null,
    @ColumnInfo(defaultValue = "2") val schemaVersion: Int = 2
)

@Entity(
    tableName = "media_assets",
    indices = [
        Index(value = ["projectId"]),
        Index(value = ["savedPostId"]),
        Index(value = ["createdAtMs"])
    ]
)
data class MediaAssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long? = null,
    val savedPostId: Long? = null,
    val localUriString: String,
    val displayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val sampledFrameCount: Int = 0,
    val encodedPayloadBytes: Long = 0L,
    val cloudStoragePath: String? = null,
    val checksumSha256: String = "",
    val createdAtMs: Long,
    @ColumnInfo(defaultValue = "2") val schemaVersion: Int = 2
)

@Entity(tableName = "app_config")
data class AppConfigEntity(
    @PrimaryKey val configKey: String = "active_runtime",
    val configVersion: Int = 1,
    val minSupportedAppVersion: String = "H1.0",
    val minSupportedDbSchema: Int = 1,
    val featureFlagsJson: String = "{}",
    val modelOrderCsv: String = "",
    val maintenanceBanner: String = "",
    val source: String = "bundled_default",
    val fetchedAtMs: Long = 0L,
    val checksumSha256: String = ""
)

@Entity(
    tableName = "activity_logs",
    indices = [Index(value = ["createdAtMs"]), Index(value = ["category"])]
)
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val eventType: String,
    val category: String,
    val severity: String,
    val message: String,
    val metadataJson: String = "{}",
    val appVersion: String = "",
    val createdAtMs: Long
)
