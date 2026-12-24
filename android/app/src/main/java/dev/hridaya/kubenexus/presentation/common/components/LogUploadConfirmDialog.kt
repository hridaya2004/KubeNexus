package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.logs.LogPasteProvider

/** Asks before logs leave the device for a paste service, where the link alone gives access. */
@Composable
fun LogUploadConfirmDialog(
    provider: LogPasteProvider,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.common_upload_logs_question)) },
        text = { Text(stringResource(R.string.common_anyone_with_the_link_can, provider.host)) },
        confirmButton = {
            TextButton(onClick = onConfirm, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.common_upload))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.common_cancel))
            }
        },
        modifier = modifier,
    )
}
