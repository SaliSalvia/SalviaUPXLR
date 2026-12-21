package com.zhenxiang.superimage.di

import android.content.Context
import com.zhenxiang.superimage.data.InputImageBus
import com.zhenxiang.superimage.data.SettingsRepository
import com.zhenxiang.superimage.work.RealESRGANWorkerManager

/**
 * Manual dependency graph. The application owns one instance.
 */
class AppGraph(context: Context) {

    val appContext = context.applicationContext

    val settingsRepository = SettingsRepository(appContext)
    val workerManager = RealESRGANWorkerManager(appContext)
    val inputImageBus = InputImageBus()
}
