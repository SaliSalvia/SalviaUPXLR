package com.zhenxiang.superimage.home

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zhenxiang.realesrgan.BackendBenchmarkResult
import com.zhenxiang.realesrgan.ComputeBackend
import com.zhenxiang.realesrgan.PerformanceProfile
import com.zhenxiang.realesrgan.RealESRGAN
import com.zhenxiang.realesrgan.UpscalingModel
import com.zhenxiang.superimage.BuildConfig
import com.zhenxiang.superimage.R
import com.zhenxiang.superimage.data.AppLanguage
import com.zhenxiang.superimage.data.AppSettings
import com.zhenxiang.superimage.data.ThemeMode
import com.zhenxiang.superimage.data.db.HistoryItemEntity
import com.zhenxiang.superimage.data.db.QueueItemEntity
import com.zhenxiang.superimage.data.db.QueueStatus
import com.zhenxiang.superimage.di.AppGraph
import com.zhenxiang.superimage.shared.model.Changelog
import com.zhenxiang.superimage.shared.model.InputImage
import com.zhenxiang.superimage.shared.model.OutputFormat
import com.zhenxiang.superimage.utils.ThermalLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class HomeUiState(
    val stagedImages: List<InputImage> = emptyList(),
    val isLoadingImages: Boolean = false,
    val imageLoadError: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val queueItems: List<QueueItemEntity> = emptyList(),
    val historyItems: List<HistoryItemEntity> = emptyList(),
    val thermalLevel: ThermalLevel = ThermalLevel.NORMAL,
    val changelog: Changelog = Changelog.Hide,
    val isBenchmarking: Boolean = false,
    val benchmarkError: Boolean = false
) {
    val activeQueueCount: Int
        get() = queueItems.count { it.status == QueueStatus.PENDING || it.status == QueueStatus.RUNNING }

    val model: UpscalingModel get() = settings.upscalingModel
    val outputFormat: OutputFormat get() = settings.outputFormat
    val themeMode: ThemeMode get() = settings.themeMode
    val language: AppLanguage get() = settings.language
    val performanceProfile: PerformanceProfile get() = settings.performanceProfile
    val computeBackend: ComputeBackend get() = settings.computeBackend
    val benchmarkResult: BackendBenchmarkResult? get() = settings.benchmarkResult
}

class HomeViewModel(private val graph: AppGraph) : ViewModel() {

    private val settingsRepository = graph.settingsRepository
    private val upscaleRepository = graph.upscaleRepository
    private val workerManager = graph.workerManager
    private val thermalMonitor = graph.thermalMonitor
    private val appContext = graph.appContext

    private val stagedImages = MutableStateFlow<List<InputImage>>(emptyList())
    private val isLoadingImages = MutableStateFlow(false)
    private val imageLoadError = MutableStateFlow(false)
    private val thermalLevel = MutableStateFlow(ThermalLevel.NORMAL)
    private val changelog = MutableStateFlow<Changelog>(Changelog.Hide)
    private val isBenchmarking = MutableStateFlow(false)
    private val benchmarkError = MutableStateFlow(false)
    private var loadJob: Job? = null
    private var benchmarkJob: Job? = null

    private val stagingState = combine(
        stagedImages,
        isLoadingImages,
        imageLoadError,
        thermalLevel,
        combine(isBenchmarking, benchmarkError) { running, error -> running to error }
    ) { images, loading, error, thermal, bench ->
        StagingBundle(images, loading, error, thermal, bench.first, bench.second)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        stagingState,
        settingsRepository.settings,
        upscaleRepository.queueFlow,
        upscaleRepository.historyFlow,
        changelog
    ) { staging, settings, queue, history, changelogState ->
        HomeUiState(
            stagedImages = staging.images,
            isLoadingImages = staging.isLoading,
            imageLoadError = staging.hasError,
            settings = settings,
            queueItems = queue,
            historyItems = history,
            thermalLevel = staging.thermalLevel,
            changelog = changelogState,
            isBenchmarking = staging.isBenchmarking,
            benchmarkError = staging.benchmarkError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = HomeUiState()
    )

    init {
        viewModelScope.launch {
            graph.inputImageBus.imageUris.collect { uris ->
                addImages(uris, replaceExisting = false)
            }
        }
        viewModelScope.launch {
            settingsRepository.recordVersionAndFlagChangelog()
            if (settingsRepository.consumeChangelogFlag()) {
                changelog.value = readChangelog()
            }
        }
        viewModelScope.launch {
            while (isActive) {
                thermalLevel.value = thermalMonitor.currentLevel()
                delay(2500L)
            }
        }
    }

    fun selectImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        addImages(uris, replaceExisting = stagedImages.value.isEmpty())
    }

    fun replaceImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        addImages(uris, replaceExisting = true)
    }

    fun removeStagedImage(tempFileName: String) {
        val current = stagedImages.value
        val removed = current.firstOrNull { it.tempFile.name == tempFileName }
        stagedImages.value = current.filterNot { it.tempFile.name == tempFileName }
        if (removed != null) {
            viewModelScope.launch(Dispatchers.IO) { removed.tempFile.delete() }
        }
    }

    fun clearStagedImages() {
        val toDelete = stagedImages.value
        stagedImages.value = emptyList()
        viewModelScope.launch(Dispatchers.IO) {
            toDelete.forEach { it.tempFile.delete() }
        }
    }

    fun consumeImageLoadError() {
        imageLoadError.value = false
    }

    fun setUpscalingModel(model: UpscalingModel) {
        viewModelScope.launch { settingsRepository.setUpscalingModel(model) }
    }

    fun setOutputFormat(format: OutputFormat) {
        viewModelScope.launch { settingsRepository.setOutputFormat(format) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsRepository.setLanguage(language) }
    }

    fun setPerformanceProfile(profile: PerformanceProfile) {
        viewModelScope.launch { settingsRepository.setPerformanceProfile(profile) }
    }

    fun setComputeBackend(backend: ComputeBackend) {
        viewModelScope.launch { settingsRepository.setComputeBackend(backend) }
    }

    fun runBackendBenchmark() {
        if (isBenchmarking.value) return
        benchmarkError.value = false
        isBenchmarking.value = true
        benchmarkJob?.cancel()
        benchmarkJob = viewModelScope.launch {
            try {
                val cacheDir = File(appContext.cacheDir, "mnn_cache").apply { mkdirs() }
                val benchModel = UpscalingModel.X2_PLUS
                val modelBytes = if (RealESRGAN.isNativeLoaded) {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            appContext.assets.open(benchModel.assetPath).use { it.readBytes() }
                        }.getOrDefault(ByteArray(0))
                    }
                } else {
                    ByteArray(0)
                }
                val result = RealESRGAN().runQuickBenchmark(
                    cacheDir = cacheDir,
                    modelData = modelBytes,
                    modelId = benchModel.id
                )
                settingsRepository.saveBenchmarkResult(result)
            } catch (e: Exception) {
                benchmarkError.value = true
            } finally {
                isBenchmarking.value = false
            }
        }
    }

    /**
     * Enqueues all staged images into Room and triggers the sequential batch worker.
     */
    fun enqueueStaged(onEnqueued: (Int) -> Unit) {
        val images = stagedImages.value
        if (images.isEmpty()) return
        val settings = uiState.value.settings
        stagedImages.value = emptyList()

        viewModelScope.launch {
            val entities = images.map { image ->
                QueueItemEntity(
                    originalFileName = image.fileName,
                    tempFileName = image.tempFile.name,
                    width = image.width,
                    height = image.height,
                    modelId = settings.upscalingModel.id,
                    formatId = settings.outputFormat.id,
                    profileId = settings.performanceProfile.id,
                    backendId = settings.computeBackend.id
                )
            }
            upscaleRepository.enqueueItems(entities)
            workerManager.ensureRunning()
            onEnqueued(entities.size)
        }
    }

    fun cancelQueueItem(id: Long) = workerManager.cancelItem(id)
    fun retryQueueItem(id: Long) = workerManager.retryItem(id)
    fun deleteQueueItem(id: Long) = workerManager.deleteQueueItem(id)
    fun cancelAllQueue() = workerManager.cancelAll()
    fun clearFinishedQueue() = workerManager.clearFinished()

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch { upscaleRepository.deleteHistoryItem(id) }
    }

    fun clearAllHistory() {
        viewModelScope.launch { upscaleRepository.clearAllHistory() }
    }

    suspend fun getHistoryItem(id: Long): HistoryItemEntity? = upscaleRepository.getHistoryById(id)

    fun hideChangelog() {
        changelog.value = Changelog.Hide
    }

    private fun addImages(uris: List<Uri>, replaceExisting: Boolean) {
        loadJob?.cancel()
        if (replaceExisting) {
            val old = stagedImages.value
            stagedImages.value = emptyList()
            viewModelScope.launch(Dispatchers.IO) {
                old.forEach { it.tempFile.delete() }
            }
        }
        isLoadingImages.value = true
        loadJob = viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri -> createInputImage(uri) }
            }
            if (loaded.isEmpty()) {
                imageLoadError.value = true
            } else {
                stagedImages.value = if (replaceExisting) loaded else stagedImages.value + loaded
            }
            isLoadingImages.value = false
        }
    }

    private fun createInputImage(uri: Uri): InputImage? = runCatching {
        val fileName = DocumentFile.fromSingleUri(appContext, uri)?.name
            ?: appContext.getString(R.string.untitled_image)
        val tempFile = copyToTempFile(uri) ?: return null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        tempFile.inputStream().use { BitmapFactory.decodeStream(it, null, options) }
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            tempFile.delete()
            null
        } else {
            InputImage(fileName, tempFile, options.outWidth, options.outHeight)
        }
    }.getOrNull()

    private fun copyToTempFile(uri: Uri): File? {
        val tempFile = workerManager.createTempImageFile()
        return runCatching {
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException("Cannot open $uri")
            tempFile
        }.getOrElse {
            tempFile.delete()
            null
        }
    }

    private suspend fun readChangelog(): Changelog = withContext(Dispatchers.IO) {
        runCatching {
            appContext.assets.open(BuildConfig.CHANGELOG_ASSET_NAME).bufferedReader().useLines { lines ->
                val items = lines.map(String::trim).filter(String::isNotEmpty).toList()
                if (items.isEmpty()) Changelog.Hide else Changelog.Show(items)
            }
        }.getOrDefault(Changelog.Hide)
    }

    private data class StagingBundle(
        val images: List<InputImage>,
        val isLoading: Boolean,
        val hasError: Boolean,
        val thermalLevel: ThermalLevel,
        val isBenchmarking: Boolean,
        val benchmarkError: Boolean
    )

    class Factory(private val graph: AppGraph) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = HomeViewModel(graph) as T
    }
}
