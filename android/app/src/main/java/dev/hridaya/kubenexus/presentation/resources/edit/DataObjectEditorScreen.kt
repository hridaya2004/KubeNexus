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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.AnimatedPresence
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.AppTextField
import dev.hridaya.kubenexus.presentation.common.components.ChangeReviewSheet
import dev.hridaya.kubenexus.presentation.common.components.ErrorBanner
import dev.hridaya.kubenexus.presentation.common.components.NamespacePicker
import dev.hridaya.kubenexus.presentation.common.components.excludingBottom
import dev.hridaya.kubenexus.presentation.common.components.rememberSyncedTextFieldState
import dev.hridaya.kubenexus.ui.icons.AppIcons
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
    uiState.review?.let { changes ->
        ChangeReviewSheet(
            changes = changes,
            onConfirm = { onAction(DataObjectEditorUiAction.ConfirmReview) },
            onDismiss = { onAction(DataObjectEditorUiAction.DismissReview) },
            maskValues = uiState.isSensitive,
        )
    }
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (uiState.isEdit) {
                            stringResource(R.string.resources_edit_named, uiState.kindName)
                        } else {
                            stringResource(R.string.resources_new_named, uiState.kindName)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            imageVector = AppIcons.Filled.Close,
                            contentDescription = stringResource(R.string.common_close),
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
                            enabled = !uiState.isLoading && !uiState.hasLoadFailed && uiState.hasChanges,
                            shapes = ButtonDefaults.shapes(),
                        ) { Text(stringResource(R.string.common_save)) }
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
                .padding(innerPadding.excludingBottom()),
        ) {
            when {
                uiState.isLoading -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    AppLoadingIndicator()
                }

                uiState.hasLoadFailed -> Column(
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
                    ) { Text(stringResource(R.string.common_retry)) }
                }

                else -> EditorForm(uiState, onAction, innerPadding.calculateBottomPadding())
            }
        }
    }
}

@Composable
private fun EditorForm(
    uiState: DataObjectEditorUiState,
    onAction: (DataObjectEditorUiAction) -> Unit,
    bottomInset: Dp,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .padding(bottom = 24.dp + bottomInset),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AnimatedPresence(uiState.errorMessage) {
            ErrorBanner(
                message = it,
                onDismiss = { onAction(DataObjectEditorUiAction.DismissError) },
            )
        }

        val nameError = uiState.fieldErrors["name"]
        AppTextField(
            value = uiState.name,
            onValueChange = { onAction(DataObjectEditorUiAction.NameChanged(it)) },
            label = { Text(stringResource(R.string.common_name)) },
            isError = nameError != null,
            supportingText = nameError?.let { { Text(it) } },
            enabled = !uiState.isEdit,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (uiState.isEdit) {
            AppTextField(
                value = uiState.namespace,
                onValueChange = {},
                label = { Text(stringResource(R.string.common_namespace)) },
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

        if (uiState.isSensitive) {
            AppTextField(
                value = uiState.type,
                onValueChange = { onAction(DataObjectEditorUiAction.TypeChanged(it)) },
                label = { Text(stringResource(R.string.common_type)) },
                enabled = !uiState.isEdit,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Text(
            text = stringResource(R.string.common_data),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        uiState.fieldErrors["entries"]?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        uiState.entries.forEachIndexed { index, entry ->
            EntryCard(
                entry = entry,
                keyError = uiState.fieldErrors["entry:$index"],
                sensitive = uiState.isSensitive,
                onAction = onAction,
            )
        }

        OutlinedButton(
            onClick = { onAction(DataObjectEditorUiAction.AddEntry) },
            modifier = Modifier.fillMaxWidth(),
            shapes = ButtonDefaults.shapes(),
        ) {
            Icon(AppIcons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.padding(start = 8.dp))
            Text(stringResource(R.string.resources_add_entry))
        }

        uiState.binaryEntries.forEach { entry ->
            Text(
                text = stringResource(R.string.resources_entry_bytes_of_binary_data, entry.key, entry.sizeBytes),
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
    var isRevealed by remember(entry.id) { mutableStateOf(false) }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(
                    onClick = { onAction(DataObjectEditorUiAction.RemoveEntry(entry.id)) },
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        AppIcons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.resources_remove_named, entry.key),
                    )
                }
            }
            AppTextField(
                value = entry.key,
                onValueChange = { onAction(DataObjectEditorUiAction.KeyChanged(entry.id, it)) },
                label = { Text(stringResource(R.string.resources_key)) },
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
                    onClick = { isRevealed = !isRevealed },
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        imageVector = if (isRevealed) AppIcons.Outlined.VisibilityOff else AppIcons.Outlined.Visibility,
                        contentDescription = stringResource(
                            if (isRevealed) R.string.resources_hide_value else R.string.resources_reveal_value,
                        ),
                    )
                }
            }
            if (sensitive && !isRevealed) {
                OutlinedSecureTextField(
                    state = valueState,
                    labelPosition = TextFieldLabelPosition.Inside(),
                    shape = OutlinedTextFieldDefaults.roundedShape,
                    colors = OutlinedTextFieldDefaults.tonalColors(),
                    label = { Text(stringResource(R.string.common_value)) },
                    textStyle = valueStyle,
                    trailingIcon = revealToggle,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                OutlinedTextField(
                    state = valueState,
                    labelPosition = TextFieldLabelPosition.Inside(),
                    shape = OutlinedTextFieldDefaults.roundedShape,
                    colors = OutlinedTextFieldDefaults.tonalColors(),
                    label = { Text(stringResource(R.string.common_value)) },
                    textStyle = valueStyle,
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2),
                    keyboardOptions = if (sensitive) {
                        KeyboardOptions(
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Password,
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
