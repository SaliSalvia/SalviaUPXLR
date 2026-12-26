package com.zhenxiang.superimage.work

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.zhenxiang.realesrgan.ComputeBackend
import com.zhenxiang.realesrgan.JNIProgressTracker
import com.zhenxiang.realesrgan.PerformanceProfile
import com.zhenxiang.realesrgan.RealESRGAN
import com.zhenxiang.realesrgan.UpscalingModel
import com.zhenxiang.realesrgan.UpscalingResult
import com.zhenxiang.realesrgan.computeOptimalTileSize
import com.zhenxiang.superimage.BuildConfig
import com.zhenxiang.superimage.R
import com.zhenxiang.superimage.SuperImageApplication
import com.zhenxiang.superimage.data.db.HistoryItemEntity
import com.zhenxiang.superimage.data.db.QueueItemEntity
import com.zhenxiang.superimage.data.db.QueueStatus
import com.zhenxiang.superimage.shared.model.OutputFormat
import com.zhenxiang.superimage.utils.FileUtils
import com.zhenxiang.superimage.utils.IntentUtils
import com.zhenxiang.superimage.utils.ThermalLevel
import com.zhenxiang.superimage.utils.TimeUtils
import com.zhenxiang.superimage.utils.addFileNameSuffix
import com.zhenxiang.superimage.utils.compress
import com.zhenxiang.superimage.utils.replaceFileExtension
import com.zhenxiang.superimage.utils.saveComparePreview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Processes all pending Room queue items sequentially in the background.
 * Reuses loaded model weights when consecutive items share the same [UpscalingModel]
 * and monitors device thermals between tiles and items.
 */
class RealESRGANWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    private val graph get() = (applicationContext as SuperImageApplication).graph
    private val repository get() = graph.upscaleRepository
    private val thermalMonitor get() = graph.thermalMonitor
    private val realESRGAN = RealESRGAN()
    private val notificationManager = NotificationManagerCompat.from(context)
    private val notificationPermissionGranted =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

    private val progressNotificationBuilder by lazy {
        NotificationCompat.Builder(applicationContext, PROGRESS_NOTIFICATION_CHANNEL_ID)
    }

    private var cachedModelId: Int? = null
    private var cachedModelData: ByteArray? = null
    private var lastProgressDispatchMs: Long = 0L

    @SuppressLint("MissingPermission")
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        var processedCount = 0
        var lastErrorCount = 0
        var lastOutputUri: Uri? = null

        val cacheDir = File(applicationContext.cacheDir, "mnn_cache").apply { mkdirs() }
        val preferredAutoBackend = runCatching {
            graph.settingsRepository.settings.first().preferredAutoBackend
        }.getOrNull()

        try {
            while (true) {
                coroutineContext.ensureActive()
                val item = repository.nextPending() ?: break

                val model = UpscalingModel.VALUES.firstOrNull { it.id == item.modelId }
                val format = OutputFormat.VALUES.firstOrNull { it.id == item.formatId }
                val profile = PerformanceProfile.VALUES.firstOrNull { it.id == item.profileId }
                    ?: PerformanceProfile.BALANCED
                val backend = ComputeBackend.VALUES.firstOrNull { it.id == item.backendId }
                    ?: ComputeBackend.AUTO

                if (model == null || format == null) {
                    repository.markFailed(item.id, InterpreterErrorCodes.UNKNOWN)
                    lastErrorCount++
                    continue
                }

                // Brief inter-item cool-down if device is hot after previous item
                if (processedCount > 0) {
                    val cooldown = when (thermalMonitor.currentLevel()) {
                        ThermalLevel.NORMAL -> 0L
                        ThermalLevel.WARM -> 350L
                        ThermalLevel.HOT -> 900L
                        ThermalLevel.CRITICAL -> 1800L
                    }
                    if (cooldown > 0L) delay(cooldown)
                }

                repository.updateProgress(item.id, JNIProgressTracker.INDETERMINATE_PROGRESS, JNIProgressTracker.INDETERMINATE_TIME)
                runCatching { setForeground(createForegroundInfo(item.originalFileName)) }

                val startMs = SystemClock.elapsedRealtime()
                val outcome = try {
                    processItem(item, model, format, profile, backend, preferredAutoBackend, cacheDir)
                } catch (e: CancellationException) {
                    repository.cancelItem(item.id)
                    throw e
                } catch (e: OutOfMemoryError) {
                    ItemOutcome.Failed(InterpreterErrorCodes.OUT_OF_MEMORY)
                } catch (e: Exception) {
                    ItemOutcome.Failed(InterpreterErrorCodes.UNKNOWN)
                }
                val executionTimeMs = SystemClock.elapsedRealtime() - startMs

                when (outcome) {
                    is ItemOutcome.Success -> {
                        val historyItem = HistoryItemEntity(
                            originalFileName = item.originalFileName,
                            outputUri = outcome.outputUri.toString(),
                            beforePreviewPath = outcome.beforePreviewPath,
                            width = outcome.inputWidth,
                            height = outcome.inputHeight,
                            outputWidth = outcome.outputWidth,
                            outputHeight = outcome.outputHeight,
                            modelId = model.id,
                            formatId = format.id,
                            executionTimeMs = executionTimeMs,
                            backendUsed = outcome.result.backendUsed,
                            tileSizeUsed = outcome.result.tileSizeUsed,
                            thermalThrottled = outcome.result.thermalThrottled
                        )
                        repository.markCompleted(item.id, outcome.outputUri.toString(), historyItem)
                        repository.getTempFile(item.tempFileName).delete()
                        lastOutputUri = outcome.outputUri
                        processedCount++
                    }
                    is ItemOutcome.Cancelled -> {
                        repository.cancelItem(item.id)
                    }
                    is ItemOutcome.Failed -> {
                        repository.markFailed(item.id, outcome.errorCode)
                        lastErrorCount++
                    }
                }
            }
        } finally {
            realESRGAN.releaseSessionCache()
            cachedModelId = null
            cachedModelData = null
        }

        if (
            (processedCount > 0 || lastErrorCount > 0) &&
            notificationPermissionGranted &&
            !ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            runCatching {
                notificationManager.notify(
                    RESULT_NOTIFICATION_ID,
                    buildResultNotification(processedCount, lastErrorCount, lastOutputUri)
                )
            }
        }

        Result.success()
    }

    private suspend fun processItem(
        item: QueueItemEntity,
        model: UpscalingModel,
        format: OutputFormat,
        profile: PerformanceProfile,
        backend: ComputeBackend,
        preferredAutoBackend: ComputeBackend?,
        cacheDir: File
    ): ItemOutcome {
        val inputFile = repository.getTempFile(item.tempFileName)
        if (!inputFile.isFile) {
            return ItemOutcome.Failed(InterpreterErrorCodes.INPUT_IMAGE)
        }

        val bounds = readImageBounds(inputFile)
            ?: return ItemOutcome.Failed(InterpreterErrorCodes.INPUT_IMAGE)

        val runtime = Runtime.getRuntime()
        val availableBytes = runtime.maxMemory() - (runtime.totalMemory() - runtime.freeMemory())
        if (!hasEnoughMemory(bounds.first, bounds.second, model.scale, availableBytes)) {
            return ItemOutcome.Failed(InterpreterErrorCodes.OUT_OF_MEMORY)
        }

        val modelData = getOrLoadModelData(model)
        val tileSize = computeOptimalTileSize(bounds.first, bounds.second, profile, availableBytes)

        var inputBitmap: Bitmap? = null
        var outputBitmap: Bitmap? = null
        var beforePreviewPath: String? = null

        try {
            val decoded = decodeInputImage(inputFile)
                ?: return ItemOutcome.Failed(InterpreterErrorCodes.INPUT_IMAGE)
            inputBitmap = decoded

            val previewFile = repository.createPreviewFile()
            val scaled = Bitmap.createBitmap(
                decoded.width * model.scale,
                decoded.height * model.scale,
                Bitmap.Config.ARGB_8888
            )
            outputBitmap = scaled

            val progressTracker = JNIProgressTracker()
            val (result, previewSaved) = coroutineScope {
                val previewDeferred = async(Dispatchers.IO) {
                    runCatching { decoded.saveComparePreview(previewFile) }.getOrDefault(false)
                }
                val progressJob = progressTracker.progressFlow
                    .onEach { updateProgress(item.id, it) }
                    .launchIn(this)
                val upscaleResult = try {
                    realESRGAN.runUpscalingOptimized(
                        progressTracker = progressTracker,
                        coroutineScope = this,
                        modelData = modelData,
                        scale = model.scale,
                        inputBitmap = decoded,
                        outputBitmap = scaled,
                        tileSize = tileSize,
                        backend = backend,
                        profile = profile,
                        thermalCooldownProvider = { thermalMonitor.cooldownDelayMs(profile) },
                        modelId = model.id,
                        preferredAutoBackend = preferredAutoBackend,
                        cacheDir = cacheDir
                    )
                } finally {
                    progressJob.cancel()
                }
                upscaleResult to previewDeferred.await()
            }
            if (previewSaved) {
                beforePreviewPath = previewFile.absolutePath
            }

            // Re-check whether user cancelled this specific item mid-flight
            val currentDbState = repository.getQueueItemById(item.id)
            if (currentDbState?.status == QueueStatus.CANCELLED) {
                beforePreviewPath?.let { File(it).delete() }
                return ItemOutcome.Cancelled
            }

            if (result.errorCode != 0) {
                beforePreviewPath?.let { File(it).delete() }
                return ItemOutcome.Failed(result.errorCode)
            }

            coroutineContext.ensureActive()

            val outputUri = saveOutputImage(item.originalFileName, scaled, format, model)
                ?: run {
                    beforePreviewPath?.let { File(it).delete() }
                    return ItemOutcome.Failed(InterpreterErrorCodes.SAVE_OUTPUT)
                }

            return ItemOutcome.Success(
                outputUri = outputUri,
                beforePreviewPath = beforePreviewPath,
                inputWidth = decoded.width,
                inputHeight = decoded.height,
                outputWidth = scaled.width,
                outputHeight = scaled.height,
                result = result
            )
        } finally {
            outputBitmap?.recycle()
            inputBitmap?.recycle()
        }
    }

    private fun getOrLoadModelData(model: UpscalingModel): ByteArray {
        val cached = cachedModelData
        if (cachedModelId == model.id && cached != null) {
            return cached
        }
        val loaded = runCatching {
            applicationContext.assets.open(model.assetPath).use { it.readBytes() }
        }.getOrDefault(ByteArray(0))
        cachedModelId = model.id
        cachedModelData = loaded
        return loaded
    }

    private fun readImageBounds(file: File): Pair<Int, Int>? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        file.inputStream().use { BitmapFactory.decodeStream(it, null, options) }
        return if (options.outWidth > 0 && options.outHeight > 0) {
            options.outWidth to options.outHeight
        } else {
            null
        }
    }

    private fun hasEnoughMemory(width: Int, height: Int, scale: Int, availableBytes: Long): Boolean {
        val requiredBytes = width.toLong() * height.toLong() * 4L * (scale.toLong() * scale + 1L)
        return requiredBytes <= (availableBytes * 0.85).toLong()
    }

    private fun decodeInputImage(file: File): Bitmap? {
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = file.inputStream().use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val oriented = runCatching {
            bitmap.transformWithExif(ExifInterface(file))
        }.getOrElse { bitmap }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && oriented.hasAlpha()) {
            oriented.flattenOnWhite()
        } else {
            oriented
        }
    }

    private fun createForegroundInfo(imageName: String): ForegroundInfo {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannelCompat.Builder(
                PROGRESS_NOTIFICATION_CHANNEL_ID,
                NotificationManagerCompat.IMPORTANCE_LOW
            )
                .setName(applicationContext.getString(R.string.upscaling_worker_progress_notification_channel_name))
                .build()
                .let { notificationManager.createNotificationChannel(it) }
        } else {
            progressNotificationBuilder.priority = NotificationCompat.PRIORITY_LOW
        }

        progressNotificationBuilder.clearActions()
        progressNotificationBuilder.apply {
            setTitleAndTicker(
                applicationContext.getString(R.string.upscaling_worker_notification_title, imageName)
            )
            setSmallIcon(R.drawable.outline_photo_size_select_large_24)
            setOngoing(true)
            setContentIntent(
                IntentUtils.mainActivityPendingIntent(
                    applicationContext,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
            addAction(
                R.drawable.baseline_close_24,
                applicationContext.getString(R.string.cancel),
                cancelWorkIntent
            )
        }

        return ForegroundInfo(PROGRESS_NOTIFICATION_ID, buildProgressNotification(null))
    }

    private fun buildProgressNotification(progress: JNIProgressTracker.Progress?): Notification =
        progressNotificationBuilder.apply {
            val value = progress?.value ?: JNIProgressTracker.INDETERMINATE_PROGRESS
            val estimatedMillisLeft = progress?.estimatedMillisLeft ?: JNIProgressTracker.INDETERMINATE_TIME

            if (value == JNIProgressTracker.INDETERMINATE_PROGRESS) {
                setProgress(100, 0, true)
            } else {
                setProgress(100, value.roundToInt(), false)
            }

            if (
                value == JNIProgressTracker.INDETERMINATE_PROGRESS ||
                estimatedMillisLeft == JNIProgressTracker.INDETERMINATE_TIME
            ) {
                setBigContentText(applicationContext.getString(R.string.upscaling_worker_notification_desc))
            } else {
                buildString {
                    append(
                        applicationContext.getString(
                            R.string.progress_and_estimated_time_template,
                            value.coerceAtMost(100f).roundToInt(),
                            TimeUtils.periodToString(applicationContext, estimatedMillisLeft)
                        )
                    )
                    append('\n')
                    append(applicationContext.getString(R.string.upscaling_worker_notification_desc))
                }.let { setBigContentText(it) }
            }
        }.build()

    @SuppressLint("MissingPermission")
    private suspend fun updateProgress(itemId: Long, progress: JNIProgressTracker.Progress) {
        val now = SystemClock.elapsedRealtime()
        val isBoundary = progress.value <= 0f || progress.value >= 100f
        if (!isBoundary && now - lastProgressDispatchMs < PROGRESS_THROTTLE_MS) {
            return
        }
        lastProgressDispatchMs = now
        repository.updateProgress(itemId, progress.value, progress.estimatedMillisLeft)
        if (notificationPermissionGranted) {
            runCatching {
                notificationManager.notify(
                    PROGRESS_NOTIFICATION_ID,
                    buildProgressNotification(progress)
                )
            }
        }
    }

    private fun buildResultNotification(
        succeeded: Int,
        failed: Int,
        lastOutputUri: Uri?
    ): Notification {
        val builder = NotificationCompat.Builder(applicationContext, RESULT_NOTIFICATION_CHANNEL_ID)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannelCompat.Builder(
                RESULT_NOTIFICATION_CHANNEL_ID,
                NotificationManagerCompat.IMPORTANCE_HIGH
            )
                .setName(applicationContext.getString(R.string.upscaling_worker_result_notification_channel_name))
                .build()
                .let { notificationManager.createNotificationChannel(it) }
        } else {
            builder.priority = NotificationCompat.PRIORITY_HIGH
        }

        val title = if (failed == 0) {
            applicationContext.getString(R.string.batch_complete_notification_title, succeeded)
        } else {
            applicationContext.getString(R.string.batch_complete_with_errors_title, succeeded, failed)
        }
        builder.apply {
            setTitleAndTicker(title)
            setSmallIcon(R.drawable.outline_photo_size_select_large_24)
            setContentText(applicationContext.getString(R.string.work_success_hint))
            setAutoCancel(true)
            setContentIntent(
                if (succeeded == 1 && lastOutputUri != null) {
                    IntentUtils.notificationPendingIntent(
                        applicationContext,
                        IntentUtils.viewImageIntent(lastOutputUri)
                    )
                } else {
                    IntentUtils.mainActivityPendingIntent(applicationContext)
                }
            )
        }
        return builder.build()
    }

    private fun saveOutputImage(
        originalFileName: String,
        bitmap: Bitmap,
        outputFormat: OutputFormat,
        upscalingModel: UpscalingModel
    ): Uri? {
        val outputFileName = originalFileName
            .addFileNameSuffix(upscalingModel.fileNameSuffix)
            .replaceFileExtension(outputFormat.formatExtension)

        val quality = if (outputFormat == OutputFormat.JPEG) 95 else 100
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveToMediaStore(outputFileName, bitmap, outputFormat, quality)
        } else {
            saveToPublicPictures(outputFileName, bitmap, outputFormat, quality)
        }
    }

    private fun saveToMediaStore(
        outputFileName: String,
        bitmap: Bitmap,
        outputFormat: OutputFormat,
        quality: Int
    ): Uri? {
        val resolver = applicationContext.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, outputFileName)
            put(MediaStore.Images.Media.MIME_TYPE, outputFormat.mimeType)
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}${File.separatorChar}$OUTPUT_FOLDER_NAME"
            )
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            ?: return null

        val written = runCatching {
            resolver.openOutputStream(uri)?.use { bitmap.compress(outputFormat, quality, it) } == true
        }.getOrDefault(false)

        if (!written) {
            runCatching { resolver.delete(uri, null, null) }
            return null
        }

        contentValues.clear()
        contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
        runCatching { resolver.update(uri, contentValues, null, null) }
        return uri
    }

    private fun saveToPublicPictures(
        outputFileName: String,
        bitmap: Bitmap,
        outputFormat: OutputFormat,
        quality: Int
    ): Uri? {
        val outputDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            OUTPUT_FOLDER_NAME
        )
        val dirReady = when {
            outputDir.isDirectory -> true
            outputDir.exists() -> false
            else -> outputDir.mkdir()
        }
        if (!dirReady) return null

        val outputFile = FileUtils.newFileAutoSuffix(outputDir, outputFileName)
        val written = runCatching {
            outputFile.outputStream().use { bitmap.compress(outputFormat, quality, it) }
        }.getOrDefault(false)
        if (!written) {
            outputFile.delete()
            return null
        }

        val uri = FileProvider.getUriForFile(
            applicationContext,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            outputFile
        )
        applicationContext.sendBroadcast(Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE, uri))
        return uri
    }

    private sealed interface ItemOutcome {
        data class Success(
            val outputUri: Uri,
            val beforePreviewPath: String?,
            val inputWidth: Int,
            val inputHeight: Int,
            val outputWidth: Int,
            val outputHeight: Int,
            val result: UpscalingResult
        ) : ItemOutcome

        data object Cancelled : ItemOutcome
        data class Failed(val errorCode: Int) : ItemOutcome
    }

    companion object {
        private const val PROGRESS_NOTIFICATION_CHANNEL_ID = "progress_ch"
        private const val RESULT_NOTIFICATION_CHANNEL_ID = "result_ch"
        private const val PROGRESS_NOTIFICATION_ID = 1
        private const val RESULT_NOTIFICATION_ID = 2
        private const val PROGRESS_THROTTLE_MS = 150L

        const val OUTPUT_FOLDER_NAME = "SalviaUPXLR"
    }
}

object InterpreterErrorCodes {
    const val UNKNOWN = 0
    const val CREATE_INTERPRETER = 1
    const val CREATE_SESSION = 2
    const val BITMAP_LOCK = 3
    const val OUT_OF_MEMORY = 4
    const val INPUT_IMAGE = 5
    const val SAVE_OUTPUT = 6
}

private val CoroutineWorker.cancelWorkIntent: PendingIntent
    get() = WorkManager.getInstance(applicationContext).createCancelPendingIntent(id)

private fun NotificationCompat.Builder.setTitleAndTicker(title: String) = apply {
    setContentTitle(title)
    setTicker(title)
}

private fun NotificationCompat.Builder.setBigContentText(text: String) = apply {
    setContentText(text)
    setStyle(NotificationCompat.BigTextStyle().bigText(text))
}

private fun Bitmap.transformWithExif(exifInterface: ExifInterface): Bitmap {
    val isFlipped = exifInterface.isFlipped
    val rotationDegrees = exifInterface.rotationDegrees
    if (!isFlipped && rotationDegrees == 0) {
        return this
    }
    val centerX = width / 2f
    val centerY = height / 2f
    val matrix = Matrix().apply {
        if (isFlipped) {
            postScale(-1f, 1f, centerX, centerY)
        }
        if (rotationDegrees != 0) {
            postRotate(rotationDegrees.toFloat(), centerX, centerY)
        }
    }
    val transformed = Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
    recycle()
    return transformed
}

private fun Bitmap.flattenOnWhite(): Bitmap {
    val flattened = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    Canvas(flattened).apply {
        drawColor(Color.WHITE)
        drawBitmap(this@flattenOnWhite, 0f, 0f, null)
    }
    recycle()
    return flattened
}
