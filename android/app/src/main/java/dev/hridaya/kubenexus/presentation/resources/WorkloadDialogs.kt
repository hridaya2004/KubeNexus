package dev.hridaya.kubenexus.presentation.resources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.ReplicaStepper
import dev.hridaya.kubenexus.ui.icons.AppIcons

/** Upper bound for the scale dialog, matching the Create Deployment form's limit. */
private const val MAX_SCALE_REPLICAS = 500

/** Asks how many Pods an object of [kind] should run. */
@Composable
internal fun ScaleDialog(
    kind: String,
    currentReplicas: Int,
    onReplicasChanged: (Int) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = AppIcons.Outlined.Tune,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(text = stringResource(R.string.resources_scale_named, kind))
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ReplicaStepper(
                    value = currentReplicas.toString(),
                    onValueChange = { onReplicasChanged(it.toInt()) },
                    range = 0..MAX_SCALE_REPLICAS,
                )

                if (currentReplicas == 0) {
                    Text(
                        text = stringResource(R.string.resources_stops_every_pod),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.resources_scale))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

/** Asks before the Pods of one object of [kind] are replaced. */
@Composable
internal fun RestartDialog(kind: String, name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        change = ObjectChange.Restart,
        question = stringResource(R.string.resources_restart_question, kind.lowercase()),
        name = name,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/** Asks before CronJob [name] starts a Job outside its schedule. */
@Composable
internal fun RunNowDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        change = ObjectChange.RunNow,
        question = stringResource(R.string.resources_run_now_question),
        name = name,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
private fun ConfirmDialog(
    change: ObjectChange,
    question: String,
    name: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = change.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(text = question)
        },
        text = {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(change.label))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}
