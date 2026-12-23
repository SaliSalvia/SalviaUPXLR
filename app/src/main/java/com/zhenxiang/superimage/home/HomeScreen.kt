package com.zhenxiang.superimage.home

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.zhenxiang.realesrgan.UpscalingModel
import com.zhenxiang.superimage.R
import com.zhenxiang.superimage.shared.model.DataState
import com.zhenxiang.superimage.shared.model.InputImage
import com.zhenxiang.superimage.shared.model.OutputFormat
import com.zhenxiang.superimage.ui.ChoiceChip
import com.zhenxiang.superimage.ui.ChoiceRow
import com.zhenxiang.superimage.ui.Hairline
import com.zhenxiang.superimage.ui.PrimaryButton
import com.zhenxiang.superimage.ui.QuietButton
import com.zhenxiang.superimage.ui.SalviaTopBar
import com.zhenxiang.superimage.ui.SectionLabel
import com.zhenxiang.superimage.ui.ValueRow
import com.zhenxiang.superimage.utils.IntentUtils
import com.zhenxiang.superimage.utils.writeStoragePermission
import android.net.Uri

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onPickImage: (Uri) -> Unit,
    onModelChange: (UpscalingModel) -> Unit,
    onFormatChange: (OutputFormat) -> Unit,
    onUpscale: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let(onPickImage)
    }
    val pickImage = { imagePicker.launch(MIME_TYPE_IMAGE) }

    var storagePermissionDenied by remember { mutableStateOf(false) }
    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onUpscale() else storagePermissionDenied = true
    }
    val startUpscale: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q || context.writeStoragePermission) {
            onUpscale()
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

    LaunchedEffect(state.image) {
        if (state.image is DataState.Error) {
            Toast.makeText(context, R.string.error_input, Toast.LENGTH_SHORT).show()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 700.dp
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                SalviaTopBar(
                    title = stringResource(R.string.app_name),
                    subtitle = stringResource(R.string.app_tagline),
                    onSettings = onOpenSettings
                )
            },
            contentWindowInsets = WindowInsets.safeDrawing
                .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
        ) { innerPadding ->
            if (isWide) {
                Row(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                    PreviewPane(
                        state = state,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onPick = pickImage
                    )
                    Box(
                        Modifier
                            .padding(vertical = 20.dp)
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.outline)
                    )
                    Controls(
                        state = state,
                        modifier = Modifier.width(390.dp).fillMaxHeight(),
                        onPick = pickImage,
                        onModelChange = onModelChange,
                        onFormatChange = onFormatChange,
                        onUpscale = startUpscale
                    )
                }
            } else {
                Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                    PreviewPane(
                        state = state,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        onPick = pickImage
                    )
                    Hairline()
                    Controls(
                        state = state,
                        modifier = Modifier.fillMaxWidth(),
                        onPick = pickImage,
                        onModelChange = onModelChange,
                        onFormatChange = onFormatChange,
                        onUpscale = startUpscale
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
    onPick: () -> Unit
) {
    Box(modifier = modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClick = onPick),
                contentAlignment = Alignment.Center
            ) {
                when (val image = state.image) {
                    is DataState.Success -> {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(image.data.tempFile)
                                .crossfade(true)
                                .build(),
                            contentDescription = image.data.fileName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(10.dp)
                        )
                        ResolutionBadge(
                            image = image.data,
                            model = state.model,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(14.dp)
                        )
                    }
                    is DataState.Loading -> CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary
                    )
                    else -> EmptyPreview(onPick)
                }
            }
        }
    }
}

@Composable
private fun ResolutionBadge(image: InputImage, model: UpscalingModel, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Text(
            text = stringResource(
                R.string.output_resolution_value,
                image.width * model.scale,
                image.height * model.scale
            ),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun EmptyPreview(onPick: () -> Unit) {
    Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_image_24),
            contentDescription = null,
            modifier = Modifier.size(44.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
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
        Spacer(Modifier.height(18.dp))
        QuietButton(
            text = stringResource(R.string.choose_image),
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
    onUpscale: () -> Unit
) {
    val image = (state.image as? DataState.Success)?.data

    Column(modifier = modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
        SectionLabel(stringResource(R.string.model_section))
        Spacer(Modifier.height(8.dp))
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

        Spacer(Modifier.height(18.dp))
        SectionLabel(stringResource(R.string.format_section))
        Spacer(Modifier.height(8.dp))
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

        if (image != null) {
            Spacer(Modifier.height(18.dp))
            Hairline()
            Spacer(Modifier.height(12.dp))
            ValueRow(
                label = stringResource(R.string.original_resolution_label),
                value = stringResource(
                    R.string.resolution_value,
                    image.width,
                    image.height
                )
            )
            ValueRow(
                label = stringResource(R.string.output_resolution_label),
                value = stringResource(
                    R.string.resolution_value,
                    image.width * state.model.scale,
                    image.height * state.model.scale
                ),
                highlighted = true
            )
            if (image.mayRunOutOfMemory(state.model)) {
                Spacer(Modifier.height(10.dp))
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
        }

        Spacer(Modifier.height(18.dp))
        if (image != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuietButton(
                    text = stringResource(R.string.change_image),
                    onClick = onPick
                )
                PrimaryButton(
                    text = stringResource(R.string.upscale_label),
                    modifier = Modifier.weight(1f),
                    iconRes = R.drawable.outline_auto_awesome_24,
                    onClick = onUpscale
                )
            }
        } else {
            PrimaryButton(
                text = stringResource(R.string.choose_image),
                modifier = Modifier.fillMaxWidth(),
                iconRes = R.drawable.ic_image_24,
                onClick = onPick
            )
        }
    }
}

private const val MIME_TYPE_IMAGE = "image/*"
