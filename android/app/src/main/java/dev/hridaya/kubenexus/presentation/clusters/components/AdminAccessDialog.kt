package dev.hridaya.kubenexus.presentation.clusters.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.util.K8sNames
import dev.hridaya.kubenexus.domain.clusters.LimitedAccess
import dev.hridaya.kubenexus.presentation.common.components.AppTextField
import dev.hridaya.kubenexus.presentation.common.components.SingleChoiceButtonGroup
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import java.time.Duration

private val DURATIONS_IN_DAYS = listOf(1, 7, 30, 90)

/** Says that a kubeconfig has full control, and offers to save a limited service account instead. */
@Composable
fun AdminAccessDialog(
    onUseAsIs: () -> Unit,
    onCreateLimited: (LimitedAccess) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var canEdit by rememberSaveable { mutableStateOf(false) }
    var editNamespace by rememberSaveable { mutableStateOf("") }
    var days by rememberSaveable { mutableIntStateOf(30) }
    val namespace = editNamespace.trim()
    val isNamespaceValid = namespace.isEmpty() || K8sNames.isValidDnsLabel(namespace)

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        icon = {
            Icon(
                imageVector = AppIcons.Outlined.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
        },
        title = { Text(stringResource(R.string.clusters_admin_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                Text(stringResource(R.string.clusters_admin_explanation))
                SingleChoiceButtonGroup(
                    options = listOf(false, true),
                    selected = canEdit,
                    label = {
                        stringResource(
                            if (it) R.string.clusters_admin_view_and_edit else R.string.clusters_admin_view_only,
                        )
                    },
                    onSelect = { canEdit = it },
                )
                Text(
                    stringResource(
                        if (canEdit) R.string.clusters_admin_edit_details else R.string.clusters_admin_view_details,
                    ),
                )
                if (canEdit) {
                    AppTextField(
                        value = editNamespace,
                        onValueChange = { editNamespace = it },
                        label = { Text(stringResource(R.string.clusters_admin_edit_only_in_namespace)) },
                        supportingText = {
                            Text(
                                stringResource(
                                    if (isNamespaceValid) {
                                        R.string.clusters_admin_namespace_blank
                                    } else {
                                        R.string.clusters_admin_namespace_invalid
                                    },
                                ),
                            )
                        },
                        isError = !isNamespaceValid,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Ascii,
                        ),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text(
                    text = stringResource(R.string.clusters_admin_expires_after),
                    style = MaterialTheme.typography.titleSmall,
                )
                SingleChoiceButtonGroup(
                    options = DURATIONS_IN_DAYS,
                    selected = days,
                    label = { pluralStringResource(R.plurals.clusters_admin_days, it, it) },
                    onSelect = { days = it },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreateLimited(
                        LimitedAccess(
                            canEdit = canEdit,
                            editNamespace = if (canEdit) namespace else "",
                            duration = Duration.ofDays(days.toLong()),
                        ),
                    )
                },
                enabled = !canEdit || isNamespaceValid,
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(R.string.clusters_admin_create_limited))
            }
        },
        dismissButton = {
            TextButton(onClick = onUseAsIs, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.clusters_admin_use_as_is))
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun AdminAccessDialogPreview() {
    KubeNexusTheme {
        AdminAccessDialog(onUseAsIs = {}, onCreateLimited = {}, onDismiss = {})
    }
}
