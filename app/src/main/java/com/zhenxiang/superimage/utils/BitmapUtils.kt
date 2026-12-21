package com.zhenxiang.superimage.utils

import android.graphics.Bitmap
import com.zhenxiang.superimage.shared.model.OutputFormat
import java.io.OutputStream

/**
 * Copy hardware bitmap to software.
 * It will simply return the input bitmap if it's not a hardware bitmap
 */
fun Bitmap.copyToSoftware(recycleHwBitmap: Boolean = false): Bitmap {
    if (config != Bitmap.Config.HARDWARE) {
        return this
    }
    val bitmapCopy = copy(Bitmap.Config.ARGB_8888, false)
    if (recycleHwBitmap) {
        recycle()
    }
    return bitmapCopy
}

fun Bitmap.compress(outputFormat: OutputFormat, quality: Int, outputStream: OutputStream): Boolean {
    val bitmapCompressFormat = when (outputFormat) {
        OutputFormat.PNG -> Bitmap.CompressFormat.PNG
        OutputFormat.JPEG -> Bitmap.CompressFormat.JPEG
    }

    return compress(bitmapCompressFormat, quality, outputStream)
}
