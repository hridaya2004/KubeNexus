package dev.hridaya.kubenexus.presentation.create.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.AppTextField
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.create.NewNamespaceUiState

@Composable
internal fun CreateNamespaceDialog(
    namespace: NewNamespaceUiState,
    onNameChanged: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.create_create_namespace),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            AppTextField(
                value = namespace.name,
                onValueChange = onNameChanged,
                label = { Text(text = stringResource(R.string.create_namespace_name)) },
                placeholder = { Text(text = stringResource(R.string.create_my_team)) },
                isError = namespace.error != null,
                supportingText = namespace.error?.let { error ->
                    { Text(text = error.text(), color = MaterialTheme.colorScheme.error) }
                },
                singleLine = true,
                enabled = !namespace.isCreating,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = !namespace.isCreating && namespace.name.isNotBlank(),
                shapes = ButtonDefaults.shapes(),
            ) {
                if (namespace.isCreating) {
                    AppLoadingIndicator(
                        modifier = Modifier.size(18.dp),
                        color = LocalContentColor.current,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.create_creating),
                        style = MaterialTheme.typography.labelLarge,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.common_create),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !namespace.isCreating,
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(text = stringResource(R.string.common_cancel))
            }
        },
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}
