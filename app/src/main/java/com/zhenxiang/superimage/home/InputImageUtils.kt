package com.zhenxiang.superimage.home

import com.zhenxiang.realesrgan.UpscalingModel
import com.zhenxiang.superimage.shared.model.InputImage

/**
 * Estimate whether the input and output bitmaps fit in the heap with some headroom.
 */
fun InputImage.mayRunOutOfMemory(model: UpscalingModel): Boolean {
    val requiredBytes = width.toLong() * height.toLong() * 4L * (model.scale.toLong() * model.scale + 1L)
    val runtime = Runtime.getRuntime()
    val availableBytes = runtime.maxMemory() - (runtime.totalMemory() - runtime.freeMemory())
    return requiredBytes > (availableBytes * 0.8).toLong()
}
