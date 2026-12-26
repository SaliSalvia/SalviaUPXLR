package com.zhenxiang.superimage.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhenxiang.realesrgan.BackendBenchmarkEntry
import com.zhenxiang.realesrgan.BackendBenchmarkResult
import com.zhenxiang.realesrgan.ComputeBackend
import com.zhenxiang.realesrgan.PerformanceProfile
import com.zhenxiang.superimage.BuildConfig
import com.zhenxiang.superimage.R
import com.zhenxiang.superimage.data.AppLanguage
import com.zhenxiang.superimage.data.ThemeMode
import com.zhenxiang.superimage.home.profileLabelRes
import com.zhenxiang.superimage.ui.AccentHairline
import com.zhenxiang.superimage.ui.CardSurface
import com.zhenxiang.superimage.ui.ChoiceChip
import com.zhenxiang.superimage.ui.ChoiceRow
import com.zhenxiang.superimage.ui.GlowingEmblemBadge
import com.zhenxiang.superimage.ui.PrimaryButton
import com.zhenxiang.superimage.ui.SalviaTopBar
import com.zhenxiang.superimage.ui.SectionLabel
import com.zhenxiang.superimage.ui.salviaAmbientBackdrop
import com.zhenxiang.superimage.utils.IntentUtils

private const val PROJECT_URL = "https://github.com/SaliSalvia/SalviaUPXLR"

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    language: AppLanguage,
    performanceProfile: PerformanceProfile,
    computeBackend: ComputeBackend,
    benchmarkResult: BackendBenchmarkResult? = null,
    isBenchmarking: Boolean = false,
    benchmarkError: Boolean = false,
    onThemeModeChange: (ThemeMode) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onPerformanceProfileChange: (PerformanceProfile) -> Unit,
    onComputeBackendChange: (ComputeBackend) -> Unit,
    onRunBenchmark: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .salviaAmbientBackdrop()
    ) {
        SalviaTopBar(
            title = stringResource(R.string.settings),
            subtitle = stringResource(R.string.app_name),
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Language & Appearance card
            CardSurface {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionLabel(stringResource(R.string.language_title), showAccentDot = true)
                    Spacer(Modifier.height(10.dp))
                    ChoiceRow {
                        AppLanguage.VALUES.forEach { lang ->
                            ChoiceChip(
                                label = stringResource(lang.labelRes),
                                selected = lang == language,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("lang_chip_${lang.name.lowercase()}"),
                                onClick = { onLanguageChange(lang) }
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    AccentHairline()
                    Spacer(Modifier.height(14.dp))

                    SectionLabel(stringResource(R.string.theme_title), showAccentDot = true)
                    Spacer(Modifier.height(10.dp))
                    ChoiceRow {
                        ThemeMode.VALUES.forEach { mode ->
                            ChoiceChip(
                                label = stringResource(mode.labelRes),
                                selected = mode == themeMode,
                                modifier = Modifier.weight(1f),
                                onClick = { onThemeModeChange(mode) }
                            )
                        }
                    }
                }
            }

            // Performance & Thermal card
            CardSurface {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionLabel(stringResource(R.string.performance_section), showAccentDot = true)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.performance_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    ChoiceRow {
                        PerformanceProfile.VALUES.forEach { profile ->
                            ChoiceChip(
                                label = stringResource(profileLabelRes(profile)),
                                selected = profile == performanceProfile,
                                modifier = Modifier.weight(1f),
                                onClick = { onPerformanceProfileChange(profile) }
                            )
                        }
                    }
                }
            }

            // Compute Backend & Quick Benchmark card
            CardSurface {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionLabel(stringResource(R.string.backend_section), showAccentDot = true)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.backend_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    ChoiceRow {
                        ComputeBackend.VALUES.forEach { backend ->
                            ChoiceChip(
                                label = if (backend == ComputeBackend.AUTO) {
                                    stringResource(R.string.backend_auto)
                                } else {
                                    backend.label
                                },
                                selected = backend == computeBackend,
                                modifier = Modifier.weight(1f),
                                onClick = { onComputeBackendChange(backend) }
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    BenchmarkPanel(
                        result = benchmarkResult,
                        isRunning = isBenchmarking,
                        hasError = benchmarkError,
                        onRun = onRunBenchmark
                    )
                }
            }

            // Creator & GitHub Hero Card
            AboutCreatorCard(
                onOpenGitHub = {
                    runCatching {
                        context.startActivity(IntentUtils.openStringUriIntent(PROJECT_URL))
                    }
                }
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun AboutCreatorCard(onOpenGitHub: () -> Unit) {
    val violetGlow = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    val emberGlow = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    MaterialTheme.colorScheme.outline,
                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
                )
            )
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(violetGlow, Color.Transparent),
                            center = Offset(size.width * 0.15f, size.height * 0.2f),
                            radius = size.maxDimension * 0.7f
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(emberGlow, Color.Transparent),
                            center = Offset(size.width * 0.9f, size.height * 0.85f),
                            radius = size.maxDimension * 0.65f
                        )
                    )
                }
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlowingEmblemBadge(
                    iconRes = R.drawable.outline_auto_awesome_24,
                    sizeDp = 54
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.creator_credit),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            AccentHairline()
            Spacer(Modifier.height(14.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .clickable(onClick = onOpenGitHub)
                    .testTag("settings_github_link"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(36.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_github_24),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.source_code_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.source_code_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        painter = painterResource(R.drawable.outline_launch_24),
                        contentDescription = stringResource(R.string.source_code_title),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.about_credits),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BenchmarkPanel(
    result: BackendBenchmarkResult?,
    isRunning: Boolean,
    hasError: Boolean,
    onRun: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = BorderStroke(
            width = 1.dp,
            color = if (result != null) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (result != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(
                            R.string.benchmark_winner_label,
                            result.winner.label,
                            result.winnerMs.coerceAtLeast(1L)
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = stringResource(R.string.benchmark_fastest_tag),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                val minMs = result.entries.minOfOrNull { it.elapsedMs }?.coerceAtLeast(1L) ?: 1L
                result.entries.forEach { entry ->
                    BenchmarkBarRow(
                        entry = entry,
                        isWinner = entry.backend == result.winner,
                        minMs = minMs
                    )
                    Spacer(Modifier.height(8.dp))
                }
            } else {
                Text(
                    text = stringResource(R.string.benchmark_idle_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
            }

            AnimatedVisibility(visible = hasError) {
                Text(
                    text = stringResource(R.string.benchmark_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            if (isRunning) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.benchmark_running),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                PrimaryButton(
                    text = stringResource(R.string.benchmark_run_button),
                    iconRes = R.drawable.outline_auto_awesome_24,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_benchmark_button"),
                    onClick = onRun
                )
            }
        }
    }
}

@Composable
private fun BenchmarkBarRow(
    entry: BackendBenchmarkEntry,
    isWinner: Boolean,
    minMs: Long
) {
    // Faster backend (lower ms) earns a longer speed bar; winner fills 100%.
    val barFraction = (minMs.toFloat() / entry.elapsedMs.coerceAtLeast(1L).toFloat()).coerceIn(0.16f, 1f)
    val barColor = if (isWinner) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.primary
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = entry.backend.label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isWinner) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Text(
                text = stringResource(R.string.benchmark_ms_value, entry.elapsedMs.coerceAtLeast(1L)),
                style = MaterialTheme.typography.labelSmall,
                color = if (isWinner) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.secondary
                }
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(barFraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(99.dp))
                    .background(barColor)
            )
        }
    }
}
