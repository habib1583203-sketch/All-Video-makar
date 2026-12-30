package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "saved_posts")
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
    val rulesJson: String?
)

@Entity(tableName = "chat_threads")
data class ChatThreadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val createdAtMs: Long,
    val updatedAtMs: Long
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
    val changeDismissed: Boolean = false
)
