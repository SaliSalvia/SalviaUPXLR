package com.zhenxiang.superimage.home

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.zhenxiang.realesrgan.PerformanceProfile
import com.zhenxiang.realesrgan.UpscalingModel
import com.zhenxiang.superimage.R
import com.zhenxiang.superimage.shared.model.InputImage
import com.zhenxiang.superimage.shared.model.OutputFormat
import com.zhenxiang.superimage.ui.AccentHairline
import com.zhenxiang.superimage.ui.ChoiceChip
import com.zhenxiang.superimage.ui.ChoiceRow
import com.zhenxiang.superimage.ui.GlowingEmblemBadge
import com.zhenxiang.superimage.ui.PrimaryButton
import com.zhenxiang.superimage.ui.QuietButton
import com.zhenxiang.superimage.ui.SalviaTopBar
import com.zhenxiang.superimage.ui.SectionLabel
import com.zhenxiang.superimage.ui.ValueRow
import com.zhenxiang.superimage.ui.salviaAmbientBackdrop
import com.zhenxiang.superimage.utils.IntentUtils
import com.zhenxiang.superimage.utils.writeStoragePermission

@Composable
fun HomeScreen(
    state: HomeUiState,
    onAddImages: (List<Uri>) -> Unit,
    onRemoveImage: (String) -> Unit,
    onClearImages: () -> Unit,
    onModelChange: (UpscalingModel) -> Unit,
    onFormatChange: (OutputFormat) -> Unit,
    onProfileChange: (PerformanceProfile) -> Unit,
    onEnqueue: () -> Unit,
    onConsumeLoadError: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val mediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris ->
        if (uris.isNotEmpty()) onAddImages(uris)
    }
    val pickImages = {
        mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    var storagePermissionDenied by remember { mutableStateOf(false) }
    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onEnqueue() else storagePermissionDenied = true
    }
    val startEnqueue: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q || context.writeStoragePermission) {
            onEnqueue()
        } else {
            storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(state.imageLoadError) {
        if (state.imageLoadError) {
            Toast.makeText(context, R.string.error_input, Toast.LENGTH_SHORT).show()
            onConsumeLoadError()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .salviaAmbientBackdrop()
    ) {
        val isWide = maxWidth >= 700.dp
        Column(modifier = Modifier.fillMaxSize()) {
            SalviaTopBar(
                title = stringResource(R.string.app_name),
                subtitle = stringResource(R.string.app_subtitle),
                thermalLevel = state.thermalLevel,
                onSettings = onOpenSettings
            )

            if (isWide) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    PreviewPane(
                        state = state,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onPick = pickImages,
                        onRemoveImage = onRemoveImage,
                        onClearAll = onClearImages
                    )
                    Box(
                        Modifier
                            .padding(vertical = 18.dp)
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.outline)
                    )
                    Controls(
                        state = state,
                        modifier = Modifier
                            .width(380.dp)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        onPick = pickImages,
                        onModelChange = onModelChange,
                        onFormatChange = onFormatChange,
                        onProfileChange = onProfileChange,
                        onEnqueue = startEnqueue
                    )
                }
            } else {
                Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    PreviewPane(
                        state = state,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        onPick = pickImages,
                        onRemoveImage = onRemoveImage,
                        onClearAll = onClearImages
                    )
                    AccentHairline()
                    Controls(
                        state = state,
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        onPick = pickImages,
                        onModelChange = onModelChange,
                        onFormatChange = onFormatChange,
                        onProfileChange = onProfileChange,
                        onEnqueue = startEnqueue
                    )
                }
            }
        }
    }

    if (storagePermissionDenied) {
        AlertDialog(
            onDismissRequest = { storagePermissionDenied = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.permission_denied_title)) },
            text = { Text(stringResource(R.string.storage_permission_denied_forever_desc)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        storagePermissionDenied = false
                        context.startActivity(IntentUtils.appSettingsIntent(context))
                    }
                ) { Text(stringResource(R.string.open_settings_label)) }
            },
            dismissButton = {
                TextButton(onClick = { storagePermissionDenied = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun PreviewPane(
    state: HomeUiState,
    modifier: Modifier = Modifier,
    onPick: () -> Unit,
    onRemoveImage: (String) -> Unit,
    onClearAll: () -> Unit
) {
    val images = state.stagedImages
    val primary = images.firstOrNull()

    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
        val violetGlow = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
        val emberGlow = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.11f)
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(violetGlow, androidx.compose.ui.graphics.Color.Transparent),
                                center = Offset(size.width * 0.22f, size.height * 0.18f),
                                radius = size.maxDimension * 0.72f
                            )
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(emberGlow, androidx.compose.ui.graphics.Color.Transparent),
                                center = Offset(size.width * 0.85f, size.height * 0.88f),
                                radius = size.maxDimension * 0.62f
                            )
                        )
                    }
                    .clickable(onClick = onPick),
                contentAlignment = Alignment.Center
            ) {
                when {
                    state.isLoadingImages && primary == null -> CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary
                    )
                    primary != null -> {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(primary.tempFile)
                                .crossfade(true)
                                .build(),
                            contentDescription = primary.fileName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp)
                        )
                        ResolutionBadge(
                            image = primary,
                            model = state.model,
                            extraCount = (images.size - 1).coerceAtLeast(0),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                        )
                    }
                    else -> EmptyPreview(onPick)
                }
            }
        }

        if (images.size > 1) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.batch_selected_count, images.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onClearAll) {
                    Text(
                        text = stringResource(R.string.clear_all),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(images, key = { it.tempFile.name }) { img ->
                    Box(modifier = Modifier.size(58.dp)) {
                        AsyncImage(
                            model = img.tempFile,
                            contentDescription = img.fileName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surface)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(48.dp)
                                .clickable { onRemoveImage(img.tempFile.name) },
                            contentAlignment = Alignment.TopEnd
                        ) {
                            Surface(
                                modifier = Modifier
                                    .padding(3.dp)
                                    .size(22.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        painter = painterResource(R.drawable.baseline_close_24),
                                        contentDescription = stringResource(R.string.delete),
                                        modifier = Modifier.size(13.dp),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Surface(
                        modifier = Modifier
                            .size(58.dp)
                            .clickable(onClick = onPick),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_queue_24),
                                contentDescription = stringResource(R.string.add_more_images),
                                modifier = Modifier.size(22.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResolutionBadge(
    image: InputImage,
    model: UpscalingModel,
    extraCount: Int,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
    ) {
        Text(
            text = if (extraCount > 0) {
                stringResource(
                    R.string.output_resolution_with_more,
                    image.width * model.scale,
                    image.height * model.scale,
                    extraCount
                )
            } else {
                stringResource(
                    R.string.output_resolution_value,
                    image.width * model.scale,
                    image.height * model.scale
                )
            },
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.tertiary
        )
    }
}

@Composable
private fun EmptyPreview(onPick: () -> Unit) {
    Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GlowingEmblemBadge(iconRes = R.drawable.ic_image_24, sizeDp = 76)
        Spacer(Modifier.height(14.dp))
        Surface(
            shape = RoundedCornerShape(99.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        ) {
            Text(
                text = stringResource(R.string.empty_models_chip),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.empty_preview_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.empty_preview_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        QuietButton(
            text = stringResource(R.string.choose_images),
            iconRes = R.drawable.ic_image_24,
            onClick = onPick
        )
    }
}

@Composable
private fun Controls(
    state: HomeUiState,
    modifier: Modifier = Modifier,
    onPick: () -> Unit,
    onModelChange: (UpscalingModel) -> Unit,
    onFormatChange: (OutputFormat) -> Unit,
    onProfileChange: (PerformanceProfile) -> Unit,
    onEnqueue: () -> Unit
) {
    val images = state.stagedImages
    val primary = images.firstOrNull()
    val hasOomRisk = images.any { it.mayRunOutOfMemory(state.model) }

    Column(modifier = modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
        SectionLabel(stringResource(R.string.model_section), showAccentDot = true)
        Spacer(Modifier.height(6.dp))
        ChoiceRow {
            UpscalingModel.VALUES.forEach { model ->
                ChoiceChip(
                    label = stringResource(model.labelRes),
                    selected = model == state.model,
                    modifier = Modifier.weight(1f),
                    onClick = { onModelChange(model) }
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        SectionLabel(stringResource(R.string.format_section), showAccentDot = true)
        Spacer(Modifier.height(6.dp))
        ChoiceRow {
            OutputFormat.VALUES.forEach { format ->
                ChoiceChip(
                    label = format.formatName,
                    selected = format == state.outputFormat,
                    modifier = Modifier.weight(1f),
                    onClick = { onFormatChange(format) }
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        SectionLabel(stringResource(R.string.performance_section), showAccentDot = true)
        Spacer(Modifier.height(6.dp))
        ChoiceRow {
            PerformanceProfile.VALUES.forEach { profile ->
                ChoiceChip(
                    label = stringResource(profileLabelRes(profile)),
                    selected = profile == state.performanceProfile,
                    modifier = Modifier.weight(1f),
                    onClick = { onProfileChange(profile) }
                )
            }
        }

        if (primary != null && images.size == 1) {
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    ValueRow(
                        label = stringResource(R.string.original_resolution_label),
                        value = stringResource(R.string.resolution_value, primary.width, primary.height)
                    )
                    ValueRow(
                        label = stringResource(R.string.output_resolution_label),
                        value = stringResource(
                            R.string.resolution_value,
                            primary.width * state.model.scale,
                            primary.height * state.model.scale
                        ),
                        highlighted = true
                    )
                }
            }
        }

        if (hasOomRisk) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_exclamation_octagon_24),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.out_of_memory_warning_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        if (images.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuietButton(
                    text = stringResource(R.string.add_more_images),
                    modifier = Modifier.testTag("home_add_more_button"),
                    onClick = onPick
                )
                PrimaryButton(
                    text = if (images.size == 1) {
                        stringResource(R.string.upscale_label)
                    } else {
                        stringResource(R.string.enqueue_count_label, images.size)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_upscale_button"),
                    iconRes = R.drawable.outline_auto_awesome_24,
                    onClick = onEnqueue
                )
            }
        } else {
            PrimaryButton(
                text = stringResource(R.string.choose_images),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_choose_images_button"),
                iconRes = R.drawable.ic_image_24,
                onClick = onPick
            )
        }
    }
}

fun profileLabelRes(profile: PerformanceProfile): Int = when (profile) {
    PerformanceProfile.COOL -> R.string.profile_cool
    PerformanceProfile.BALANCED -> R.string.profile_balanced
    PerformanceProfile.MAX_SPEED -> R.string.profile_max_speed
}
