package dev.hridaya.kubenexus.presentation.clusters.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.presentation.common.withConfirmHaptic
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun DeleteClusterDialog(
    cluster: Cluster,
    onDismiss: () -> Unit,
    onConfirmDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.clusters_remove_question, cluster.name),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.clusters_its_saved_kubeconfig_is_deleted),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            TextButton(
                onClick = withConfirmHaptic { onConfirmDelete(cluster.id) },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(R.string.common_remove))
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
private fun DeleteClusterDialogPreview() {
    KubeNexusTheme {
        DeleteClusterDialog(
            cluster = Cluster(
                id = "1",
                name = "production-cluster",
                serverUrl = "https://k8s.example.com:6443",
                contextName = "prod-context",
                userName = "admin",
                namespace = "default",
            ),
            onDismiss = {},
            onConfirmDelete = {},
        )
    }
}
