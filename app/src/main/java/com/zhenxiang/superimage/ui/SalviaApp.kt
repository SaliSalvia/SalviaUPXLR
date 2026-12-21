package com.zhenxiang.superimage.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zhenxiang.superimage.BuildConfig
import com.zhenxiang.superimage.R
import com.zhenxiang.superimage.data.ThemeMode
import com.zhenxiang.superimage.home.HomeScreen
import com.zhenxiang.superimage.home.HomeViewModel
import com.zhenxiang.superimage.home.WorkDialog
import com.zhenxiang.superimage.settings.SettingsScreen
import com.zhenxiang.superimage.shared.model.Changelog
import com.zhenxiang.superimage.ui.theme.SalviaTheme

@Composable
fun SalviaApp(viewModel: HomeViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showSettings by rememberSaveable { mutableStateOf(false) }

    SalviaTheme(darkTheme = state.themeMode.isDark()) {
        if (showSettings) {
            BackHandler { showSettings = false }
            SettingsScreen(
                themeMode = state.themeMode,
                onThemeModeChange = viewModel::setThemeMode,
                onBack = { showSettings = false }
            )
        } else {
            HomeScreen(
                state = state,
                onPickImage = viewModel::selectImage,
                onModelChange = viewModel::setUpscalingModel,
                onFormatChange = viewModel::setOutputFormat,
                onUpscale = viewModel::upscale,
                onOpenSettings = { showSettings = true }
            )
        }

        (state.changelog as? Changelog.Show)?.let {
            ChangelogDialog(items = it.items, onDismiss = viewModel::hideChangelog)
        }

        state.work?.let {
            WorkDialog(
                work = it,
                onCancel = viewModel::cancelWork,
                onRetry = viewModel::upscale,
                onDismiss = viewModel::dismissWork
            )
        }
    }
}

@Composable
private fun ChangelogDialog(items: List<String>, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(24.dp),
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
        Text(
            text = stringResource(R.string.changelog_dialog_title),
            style = MaterialTheme.typography.headlineSmall
        )
    },
    text = {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            Text(
                text = stringResource(R.string.version_template, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            items.forEach { item ->
                Text(
                    text = "•  $item",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
        }
    },
    confirmButton = {
        TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
    }
)

@Composable
private fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.AUTO -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}
