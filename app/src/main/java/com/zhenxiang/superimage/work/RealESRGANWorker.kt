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
import androidx.annotation.RequiresPermission
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.zhenxiang.realesrgan.JNIProgressTracker
import com.zhenxiang.realesrgan.RealESRGAN
import com.zhenxiang.realesrgan.UpscalingModel
import com.zhenxiang.superimage.BuildConfig
import com.zhenxiang.superimage.R
import com.zhenxiang.superimage.shared.model.DataResult
import com.zhenxiang.superimage.shared.model.OutputFormat
import com.zhenxiang.superimage.utils.FileUtils
import com.zhenxiang.superimage.utils.IntentUtils
import com.zhenxiang.superimage.utils.TimeUtils
import com.zhenxiang.superimage.utils.addFileNameSuffix
import com.zhenxiang.superimage.utils.compress
import com.zhenxiang.superimage.utils.replaceFileExtension
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Runs Real-ESRGAN on a single image in the background and saves the result to the gallery.
 */
class RealESRGANWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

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

    @SuppressLint("MissingPermission")
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val imageName = inputData.getString(INPUT_IMAGE_NAME_PARAM)
        val tempFileName = inputData.getString(INPUT_IMAGE_TEMP_FILE_NAME_PARAM)
        val outputFormat = inputData.getString(OUTPUT_IMAGE_FORMAT_PARAM)?.let(OutputFormat::fromFormatName)
        val upscalingModel = inputData.getInt(UPSCALING_MODEL_ID_PARAM, Int.MIN_VALUE).let { id ->
            UpscalingModel.VALUES.firstOrNull { it.id == id }
        }

        if (imageName == null || tempFileName == null || outputFormat == null || upscalingModel == null) {
            return@withContext Result.failure(workDataOf(OUTPUT_ERROR_PARAM to InterpreterErrorCodes.UNKNOWN))
        }

        val startMillis = SystemClock.elapsedRealtime()
        val result: DataResult<Uri, Int> = try {
            process(
                imageName = imageName,
                inputFile = RealESRGANWorkerManager.getTempFile(applicationContext, tempFileName),
                outputFormat = outputFormat,
                upscalingModel = upscalingModel
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: OutOfMemoryError) {
            DataResult.Error(InterpreterErrorCodes.OUT_OF_MEMORY)
        } catch (e: Exception) {
            DataResult.Error(InterpreterErrorCodes.UNKNOWN)
        }
        val executionTime = SystemClock.elapsedRealtime() - startMillis

        // Only notify when the app is not in the foreground and we may post notifications
        if (
            notificationPermissionGranted &&
            !ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            runCatching {
                notificationManager.notify(
                    RESULT_NOTIFICATION_ID,
                    buildResultNotification(imageName, result)
                )
            }
        }

        when (result) {
            is DataResult.Success -> Result.success(
                workDataOf(
                    OUTPUT_FILE_URI_PARAM to result.data.toString(),
                    OUTPUT_EXECUTION_TIME_PARAM to executionTime
                )
            )
            is DataResult.Error -> Result.failure(
                workDataOf(OUTPUT_ERROR_PARAM to result.error)
            )
        }
    }

    private suspend fun process(
        imageName: String,
        inputFile: File,
        outputFormat: OutputFormat,
        upscalingModel: UpscalingModel
    ): DataResult<Uri, Int> {
        if (!inputFile.isFile) {
            return DataResult.Error(InterpreterErrorCodes.INPUT_IMAGE)
        }

        val bounds = readImageBounds(inputFile)
            ?: return DataResult.Error(InterpreterErrorCodes.INPUT_IMAGE)

        if (!hasEnoughMemory(bounds.first, bounds.second, upscalingModel.scale)) {
            return DataResult.Error(InterpreterErrorCodes.OUT_OF_MEMORY)
        }

        val modelData = loadModelData(upscalingModel)
            ?: return DataResult.Error(InterpreterErrorCodes.CREATE_INTERPRETER)

        var inputBitmap: Bitmap? = null
        var outputBitmap: Bitmap? = null

        try {
            val decoded = decodeInputImage(inputFile)
                ?: return DataResult.Error(InterpreterErrorCodes.INPUT_IMAGE)
            inputBitmap = decoded

            val scaled = Bitmap.createBitmap(
                decoded.width * upscalingModel.scale,
                decoded.height * upscalingModel.scale,
                Bitmap.Config.ARGB_8888
            )
            outputBitmap = scaled

            // Creates the notification channel before progress updates are posted
            runCatching { setForeground(createForegroundInfo(imageName)) }

            val progressTracker = JNIProgressTracker()
            val result = coroutineScope {
                val progressJob = progressTracker.progressFlow
                    .onEach { updateProgress(it) }
                    .launchIn(this)
                try {
                    realESRGAN.runUpscaling(
                        progressTracker,
                        this,
                        modelData,
                        upscalingModel.scale,
                        decoded,
                        scaled
                    )
                } finally {
                    progressJob.cancel()
                }
            }

            if (result != 0) {
                return DataResult.Error(result)
            }

            // A cancelled job must not write a partial image
            coroutineContext.ensureActive()

            val outputUri = saveOutputImage(imageName, scaled, outputFormat, upscalingModel)
                ?: return DataResult.Error(InterpreterErrorCodes.SAVE_OUTPUT)

            return DataResult.Success(outputUri)
        } finally {
            outputBitmap?.recycle()
            inputBitmap?.recycle()
        }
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

    /**
     * Rough check that the input, output and the model buffers fit in the app heap.
     */
    private fun hasEnoughMemory(width: Int, height: Int, scale: Int): Boolean {
        val requiredBytes = width.toLong() * height.toLong() * 4L * (scale.toLong() * scale + 1L)
        val runtime = Runtime.getRuntime()
        val availableBytes = runtime.maxMemory() - (runtime.totalMemory() - runtime.freeMemory())
        return requiredBytes <= (availableBytes * 0.8).toLong()
    }

    private fun loadModelData(upscalingModel: UpscalingModel): ByteArray? = try {
        applicationContext.assets.open(upscalingModel.assetPath).use { it.readBytes() }
    } catch (e: Exception) {
        null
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
    private suspend fun updateProgress(progress: JNIProgressTracker.Progress) {
        setProgress(
            workDataOf(
                PROGRESS_VALUE_PARAM to progress.value,
                ESTIMATED_MILLIS_LEFT_PARAM to progress.estimatedMillisLeft
            )
        )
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
        imageName: String,
        result: DataResult<Uri, Int>
    ): Notification {
        val notificationBuilder = NotificationCompat.Builder(applicationContext, RESULT_NOTIFICATION_CHANNEL_ID)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannelCompat.Builder(
                RESULT_NOTIFICATION_CHANNEL_ID,
                NotificationManagerCompat.IMPORTANCE_HIGH
            )
                .setName(applicationContext.getString(R.string.upscaling_worker_result_notification_channel_name))
                .build()
                .let { notificationManager.createNotificationChannel(it) }
        } else {
            notificationBuilder.priority = NotificationCompat.PRIORITY_HIGH
        }

        if (result is DataResult.Success) {
            notificationBuilder.apply {
                setTitleAndTicker(
                    applicationContext.getString(
                        R.string.upscaling_worker_success_notification_title,
                        imageName
                    )
                )
                setSmallIcon(R.drawable.outline_photo_size_select_large_24)
                setContentText(applicationContext.getString(R.string.upscaling_worker_success_notification_desc))
                setAutoCancel(true)
                setContentIntent(
                    IntentUtils.notificationPendingIntent(
                        applicationContext,
                        IntentUtils.viewImageIntent(result.data)
                    )
                )
            }
        } else {
            notificationBuilder.apply {
                setTitleAndTicker(
                    applicationContext.getString(
                        R.string.upscaling_worker_error_notification_title,
                        imageName
                    )
                )
                setSmallIcon(R.drawable.outline_photo_size_select_large_24)
                setAutoCancel(true)
                setContentIntent(IntentUtils.mainActivityPendingIntent(applicationContext))
            }
        }

        return notificationBuilder.build()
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

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveToMediaStore(outputFileName, bitmap, outputFormat)
        } else {
            saveToPublicPictures(outputFileName, bitmap, outputFormat)
        }
    }

    private fun saveToMediaStore(
        outputFileName: String,
        bitmap: Bitmap,
        outputFormat: OutputFormat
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
            resolver.openOutputStream(uri)?.use { bitmap.compress(outputFormat, 100, it) } == true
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
        outputFormat: OutputFormat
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
            outputFile.outputStream().use { bitmap.compress(outputFormat, 100, it) }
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

    data class InputData(
        val originalFileName: String,
        val tempFileName: String,
        val outputFormat: OutputFormat,
        val upscalingModel: UpscalingModel
    ) {
        fun toWorkData(): androidx.work.Data = workDataOf(
            INPUT_IMAGE_TEMP_FILE_NAME_PARAM to tempFileName,
            INPUT_IMAGE_NAME_PARAM to originalFileName,
            OUTPUT_IMAGE_FORMAT_PARAM to outputFormat.formatName,
            UPSCALING_MODEL_ID_PARAM to upscalingModel.id
        )
    }

    sealed interface Progress {

        /**
         * @param progress progress in range 0 to 100 or [JNIProgressTracker.INDETERMINATE_PROGRESS]
         * @param estimatedMillisLeft estimated time left in milliseconds
         */
        data class Running(val progress: Float, val estimatedMillisLeft: Long) : Progress

        /**
         * @param outputFileUri the [Uri] of the output image
         * @param executionTime execution time of the work in milliseconds
         */
        data class Success(val outputFileUri: Uri, val executionTime: Long) : Progress

        data class Failed(val error: Int) : Progress

        companion object {

            fun fromWorkInfo(workInfo: WorkInfo): Progress? = when (workInfo.state) {
                WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> Running(
                    JNIProgressTracker.INDETERMINATE_PROGRESS,
                    JNIProgressTracker.INDETERMINATE_TIME
                )
                WorkInfo.State.RUNNING -> Running(
                    workInfo.progress.getFloat(
                        PROGRESS_VALUE_PARAM,
                        JNIProgressTracker.INDETERMINATE_PROGRESS
                    ),
                    workInfo.progress.getLong(
                        ESTIMATED_MILLIS_LEFT_PARAM,
                        JNIProgressTracker.INDETERMINATE_TIME
                    )
                )
                WorkInfo.State.SUCCEEDED -> workInfo.outputData
                    .getString(OUTPUT_FILE_URI_PARAM)
                    ?.toUri()
                    ?.let {
                        Success(
                            it,
                            workInfo.outputData.getLong(OUTPUT_EXECUTION_TIME_PARAM, 0)
                        )
                    }
                WorkInfo.State.FAILED -> Failed(
                    workInfo.outputData.getInt(OUTPUT_ERROR_PARAM, InterpreterErrorCodes.UNKNOWN)
                )
                WorkInfo.State.CANCELLED -> null
            }
        }
    }

    companion object {

        private const val INPUT_IMAGE_TEMP_FILE_NAME_PARAM = "input_image_uri"
        private const val INPUT_IMAGE_NAME_PARAM = "input_image_name"
        private const val PROGRESS_VALUE_PARAM = "progress"
        private const val ESTIMATED_MILLIS_LEFT_PARAM = "est_time"
        private const val OUTPUT_IMAGE_FORMAT_PARAM = "output_format"
        private const val OUTPUT_FILE_URI_PARAM = "output_uri"
        private const val OUTPUT_EXECUTION_TIME_PARAM = "exec_time"
        private const val OUTPUT_ERROR_PARAM = "output_error"
        private const val UPSCALING_MODEL_ID_PARAM = "model_id"

        private const val PROGRESS_NOTIFICATION_CHANNEL_ID = "progress_ch"
        private const val RESULT_NOTIFICATION_CHANNEL_ID = "result_ch"
        private const val PROGRESS_NOTIFICATION_ID = 1
        private const val RESULT_NOTIFICATION_ID = 2

        const val OUTPUT_FOLDER_NAME = "Salvia"
    }
}

/**
 * Error values shared with the native layer.
 */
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

/**
 * If EXIF contains transformations to apply return new a bitmap with the transformations and recycle original
 * Otherwise return original bitmap
 */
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

/**
 * Real-ESRGAN drops the alpha channel. Draw the image on white first so transparent areas
 * do not turn black.
 */
private fun Bitmap.flattenOnWhite(): Bitmap {
    val flattened = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    Canvas(flattened).apply {
        drawColor(Color.WHITE)
        drawBitmap(this@flattenOnWhite, 0f, 0f, null)
    }
    recycle()
    return flattened
}
