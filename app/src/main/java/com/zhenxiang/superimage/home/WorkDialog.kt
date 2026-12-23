package com.zhenxiang.superimage.home

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhenxiang.realesrgan.InterpreterError
import com.zhenxiang.realesrgan.JNIProgressTracker
import com.zhenxiang.superimage.R
import com.zhenxiang.superimage.utils.IntentUtils
import com.zhenxiang.superimage.utils.TimeUtils
import com.zhenxiang.superimage.work.RealESRGANWorker
import com.zhenxiang.superimage.work.TrackedWork
import kotlin.math.roundToInt

@Composable
fun WorkDialog(
    work: TrackedWork,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val progress = work.progress

    AlertDialog(
        onDismissRequest = { if (progress !is RealESRGANWorker.Progress.Running) onDismiss() },
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = when (progress) {
                    is RealESRGANWorker.Progress.Running -> stringResource(
                        R.string.upscaling_worker_notification_title,
                        work.input.originalFileName
                    )
                    is RealESRGANWorker.Progress.Success -> stringResource(R.string.work_success_title)
                    is RealESRGANWorker.Progress.Failed -> stringResource(R.string.work_failed_title)
                },
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                when (progress) {
                    is RealESRGANWorker.Progress.Running -> {
                        val value = progress.progress
                        if (value == JNIProgressTracker.INDETERMINATE_PROGRESS) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(6.dp),
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            LinearProgressIndicator(
                                progress = (value / 100f).coerceIn(0f, 1f),
                                modifier = Modifier.fillMaxWidth().height(6.dp),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (
                                value == JNIProgressTracker.INDETERMINATE_PROGRESS ||
                                progress.estimatedMillisLeft == JNIProgressTracker.INDETERMINATE_TIME
                            ) {
                                stringResource(R.string.progress_indeterminate)
                            } else {
                                stringResource(
                                    R.string.progress_and_estimated_time_template,
                                    value.coerceAtMost(100f).roundToInt(),
                                    TimeUtils.periodToString(context, progress.estimatedMillisLeft)
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.upscaling_worker_notification_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    is RealESRGANWorker.Progress.Success -> {
                        Text(
                            text = stringResource(
                                R.string.execution_time_template,
                                TimeUtils.periodToString(context, progress.executionTime)
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.work_success_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    is RealESRGANWorker.Progress.Failed -> {
                        Text(
                            text = stringResource(errorMessageRes(progress.error)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            when (progress) {
                is RealESRGANWorker.Progress.Running -> TextButton(onClick = onCancel) {
                    Text(stringResource(R.string.cancel))
                }
                is RealESRGANWorker.Progress.Success -> TextButton(
                    onClick = {
                        openImage(context, progress.outputFileUri)
                        onDismiss()
                    }
                ) {
                    Text(stringResource(R.string.open))
                }
                is RealESRGANWorker.Progress.Failed -> TextButton(onClick = onRetry) {
                    Text(stringResource(R.string.retry))
                }
            }
        },
        dismissButton = {
            when (progress) {
                is RealESRGANWorker.Progress.Running -> Unit
                is RealESRGANWorker.Progress.Success,
                is RealESRGANWorker.Progress.Failed -> TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.close))
                }
            }
        }
    )
}

fun errorMessageRes(error: Int): Int = when (InterpreterError.fromNativeErrorEnum(error)) {
    InterpreterError.CREATE_INTERPRETER -> R.string.error_create_interpreter
    InterpreterError.CREATE_SESSION -> R.string.error_no_backend
    InterpreterError.BITMAP_LOCK -> R.string.error_bitmap_lock
    InterpreterError.OUT_OF_MEMORY -> R.string.error_out_of_memory
    InterpreterError.INPUT_IMAGE -> R.string.error_input
    InterpreterError.SAVE_OUTPUT -> R.string.error_save_output
    InterpreterError.UNKNOWN -> R.string.error_unknown
}

private fun openImage(context: android.content.Context, uri: Uri) {
    runCatching {
        context.startActivity(IntentUtils.viewImageIntent(uri))
    }
}
