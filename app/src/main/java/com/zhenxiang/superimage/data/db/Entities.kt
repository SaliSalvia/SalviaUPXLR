package com.zhenxiang.superimage.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

object QueueStatus {
    const val PENDING = 0
    const val RUNNING = 1
    const val COMPLETED = 2
    const val FAILED = 3
    const val CANCELLED = 4
}

@Entity(tableName = "queue_items")
data class QueueItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val originalFileName: String,
    val tempFileName: String,
    val width: Int,
    val height: Int,
    val modelId: Int,
    val formatId: Int,
    val profileId: Int,
    val backendId: Int,
    val status: Int = QueueStatus.PENDING,
    val progress: Float = -1f,
    val estimatedMillisLeft: Long = -1L,
    val errorCode: Int = 0,
    val outputUri: String? = null,
    val historyId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "history_items")
data class HistoryItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val originalFileName: String,
    val outputUri: String,
    val beforePreviewPath: String?,
    val width: Int,
    val height: Int,
    val outputWidth: Int,
    val outputHeight: Int,
    val modelId: Int,
    val formatId: Int,
    val executionTimeMs: Long,
    val backendUsed: String,
    val tileSizeUsed: Int,
    val thermalThrottled: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)
