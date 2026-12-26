package com.zhenxiang.superimage.data

import com.zhenxiang.superimage.R
import com.zhenxiang.superimage.common.Identifiable

enum class AppLanguage(
    override val id: Int,
    val labelRes: Int,
    val languageTag: String
) : Identifiable<Int> {
    SYSTEM(0, R.string.language_system, ""),
    ENGLISH(1, R.string.language_english, "en"),
    PERSIAN(2, R.string.language_persian, "fa");

    companion object : Identifiable.EnumCompanion<AppLanguage> {
        override val VALUES = values()
    }
}
