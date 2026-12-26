package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.ui.icons.AppIcons

/** The menu is a plain column, so a cluster with thousands of namespaces shows the first few and asks for more typing. */
private const val MAX_SHOWN = 50

/**
 * Typeahead namespace picker for a new object. Typing narrows the list; the chosen
 * namespace only changes when an option is picked or typed in full, and the field falls back
 * to it otherwise.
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
        (availableNamespaces + selectedNamespace).distinct().sorted()
    }
    var isExpanded by remember { mutableStateOf(false) }
    var query by remember(selectedNamespace) { mutableStateOf(selectedNamespace) }
    var isEdited by remember(selectedNamespace) { mutableStateOf(false) }
    val matching = remember(options, query, isEdited) {
        if (isEdited) options.filter { it.contains(query.trim(), ignoreCase = true) } else options
    }
    val shown = remember(matching) { matching.take(MAX_SHOWN) }

    ExposedDropdownMenuBox(
        expanded = isExpanded,
        onExpandedChange = { isExpanded = it },
        modifier = modifier.fillMaxWidth(),
    ) {
        AppTextField(
            value = query,
            onValueChange = {
                query = it
                isEdited = true
                isExpanded = true
            },
            label = { Text(stringResource(R.string.common_namespace)) },
            singleLine = true,
            isError = namespaceError != null,
            supportingText = namespaceError?.let { error -> { Text(error) } },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(
                    expanded = isExpanded,
                    modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.SecondaryEditable),
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
        )
        ExposedDropdownMenu(
            expanded = isExpanded,
            onDismissRequest = {
                isExpanded = false
                val typed = query.trim()
                if (isEdited && typed in options) onSelectNamespace(typed)
                query = selectedNamespace
                isEdited = false
            },
            containerColor = MenuDefaults.groupStandardContainerColor,
            shape = MenuDefaults.standaloneGroupShape,
            modifier = Modifier.heightIn(max = 280.dp),
        ) {
            val createCount = if (onCreateNamespaceClick != null) 1 else 0
            val count = createCount + (if (shown.isEmpty()) 1 else 0) + shown.size +
                (if (matching.size > shown.size) 1 else 0)
            if (onCreateNamespaceClick != null) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(R.string.common_create_new_namespace),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = AppIcons.Outlined.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    onClick = {
                        isExpanded = false
                        onCreateNamespaceClick()
                    },
                    shape = MenuDefaults.itemShape(0, count).shape,
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
            if (shown.isEmpty()) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.common_no_namespaces_match, query.trim())) },
                    onClick = {},
                    enabled = false,
                    shape = MenuDefaults.itemShape(createCount, count).shape,
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
            shown.forEachIndexed { index, namespace ->
                SelectableDropdownMenuItem(
                    shapes = MenuDefaults.itemShape(createCount + index, count),
                    text = { Text(namespace, style = MaterialTheme.typography.bodyLarge) },
                    selected = namespace == selectedNamespace,
                    selectedLeadingIcon = {
                        Icon(
                            imageVector = AppIcons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(MenuDefaults.LeadingIconSize),
                        )
                    },
                    onClick = {
                        onSelectNamespace(namespace)
                        query = namespace
                        isEdited = false
                        isExpanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
            if (matching.size > shown.size) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.common_keep_typing_to_narrow_namespaces, matching.size)) },
                    onClick = {},
                    enabled = false,
                    shape = MenuDefaults.itemShape(count - 1, count).shape,
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}
