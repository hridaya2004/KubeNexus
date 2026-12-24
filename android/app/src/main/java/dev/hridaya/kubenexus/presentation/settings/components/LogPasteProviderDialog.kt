package dev.hridaya.kubenexus.presentation.settings.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.logs.LogPasteProvider
import dev.hridaya.kubenexus.domain.logs.LogPasteSettings
import dev.hridaya.kubenexus.domain.logs.PasteApi
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.AppTextField
import dev.hridaya.kubenexus.ui.icons.AppIcons
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Chooses where logs are uploaded, adds a server of one's own and deletes the ones not wanted.
 * Nothing changes until Save, which first asks a new server what it speaks. The chosen server cannot be deleted, so there is always one.
 */
@Composable
fun LogPasteProviderDialog(
    settings: LogPasteSettings,
    onDetect: suspend (host: String) -> Result<LogPasteProvider>,
    onSave: (LogPasteSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    var providers by remember { mutableStateOf(settings.providers) }
    // Null while the server being typed is the chosen one.
    var selected by remember { mutableStateOf<LogPasteProvider?>(settings.selected) }
    var host by rememberSaveable { mutableStateOf("") }
    // Only whether it is a usable host matters here; detection settles the protocol.
    val typed = LogPasteProvider.custom(host, PasteApi.DPASTE)
    val scope = rememberCoroutineScope()
    var check by remember { mutableStateOf<Job?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    fun stopChecking() {
        check?.cancel()
        check = null
        error = null
    }

    fun save(provider: LogPasteProvider) {
        val others = providers.filterNot { it.host == provider.host }
        onSave(LogPasteSettings.of(others + provider, provider))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_log_upload_service)) },
        text = {
            Column(
                modifier = Modifier
                    .selectableGroup()
                    .verticalScroll(rememberScrollState()),
            ) {
                providers.forEach { provider ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ChoiceRow(
                            label = provider.host,
                            selected = provider == selected,
                            onSelect = {
                                stopChecking()
                                selected = provider
                            },
                            modifier = Modifier.weight(1f),
                        )
                        // The last one stays, so there is always a server to fall back on.
                        if (provider != selected && providers.size > 1) {
                            IconButton(
                                onClick = { providers = providers - provider },
                                shapes = IconButtonDefaults.shapes(),
                            ) {
                                Icon(
                                    imageVector = AppIcons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.settings_delete_named, provider.host),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
                ChoiceRow(
                    label = stringResource(R.string.settings_your_own_server),
                    selected = selected == null,
                    onSelect = { selected = null },
                )
                AppTextField(
                    value = host,
                    onValueChange = {
                        stopChecking()
                        host = it
                        selected = null
                    },
                    label = { Text(stringResource(R.string.settings_hostname)) },
                    placeholder = { Text(stringResource(R.string.settings_paste_example_com)) },
                    isError = error != null || (host.isNotBlank() && typed == null),
                    supportingText = error?.let { { Text(it) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val known = selected
                    if (known != null) {
                        save(known)
                    } else if (typed != null) {
                        error = null
                        check = scope.launch {
                            when (val found = onDetect(typed.host)) {
                                is Result.Success -> save(found.data)
                                is Result.Error -> error = found.error.message
                            }
                            check = null
                        }
                    }
                },
                enabled = check == null && (selected != null || typed != null),
                shapes = ButtonDefaults.shapes(),
            ) {
                if (check == null) {
                    Text(stringResource(R.string.common_save))
                } else {
                    AppLoadingIndicator(modifier = Modifier.size(24.dp))
                }
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

@Composable
private fun ChoiceRow(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .heightIn(min = 56.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
    }
}
