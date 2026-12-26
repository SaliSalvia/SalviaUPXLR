package com.zhenxiang.superimage.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UpscaleDao {

    // Queue
    @Query("SELECT * FROM queue_items ORDER BY createdAt ASC, id ASC")
    fun observeQueue(): Flow<List<QueueItemEntity>>

    @Query("SELECT * FROM queue_items WHERE status = :pending ORDER BY createdAt ASC, id ASC LIMIT 1")
    suspend fun nextPendingItem(pending: Int = QueueStatus.PENDING): QueueItemEntity?

    @Query("SELECT COUNT(*) FROM queue_items WHERE status = :pending OR status = :running")
    suspend fun countActiveQueue(
        pending: Int = QueueStatus.PENDING,
        running: Int = QueueStatus.RUNNING
    ): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQueueItems(items: List<QueueItemEntity>): List<Long>

    @Query("UPDATE queue_items SET status = :status, progress = :progress, estimatedMillisLeft = :estimatedMillisLeft, errorCode = :errorCode WHERE id = :id AND status != :cancelled")
    suspend fun updateQueueProgress(
        id: Long,
        status: Int,
        progress: Float,
        estimatedMillisLeft: Long,
        errorCode: Int = 0,
        cancelled: Int = QueueStatus.CANCELLED
    )

    @Query("UPDATE queue_items SET status = :status, progress = 100, estimatedMillisLeft = 0, outputUri = :outputUri, historyId = :historyId WHERE id = :id")
    suspend fun markQueueCompleted(
        id: Long,
        status: Int = QueueStatus.COMPLETED,
        outputUri: String,
        historyId: Long
    )

    @Query("UPDATE queue_items SET status = :pending, progress = -1, estimatedMillisLeft = -1, errorCode = 0 WHERE id = :id")
    suspend fun retryQueueItem(id: Long, pending: Int = QueueStatus.PENDING)

    @Query("UPDATE queue_items SET status = :cancelled, progress = -1, estimatedMillisLeft = -1 WHERE status = :pending OR status = :running")
    suspend fun cancelAllActiveQueue(
        cancelled: Int = QueueStatus.CANCELLED,
        pending: Int = QueueStatus.PENDING,
        running: Int = QueueStatus.RUNNING
    )

    @Query("UPDATE queue_items SET status = :cancelled, progress = -1, estimatedMillisLeft = -1 WHERE id = :id AND (status = :pending OR status = :running)")
    suspend fun cancelQueueItem(
        id: Long,
        cancelled: Int = QueueStatus.CANCELLED,
        pending: Int = QueueStatus.PENDING,
        running: Int = QueueStatus.RUNNING
    )

    @Query("SELECT * FROM queue_items WHERE id = :id LIMIT 1")
    suspend fun getQueueItemById(id: Long): QueueItemEntity?

    @Query("DELETE FROM queue_items WHERE id = :id")
    suspend fun deleteQueueItem(id: Long)

    @Query("DELETE FROM queue_items WHERE status = :completed OR status = :failed OR status = :cancelled")
    suspend fun clearFinishedQueue(
        completed: Int = QueueStatus.COMPLETED,
        failed: Int = QueueStatus.FAILED,
        cancelled: Int = QueueStatus.CANCELLED
    )

    @Query("SELECT tempFileName FROM queue_items WHERE status = :pending OR status = :running")
    suspend fun getActiveTempFileNames(
        pending: Int = QueueStatus.PENDING,
        running: Int = QueueStatus.RUNNING
    ): List<String>

    // History
    @Query("SELECT * FROM history_items ORDER BY createdAt DESC, id DESC")
    fun observeHistory(): Flow<List<HistoryItemEntity>>

    @Query("SELECT * FROM history_items WHERE id = :id LIMIT 1")
    suspend fun getHistoryItemById(id: Long): HistoryItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistoryItem(item: HistoryItemEntity): Long

    @Query("DELETE FROM history_items WHERE id = :id")
    suspend fun deleteHistoryItem(id: Long)

    @Query("DELETE FROM history_items")
    suspend fun clearAllHistory()

    @Query("SELECT beforePreviewPath FROM history_items WHERE beforePreviewPath IS NOT NULL")
    suspend fun getAllPreviewPaths(): List<String>
}
