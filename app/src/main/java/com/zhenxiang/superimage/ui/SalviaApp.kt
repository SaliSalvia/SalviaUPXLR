package com.zhenxiang.superimage.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zhenxiang.superimage.BuildConfig
import com.zhenxiang.superimage.R
import com.zhenxiang.superimage.compare.CompareScreen
import com.zhenxiang.superimage.data.AppLanguage
import com.zhenxiang.superimage.data.ThemeMode
import com.zhenxiang.superimage.data.db.HistoryItemEntity
import com.zhenxiang.superimage.history.HistoryScreen
import com.zhenxiang.superimage.home.HomeScreen
import com.zhenxiang.superimage.home.HomeViewModel
import com.zhenxiang.superimage.queue.QueueScreen
import com.zhenxiang.superimage.settings.SettingsScreen
import com.zhenxiang.superimage.shared.model.Changelog
import com.zhenxiang.superimage.ui.theme.SalviaTheme
import kotlinx.coroutines.launch
import java.util.Locale

private enum class AppTab(val labelRes: Int, val iconRes: Int, val testTag: String) {
    UPSCALE(R.string.tab_upscale, R.drawable.outline_auto_awesome_24, "tab_upscale"),
    QUEUE(R.string.tab_queue, R.drawable.ic_queue_24, "tab_queue"),
    HISTORY(R.string.tab_history, R.drawable.ic_history_24, "tab_history")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalviaApp(viewModel: HomeViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by rememberSaveable { mutableStateOf(AppTab.UPSCALE) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var activeCompare by remember { mutableStateOf<HistoryItemEntity?>(null) }

    val isPersian = when (state.language) {
        AppLanguage.PERSIAN -> true
        AppLanguage.ENGLISH -> false
        AppLanguage.SYSTEM -> Locale.getDefault().language == "fa"
    }

    SalviaTheme(darkTheme = state.themeMode.isDark(), isPersian = isPersian) {
        val compareItem = activeCompare
        when {
            compareItem != null -> {
                BackHandler { activeCompare = null }
                CompareScreen(
                    item = compareItem,
                    onBack = { activeCompare = null },
                    onDelete = { viewModel.deleteHistoryItem(compareItem.id) }
                )
            }
            showSettings -> {
                BackHandler { showSettings = false }
                SettingsScreen(
                    themeMode = state.themeMode,
                    language = state.language,
                    performanceProfile = state.performanceProfile,
                    computeBackend = state.computeBackend,
                    benchmarkResult = state.benchmarkResult,
                    isBenchmarking = state.isBenchmarking,
                    benchmarkError = state.benchmarkError,
                    onThemeModeChange = viewModel::setThemeMode,
                    onLanguageChange = viewModel::setLanguage,
                    onPerformanceProfileChange = viewModel::setPerformanceProfile,
                    onComputeBackendChange = viewModel::setComputeBackend,
                    onRunBenchmark = viewModel::runBackendBenchmark,
                    onBack = { showSettings = false }
                )
            }
            else -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 700.dp

                    val contentSlot: @Composable (Modifier) -> Unit = { mod ->
                        Box(modifier = mod) {
                            when (activeTab) {
                                AppTab.UPSCALE -> HomeScreen(
                                    state = state,
                                    onAddImages = viewModel::selectImages,
                                    onRemoveImage = viewModel::removeStagedImage,
                                    onClearImages = viewModel::clearStagedImages,
                                    onModelChange = viewModel::setUpscalingModel,
                                    onFormatChange = viewModel::setOutputFormat,
                                    onProfileChange = viewModel::setPerformanceProfile,
                                    onEnqueue = {
                                        viewModel.enqueueStaged { count ->
                                            activeTab = AppTab.QUEUE
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    context.getString(R.string.enqueued_snackbar, count)
                                                )
                                            }
                                        }
                                    },
                                    onConsumeLoadError = viewModel::consumeImageLoadError,
                                    onOpenSettings = { showSettings = true }
                                )
                                AppTab.QUEUE -> QueueScreen(
                                    items = state.queueItems,
                                    thermalLevel = state.thermalLevel,
                                    onCancelItem = viewModel::cancelQueueItem,
                                    onRetryItem = viewModel::retryQueueItem,
                                    onDeleteItem = viewModel::deleteQueueItem,
                                    onCancelAll = viewModel::cancelAllQueue,
                                    onClearFinished = viewModel::clearFinishedQueue,
                                    onOpenCompare = { historyId ->
                                        scope.launch {
                                            activeCompare = viewModel.getHistoryItem(historyId)
                                        }
                                    },
                                    onGoToUpscale = { activeTab = AppTab.UPSCALE },
                                    onOpenSettings = { showSettings = true }
                                )
                                AppTab.HISTORY -> HistoryScreen(
                                    items = state.historyItems,
                                    thermalLevel = state.thermalLevel,
                                    onCompare = { activeCompare = it },
                                    onDeleteItem = viewModel::deleteHistoryItem,
                                    onClearAll = viewModel::clearAllHistory,
                                    onOpenSettings = { showSettings = true }
                                )
                            }
                        }
                    }

                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useRail) {
                                SalviaBottomBar(
                                    activeTab = activeTab,
                                    queueBadgeCount = state.activeQueueCount,
                                    onSelect = { activeTab = it }
                                )
                            }
                        },
                        contentWindowInsets = WindowInsets(0, 0, 0, 0)
                    ) { innerPadding ->
                        if (useRail) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                SalviaNavRail(
                                    activeTab = activeTab,
                                    queueBadgeCount = state.activeQueueCount,
                                    onSelect = { activeTab = it }
                                )
                                contentSlot(Modifier.weight(1f).fillMaxSize())
                            }
                        } else {
                            contentSlot(
                                Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            )
                        }
                    }
                }
            }
        }

        (state.changelog as? Changelog.Show)?.let {
            ChangelogDialog(items = it.items, onDismiss = viewModel::hideChangelog)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SalviaBottomBar(
    activeTab: AppTab,
    queueBadgeCount: Int,
    onSelect: (AppTab) -> Unit
) {
    Column {
        AccentHairline()
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            AppTab.values().forEach { tab ->
                val selected = tab == activeTab
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelect(tab) },
                    modifier = Modifier.testTag(tab.testTag),
                    icon = {
                        BadgedBox(
                            badge = {
                                if (tab == AppTab.QUEUE && queueBadgeCount > 0) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.tertiary,
                                        contentColor = MaterialTheme.colorScheme.onTertiary
                                    ) {
                                        Text(queueBadgeCount.toString())
                                    }
                                }
                            }
                        ) {
                            Icon(
                                painter = painterResource(tab.iconRes),
                                contentDescription = stringResource(tab.labelRes),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    },
                    label = {
                        Text(
                            text = stringResource(tab.labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.secondary,
                        selectedTextColor = MaterialTheme.colorScheme.secondary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SalviaNavRail(
    activeTab: AppTab,
    queueBadgeCount: Int,
    onSelect: (AppTab) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.statusBarsPadding()
    ) {
        AppTab.values().forEach { tab ->
            val selected = tab == activeTab
            NavigationRailItem(
                selected = selected,
                onClick = { onSelect(tab) },
                modifier = Modifier.testTag(tab.testTag),
                icon = {
                    BadgedBox(
                        badge = {
                            if (tab == AppTab.QUEUE && queueBadgeCount > 0) {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.tertiary,
                                    contentColor = MaterialTheme.colorScheme.onTertiary
                                ) {
                                    Text(queueBadgeCount.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            painter = painterResource(tab.iconRes),
                            contentDescription = stringResource(tab.labelRes),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                },
                label = {
                    Text(
                        text = stringResource(tab.labelRes),
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.secondary,
                    selectedTextColor = MaterialTheme.colorScheme.secondary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                color = MaterialTheme.colorScheme.tertiary,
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
