package com.zhenxiang.superimage.di

import android.content.Context
import com.zhenxiang.superimage.data.InputImageBus
import com.zhenxiang.superimage.data.SettingsRepository
import com.zhenxiang.superimage.data.UpscaleRepository
import com.zhenxiang.superimage.data.db.SalviaDatabase
import com.zhenxiang.superimage.utils.ThermalMonitor
import com.zhenxiang.superimage.work.RealESRGANWorkerManager

/**
 * Manual dependency graph. The application owns one instance.
 */
class AppGraph(context: Context) {

    val appContext = context.applicationContext

    val database = SalviaDatabase.getInstance(appContext)
    val settingsRepository = SettingsRepository(appContext)
    val upscaleRepository = UpscaleRepository(appContext, database.upscaleDao())
    val thermalMonitor = ThermalMonitor(appContext)
    val workerManager = RealESRGANWorkerManager(appContext, upscaleRepository)
    val inputImageBus = InputImageBus()
}
