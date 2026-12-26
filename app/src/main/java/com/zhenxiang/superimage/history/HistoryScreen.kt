package com.zhenxiang.superimage.history

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.zhenxiang.realesrgan.UpscalingModel
import com.zhenxiang.superimage.R
import com.zhenxiang.superimage.data.db.HistoryItemEntity
import com.zhenxiang.superimage.shared.model.OutputFormat
import com.zhenxiang.superimage.ui.CardSurface
import com.zhenxiang.superimage.ui.ChoiceChip
import com.zhenxiang.superimage.ui.GlowingEmblemBadge
import com.zhenxiang.superimage.ui.SalviaTopBar
import com.zhenxiang.superimage.ui.salviaAmbientBackdrop
import com.zhenxiang.superimage.utils.IntentUtils
import com.zhenxiang.superimage.utils.ThermalLevel
import com.zhenxiang.superimage.utils.TimeUtils
import java.io.File

@Composable
fun HistoryScreen(
    items: List<HistoryItemEntity>,
    thermalLevel: ThermalLevel,
    onCompare: (HistoryItemEntity) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onClearAll: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    var selectedModelFilter by remember { mutableStateOf<Int?>(null) }
    var confirmClearAll by remember { mutableStateOf(false) }

    val filtered = remember(items, selectedModelFilter) {
        if (selectedModelFilter == null) items else items.filter { it.modelId == selectedModelFilter }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .salviaAmbientBackdrop()
    ) {
        SalviaTopBar(
            title = stringResource(R.string.tab_history),
            subtitle = stringResource(R.string.app_name),
            thermalLevel = thermalLevel,
            onSettings = onOpenSettings
        )

        if (items.isEmpty()) {
            EmptyHistoryState()
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChoiceChip(
                    label = stringResource(R.string.filter_all),
                    selected = selectedModelFilter == null,
                    onClick = { selectedModelFilter = null }
                )
                UpscalingModel.VALUES.forEach { model ->
                    ChoiceChip(
                        label = stringResource(model.labelRes),
                        selected = selectedModelFilter == model.id,
                        onClick = { selectedModelFilter = model.id }
                    )
                }
                TextButton(
                    onClick = { confirmClearAll = true },
                    modifier = Modifier.testTag("history_clear_all_button")
                ) {
                    Text(
                        text = stringResource(R.string.clear_all),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.history_filter_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(10.dp))
                        TextButton(onClick = { selectedModelFilter = null }) {
                            Text(
                                text = stringResource(R.string.filter_all),
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        HistoryItemCard(
                            item = item,
                            onClick = { onCompare(item) },
                            onShare = {
                                runCatching {
                                    context.startActivity(
                                        IntentUtils.shareImageIntent(
                                            Uri.parse(item.outputUri),
                                            context.getString(R.string.share)
                                        )
                                    )
                                }
                            },
                            onDelete = { onDeleteItem(item.id) }
                        )
                    }
                }
            }
        }
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.clear_history_title)) },
            text = { Text(stringResource(R.string.clear_history_desc)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearAll = false
                        onClearAll()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.clear_all),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun HistoryItemCard(
    item: HistoryItemEntity,
    onClick: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val model = UpscalingModel.VALUES.firstOrNull { it.id == item.modelId } ?: UpscalingModel.X2_PLUS
    val format = OutputFormat.VALUES.firstOrNull { it.id == item.formatId } ?: OutputFormat.PNG
    val previewSource: Any = item.beforePreviewPath
        ?.let(::File)
        ?.takeIf { it.isFile }
        ?: Uri.parse(item.outputUri)

    CardSurface(modifier = Modifier.clickable(onClick = onClick)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(previewSource)
                    .crossfade(true)
                    .build(),
                contentDescription = item.originalFileName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.originalFileName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "\u2066${item.width}×${item.height} → ${item.outputWidth}×${item.outputHeight}\u2069",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(Modifier.height(3.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MetaTag(text = stringResource(model.labelRes))
                    MetaTag(text = format.formatName)
                    if (item.thermalThrottled) {
                        Icon(
                            painter = painterResource(R.drawable.ic_thermostat_24),
                            contentDescription = stringResource(R.string.thermal_cooled_tag),
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${item.backendUsed} · ${TimeUtils.periodToString(context, item.executionTimeMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column {
                IconButton(onClick = onShare) {
                    Icon(
                        painter = painterResource(R.drawable.ic_share_24),
                        contentDescription = stringResource(R.string.share),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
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
}

@Composable
private fun MetaTag(text: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun EmptyHistoryState() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            GlowingEmblemBadge(iconRes = R.drawable.ic_history_24, sizeDp = 76)
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.history_empty_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.history_empty_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
