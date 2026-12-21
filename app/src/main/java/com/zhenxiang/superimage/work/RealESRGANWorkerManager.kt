package com.zhenxiang.superimage.work

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.lifecycle.asFlow
import androidx.work.WorkManager
import com.zhenxiang.realesrgan.JNIProgressTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Tracks the single upscaling job and its progress.
 */
class RealESRGANWorkerManager(private val context: Context) {

    private val workManager = WorkManager.getInstance(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _currentWork = MutableStateFlow<TrackedWork?>(null)
    val currentWork: StateFlow<TrackedWork?> = _currentWork.asStateFlow()

    private var enqueueJob: Job? = null
    private var observerJob: Job? = null

    fun beginWork(input: RealESRGANWorker.InputData) {
        if (enqueueJob?.isActive == true || observerJob?.isActive == true) {
            return
        }
        enqueueJob = scope.launch {
            val workInProgress = withContext(Dispatchers.IO) {
                runCatching {
                    workManager.getWorkInfosForUniqueWork(UNIQUE_WORK_ID).await().any {
                        it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED
                    }
                }.getOrDefault(false)
            }
            if (workInProgress) {
                enqueueJob = null
                return@launch
            }

            val request = OneTimeWorkRequestBuilder<RealESRGANWorker>()
                .setInputData(input.toWorkData())
                .build()

            withContext(Dispatchers.IO) {
                workManager.enqueueUniqueWork(UNIQUE_WORK_ID, ExistingWorkPolicy.KEEP, request)
            }

            _currentWork.value = TrackedWork(
                input,
                RealESRGANWorker.Progress.Running(
                    JNIProgressTracker.INDETERMINATE_PROGRESS,
                    JNIProgressTracker.INDETERMINATE_TIME
                )
            )
            observe(request.id, input)
            enqueueJob = null
        }
    }

    private fun observe(workId: UUID, input: RealESRGANWorker.InputData) {
        observerJob?.cancel()
        observerJob = scope.launch {
            workManager.getWorkInfoByIdLiveData(workId).asFlow().collect { workInfo ->
                val progress = workInfo?.let { RealESRGANWorker.Progress.fromWorkInfo(it) }
                _currentWork.value = progress?.let { TrackedWork(input, it) }
                if (progress == null || progress !is RealESRGANWorker.Progress.Running) {
                    observerJob = null
                    currentCoroutineContext().cancel()
                }
            }
        }
    }

    fun cancelWork() {
        workManager.cancelUniqueWork(UNIQUE_WORK_ID)
    }

    /**
     * Forget the finished job so its dialog is not shown again.
     *
     * @return whether a finished job was cleared
     */
    fun clearCompleted(): Boolean {
        val work = _currentWork.value ?: return false
        if (work.progress is RealESRGANWorker.Progress.Running) {
            return false
        }
        _currentWork.value = null
        return true
    }

    fun createTempImageFile(): File {
        val tempDir = getTempDir(context)
        if (!tempDir.isDirectory) {
            tempDir.delete()
            tempDir.mkdirs()
        }
        return File(tempDir, UUID.randomUUID().toString()).apply { createNewFile() }
    }

    /**
     * Delete a temp image file unless the running job uses it.
     *
     * @return whether the file was kept because the job uses it
     */
    fun deleteTempImageFile(file: File): Boolean {
        val inUse = _currentWork.value?.let {
            it.progress is RealESRGANWorker.Progress.Running && it.input.tempFileName == file.name
        } ?: false
        if (!inUse) {
            file.delete()
        }
        return inUse
    }

    suspend fun cleanTempFiles() = withContext(Dispatchers.IO) {
        getTempDir(context).deleteRecursively()
        Unit
    }

    companion object {
        const val UNIQUE_WORK_ID = "resrgan_upscale"

        private fun getTempDir(context: Context) = File(context.noBackupFilesDir, "temp_images")

        fun getTempFile(context: Context, fileName: String): File =
            File(getTempDir(context), fileName)
    }
}

data class TrackedWork(
    val input: RealESRGANWorker.InputData,
    val progress: RealESRGANWorker.Progress
)
