package com.zhenxiang.superimage.queue

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhenxiang.realesrgan.JNIProgressTracker
import com.zhenxiang.realesrgan.UpscalingModel
import com.zhenxiang.superimage.R
import com.zhenxiang.superimage.data.db.QueueItemEntity
import com.zhenxiang.superimage.data.db.QueueStatus
import com.zhenxiang.superimage.home.errorMessageRes
import com.zhenxiang.superimage.shared.model.OutputFormat
import com.zhenxiang.superimage.ui.CardSurface
import com.zhenxiang.superimage.ui.GlowingEmblemBadge
import com.zhenxiang.superimage.ui.QuietButton
import com.zhenxiang.superimage.ui.SalviaTopBar
import com.zhenxiang.superimage.ui.ThermalPill
import com.zhenxiang.superimage.ui.salviaAmbientBackdrop
import com.zhenxiang.superimage.utils.ThermalLevel
import com.zhenxiang.superimage.utils.TimeUtils
import kotlin.math.roundToInt

@Composable
fun QueueScreen(
    items: List<QueueItemEntity>,
    thermalLevel: ThermalLevel,
    onCancelItem: (Long) -> Unit,
    onRetryItem: (Long) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onCancelAll: () -> Unit,
    onClearFinished: () -> Unit,
    onOpenCompare: (Long) -> Unit,
    onGoToUpscale: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val activeCount = items.count { it.status == QueueStatus.PENDING || it.status == QueueStatus.RUNNING }
    val completedCount = items.count { it.status == QueueStatus.COMPLETED }
    val finishedCount = items.count {
        it.status == QueueStatus.COMPLETED ||
            it.status == QueueStatus.FAILED ||
            it.status == QueueStatus.CANCELLED
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .salviaAmbientBackdrop()
    ) {
        SalviaTopBar(
            title = stringResource(R.string.tab_queue),
            subtitle = stringResource(R.string.app_name),
            thermalLevel = thermalLevel,
            onSettings = onOpenSettings
        )

        if (items.isEmpty()) {
            EmptyQueueState(onGoToUpscale = onGoToUpscale)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    QueueSummaryCard(
                        total = items.size,
                        active = activeCount,
                        completed = completedCount,
                        thermalLevel = thermalLevel,
                        showClear = finishedCount > 0,
                        onCancelAll = onCancelAll,
                        onClearFinished = onClearFinished
                    )
                }

                items(items, key = { it.id }) { item ->
                    QueueItemCard(
                        item = item,
                        onCancel = { onCancelItem(item.id) },
                        onRetry = { onRetryItem(item.id) },
                        onDelete = { onDeleteItem(item.id) },
                        onCompare = { item.historyId?.let(onOpenCompare) }
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueSummaryCard(
    total: Int,
    active: Int,
    completed: Int,
    thermalLevel: ThermalLevel,
    showClear: Boolean,
    onCancelAll: () -> Unit,
    onClearFinished: () -> Unit
) {
    CardSurface {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.queue_summary_title, completed, total),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (active > 0) {
                            stringResource(R.string.queue_active_subtitle, active)
                        } else {
                            stringResource(R.string.queue_idle_subtitle)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ThermalPill(level = thermalLevel)
            }

            Spacer(Modifier.height(12.dp))
            val summaryProgress by animateFloatAsState(
                targetValue = if (total > 0) (completed.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
            )
            LinearProgressIndicator(
                progress = summaryProgress,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            AnimatedVisibility(visible = active > 0 || showClear) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (active > 0) {
                        TextButton(
                            onClick = onCancelAll,
                            modifier = Modifier.testTag("queue_cancel_all_button")
                        ) {
                            Text(
                                text = stringResource(R.string.cancel_all),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    if (showClear) {
                        TextButton(
                            onClick = onClearFinished,
                            modifier = Modifier.testTag("queue_clear_finished_button")
                        ) {
                            Text(stringResource(R.string.clear_finished))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueItemCard(
    item: QueueItemEntity,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
    onCompare: () -> Unit
) {
    val context = LocalContext.current
    val model = UpscalingModel.VALUES.firstOrNull { it.id == item.modelId } ?: UpscalingModel.X2_PLUS
    val format = OutputFormat.VALUES.firstOrNull { it.id == item.formatId } ?: OutputFormat.PNG

    CardSurface(
        borderColor = if (item.status == QueueStatus.RUNNING) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.outline
        }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadgeIcon(status = item.status)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.originalFileName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${stringResource(model.labelRes)} · ${format.formatName} · \u2066${item.width}×${item.height} → ${item.width * model.scale}×${item.height * model.scale}\u2069",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                when (item.status) {
                    QueueStatus.PENDING, QueueStatus.RUNNING -> {
                        IconButton(onClick = onCancel) {
                            Icon(
                                painter = painterResource(R.drawable.baseline_close_24),
                                contentDescription = stringResource(R.string.cancel),
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    QueueStatus.COMPLETED -> {
                        if (item.historyId != null) {
                            IconButton(onClick = onCompare) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_compare_24),
                                    contentDescription = stringResource(R.string.compare_action),
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete_24),
                                contentDescription = stringResource(R.string.delete),
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    QueueStatus.FAILED, QueueStatus.CANCELLED -> {
                        IconButton(onClick = onRetry) {
                            Icon(
                                painter = painterResource(R.drawable.ic_refresh_24),
                                contentDescription = stringResource(R.string.retry),
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete_24),
                                contentDescription = stringResource(R.string.delete),
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (item.status == QueueStatus.RUNNING) {
                Spacer(Modifier.height(10.dp))
                if (item.progress == JNIProgressTracker.INDETERMINATE_PROGRESS) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                } else {
                    val itemProgress by animateFloatAsState(
                        targetValue = (item.progress / 100f).coerceIn(0f, 1f)
                    )
                    LinearProgressIndicator(
                        progress = itemProgress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (
                        item.progress == JNIProgressTracker.INDETERMINATE_PROGRESS ||
                        item.estimatedMillisLeft == JNIProgressTracker.INDETERMINATE_TIME
                    ) {
                        stringResource(R.string.progress_indeterminate)
                    } else {
                        stringResource(
                            R.string.progress_and_estimated_time_template,
                            item.progress.coerceAtMost(100f).roundToInt(),
                            TimeUtils.periodToString(context, item.estimatedMillisLeft)
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            } else if (item.status == QueueStatus.PENDING) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.queue_status_pending),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (item.status == QueueStatus.FAILED) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(errorMessageRes(item.errorCode)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            } else if (item.status == QueueStatus.CANCELLED) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.queue_status_cancelled),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatusBadgeIcon(status: Int) {
    val (iconRes, tint, bg) = when (status) {
        QueueStatus.COMPLETED -> Triple(
            R.drawable.ic_check_circle_24,
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.primaryContainer
        )
        QueueStatus.FAILED -> Triple(
            R.drawable.ic_exclamation_octagon_24,
            MaterialTheme.colorScheme.error,
            MaterialTheme.colorScheme.errorContainer
        )
        QueueStatus.RUNNING -> Triple(
            R.drawable.outline_auto_awesome_24,
            MaterialTheme.colorScheme.tertiary,
            MaterialTheme.colorScheme.tertiaryContainer
        )
        else -> Triple(
            R.drawable.ic_queue_24,
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceVariant
        )
    }
    Surface(
        modifier = Modifier.size(40.dp),
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.25f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = tint
            )
        }
    }
}

@Composable
private fun EmptyQueueState(onGoToUpscale: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            GlowingEmblemBadge(iconRes = R.drawable.ic_queue_24, sizeDp = 76)
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.queue_empty_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.queue_empty_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            QuietButton(
                text = stringResource(R.string.choose_images),
                iconRes = R.drawable.ic_image_24,
                onClick = onGoToUpscale
            )
        }
    }
}
