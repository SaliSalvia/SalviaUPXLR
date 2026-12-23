package com.zhenxiang.superimage

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.zhenxiang.superimage.data.ThemeMode
import com.zhenxiang.superimage.di.AppGraph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.launchIn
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
            .onEach { AppCompatDelegate.setDefaultNightMode(it.themeMode.delegateNightMode) }
            .launchIn(applicationScope)
    }
}

private val ThemeMode.delegateNightMode: Int
    get() = when (this) {
        ThemeMode.AUTO -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
        ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
    }
