package com.zhenxiang.superimage.data

import com.zhenxiang.realesrgan.UpscalingModel
import com.zhenxiang.superimage.shared.model.OutputFormat

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val outputFormat: OutputFormat = OutputFormat.PNG,
    val upscalingModel: UpscalingModel = UpscalingModel.X2_PLUS
)
