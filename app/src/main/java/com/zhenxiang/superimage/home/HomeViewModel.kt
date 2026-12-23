package com.zhenxiang.superimage.home

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zhenxiang.realesrgan.UpscalingModel
import com.zhenxiang.superimage.BuildConfig
import com.zhenxiang.superimage.R
import com.zhenxiang.superimage.data.ThemeMode
import com.zhenxiang.superimage.di.AppGraph
import com.zhenxiang.superimage.shared.model.Changelog
import com.zhenxiang.superimage.shared.model.DataState
import com.zhenxiang.superimage.shared.model.InputImage
import com.zhenxiang.superimage.shared.model.OutputFormat
import com.zhenxiang.superimage.work.RealESRGANWorker
import com.zhenxiang.superimage.work.TrackedWork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class HomeUiState(
    val image: DataState<InputImage, Unit>? = null,
    val model: UpscalingModel = UpscalingModel.X2_PLUS,
    val outputFormat: OutputFormat = OutputFormat.PNG,
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val work: TrackedWork? = null,
    val changelog: Changelog = Changelog.Hide
)

class HomeViewModel(private val graph: AppGraph) : ViewModel() {

    private val settingsRepository = graph.settingsRepository
    private val workerManager = graph.workerManager
    private val appContext = graph.appContext

    private val selectedImage = MutableStateFlow<DataState<InputImage, Unit>?>(null)
    private val changelog = MutableStateFlow<Changelog>(Changelog.Hide)
    private var loadJob: Job? = null

    val uiState: StateFlow<HomeUiState> =
        combine(selectedImage, workerManager.currentWork, settingsRepository.settings, changelog) {
                image, work, settings, changelogState ->
            HomeUiState(
                image = image,
                model = settings.upscalingModel,
                outputFormat = settings.outputFormat,
                themeMode = settings.themeMode,
                work = work,
                changelog = changelogState
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = HomeUiState()
        )

    init {
        viewModelScope.launch {
            graph.inputImageBus.imageUris.collect { loadImage(it) }
        }
        viewModelScope.launch {
            settingsRepository.recordVersionAndFlagChangelog()
            if (settingsRepository.consumeChangelogFlag()) {
                changelog.value = readChangelog()
            }
        }
    }

    fun selectImage(uri: Uri) = loadImage(uri)

    fun setUpscalingModel(model: UpscalingModel) {
        viewModelScope.launch { settingsRepository.setUpscalingModel(model) }
    }

    fun setOutputFormat(format: OutputFormat) {
        viewModelScope.launch { settingsRepository.setOutputFormat(format) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun upscale() {
        val image = (selectedImage.value as? DataState.Success)?.data ?: return
        val state = uiState.value
        workerManager.beginWork(
            RealESRGANWorker.InputData(
                originalFileName = image.fileName,
                tempFileName = image.tempFile.name,
                outputFormat = state.outputFormat,
                upscalingModel = state.model
            )
        )
    }

    fun cancelWork() = workerManager.cancelWork()

    fun dismissWork() {
        val finishedWithSuccess =
            (uiState.value.work?.progress as? RealESRGANWorker.Progress.Success) != null
        if (workerManager.clearCompleted() && finishedWithSuccess) {
            clearSelectedImage()
        }
    }

    fun hideChangelog() {
        changelog.value = Changelog.Hide
    }

    private fun clearSelectedImage() {
        val image = (selectedImage.value as? DataState.Success)?.data
        selectedImage.value = null
        if (image != null) {
            viewModelScope.launch(Dispatchers.IO) {
                workerManager.deleteTempImageFile(image.tempFile)
            }
        }
    }

    private fun loadImage(uri: Uri) {
        loadJob?.cancel()
        (selectedImage.value as? DataState.Success)?.data?.tempFile?.let {
            workerManager.deleteTempImageFile(it)
        }
        selectedImage.value = DataState.Loading()
        loadJob = viewModelScope.launch {
            val image = withContext(Dispatchers.IO) { createInputImage(uri) }
            selectedImage.value = image?.let { DataState.Success(it) } ?: DataState.Error(Unit)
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

    class Factory(private val graph: AppGraph) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = HomeViewModel(graph) as T
    }
}
