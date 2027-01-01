package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedPostDao {
    @Query("SELECT * FROM saved_posts ORDER BY createdAtMs DESC")
    fun observeAllPosts(): Flow<List<SavedPostEntity>>

    @Query("SELECT * FROM saved_posts ORDER BY createdAtMs DESC")
    suspend fun getAllPostsOnce(): List<SavedPostEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPost(post: SavedPostEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(posts: List<SavedPostEntity>)

    @Query("UPDATE saved_posts SET postsJson = :postsJson, rulesJson = :rulesJson, updatedAtMs = :updatedAtMs, contentChecksum = :checksum WHERE id = :id")
    suspend fun updatePostContentAndRules(
        id: Long,
        postsJson: String,
        rulesJson: String?,
        updatedAtMs: Long = System.currentTimeMillis(),
        checksum: String = ""
    )

    @Query("SELECT COUNT(*) FROM saved_posts")
    suspend fun countPosts(): Int

    @Query("DELETE FROM saved_posts WHERE id = :id")
    suspend fun deletePostById(id: Long)

    @Query("DELETE FROM saved_posts")
    suspend fun deleteAllPosts()
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_threads ORDER BY updatedAtMs DESC")
    fun observeThreads(): Flow<List<ChatThreadEntity>>

    @Query("SELECT * FROM chat_threads ORDER BY updatedAtMs DESC")
    suspend fun getAllThreadsOnce(): List<ChatThreadEntity>

    @Query("SELECT * FROM chat_messages WHERE threadId = :threadId ORDER BY createdAtMs ASC, id ASC")
    fun observeMessagesForThread(threadId: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE threadId = :threadId ORDER BY createdAtMs ASC, id ASC")
    suspend fun getMessagesForThread(threadId: Long): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages ORDER BY id ASC")
    suspend fun getAllMessagesOnce(): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertThread(thread: ChatThreadEntity): Long

    @Query("UPDATE chat_threads SET title = :title, updatedAtMs = :updatedAtMs WHERE id = :threadId")
    suspend fun updateThreadMeta(threadId: Long, title: String, updatedAtMs: Long)

    @Query("UPDATE chat_threads SET updatedAtMs = :updatedAtMs WHERE id = :threadId")
    suspend fun touchThread(threadId: Long, updatedAtMs: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("UPDATE chat_messages SET changeApplied = :applied, changeDismissed = :dismissed WHERE id = :messageId")
    suspend fun updateMessageChangeStatus(messageId: Long, applied: Boolean, dismissed: Boolean)

    @Query("DELETE FROM chat_threads WHERE id = :threadId")
    suspend fun deleteThread(threadId: Long)

    @Query("DELETE FROM chat_threads")
    suspend fun deleteAllThreads()
}

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profiles WHERE id = :id LIMIT 1")
    fun observeProfile(id: String = "local_default"): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfileOnce(id: String = "local_default"): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query("DELETE FROM user_profiles")
    suspend fun deleteAllProfiles()
}

@Dao
interface VideoProjectDao {
    @Query("SELECT * FROM video_projects ORDER BY updatedAtMs DESC")
    fun observeAllProjects(): Flow<List<VideoProjectEntity>>

    @Query("SELECT * FROM video_projects ORDER BY updatedAtMs DESC")
    suspend fun getAllProjectsOnce(): List<VideoProjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: VideoProjectEntity): Long

    @Query("UPDATE video_projects SET status = :status, latestPostId = :latestPostId, updatedAtMs = :updatedAtMs WHERE id = :projectId")
    suspend fun updateProjectResult(projectId: Long, status: String, latestPostId: Long?, updatedAtMs: Long)

    @Query("DELETE FROM video_projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: Long)

    @Query("DELETE FROM video_projects")
    suspend fun deleteAllProjects()
}

@Dao
interface MediaAssetDao {
    @Query("SELECT * FROM media_assets ORDER BY createdAtMs DESC")
    fun observeAllAssets(): Flow<List<MediaAssetEntity>>

    @Query("SELECT * FROM media_assets ORDER BY createdAtMs DESC")
    suspend fun getAllAssetsOnce(): List<MediaAssetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAsset(asset: MediaAssetEntity): Long

    @Query("DELETE FROM media_assets")
    suspend fun deleteAllAssets()
}

@Dao
interface AppConfigDao {
    @Query("SELECT * FROM app_config WHERE configKey = :key LIMIT 1")
    fun observeConfig(key: String = "active_runtime"): Flow<AppConfigEntity?>

    @Query("SELECT * FROM app_config WHERE configKey = :key LIMIT 1")
    suspend fun getConfigOnce(key: String = "active_runtime"): AppConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: AppConfigEntity)

    @Query("DELETE FROM app_config")
    suspend fun deleteAllConfig()
}

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM activity_logs ORDER BY createdAtMs DESC, id DESC LIMIT :limit")
    fun observeRecentLogs(limit: Int = 100): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs ORDER BY createdAtMs DESC, id DESC LIMIT :limit")
    suspend fun getRecentLogsOnce(limit: Int = 100): List<ActivityLogEntity>

    @Query("SELECT COUNT(*) FROM activity_logs")
    suspend fun countLogs(): Int

    @Insert
    suspend fun insertLog(log: ActivityLogEntity): Long

    @Query("DELETE FROM activity_logs WHERE id NOT IN (SELECT id FROM activity_logs ORDER BY createdAtMs DESC, id DESC LIMIT :keepCount)")
    suspend fun pruneOldLogs(keepCount: Int = 200)

    @Query("DELETE FROM activity_logs")
    suspend fun deleteAllLogs()
}
