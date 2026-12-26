package dev.hridaya.kubenexus.presentation.portforward

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.AppTextField

/**
 * Local port input shared by the pod and service forward dialogs. An empty field shows a
 * placeholder rather than an error, so a missing suggestion does not look like a mistake.
 */
@Composable
internal fun LocalPortField(
    input: String,
    errorMessage: String?,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shownError = errorMessage.takeIf { input.isNotBlank() }
    AppTextField(
        value = input,
        onValueChange = onChange,
        label = { Text(stringResource(R.string.portforward_local_port)) },
        placeholder = { Text(stringResource(R.string.portforward_local_port_example)) },
        prefix = { Text("127.0.0.1:") },
        singleLine = true,
        isError = shownError != null,
        supportingText = {
            Text(
                text = shownError
                    ?: if (input.isBlank()) {
                        stringResource(R.string.portforward_no_free_port_to_suggest)
                    } else {
                        stringResource(R.string.portforward_defaults_to_the_remote_port)
                    },
                color =
                    if (shownError != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            )
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.fillMaxWidth(),
    )
}
