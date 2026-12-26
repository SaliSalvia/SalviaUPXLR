package com.zhenxiang.superimage.data

import android.content.Context
import com.zhenxiang.superimage.data.db.HistoryItemEntity
import com.zhenxiang.superimage.data.db.QueueItemEntity
import com.zhenxiang.superimage.data.db.QueueStatus
import com.zhenxiang.superimage.data.db.UpscaleDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Single source of truth for the offline batch upscaling queue and completed output history.
 */
class UpscaleRepository(
    private val context: Context,
    private val dao: UpscaleDao
) {
    val queueFlow: Flow<List<QueueItemEntity>> = dao.observeQueue()
    val historyFlow: Flow<List<HistoryItemEntity>> = dao.observeHistory()

    fun getTempDir(): File = File(context.noBackupFilesDir, "temp_images").apply {
        if (!isDirectory) {
            delete()
            mkdirs()
        }
    }

    fun getTempFile(fileName: String): File = File(getTempDir(), fileName)

    fun createTempFile(): File = File(getTempDir(), UUID.randomUUID().toString()).apply { createNewFile() }

    fun createPreviewFile(): File {
        val dir = File(context.filesDir, "compare_previews").apply {
            if (!isDirectory) {
                delete()
                mkdirs()
            }
        }
        return File(dir, "${UUID.randomUUID()}.jpg")
    }

    suspend fun enqueueItems(items: List<QueueItemEntity>): List<Long> = dao.insertQueueItems(items)

    suspend fun nextPending(): QueueItemEntity? = dao.nextPendingItem()

    suspend fun countActive(): Int = dao.countActiveQueue()

    suspend fun updateProgress(id: Long, progress: Float, estimatedMillisLeft: Long) =
        dao.updateQueueProgress(id, QueueStatus.RUNNING, progress, estimatedMillisLeft)

    suspend fun markFailed(id: Long, errorCode: Int) =
        dao.updateQueueProgress(id, QueueStatus.FAILED, -1f, -1L, errorCode)

    suspend fun markCompleted(id: Long, outputUri: String, historyItem: HistoryItemEntity): Long {
        val historyId = dao.insertHistoryItem(historyItem)
        dao.markQueueCompleted(id, QueueStatus.COMPLETED, outputUri, historyId)
        return historyId
    }

    suspend fun retryItem(id: Long) = dao.retryQueueItem(id)

    suspend fun cancelItem(id: Long) = dao.cancelQueueItem(id)

    suspend fun cancelAllActive() = dao.cancelAllActiveQueue()

    suspend fun deleteQueueItem(id: Long) = withContext(Dispatchers.IO) {
        val item = dao.getQueueItemById(id)
        dao.deleteQueueItem(id)
        if (item != null && item.status != QueueStatus.RUNNING) {
            getTempFile(item.tempFileName).delete()
        }
    }

    suspend fun clearFinishedQueue() = withContext(Dispatchers.IO) {
        dao.clearFinishedQueue()
        cleanOrphanTempFiles()
    }

    suspend fun getHistoryById(id: Long): HistoryItemEntity? = dao.getHistoryItemById(id)

    suspend fun deleteHistoryItem(id: Long) = withContext(Dispatchers.IO) {
        val item = dao.getHistoryItemById(id)
        dao.deleteHistoryItem(id)
        item?.beforePreviewPath?.let { path -> File(path).delete() }
    }

    suspend fun clearAllHistory() = withContext(Dispatchers.IO) {
        val paths = dao.getAllPreviewPaths()
        dao.clearAllHistory()
        paths.forEach { File(it).delete() }
    }

    suspend fun cleanOrphanTempFiles() = withContext(Dispatchers.IO) {
        val activeNames = dao.getActiveTempFileNames().toSet()
        getTempDir().listFiles()?.forEach { file ->
            if (file.name !in activeNames) {
                file.delete()
            }
        }
    }

    suspend fun getQueueItemById(id: Long): QueueItemEntity? = dao.getQueueItemById(id)
}
