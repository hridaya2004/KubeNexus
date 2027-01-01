package dev.hridaya.kubenexus.presentation.clusters.components

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.common.components.AppTextField
import dev.hridaya.kubenexus.presentation.common.components.LargeActionButton
import dev.hridaya.kubenexus.presentation.common.components.TileColors
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddClusterBottomSheet(
    kubeconfigInput: String,
    customClusterName: String,
    kubeconfigError: UiText?,
    isConnecting: Boolean,
    onKubeconfigChanged: (String) -> Unit,
    onClusterNameChanged: (String) -> Unit,
    onFileImported: (content: String, fileName: String?) -> Unit,
    onFileImportFailed: (message: UiText) -> Unit,
    onConnectAndSave: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri != null) {
            // The provider may be slow (a cloud document) and the file arbitrarily large, so it is
            // read off the main thread and never beyond the size a kubeconfig can have.
            scope.launch {
                when (val file = readKubeconfigFile(context, uri)) {
                    is KubeconfigFile.Loaded -> onFileImported(file.content, file.name)
                    is KubeconfigFile.Failed -> onFileImportFailed(file.message)
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (!isConnecting) {
                scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
            }
        },
        sheetState = sheetState,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .verticalScroll(scrollState),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ClusterIcon(
                    colors = TileColors(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.onPrimary,
                    ),
                    size = 56.dp,
                )
                Text(
                    text = stringResource(R.string.clusters_add_kubernetes_cluster),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    modifier = Modifier.semantics { heading() },
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            LargeActionButton(
                text = stringResource(R.string.clusters_import_kubeconfig_file),
                onClick = { filePickerLauncher.launch("*/*") },
                icon = AppIcons.Outlined.FileUpload,
                enabled = !isConnecting,
                colors = ButtonDefaults.filledTonalButtonColors(),
            )

            Spacer(modifier = Modifier.height(16.dp))

            AppTextField(
                value = customClusterName,
                onValueChange = onClusterNameChanged,
                label = { Text(stringResource(R.string.clusters_cluster_alias_name_optional)) },
                placeholder = { Text(stringResource(R.string.clusters_e_g_production_us_east)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                singleLine = true,
                enabled = !isConnecting,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(12.dp))

            AppTextField(
                value = kubeconfigInput,
                onValueChange = onKubeconfigChanged,
                label = { Text(stringResource(R.string.clusters_kubeconfig_yaml)) },
                placeholder = {
                    Text(
                        stringResource(R.string.clusters_apiversion_v1_kind_config_clusters),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                        ),
                    )
                },
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                ),
                isError = kubeconfigError != null,
                supportingText = kubeconfigError?.let {
                    {
                        Text(
                            it.text(),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                },
                // Autocorrect and auto-capitalization would rewrite YAML keys and tokens as they are typed.
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Ascii,
                ),
                minLines = 7,
                maxLines = 14,
                enabled = !isConnecting,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(24.dp))

            LargeActionButton(
                text = stringResource(
                    if (isConnecting) R.string.clusters_validating_connecting else R.string.clusters_connect_save,
                ),
                onClick = onConnectAndSave,
                icon = AppIcons.Outlined.Link,
                enabled = !isConnecting && kubeconfigInput.isNotBlank(),
                loading = isConnecting,
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

private sealed interface KubeconfigFile {
    data class Loaded(val content: String, val name: String?) : KubeconfigFile
    data class Failed(val message: UiText) : KubeconfigFile
}

private suspend fun readKubeconfigFile(
    context: Context,
    uri: Uri,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
): KubeconfigFile = withContext(dispatcher) {
    runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            input.readNBytes(Cluster.MAX_KUBECONFIG_BYTES + 1)
        }
        when {
            bytes == null -> KubeconfigFile.Failed(uiText(R.string.clusters_couldnt_open_that_file))
            bytes.size > Cluster.MAX_KUBECONFIG_BYTES ->
                KubeconfigFile.Failed(uiText(R.string.clusters_that_file_is_too_large))

            else -> KubeconfigFile.Loaded(bytes.decodeToString(), getFileName(context, uri))
        }
    }.getOrElse { cause ->
        if (cause is CancellationException) throw cause
        KubeconfigFile.Failed(
            uiText(R.string.clusters_couldnt_read_that_file, cause.message ?: cause.javaClass.simpleName),
        )
    }
}

private fun getFileName(context: Context, uri: Uri): String? {
    var result: String? = null
    if (uri.scheme == "content") {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) {
                    result = cursor.getString(index)
                }
            }
        }
    }
    return result ?: uri.lastPathSegment
}

@Preview(showBackground = true)
@Composable
private fun AddClusterBottomSheetPreview() {
    KubeNexusTheme {
        AddClusterBottomSheet(
            kubeconfigInput = "apiVersion: v1\nkind: Config\nclusters: []",
            customClusterName = "Production US-East",
            kubeconfigError = null,
            isConnecting = false,
            onKubeconfigChanged = {},
            onClusterNameChanged = {},
            onFileImported = { _, _ -> },
            onFileImportFailed = {},
            onConnectAndSave = {},
            onDismiss = {},
        )
    }
}
