package dev.hridaya.kubenexus.presentation.resources.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.resources.DataEntry
import dev.hridaya.kubenexus.domain.resources.GenericObjectDetails
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.components.ActionGroup
import dev.hridaya.kubenexus.presentation.common.components.AnimatedPresence
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.ButtonTooltip
import dev.hridaya.kubenexus.presentation.common.components.DeleteResourceButton
import dev.hridaya.kubenexus.presentation.common.components.JsonFields
import dev.hridaya.kubenexus.presentation.common.components.ObjectMetadataCard
import dev.hridaya.kubenexus.presentation.common.components.OverflowItem
import dev.hridaya.kubenexus.presentation.resources.DeleteResourceDialog
import dev.hridaya.kubenexus.presentation.resources.ObjectChange
import dev.hridaya.kubenexus.presentation.resources.RestartDialog
import dev.hridaya.kubenexus.presentation.resources.RunNowDialog
import dev.hridaya.kubenexus.presentation.resources.ScaleDialog
import dev.hridaya.kubenexus.presentation.resources.kinds.GenericPresentation
import dev.hridaya.kubenexus.ui.icons.AppIcons
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

@Composable
fun GenericDetailRoute(
    presentation: GenericPresentation,
    viewModel: GenericDetailViewModel,
    onNavigateBack: () -> Unit,
    onEdit: (asManifest: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onOpenPod: (Pod) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalAppMessenger.current
    LaunchedEffect(viewModel) { viewModel.onAction(GenericDetailUiAction.Refresh) }
    LaunchedEffect(viewModel.effects) {
        viewModel.effects.collect { effect ->
            when (effect) {
                GenericDetailUiEffect.NavigateBack -> onNavigateBack()
                is GenericDetailUiEffect.ShowSnackbar -> messenger.show(effect.message)
            }
        }
    }
    GenericDetailScreen(
        presentation = presentation,
        uiState = uiState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        onEdit = { onEdit(uiState.editMode == EditMode.Manifest) },
        onOpenPod = onOpenPod,
        modifier = modifier,
    )
}

@Composable
fun GenericDetailScreen(
    presentation: GenericPresentation,
    uiState: GenericDetailUiState,
    onAction: (GenericDetailUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenPod: (Pod) -> Unit = {},
) {
    val detail = uiState.detail
    DetailScaffold(
        name = uiState.name,
        namespace = uiState.namespace,
        state = detail,
        onRefresh = { onAction(GenericDetailUiAction.Refresh) },
        onNavigateBack = onNavigateBack,
        modifier = modifier,
        actions = {
            if (uiState.editMode != null) {
                ButtonTooltip(stringResource(R.string.common_edit), isInAppBar = true) {
                    IconButton(onClick = onEdit, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            imageVector = AppIcons.Outlined.Edit,
                            contentDescription = stringResource(R.string.common_edit),
                        )
                    }
                }
            }
        },
    ) { details, bottomInset ->
        GenericDetailContent(
            details = details,
            bottomInset = bottomInset,
            actions = {
                AnimatedPresence(Unit.takeIf { uiState.isMutating }) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        AppLoadingIndicator()
                    }
                }
                if (presentation.changes.isNotEmpty()) {
                    ActionGroup(
                        uiState.offered(presentation.changes).map { change ->
                            OverflowItem(
                                label = stringResource(change.label),
                                icon = change.icon,
                                onClick = { onAction(GenericDetailUiAction.Choose(change)) },
                                isEnabled = !uiState.isMutating,
                            )
                        },
                    )
                }
            },
            end = {
                if (presentation.isDeletable) {
                    DeleteResourceButton(
                        text = stringResource(R.string.resources_delete_named, presentation.singularTitle),
                        onClick = { onAction(GenericDetailUiAction.Choose(ObjectChange.Delete)) },
                        enabled = !uiState.isMutating,
                    )
                }
            },
        ) {
            EventsAccordion(
                events = detail.events,
                onRetry = { onAction(GenericDetailUiAction.LoadEvents) },
            )
            if (uiState.canShowPods) {
                PodsAccordion(
                    pods = detail.pods,
                    onLoad = { onAction(GenericDetailUiAction.LoadPods) },
                    onOpen = onOpenPod,
                )
            }
        }
    }

    when (uiState.confirming) {
        ObjectChange.Scale -> ScaleDialog(
            kind = presentation.singularTitle,
            currentReplicas = uiState.scaleInput,
            onReplicasChanged = { onAction(GenericDetailUiAction.ScaleInputChanged(it)) },
            onConfirm = { onAction(GenericDetailUiAction.Confirm) },
            onDismiss = { onAction(GenericDetailUiAction.Dismiss) },
        )

        ObjectChange.Restart -> RestartDialog(
            kind = presentation.singularTitle,
            name = uiState.name,
            onConfirm = { onAction(GenericDetailUiAction.Confirm) },
            onDismiss = { onAction(GenericDetailUiAction.Dismiss) },
        )

        ObjectChange.RunNow -> RunNowDialog(
            name = uiState.name,
            onConfirm = { onAction(GenericDetailUiAction.Confirm) },
            onDismiss = { onAction(GenericDetailUiAction.Dismiss) },
        )

        ObjectChange.Delete -> DeleteResourceDialog(
            presentation = presentation,
            name = uiState.name,
            namespace = uiState.namespace,
            onConfirm = { onAction(GenericDetailUiAction.Confirm) },
            onDismiss = { onAction(GenericDetailUiAction.Dismiss) },
        )

        ObjectChange.Suspend,
        ObjectChange.Resume,
        ObjectChange.Cordon,
        ObjectChange.Uncordon,
        null,
        -> Unit
    }
}

@Composable
private fun GenericDetailContent(
    details: GenericObjectDetails,
    bottomInset: Dp,
    actions: @Composable () -> Unit,
    end: @Composable () -> Unit,
    related: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .padding(bottom = 24.dp + bottomInset),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        details.status?.let { ObjectStatusCard(it, details.creationTimestampMillis) }
        actions()
        related()
        details.type?.let { type ->
            Text(
                text = stringResource(R.string.resources_type_named, type),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (details.entries.isNotEmpty() || details.fields == null) {
            DataCard(entries = details.entries, sensitive = details.isSensitive)
        }
        details.fields?.let { FieldsCard(it) }
        ObjectMetadataCard(
            labels = details.labels,
            annotations = details.annotations,
            modifier = Modifier.fillMaxWidth(),
        )
        end()
    }
}

@Composable
private fun FieldsCard(fields: String) {
    val root = remember(fields) {
        try {
            Json.parseToJsonElement(fields) as? JsonObject
        } catch (_: SerializationException) {
            null
        }
    } ?: return
    JsonFields(root = root)
}

@Composable
private fun DataCard(entries: List<DataEntry>, sensitive: Boolean) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Text(
                text = stringResource(R.string.resources_data_with_count, entries.size),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            if (entries.isEmpty()) {
                Text(
                    text = stringResource(R.string.resources_no_data),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            entries.forEach { DataEntryRow(it, sensitive) }
        }
    }
}

@Composable
private fun DataEntryRow(entry: DataEntry, sensitive: Boolean) {
    // Plain `remember`, not saveable: a revealed value must not survive a rotation or restart.
    var isRevealed by remember { mutableStateOf(false) }
    val shown = if (sensitive && !isRevealed) entry.encoded else entry.value
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = entry.key,
                style = MaterialTheme.typography.labelLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (sensitive && entry.value != null) {
                IconToggleButton(
                    checked = isRevealed,
                    onCheckedChange = { isRevealed = it },
                    shapes = IconButtonDefaults.toggleableShapes(),
                ) {
                    Icon(
                        imageVector = if (isRevealed) AppIcons.Outlined.VisibilityOff else AppIcons.Outlined.Visibility,
                        contentDescription = if (isRevealed) {
                            stringResource(R.string.resources_hide_named, entry.key)
                        } else {
                            stringResource(R.string.resources_reveal_named, entry.key)
                        },
                    )
                }
            }
        }
        val valueStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
        ) {
            Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                if (shown != null) {
                    SelectionContainer { Text(text = shown, style = valueStyle) }
                } else {
                    Text(
                        text = stringResource(R.string.resources_bytes_of_binary_data, entry.sizeBytes),
                        style = valueStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
