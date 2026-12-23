package com.zhenxiang.superimage.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zhenxiang.realesrgan.UpscalingModel
import com.zhenxiang.superimage.BuildConfig
import com.zhenxiang.superimage.shared.model.OutputFormat
import com.zhenxiang.superimage.utils.appNeverUpdated
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * Single source of truth for user preferences.
 */
class SettingsRepository(private val context: Context) {

    private val dataStore = context.settingsDataStore

    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            themeMode = ThemeMode.fromId(prefs[THEME_MODE_KEY]) ?: ThemeMode.AUTO,
            outputFormat = OutputFormat.VALUES.firstOrNull { it.id == prefs[OUTPUT_FORMAT_KEY] }
                ?: OutputFormat.PNG,
            upscalingModel = UpscalingModel.VALUES.firstOrNull { it.id == prefs[UPSCALING_MODEL_KEY] }
                ?: UpscalingModel.X2_PLUS
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = dataStore.edit {
        it[THEME_MODE_KEY] = mode.id
    }

    suspend fun setOutputFormat(format: OutputFormat) = dataStore.edit {
        it[OUTPUT_FORMAT_KEY] = format.id
    }

    suspend fun setUpscalingModel(model: UpscalingModel) = dataStore.edit {
        it[UPSCALING_MODEL_KEY] = model.id
    }

    /**
     * Store the running version code and flag the changelog when the app was updated.
     */
    suspend fun recordVersionAndFlagChangelog() {
        val storedVersionCode = dataStore.data.first()[VERSION_CODE_KEY]
        if (storedVersionCode == BuildConfig.VERSION_CODE) {
            return
        }
        // First run after a fresh install never shows the changelog
        val wasUpdated = if (storedVersionCode == null) {
            !context.appNeverUpdated
        } else {
            storedVersionCode < BuildConfig.VERSION_CODE
        }
        dataStore.edit {
            it[VERSION_CODE_KEY] = BuildConfig.VERSION_CODE
            if (wasUpdated) {
                it[SHOW_CHANGELOG_KEY] = true
            }
        }
    }

    /**
     * @return whether the changelog should be shown now. The flag is cleared.
     */
    suspend fun consumeChangelogFlag(): Boolean {
        val shouldShow = dataStore.data.first()[SHOW_CHANGELOG_KEY] == true
        if (shouldShow) {
            dataStore.edit { it.remove(SHOW_CHANGELOG_KEY) }
        }
        return shouldShow
    }

    companion object {
        private val THEME_MODE_KEY = intPreferencesKey("theme_mode")
        private val OUTPUT_FORMAT_KEY = intPreferencesKey("output_format")
        private val UPSCALING_MODEL_KEY = intPreferencesKey("upscaling_model")
        private val VERSION_CODE_KEY = intPreferencesKey("version_code")
        private val SHOW_CHANGELOG_KEY = booleanPreferencesKey("show_changelog")
    }
}
