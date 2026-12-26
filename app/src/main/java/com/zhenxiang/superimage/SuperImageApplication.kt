package com.zhenxiang.superimage

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.zhenxiang.superimage.data.AppLanguage
import com.zhenxiang.superimage.data.ThemeMode
import com.zhenxiang.superimage.di.AppGraph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

class SuperImageApplication : Application() {

    lateinit var graph: AppGraph
        private set

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)

        applicationScope.launch(Dispatchers.IO) {
            graph.workerManager.cleanTempFiles()
        }

        graph.settingsRepository.settings
            .map { it.themeMode }
            .distinctUntilChanged()
            .onEach { AppCompatDelegate.setDefaultNightMode(it.delegateNightMode) }
            .launchIn(applicationScope)

        graph.settingsRepository.settings
            .map { it.language }
            .distinctUntilChanged()
            .onEach { applyAppLanguage(it) }
            .launchIn(applicationScope)
    }

    companion object {
        fun applyAppLanguage(language: AppLanguage) {
            val desired = if (language.languageTag.isEmpty()) {
                LocaleListCompat.getEmptyLocaleList()
            } else {
                LocaleListCompat.forLanguageTags(language.languageTag)
            }
            if (AppCompatDelegate.getApplicationLocales() != desired) {
                AppCompatDelegate.setApplicationLocales(desired)
            }
        }
    }
}

private val ThemeMode.delegateNightMode: Int
    get() = when (this) {
        ThemeMode.AUTO -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
        ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
    }
