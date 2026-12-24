package dev.hridaya.kubenexus.presentation.logs.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.rememberSyncedTextFieldState

@Composable
internal fun LogSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        state = rememberSyncedTextFieldState(query, onQueryChange),
        placeholder = {
            Text(
                stringResource(R.string.common_filter_logs),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                ),
                color = TerminalGutter,
            )
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        shape = OutlinedTextFieldDefaults.roundedShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TerminalText,
            unfocusedTextColor = TerminalText,
            focusedBorderColor = TerminalCyan,
            unfocusedBorderColor = TerminalGutter,
            focusedContainerColor = TerminalHeaderBg,
            unfocusedContainerColor = TerminalHeaderBg,
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}
