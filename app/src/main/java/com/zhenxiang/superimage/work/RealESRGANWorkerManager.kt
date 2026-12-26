package com.zhenxiang.superimage.work

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.zhenxiang.superimage.data.UpscaleRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Coordinates the single sequential batch upscaling worker backed by Room queue items.
 */
class RealESRGANWorkerManager(
    private val context: Context,
    private val repository: UpscaleRepository
) {
    private val workManager = WorkManager.getInstance(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun ensureRunning() {
        val request = OneTimeWorkRequestBuilder<RealESRGANWorker>().build()
        workManager.enqueueUniqueWork(UNIQUE_WORK_ID, ExistingWorkPolicy.KEEP, request)
    }

    fun cancelItem(id: Long) {
        scope.launch {
            repository.cancelItem(id)
        }
    }

    fun retryItem(id: Long) {
        scope.launch {
            repository.retryItem(id)
            ensureRunning()
        }
    }

    fun deleteQueueItem(id: Long) {
        scope.launch {
            repository.deleteQueueItem(id)
        }
    }

    fun cancelAll() {
        scope.launch {
            repository.cancelAllActive()
            workManager.cancelUniqueWork(UNIQUE_WORK_ID)
        }
    }

    fun clearFinished() {
        scope.launch {
            repository.clearFinishedQueue()
        }
    }

    fun createTempImageFile(): File = repository.createTempFile()

    fun deleteTempImageFile(file: File) {
        scope.launch {
            val active = repository.countActive()
            if (active == 0) {
                file.delete()
            }
        }
    }

    suspend fun cleanTempFiles() = withContext(Dispatchers.IO) {
        repository.cleanOrphanTempFiles()
    }

    companion object {
        const val UNIQUE_WORK_ID = "salvia_upxlr_batch_upscale"
    }
}
