package com.zhenxiang.superimage.data

import androidx.annotation.StringRes
import com.zhenxiang.superimage.R

/**
 * How the app picks between the light and dark palette.
 */
enum class ThemeMode(val id: Int, @StringRes val labelRes: Int) {

    AUTO(0, R.string.theme_auto),
    LIGHT(1, R.string.theme_light),
    DARK(2, R.string.theme_dark);

    companion object {
        val VALUES = values()

        fun fromId(id: Int?): ThemeMode? = VALUES.firstOrNull { it.id == id }
    }
}
