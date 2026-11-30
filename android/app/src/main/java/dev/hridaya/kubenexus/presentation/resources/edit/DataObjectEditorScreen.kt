package dev.hridaya.kubenexus.presentation.resources.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.ErrorBanner
import dev.hridaya.kubenexus.presentation.common.components.NamespacePicker
import dev.hridaya.kubenexus.presentation.common.components.rememberSyncedTextFieldState
import dev.hridaya.kubenexus.ui.theme.appBarColors

@Composable
fun DataObjectEditorRoute(
    viewModel: DataObjectEditorViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    DataObjectEditorScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )
}

@Composable
fun DataObjectEditorScreen(
    uiState: DataObjectEditorUiState,
    onAction: (DataObjectEditorUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (uiState.isEdit) "Edit ${uiState.kindName}" else "New ${uiState.kindName}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    if (uiState.isSaving) {
                        AppLoadingIndicator(
                            modifier = Modifier.size(24.dp),
                            color = LocalContentColor.current,
                        )
                    } else {
                        TextButton(
                            onClick = { onAction(DataObjectEditorUiAction.Save) },
                            enabled = !uiState.isLoading && !uiState.loadFailed,
                            shapes = ButtonDefaults.shapes(),
                        ) { Text("Save") }
                    }
                    Spacer(modifier = Modifier.padding(end = 8.dp))
                },
                colors = appBarColors(),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                uiState.isLoading -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    AppLoadingIndicator()
                }

                uiState.loadFailed -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = uiState.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = { onAction(DataObjectEditorUiAction.Retry) },
                        shapes = ButtonDefaults.shapes(),
                    ) { Text("Retry") }
                }

                else -> EditorForm(uiState, onAction)
            }
        }
    }
}

@Composable
private fun EditorForm(
    uiState: DataObjectEditorUiState,
    onAction: (DataObjectEditorUiAction) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        uiState.errorMessage?.let {
            ErrorBanner(
                message = it,
                onDismiss = { onAction(DataObjectEditorUiAction.DismissError) })
        }

        val nameError = uiState.fieldErrors["name"]
        OutlinedTextField(
            value = uiState.name,
            onValueChange = { onAction(DataObjectEditorUiAction.NameChanged(it)) },
            label = { Text("Name") },
            isError = nameError != null,
            supportingText = nameError?.let { { Text(it) } },
            enabled = !uiState.isEdit,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (uiState.isEdit) {
            OutlinedTextField(
                value = uiState.namespace,
                onValueChange = {},
                label = { Text("Namespace") },
                enabled = false,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            NamespacePicker(
                selectedNamespace = uiState.namespace,
                namespaceError = uiState.fieldErrors["namespace"],
                availableNamespaces = uiState.availableNamespaces,
                onSelectNamespace = { onAction(DataObjectEditorUiAction.NamespaceChanged(it)) },
                onCreateNamespaceClick = null,
            )
        }

        if (uiState.sensitive) {
            OutlinedTextField(
                value = uiState.type,
                onValueChange = { onAction(DataObjectEditorUiAction.TypeChanged(it)) },
                label = { Text("Type") },
                enabled = !uiState.isEdit,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Text(
            text = "Data",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        uiState.fieldErrors["entries"]?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        uiState.entries.forEachIndexed { index, entry ->
            EntryCard(
                entry = entry,
                keyError = uiState.fieldErrors["entry:$index"],
                sensitive = uiState.sensitive,
                onAction = onAction,
            )
        }

        OutlinedButton(
            onClick = { onAction(DataObjectEditorUiAction.AddEntry) },
            modifier = Modifier.fillMaxWidth(),
            shapes = ButtonDefaults.shapes(),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.padding(start = 8.dp))
            Text("Add entry")
        }

        uiState.binaryEntries.forEach { entry ->
            Text(
                text = "${entry.key}: ${entry.sizeBytes} bytes of binary data, kept as it is",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EntryCard(
    entry: EntryField,
    keyError: String?,
    sensitive: Boolean,
    onAction: (DataObjectEditorUiAction) -> Unit,
) {
    var revealed by remember(entry.id) { mutableStateOf(false) }
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(
                    onClick = { onAction(DataObjectEditorUiAction.RemoveEntry(entry.id)) },
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove ${entry.key}")
                }
            }
            OutlinedTextField(
                value = entry.key,
                onValueChange = { onAction(DataObjectEditorUiAction.KeyChanged(entry.id, it)) },
                label = { Text("Key") },
                isError = keyError != null,
                supportingText = keyError?.let { { Text(it) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            val valueState = rememberSyncedTextFieldState(entry.value) {
                onAction(DataObjectEditorUiAction.ValueChanged(entry.id, it))
            }
            val valueStyle =
                MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
            val revealToggle: @Composable () -> Unit = {
                IconButton(
                    onClick = { revealed = !revealed },
                    shapes = IconButtonDefaults.shapes()
                ) {
                    Icon(
                        imageVector = if (revealed) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = if (revealed) "Hide value" else "Reveal value",
                    )
                }
            }
            if (sensitive && !revealed) {
                OutlinedSecureTextField(
                    state = valueState,
                    label = { Text("Value") },
                    textStyle = valueStyle,
                    trailingIcon = revealToggle,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                OutlinedTextField(
                    state = valueState,
                    label = { Text("Value") },
                    textStyle = valueStyle,
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2),
                    keyboardOptions = if (sensitive) {
                        KeyboardOptions(
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Password
                        )
                    } else {
                        KeyboardOptions.Default
                    },
                    trailingIcon = if (sensitive) revealToggle else null,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
