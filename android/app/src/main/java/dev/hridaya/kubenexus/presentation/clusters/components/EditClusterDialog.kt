package dev.hridaya.kubenexus.presentation.clusters.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.presentation.common.components.AppTextField
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun EditClusterDialog(
    cluster: Cluster,
    onDismiss: () -> Unit,
    onSaveName: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var nameInput by rememberSaveable { mutableStateOf(cluster.name) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.clusters_edit_cluster_alias),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                AppTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text(stringResource(R.string.clusters_cluster_alias)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (nameInput.isNotBlank()) {
                        onSaveName(cluster.id, nameInput.trim())
                    }
                },
                enabled = nameInput.isNotBlank(),
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.common_cancel))
            }
        },
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    )
}

@Preview(showBackground = true)
@Composable
private fun EditClusterDialogPreview() {
    KubeNexusTheme {
        EditClusterDialog(
            cluster = Cluster(
                id = "1",
                name = "k8s-production",
                serverUrl = "https://k8s.example.com:6443",
                contextName = "prod-context",
                userName = "admin",
                namespace = "default",
            ),
            onDismiss = {},
            onSaveName = { _, _ -> },
        )
    }
}
