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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.HandleBack
import dev.hridaya.kubenexus.presentation.common.components.AnimatedPresence
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.ChangeReviewSheet
import dev.hridaya.kubenexus.presentation.common.components.ErrorBanner
import dev.hridaya.kubenexus.presentation.common.components.JsonTree
import dev.hridaya.kubenexus.presentation.common.components.excludingBottom
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.common.withConfirmHaptic
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.appBarColors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@Composable
fun ManifestEditorRoute(
    viewModel: ManifestEditorViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ManifestEditorScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )
}

@Composable
fun ManifestEditorScreen(
    uiState: ManifestEditorUiState,
    onAction: (ManifestEditorUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isConfirmingDiscard by remember { mutableStateOf(false) }
    val close = { if (uiState.hasChanges) isConfirmingDiscard = true else onNavigateBack() }
    HandleBack(enabled = uiState.hasChanges) { isConfirmingDiscard = true }
    if (isConfirmingDiscard) {
        AlertDialog(
            onDismissRequest = { isConfirmingDiscard = false },
            title = { Text(stringResource(R.string.resources_discard_changes_question)) },
            text = { Text(stringResource(R.string.resources_your_edits_have_not_been)) },
            confirmButton = {
                TextButton(
                    onClick = withConfirmHaptic(onNavigateBack),
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(R.string.resources_discard)) }
            },
            dismissButton = {
                TextButton(onClick = { isConfirmingDiscard = false }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.resources_keep_editing))
                }
            },
        )
    }
    uiState.review?.let { changes ->
        ChangeReviewSheet(
            changes = changes,
            onConfirm = { onAction(ManifestEditorUiAction.ConfirmReview) },
            onDismiss = { onAction(ManifestEditorUiAction.DismissReview) },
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
                        text = stringResource(R.string.resources_edit_named, uiState.kindName),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = close, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            imageVector = AppIcons.Filled.Close,
                            contentDescription = stringResource(R.string.common_close),
                        )
                    }
                },
                actions = {
                    val leading = ButtonGroupDefaults.connectedLeadingButtonShapes()
                    val trailing = ButtonGroupDefaults.connectedTrailingButtonShapes()
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 12.dp),
                    ) {
                        FilledTonalIconButton(
                            onClick = { onAction(ManifestEditorUiAction.Undo) },
                            enabled = uiState.canUndo && !uiState.isSaving,
                            shapes = IconButtonShapes(leading.shape, leading.pressedShape),
                            modifier = Modifier.size(width = 48.dp, height = 40.dp),
                        ) { Icon(AppIcons.Outlined.Undo, contentDescription = stringResource(R.string.common_undo)) }
                        Button(
                            onClick = { onAction(ManifestEditorUiAction.Save) },
                            enabled = !uiState.isSaving && !uiState.isLoading &&
                                !uiState.hasLoadFailed && uiState.hasChanges,
                            shapes = ButtonShapes(trailing.shape, trailing.pressedShape),
                        ) {
                            if (uiState.isSaving) {
                                AppLoadingIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = LocalContentColor.current,
                                )
                            } else {
                                Text(
                                    if (uiState.changeCount > 0) {
                                        stringResource(R.string.resources_review_named, uiState.changeCount)
                                    } else {
                                        stringResource(R.string.common_save)
                                    },
                                )
                            }
                        }
                    }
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
                        text = uiState.errorMessage?.text().orEmpty(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = { onAction(ManifestEditorUiAction.Retry) },
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(R.string.common_retry)) }
                }

                else -> Column(modifier = Modifier.fillMaxSize()) {
                    // Outside the scrolling part, so a failed save is seen wherever one is.
                    AnimatedPresence(uiState.errorMessage?.text()) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            ErrorBanner(
                                message = it,
                                onDismiss = { onAction(ManifestEditorUiAction.DismissError) },
                            )
                            if (uiState.isOutdated) {
                                TextButton(
                                    onClick = { onAction(ManifestEditorUiAction.Retry) },
                                    shapes = ButtonDefaults.shapes(),
                                ) { Text(stringResource(R.string.resources_discard_and_reload)) }
                            }
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                            .padding(bottom = 24.dp + innerPadding.calculateBottomPadding()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Identity(uiState.root)
                        JsonTree(
                            root = uiState.root,
                            schema = uiState.schema,
                            onChange = { onAction(ManifestEditorUiAction.Changed(it)) },
                        )
                    }
                }
            }
        }
    }
}

/** The fields that cannot be edited, shown as what is being edited. */
@Composable
private fun Identity(root: JsonObject) {
    val metadata = root["metadata"] as? JsonObject
    fun text(from: JsonObject?, key: String) = (from?.get(key) as? JsonPrimitive)?.content
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .semantics(mergeDescendants = true) { heading() },
    ) {
        Text(
            text = text(metadata, "name").orEmpty(),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        listOfNotNull(
            text(metadata, "namespace")?.let { stringResource(R.string.resources_namespace_named, it) },
            text(root, "apiVersion")?.let { stringResource(R.string.resources_api_version_named, it) },
        ).forEach {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
