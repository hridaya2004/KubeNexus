package dev.hridaya.kubenexus.presentation.resources

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.withConfirmHaptic
import dev.hridaya.kubenexus.presentation.resources.kinds.DeploymentsPresentation
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

/** Asks before one object of [presentation]'s kind is deleted. */
@Composable
fun DeleteResourceDialog(
    presentation: ResourcePresentation<*>,
    name: String,
    namespace: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    isDeleting: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        icon = {
            Icon(
                imageVector = AppIcons.Outlined.Delete,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
        },
        title = {
            Text(text = stringResource(R.string.resources_delete_question, presentation.singularTitle.lowercase()))
        },
        text = {
            Text(
                text = listOfNotNull(
                    if (namespace.isBlank()) {
                        name
                    } else {
                        stringResource(R.string.resources_name_in_namespace, name, namespace)
                    },
                    presentation.deletedWith?.let { stringResource(it) },
                ).joinToString(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            TextButton(
                onClick = withConfirmHaptic(onConfirm),
                enabled = !isDeleting,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(if (isDeleting) R.string.resources_deleting else R.string.common_delete))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isDeleting,
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun DeleteResourceDialogPreview() {
    KubeNexusTheme {
        DeleteResourceDialog(
            presentation = DeploymentsPresentation,
            name = "web-frontend",
            namespace = "default",
            onConfirm = {},
            onDismiss = {},
        )
    }
}
