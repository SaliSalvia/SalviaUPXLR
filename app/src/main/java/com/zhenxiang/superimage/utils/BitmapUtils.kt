package com.zhenxiang.superimage.utils

import android.graphics.Bitmap
import android.os.Build
import com.zhenxiang.superimage.shared.model.OutputFormat
import java.io.BufferedOutputStream
import java.io.File
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.roundToInt

private const val IO_BUFFER_BYTES = 64 * 1024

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

/**
 * Compresses the bitmap using a 64KB buffered stream to reduce syscall overhead on large outputs.
 * Uses true lossless encoding for PNG and API 30+ WebP outputs to preserve full pixel fidelity.
 */
fun Bitmap.compress(outputFormat: OutputFormat, quality: Int, outputStream: OutputStream): Boolean {
    val bitmapCompressFormat = when (outputFormat) {
        OutputFormat.PNG -> Bitmap.CompressFormat.PNG
        OutputFormat.JPEG -> Bitmap.CompressFormat.JPEG
        OutputFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSLESS
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
    }

    val isLosslessWebp = outputFormat == OutputFormat.WEBP && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
    val effectiveQuality = if (isLosslessWebp) 50 else quality
    val buffered = if (outputStream is BufferedOutputStream) {
        outputStream
    } else {
        BufferedOutputStream(outputStream, IO_BUFFER_BYTES)
    }
    val written = compress(bitmapCompressFormat, effectiveQuality, buffered)
    if (written) {
        buffered.flush()
    }
    return written
}

/**
 * Stores a compact JPEG preview of the original image for fast Before/After slider comparisons
 * inside History without keeping full uncompressed copies on disk.
 */
fun Bitmap.saveComparePreview(destFile: File, maxDimension: Int = 1280): Boolean {
    destFile.parentFile?.mkdirs()
    val largest = max(width, height)
    val preview = if (largest > maxDimension) {
        val ratio = maxDimension.toFloat() / largest.toFloat()
        val targetW = (width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (height * ratio).roundToInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(this, targetW, targetH, true)
    } else {
        this
    }
    return try {
        BufferedOutputStream(destFile.outputStream(), IO_BUFFER_BYTES).use {
            val ok = preview.compress(Bitmap.CompressFormat.JPEG, 88, it)
            if (ok) it.flush()
            ok
        }
    } finally {
        if (preview !== this) {
            preview.recycle()
        }
    }
}
