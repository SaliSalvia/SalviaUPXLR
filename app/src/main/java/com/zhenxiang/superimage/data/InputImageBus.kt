package com.zhenxiang.superimage.data

import android.content.Intent
import android.net.Uri
import android.os.Build
import com.zhenxiang.superimage.utils.getParcelableExtraCompat
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Carries single or multiple images shared into the app from other apps to the UI.
 */
class InputImageBus {

    private val channel = Channel<List<Uri>>(Channel.BUFFERED)

    val imageUris: Flow<List<Uri>> = channel.receiveAsFlow()

    fun submit(intent: Intent?): Boolean {
        if (intent == null || intent.type?.startsWith("image/") != true) {
            return false
        }
        val uris = when (intent.action) {
            Intent.ACTION_SEND -> {
                intent.getParcelableExtraCompat<Uri>(Intent.EXTRA_STREAM)?.let(::listOf).orEmpty()
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
                }
            }
            else -> emptyList()
        }
        if (uris.isEmpty()) return false
        channel.trySend(uris)
        return true
    }
}
