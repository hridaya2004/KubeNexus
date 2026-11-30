package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.presentation.common.NamespaceNameValidator
import dev.hridaya.kubenexus.presentation.common.isSystemNamespace
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import kotlinx.coroutines.launch

/**
 * Multi-select namespace picker. Ticks are held in the sheet and applied when it closes, by the
 * button or by dismissing it; pinning and the system-namespace chip take effect at once.
 *
 * Which section a namespace sits in, and which system namespaces are listed, is fixed when the
 * sheet opens, so rows do not jump while the user taps them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NamespaceFilterSheet(
    namespaces: List<String>,
    selected: Set<String>,
    pinned: Set<String>,
    showSystem: Boolean,
    offline: Boolean,
    onTogglePinned: (String) -> Unit,
    onShowSystemChange: (Boolean) -> Unit,
    onApply: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    var draft by rememberSaveable { mutableStateOf(selected.toList()) }
    var query by rememberSaveable { mutableStateOf("") }
    var openSelected by rememberSaveable { mutableStateOf(selected.sorted()) }
    val openPinned = rememberSaveable { pinned.sorted() }

    val needle = query.trim()
    val listed = remember(namespaces, showSystem, openSelected, openPinned) {
        namespaces.filter { showSystem || !isSystemNamespace(it) || it in openSelected || it in openPinned }
    }
    val matches =
        remember(listed, needle) { listed.filter { it.contains(needle, ignoreCase = true) } }
    val selectedRows = openSelected.filter { it.contains(needle, ignoreCase = true) }
    val pinnedRows = openPinned.filter { it !in openSelected && it in matches }
    val otherRows = matches.filter { it !in openSelected && it !in openPinned }
    val hiddenSystem = remember(namespaces, listed, needle) {
        namespaces.count { it !in listed && it.contains(needle, ignoreCase = true) }
    }
    val typedName = needle.takeIf {
        it.isNotEmpty() && NamespaceNameValidator.errorFor(it) == null &&
                it !in namespaces && it !in openSelected
    }

    fun commit() {
        onApply(draft.toSet())
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    ModalBottomSheet(
        onDismissRequest = ::commit,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp),
            ) {
                Text(
                    text = "Namespaces",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                FilterChip(
                    selected = showSystem,
                    onClick = { onShowSystemChange(!showSystem) },
                    label = { Text("System") },
                    leadingIcon = if (showSystem) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(FilterChipDefaults.IconSize),
                            )
                        }
                    } else {
                        null
                    },
                    shape = MaterialTheme.shapes.small,
                )
                TextButton(
                    onClick = { draft = emptyList() },
                    enabled = draft.isNotEmpty(),
                    shapes = ButtonDefaults.shapes(),
                ) { Text("Clear") }
            }

            if (offline) {
                Text(
                    text = "Offline \u00b7 showing saved namespaces",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }

            SearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Search ${listed.size} namespaces",
            )

            if (pinned.isEmpty() && namespaces.isNotEmpty() && needle.isEmpty()) {
                Text(
                    text = "Pin a namespace to keep it here and as a quick filter on the list.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(min = 120.dp),
            ) {
                if (typedName != null) {
                    item(key = "_use-typed", contentType = "typed") {
                        SegmentedListItem(
                            onClick = {
                                openSelected = openSelected + typedName
                                draft = draft + typedName
                                query = ""
                            },
                            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                            colors = segmentedListItemColors(),
                            leadingContent = { Icon(Icons.Filled.Add, contentDescription = null) },
                            modifier = Modifier.animateItem(),
                        ) { Text("Use \"$typedName\"") }
                    }
                }
                section("Selected", selectedRows, draft, pinned, onTogglePinned) {
                    draft = draft.toggled(it)
                }
                section("Pinned", pinnedRows, draft, pinned, onTogglePinned) {
                    draft = draft.toggled(it)
                }
                section("All (A–Z)", otherRows, draft, pinned, onTogglePinned) {
                    draft = draft.toggled(it)
                }

                if (selectedRows.isEmpty() && pinnedRows.isEmpty() && otherRows.isEmpty() && typedName == null) {
                    item(key = "_empty", contentType = "empty") {
                        Text(
                            text = if (needle.isEmpty()) "No namespaces found" else "No namespaces match \"$needle\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                        )
                    }
                }
                if (hiddenSystem > 0 && !showSystem) {
                    item(key = "_hidden-system", contentType = "hint") {
                        TextButton(
                            onClick = { onShowSystemChange(true) },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (hiddenSystem == 1) "1 system namespace hidden · Show" else "$hiddenSystem system namespaces hidden · Show")
                        }
                    }
                }
            }

            Button(
                onClick = ::commit,
                shapes = ButtonDefaults.shapesFor(ButtonDefaults.MediumContainerHeight),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = ButtonDefaults.MediumContainerHeight),
            ) {
                Text(
                    text = when (draft.size) {
                        0 -> "Show all namespaces"
                        1 -> "Show 1 namespace"
                        else -> "Show ${draft.size} namespaces"
                    },
                    style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
                )
            }
        }
    }
}

private fun List<String>.toggled(name: String): List<String> =
    if (name in this) this - name else this + name

private fun LazyListScope.section(
    title: String,
    names: List<String>,
    draft: List<String>,
    pinned: Set<String>,
    onTogglePinned: (String) -> Unit,
    onToggle: (String) -> Unit,
) {
    if (names.isEmpty()) return
    item(key = "_header-$title", contentType = "header") {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
                .semantics { heading() },
        )
    }
    itemsIndexed(
        names,
        key = { _, name -> name },
        contentType = { _, _ -> "namespace" }) { index, name ->
        NamespaceRow(
            name = name,
            checked = name in draft,
            pinned = name in pinned,
            index = index,
            count = names.size,
            onToggle = { onToggle(name) },
            onTogglePinned = { onTogglePinned(name) },
        )
    }
}

@Composable
private fun LazyItemScope.NamespaceRow(
    name: String,
    checked: Boolean,
    pinned: Boolean,
    index: Int,
    count: Int,
    onToggle: () -> Unit,
    onTogglePinned: () -> Unit,
) {
    SegmentedListItem(
        checked = checked,
        onCheckedChange = { onToggle() },
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = segmentedListItemColors(),
        leadingContent = { Checkbox(checked = checked, onCheckedChange = null) },
        trailingContent = {
            IconToggleButton(
                checked = pinned,
                onCheckedChange = { onTogglePinned() },
                shapes = IconButtonDefaults.toggleableShapes(),
                colors = IconButtonDefaults.iconToggleButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    checkedContentColor = MaterialTheme.colorScheme.primary,
                ),
            ) {
                Icon(
                    imageVector = if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = "Pin $name",
                )
            }
        },
        modifier = Modifier.animateItem(),
    ) { Text(name, style = MaterialTheme.typography.bodyLarge) }
}

@Preview(showBackground = true)
@Composable
private fun NamespaceFilterSheetPreview() {
    KubeNexusTheme {
        NamespaceFilterSheet(
            namespaces = listOf("argocd", "default", "kube-system", "monitoring"),
            selected = setOf("argocd"),
            pinned = setOf("argocd", "monitoring"),
            showSystem = false,
            offline = false,
            onTogglePinned = {},
            onShowSystemChange = {},
            onApply = {},
            onDismiss = {},
        )
    }
}
