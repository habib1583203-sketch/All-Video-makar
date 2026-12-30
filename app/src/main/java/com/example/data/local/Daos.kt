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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPost(post: SavedPostEntity): Long

    @Query("UPDATE saved_posts SET postsJson = :postsJson, rulesJson = :rulesJson WHERE id = :id")
    suspend fun updatePostContentAndRules(id: Long, postsJson: String, rulesJson: String?)

    @Query("DELETE FROM saved_posts WHERE id = :id")
    suspend fun deletePostById(id: Long)

    @Query("DELETE FROM saved_posts")
    suspend fun deleteAllPosts()
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_threads ORDER BY updatedAtMs DESC")
    fun observeThreads(): Flow<List<ChatThreadEntity>>

    @Query("SELECT * FROM chat_messages WHERE threadId = :threadId ORDER BY createdAtMs ASC, id ASC")
    fun observeMessagesForThread(threadId: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE threadId = :threadId ORDER BY createdAtMs ASC, id ASC")
    suspend fun getMessagesForThread(threadId: Long): List<ChatMessageEntity>

    @Insert
    suspend fun insertThread(thread: ChatThreadEntity): Long

    @Query("UPDATE chat_threads SET title = :title, updatedAtMs = :updatedAtMs WHERE id = :threadId")
    suspend fun updateThreadMeta(threadId: Long, title: String, updatedAtMs: Long)

    @Query("UPDATE chat_threads SET updatedAtMs = :updatedAtMs WHERE id = :threadId")
    suspend fun touchThread(threadId: Long, updatedAtMs: Long)

    @Insert
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("UPDATE chat_messages SET changeApplied = :applied, changeDismissed = :dismissed WHERE id = :messageId")
    suspend fun updateMessageChangeStatus(messageId: Long, applied: Boolean, dismissed: Boolean)

    @Query("DELETE FROM chat_threads WHERE id = :threadId")
    suspend fun deleteThread(threadId: Long)

    @Query("DELETE FROM chat_threads")
    suspend fun deleteAllThreads()
}
