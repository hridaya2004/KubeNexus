package dev.hridaya.kubenexus.presentation.create

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.create.ManifestDraft
import dev.hridaya.kubenexus.domain.create.startDraft
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.components.AnimatedPresence
import dev.hridaya.kubenexus.presentation.common.components.ErrorBanner
import dev.hridaya.kubenexus.presentation.common.components.LargeActionButton
import dev.hridaya.kubenexus.presentation.common.components.NamespacePicker
import dev.hridaya.kubenexus.presentation.common.components.collapsedAppBarScrollBehavior
import dev.hridaya.kubenexus.presentation.common.components.excludingBottom
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.create.components.CreateNamespaceDialog
import dev.hridaya.kubenexus.presentation.create.components.ManifestFields
import dev.hridaya.kubenexus.presentation.create.components.ReviewFields
import dev.hridaya.kubenexus.presentation.create.components.StepHeader
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import dev.hridaya.kubenexus.ui.theme.appBarColors

/** Creates an object of the kind that [blank] is an empty draft of, then closes. */
@Composable
internal fun CreateResourceRoute(
    blank: ManifestDraft,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: CreateResourceViewModel = hiltViewModel(
        creationCallback = { factory: CreateResourceViewModel.Factory -> factory.create(blank) },
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val messenger = LocalAppMessenger.current
    LaunchedEffect(viewModel.effects) {
        viewModel.effects.collect { effect ->
            if (effect is CreateResourceUiEffect.Created) onDismiss()
            messenger.show(effect.message)
        }
    }
    CreateResourceScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        onNavigateBack = onDismiss,
        modifier = modifier,
    )
}

@Composable
private fun CreateResourceScreen(
    uiState: CreateResourceUiState,
    onAction: (CreateResourceUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = collapsedAppBarScrollBehavior(
        TopAppBarDefaults.MediumFlexibleAppBarWithSubtitleExpandedHeight,
    )
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(text = stringResource(R.string.create_create_named, uiState.draft.kind)) },
                // Always visible, so the cluster the object lands on is never a guess.
                subtitle = {
                    Text(
                        text = uiState.clusterName?.let { stringResource(R.string.create_on_named, it) }
                            ?: stringResource(R.string.common_no_active_cluster),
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
                colors = appBarColors(),
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            if (uiState.step == CreateStep.FORM) {
                LargeActionButton(
                    text = stringResource(R.string.create_preview_manifest),
                    onClick = { onAction(CreateResourceUiAction.PreviewSubmitted) },
                    enabled = uiState.fieldErrors.isEmpty() && !uiState.isLoadingFields,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding.excludingBottom())
                .consumeWindowInsets(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp + innerPadding.calculateBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            StepHeader(
                step = uiState.step.ordinal + 1,
                description = when (uiState.step) {
                    CreateStep.FORM -> stringResource(R.string.create_configure_named, uiState.draft.kind)
                    CreateStep.REVIEW -> stringResource(R.string.create_review_the_manifest)
                },
            )
            AnimatedPresence(uiState.errorMessage?.text()) { message ->
                ErrorBanner(
                    message = message,
                    onDismiss = { onAction(CreateResourceUiAction.DismissError) },
                )
            }
            when (uiState.step) {
                CreateStep.FORM -> DraftFields(uiState, onAction)
                CreateStep.REVIEW -> ReviewFields(
                    reviewedYaml = uiState.reviewedYaml,
                    isSubmitting = uiState.isSubmitting,
                    onYamlChange = { onAction(CreateResourceUiAction.ReviewedYamlChanged(it)) },
                    onBack = { onAction(CreateResourceUiAction.BackToFormClicked) },
                    onApply = { onAction(CreateResourceUiAction.ApplySubmitted) },
                )
            }
        }
    }

    uiState.newNamespace?.let { namespace ->
        CreateNamespaceDialog(
            namespace = namespace,
            onNameChanged = { onAction(CreateResourceUiAction.NewNamespaceNameChanged(it)) },
            onConfirm = { onAction(CreateResourceUiAction.CreateNamespaceSubmitted) },
            onDismiss = { onAction(CreateResourceUiAction.DismissCreateNamespaceClicked) },
        )
    }
}

@Composable
private fun DraftFields(
    uiState: CreateResourceUiState,
    onAction: (CreateResourceUiAction) -> Unit,
) {
    val draft = uiState.draft
    val errors = uiState.fieldErrors
    val onChange: (ManifestDraft) -> Unit = { onAction(CreateResourceUiAction.DraftChanged(it)) }
    ManifestFields(
        draft = draft,
        errors = errors,
        schema = uiState.schema,
        isLoading = uiState.isLoadingFields,
        onChange = onChange,
        namespacePicker = {
            NamespacePicker(
                selectedNamespace = draft.namespace,
                namespaceError = errors["namespace"],
                availableNamespaces = uiState.namespaces,
                onSelectNamespace = { onChange(draft.inNamespace(it)) },
                onCreateNamespaceClick = { onAction(CreateResourceUiAction.CreateNamespaceClicked) },
            )
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun CreateServicePreview() = ScreenPreview(startDraft(ResourceKinds.Services.type))

@Preview(showBackground = true)
@Composable
private fun ReviewPreview() =
    ScreenPreview(startDraft(ResourceKinds.Pods.type).named("my-pod"), CreateStep.REVIEW)

@Composable
private fun ScreenPreview(draft: ManifestDraft, step: CreateStep = CreateStep.FORM) {
    KubeNexusTheme {
        CreateResourceScreen(
            uiState = CreateResourceUiState(
                draft = draft,
                clusterName = "minikube",
                namespaces = listOf("default", "kube-system", "monitoring"),
                step = step,
                reviewedYaml = draft.manifest(),
            ),
            onAction = {},
            onNavigateBack = {},
        )
    }
}
