package com.zhenxiang.superimage.compare

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.zhenxiang.realesrgan.UpscalingModel
import com.zhenxiang.superimage.R
import com.zhenxiang.superimage.data.db.HistoryItemEntity
import com.zhenxiang.superimage.ui.AccentHairline
import com.zhenxiang.superimage.utils.IntentUtils
import com.zhenxiang.superimage.utils.TimeUtils
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Full-screen Before/After comparison viewer with draggable split divider
 * and synchronized pinch-to-zoom / pan across both image layers.
 */
@Composable
fun CompareScreen(
    item: HistoryItemEntity,
    onBack: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val outputUri = remember(item.outputUri) { Uri.parse(item.outputUri) }
    val beforeFile = remember(item.beforePreviewPath) {
        item.beforePreviewPath?.let(::File)?.takeIf { it.isFile }
    }
    val model = UpscalingModel.VALUES.firstOrNull { it.id == item.modelId } ?: UpscalingModel.X2_PLUS

    var splitFraction by remember { mutableStateOf(0.5f) }
    var snappedCenter by remember { mutableStateOf(true) }
    var zoom by remember { mutableStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("compare_back_button")) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_back_24),
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.originalFileName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "\u2066${item.width}×${item.height} → ${item.outputWidth}×${item.outputHeight}\u2069 · ${stringResource(model.labelRes)} · ${TimeUtils.periodToString(context, item.executionTimeMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        AccentHairline()

        // Comparison viewport always uses LTR geometry for consistent visual split math
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.scrim)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (zoom > 1.05f) {
                                    zoom = 1f
                                    pan = Offset.Zero
                                } else {
                                    zoom = 2.5f
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, panChange, zoomChange, _ ->
                            val newZoom = (zoom * zoomChange).coerceIn(1f, 5f)
                            zoom = newZoom
                            if (newZoom <= 1.01f) {
                                pan = Offset.Zero
                            } else {
                                val maxX = (size.width * (newZoom - 1f)) / 2f
                                val maxY = (size.height * (newZoom - 1f)) / 2f
                                pan = Offset(
                                    (pan.x + panChange.x).coerceIn(-maxX, maxX),
                                    (pan.y + panChange.y).coerceIn(-maxY, maxY)
                                )
                            }
                        }
                    }
            ) {
                val widthPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)
                val dividerX = widthPx * splitFraction

                val transformModifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = zoom,
                        scaleY = zoom,
                        translationX = pan.x,
                        translationY = pan.y
                    )

                // Upscaled layer (full right / background)
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(outputUri)
                        .crossfade(false)
                        .build(),
                    contentDescription = stringResource(R.string.compare_after_label),
                    contentScale = ContentScale.Fit,
                    modifier = transformModifier
                )

                // Original layer clipped to left side of split line
                if (beforeFile != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(LeftClipShape(splitFraction))
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(beforeFile)
                                .crossfade(false)
                                .build(),
                            contentDescription = stringResource(R.string.compare_before_label),
                            contentScale = ContentScale.Fit,
                            modifier = transformModifier
                        )
                    }
                }

                // Corner labels
                if (beforeFile != null) {
                    CompareBadge(
                        text = stringResource(R.string.compare_before_label),
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(14.dp)
                    )
                }
                CompareBadge(
                    text = stringResource(R.string.compare_after_label),
                    borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.75f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp)
                )

                // Draggable split divider
                if (beforeFile != null) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset((dividerX - 24.dp.toPx()).roundToInt(), 0) }
                            .width(48.dp)
                            .fillMaxHeight()
                            .pointerInput(widthPx) {
                                detectHorizontalDragGestures { _, dragAmount ->
                                    val updated = ((splitFraction * widthPx + dragAmount) / widthPx)
                                        .coerceIn(0.05f, 0.95f)
                                    val nearCenter = abs(updated - 0.5f) < 0.015f
                                    if (nearCenter && !snappedCenter) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    snappedCenter = nearCenter
                                    splitFraction = if (nearCenter) 0.5f else updated
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .fillMaxHeight()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            Color.White,
                                            MaterialTheme.colorScheme.tertiary
                                        )
                                    )
                                )
                        )
                        Surface(
                            modifier = Modifier.size(40.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            border = BorderStroke(2.dp, MaterialTheme.colorScheme.onPrimary)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_compare_24),
                                    contentDescription = stringResource(R.string.compare_action),
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom actions
        AccentHairline()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ActionItem(
                iconRes = R.drawable.ic_share_24,
                label = stringResource(R.string.share),
                onClick = {
                    runCatching {
                        context.startActivity(
                            IntentUtils.shareImageIntent(
                                outputUri,
                                context.getString(R.string.share)
                            )
                        )
                    }
                }
            )
            ActionItem(
                iconRes = R.drawable.outline_launch_24,
                label = stringResource(R.string.open),
                onClick = {
                    runCatching {
                        context.startActivity(IntentUtils.viewImageIntent(outputUri))
                    }
                }
            )
            ActionItem(
                iconRes = R.drawable.ic_refresh_24,
                label = stringResource(R.string.reset_zoom),
                onClick = {
                    zoom = 1f
                    pan = Offset.Zero
                    splitFraction = 0.5f
                }
            )
            ActionItem(
                iconRes = R.drawable.ic_delete_24,
                label = stringResource(R.string.delete),
                tint = MaterialTheme.colorScheme.error,
                onClick = {
                    onDelete()
                    onBack()
                }
            )
        }
    }
}

private class LeftClipShape(private val fraction: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        return Outline.Rectangle(Rect(0f, 0f, size.width * fraction.coerceIn(0f, 1f), size.height))
    }
}

@Composable
private fun CompareBadge(
    text: String,
    borderColor: Color = Color.White.copy(alpha = 0.25f),
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = Color.Black.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White
        )
    }
}

@Composable
private fun ActionItem(
    iconRes: Int,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                modifier = Modifier.size(22.dp),
                tint = tint
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1
        )
    }
}
