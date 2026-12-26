package com.zhenxiang.superimage

import android.annotation.SuppressLint
import android.content.Context
import androidx.startup.Initializer
import androidx.work.Configuration
import androidx.work.Logger
import androidx.work.WorkManager
import com.zhenxiang.superimage.work.RealESRGANWorkerManager

/**
 * Initializes [androidx.work.WorkManager] using `androidx.startup`.
 */
class SuperImageWorkManagerInitializer : Initializer<WorkManager> {

    @SuppressLint("RestrictedApi")
    override fun create(context: Context): WorkManager {
        Logger.get().debug(TAG, "Initializing WorkManager with default configuration.")
        WorkManager.initialize(context, Configuration.Builder().build())
        val instance = WorkManager.getInstance(context)
        instance.cancelUniqueWork(RealESRGANWorkerManager.UNIQUE_WORK_ID)
        return instance
    }

    override fun dependencies(): List<Class<out Initializer<*>?>> = emptyList()

    companion object {
        @SuppressLint("RestrictedApi")
        private val TAG = Logger.tagWithPrefix("WrkMgrInitializer")
    }
}