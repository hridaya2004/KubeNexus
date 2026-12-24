package dev.hridaya.kubenexus.presentation.argocd.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.domain.argocd.ApplicationDeployment
import dev.hridaya.kubenexus.domain.argocd.SyncOptions
import dev.hridaya.kubenexus.presentation.argocd.detail.ResourceComparison
import dev.hridaya.kubenexus.presentation.argocd.shortRevisions
import dev.hridaya.kubenexus.presentation.common.components.ChangeCard
import dev.hridaya.kubenexus.presentation.common.withConfirmHaptic
import dev.hridaya.kubenexus.ui.icons.AppIcons

@Composable
internal fun SyncDialog(
    name: String,
    options: SyncOptions,
    onOptionsChange: (SyncOptions) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = AppIcons.Outlined.CloudUpload,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text(text = "Sync $name?") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OptionRow(
                    label = "Prune",
                    description = "Delete what the source no longer declares",
                    checked = options.prune,
                    onCheckedChange = { onOptionsChange(options.copy(prune = it)) },
                )
                OptionRow(
                    label = "Force",
                    description = "Delete and recreate what cannot be changed",
                    checked = options.force,
                    onCheckedChange = { onOptionsChange(options.copy(force = it)) },
                )
                OptionRow(
                    label = "Dry run",
                    description = "Only try it, changing nothing",
                    checked = options.dryRun,
                    onCheckedChange = { onOptionsChange(options.copy(dryRun = it)) },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = withConfirmHaptic(onConfirm), shapes = ButtonDefaults.shapes()) {
                Text(if (options.dryRun) "Try" else "Sync")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
        },
    )
}

@Composable
private fun OptionRow(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .heightIn(min = 64.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Column {
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
            Text(text = description, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun RollbackDialog(
    name: String,
    deployment: ApplicationDeployment,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = AppIcons.Outlined.RestartAlt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text(text = "Roll back $name?") },
        text = {
            Text(
                text = "To ${shortRevisions(deployment.revisions)}. It is out of sync until the " +
                        "source is reverted too.",
            )
        },
        confirmButton = {
            TextButton(onClick = withConfirmHaptic(onConfirm), shapes = ButtonDefaults.shapes()) {
                Text("Roll back")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
        },
    )
}

/** What a sync would change in one resource. Shown once [comparison] has loaded. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ComparisonSheet(comparison: ResourceComparison, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Text(
                text = "${comparison.resource.kind} ${comparison.resource.name}",
                style = MaterialTheme.typography.titleLargeEmphasized,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = comparison.note ?: "What a sync would change",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(
                    comparison.changes.groupBy { it.group }.entries.toList(),
                    key = { it.key },
                ) { (group, changes) -> ChangeCard(group, changes, maskValues = false) }
            }
        }
    }
}
