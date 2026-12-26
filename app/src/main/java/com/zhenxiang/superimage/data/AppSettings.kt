package com.zhenxiang.superimage.data

import com.zhenxiang.realesrgan.BackendBenchmarkResult
import com.zhenxiang.realesrgan.ComputeBackend
import com.zhenxiang.realesrgan.PerformanceProfile
import com.zhenxiang.realesrgan.UpscalingModel
import com.zhenxiang.superimage.shared.model.OutputFormat

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val outputFormat: OutputFormat = OutputFormat.PNG,
    val upscalingModel: UpscalingModel = UpscalingModel.X2_PLUS,
    val performanceProfile: PerformanceProfile = PerformanceProfile.BALANCED,
    val computeBackend: ComputeBackend = ComputeBackend.AUTO,
    val benchmarkResult: BackendBenchmarkResult? = null
) {
    val preferredAutoBackend: ComputeBackend?
        get() = benchmarkResult?.winner?.takeIf { it != ComputeBackend.AUTO }
}
