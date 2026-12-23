package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

/** [AppTextField] for a password or a token, which it hides as it is typed. */
@Composable
fun AppSecureTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    OutlinedSecureTextField(
        state = rememberSyncedTextFieldState(value, onValueChange),
        modifier = modifier,
        enabled = enabled,
        labelPosition = TextFieldLabelPosition.Inside(),
        label = { Text(label) },
        shape = OutlinedTextFieldDefaults.roundedShape,
        colors = OutlinedTextFieldDefaults.tonalColors(),
    )
}

@Preview(showBackground = true)
@Composable
private fun AppSecureTextFieldPreview() {
    KubeNexusTheme {
        AppSecureTextField(value = "hunter2", onValueChange = {}, label = "Password")
    }
}
