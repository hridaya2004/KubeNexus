package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.presentation.common.ALL_NAMESPACES_FILTER

/** The menu is a plain column, so a cluster with thousands of namespaces shows the first few and asks for more typing. */
private const val MAX_SHOWN = 50

/**
 * Typeahead namespace picker shared by the create flows. Typing narrows the list; the chosen
 * namespace only changes when an option is picked, and the field falls back to it otherwise.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NamespacePicker(
    selectedNamespace: String,
    namespaceError: String?,
    availableNamespaces: List<String>,
    onSelectNamespace: (String) -> Unit,
    onCreateNamespaceClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    // The workload must land in one concrete namespace; keep the current value
    // selectable even if it is not in the fetched list yet.
    val options = remember(availableNamespaces, selectedNamespace) {
        (availableNamespaces + selectedNamespace)
            .filter { it.isNotBlank() && it != ALL_NAMESPACES_FILTER }
            .distinct()
            .sorted()
    }
    var expanded by remember { mutableStateOf(false) }
    var query by remember(selectedNamespace) { mutableStateOf(selectedNamespace) }
    var edited by remember(selectedNamespace) { mutableStateOf(false) }
    val matching = remember(options, query, edited) {
        if (edited) options.filter { it.contains(query.trim(), ignoreCase = true) } else options
    }
    val shown = remember(matching) { matching.take(MAX_SHOWN) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                edited = true
                expanded = true
            },
            label = { Text("Namespace") },
            singleLine = true,
            isError = namespaceError != null,
            supportingText = namespaceError?.let { error -> { Text(error) } },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(
                    expanded = expanded,
                    modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.SecondaryEditable),
                )
            },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
                query = selectedNamespace
                edited = false
            },
            containerColor = MenuDefaults.groupStandardContainerColor,
            shape = MenuDefaults.standaloneGroupShape,
            modifier = Modifier.heightIn(max = 280.dp),
        ) {
            if (onCreateNamespaceClick != null) {
                DropdownMenuItem(
                    text = {
                        Text(
                            "Create new namespace",
                            color = MaterialTheme.colorScheme.primary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    onClick = {
                        expanded = false
                        onCreateNamespaceClick()
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
            if (shown.isEmpty()) {
                DropdownMenuItem(
                    text = { Text("No namespaces match \"${query.trim()}\"") },
                    onClick = {},
                    enabled = false,
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
            shown.forEachIndexed { index, namespace ->
                SelectableDropdownMenuItem(
                    shapes = MenuDefaults.itemShape(index, shown.size),
                    text = { Text(namespace, style = MaterialTheme.typography.bodyLarge) },
                    selected = namespace == selectedNamespace,
                    selectedLeadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(MenuDefaults.LeadingIconSize),
                        )
                    },
                    onClick = {
                        onSelectNamespace(namespace)
                        query = namespace
                        edited = false
                        expanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
            if (matching.size > shown.size) {
                DropdownMenuItem(
                    text = { Text("Keep typing to narrow ${matching.size} namespaces") },
                    onClick = {},
                    enabled = false,
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}

/**
 * Create-namespace dialog shared by the create-deployment and create-pod flows.
 */
@Composable
fun CreateNamespaceDialog(
    namespaceName: String,
    errorMessage: String?,
    isCreating: Boolean,
    onNameChanged: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Create namespace",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            OutlinedTextField(
                value = namespaceName,
                onValueChange = onNameChanged,
                label = { Text(text = "Namespace name") },
                placeholder = { Text(text = "my-team") },
                isError = errorMessage != null,
                supportingText = errorMessage?.let { error ->
                    { Text(text = error, color = MaterialTheme.colorScheme.error) }
                },
                singleLine = true,
                enabled = !isCreating,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !isCreating && namespaceName.isNotBlank(),
                modifier = Modifier.height(48.dp),
                shapes = ButtonDefaults.shapes(),
            ) {
                if (isCreating) {
                    AppLoadingIndicator(
                        modifier = Modifier.size(18.dp),
                        color = LocalContentColor.current,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Creating",
                        style = MaterialTheme.typography.labelLarge,
                    )
                } else {
                    Text(
                        text = "Create",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isCreating,
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(text = "Cancel")
            }
        },
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}
