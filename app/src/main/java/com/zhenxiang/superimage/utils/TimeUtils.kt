package com.zhenxiang.superimage.utils

import android.content.Context
import android.content.res.Resources
import androidx.annotation.PluralsRes
import com.zhenxiang.superimage.R

object TimeUtils {

    private const val MAX_MILLIS = 2_562_047_788_015L

    /**
     * Format a duration as "1 hour 4 mins 9 secs", skipping leading zero units.
     */
    fun periodToString(context: Context, millis: Long): String = with(context.resources) {
        val unitSpace = getString(R.string.time_unit_space)
        val wordSpace = getString(R.string.word_space)
        val totalSeconds = ((millis.coerceIn(0L, MAX_MILLIS) + 500) / 1000)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60

        fun part(value: Long, @PluralsRes pluralsId: Int) = buildString {
            append(value)
            append(unitSpace)
            append(getQuantityString(pluralsId, value.toInt()))
        }

        buildString {
            if (hours > 0) {
                append(part(hours, R.plurals.hour))
                append(wordSpace)
            }
            if (hours > 0 || minutes > 0) {
                append(part(minutes, R.plurals.minute))
                append(wordSpace)
            }
            append(part(seconds, R.plurals.second))
        }
    }
}
