package com.zhenxiang.superimage.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zhenxiang.realesrgan.BackendBenchmarkEntry
import com.zhenxiang.realesrgan.BackendBenchmarkResult
import com.zhenxiang.realesrgan.ComputeBackend
import com.zhenxiang.realesrgan.PerformanceProfile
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
            themeMode = ThemeMode.fromId(prefs[THEME_MODE_KEY]) ?: ThemeMode.DARK,
            language = AppLanguage.fromId(prefs[LANGUAGE_KEY]) ?: AppLanguage.SYSTEM,
            outputFormat = OutputFormat.VALUES.firstOrNull { it.id == prefs[OUTPUT_FORMAT_KEY] }
                ?: OutputFormat.PNG,
            upscalingModel = UpscalingModel.VALUES.firstOrNull { it.id == prefs[UPSCALING_MODEL_KEY] }
                ?: UpscalingModel.X2_PLUS,
            performanceProfile = PerformanceProfile.VALUES.firstOrNull { it.id == prefs[PERFORMANCE_PROFILE_KEY] }
                ?: PerformanceProfile.BALANCED,
            computeBackend = ComputeBackend.VALUES.firstOrNull { it.id == prefs[COMPUTE_BACKEND_KEY] }
                ?: ComputeBackend.AUTO,
            benchmarkResult = decodeBenchmarkResult(
                winnerId = prefs[BENCHMARK_WINNER_KEY],
                encodedScores = prefs[BENCHMARK_SCORES_KEY],
                measuredAt = prefs[BENCHMARK_TIMESTAMP_KEY]
            )
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = dataStore.edit {
        it[THEME_MODE_KEY] = mode.id
    }

    suspend fun setLanguage(language: AppLanguage) = dataStore.edit {
        it[LANGUAGE_KEY] = language.id
    }

    suspend fun setOutputFormat(format: OutputFormat) = dataStore.edit {
        it[OUTPUT_FORMAT_KEY] = format.id
    }

    suspend fun setUpscalingModel(model: UpscalingModel) = dataStore.edit {
        it[UPSCALING_MODEL_KEY] = model.id
    }

    suspend fun setPerformanceProfile(profile: PerformanceProfile) = dataStore.edit {
        it[PERFORMANCE_PROFILE_KEY] = profile.id
    }

    suspend fun setComputeBackend(backend: ComputeBackend) = dataStore.edit {
        it[COMPUTE_BACKEND_KEY] = backend.id
    }

    suspend fun saveBenchmarkResult(result: BackendBenchmarkResult) = dataStore.edit { prefs ->
        prefs[BENCHMARK_WINNER_KEY] = result.winner.id
        prefs[BENCHMARK_SCORES_KEY] = result.entries.joinToString(";") {
            "${it.backend.id}:${it.elapsedMs}:${if (it.available) 1 else 0}"
        }
        prefs[BENCHMARK_TIMESTAMP_KEY] = result.measuredAtEpochMs
    }

    suspend fun recordVersionAndFlagChangelog() {
        val storedVersionCode = dataStore.data.first()[VERSION_CODE_KEY]
        if (storedVersionCode == BuildConfig.VERSION_CODE) {
            return
        }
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

    suspend fun consumeChangelogFlag(): Boolean {
        val shouldShow = dataStore.data.first()[SHOW_CHANGELOG_KEY] == true
        if (shouldShow) {
            dataStore.edit { it.remove(SHOW_CHANGELOG_KEY) }
        }
        return shouldShow
    }

    private fun decodeBenchmarkResult(
        winnerId: Int?,
        encodedScores: String?,
        measuredAt: Long?
    ): BackendBenchmarkResult? {
        if (winnerId == null || encodedScores.isNullOrBlank()) return null
        val winner = ComputeBackend.VALUES.firstOrNull { it.id == winnerId } ?: return null
        val entries = encodedScores.split(";").mapNotNull { token ->
            val parts = token.split(":")
            if (parts.size < 3) return@mapNotNull null
            val backend = ComputeBackend.VALUES.firstOrNull { it.id == parts[0].toIntOrNull() }
                ?: return@mapNotNull null
            val ms = parts[1].toLongOrNull() ?: return@mapNotNull null
            val available = parts[2] == "1"
            BackendBenchmarkEntry(backend = backend, elapsedMs = ms, available = available)
        }
        if (entries.isEmpty()) return null
        return BackendBenchmarkResult(
            winner = winner,
            entries = entries,
            measuredAtEpochMs = measuredAt ?: 0L
        )
    }

    companion object {
        private val THEME_MODE_KEY = intPreferencesKey("theme_mode")
        private val LANGUAGE_KEY = intPreferencesKey("language")
        private val OUTPUT_FORMAT_KEY = intPreferencesKey("output_format")
        private val UPSCALING_MODEL_KEY = intPreferencesKey("upscaling_model")
        private val PERFORMANCE_PROFILE_KEY = intPreferencesKey("performance_profile")
        private val COMPUTE_BACKEND_KEY = intPreferencesKey("compute_backend")
        private val BENCHMARK_WINNER_KEY = intPreferencesKey("benchmark_winner")
        private val BENCHMARK_SCORES_KEY = stringPreferencesKey("benchmark_scores")
        private val BENCHMARK_TIMESTAMP_KEY = longPreferencesKey("benchmark_timestamp")
        private val VERSION_CODE_KEY = intPreferencesKey("version_code")
        private val SHOW_CHANGELOG_KEY = booleanPreferencesKey("show_changelog")
    }
}
