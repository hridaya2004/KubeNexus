package dev.hridaya.kubenexus.presentation.logs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.LifecycleStartEffect
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.share.LogExportHelper

/**
 * What a screen with [logs] does besides showing them: it closes a live stream while it is
 * hidden, and offers the link of an upload to share. [title] names the logs in what is shared.
 */
@Composable
internal fun LogReaderEffects(logs: LogReader, title: String) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val messenger = LocalAppMessenger.current

    LaunchedEffect(logs) {
        logs.uploads.collect { upload ->
            when (upload) {
                is Result.Success ->
                    LogExportHelper.shareLink(context, messenger, upload.data, subject = title)

                is Result.Error -> messenger.show(
                    resources.getString(R.string.logs_export_failed_named, upload.error.message),
                )
            }
        }
    }

    // Tied to visibility, because the reader outlives the UI.
    LifecycleStartEffect(logs) {
        logs.resume()
        onStopOrDispose { logs.pause() }
    }
}
