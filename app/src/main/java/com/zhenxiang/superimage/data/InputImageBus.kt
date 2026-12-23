package com.zhenxiang.superimage.data

import android.content.Intent
import android.net.Uri
import com.zhenxiang.superimage.utils.getParcelableExtraCompat
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * Carries images shared into the app from other apps to the UI.
 */
class InputImageBus {

    private val channel = Channel<Uri>(Channel.CONFLATED)

    val imageUris: Flow<Uri> = channel.receiveAsFlow()

    /**
     * @return whether the [intent] contained an image
     */
    fun submit(intent: Intent?): Boolean {
        if (intent?.action != Intent.ACTION_SEND || intent.type?.startsWith("image/") != true) {
            return false
        }
        val uri = intent.getParcelableExtraCompat<Uri>(Intent.EXTRA_STREAM) ?: return false
        channel.trySend(uri)
        return true
    }
}
