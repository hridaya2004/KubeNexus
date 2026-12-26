package dev.hridaya.kubenexus.presentation.namespaces.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.CheckSwitch
import dev.hridaya.kubenexus.presentation.common.components.segmentedListItemColors
import dev.hridaya.kubenexus.presentation.resources.ResourceGroup
import kotlinx.coroutines.launch

/**
 * Chooses what is on the map. Like the namespace picker, ticks are held in the sheet and applied
 * when it closes, by the button or by dismissing it, and the switch is applied at once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MapKindsSheet(
    kinds: List<ResourceGroup>,
    hidden: Set<String>,
    latestOnly: Boolean,
    onLatestOnlyChange: (Boolean) -> Unit,
    onApply: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    var draft by rememberSaveable { mutableStateOf(hidden.toList()) }
    val shown = kinds.sumOf { group -> group.resources.count { it.key !in draft } }

    fun commit() {
        onApply(draft.toSet())
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    ModalBottomSheet(onDismissRequest = ::commit, sheetState = sheetState) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 8.dp),
            ) {
                Text(
                    text = stringResource(R.string.namespaces_kinds_on_the_map),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { heading() },
                )
                TextButton(
                    onClick = { draft = emptyList() },
                    enabled = draft.isNotEmpty(),
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(R.string.common_show_all)) }
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                modifier = Modifier.weight(1f, fill = false),
            ) {
                item(key = "_latest-only", contentType = "switch") {
                    SegmentedListItem(
                        checked = latestOnly,
                        onCheckedChange = onLatestOnlyChange,
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                        colors = segmentedListItemColors(MaterialTheme.colorScheme.surfaceContainerHigh),
                        supportingContent = { Text(stringResource(R.string.namespaces_hide_older_ones_that_have)) },
                        trailingContent = { CheckSwitch(latestOnly, onCheckedChange = null) },
                    ) {
                        Text(
                            stringResource(R.string.namespaces_latest_replicasets_only),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
                kinds.forEach { group ->
                    val keys = group.resources.map { it.key }
                    item(key = "_header-${group.title}", contentType = "header") {
                        KindGroupHeader(
                            title = stringResource(group.title),
                            state = when (keys.count { it in draft }) {
                                0 -> ToggleableState.On
                                keys.size -> ToggleableState.Off
                                else -> ToggleableState.Indeterminate
                            },
                            onToggle = {
                                draft = if (keys.any { it in draft }) draft - keys.toSet() else draft + keys
                            },
                        )
                    }
                    itemsIndexed(
                        group.resources,
                        key = { _, kind -> kind.key },
                        contentType = { _, _ -> "kind" },
                    ) { index, kind ->
                        val isChecked = kind.key !in draft
                        SegmentedListItem(
                            checked = isChecked,
                            onCheckedChange = {
                                draft = if (isChecked) draft + kind.key else draft - kind.key
                            },
                            shapes = ListItemDefaults.segmentedShapes(index, group.resources.size),
                            colors = segmentedListItemColors(MaterialTheme.colorScheme.surfaceContainerHigh),
                            leadingContent = { Icon(kind.icon, contentDescription = null) },
                            trailingContent = { Checkbox(checked = isChecked, onCheckedChange = null) },
                        ) { Text(kind.title, style = MaterialTheme.typography.bodyLarge) }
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
                    text = pluralStringResource(R.plurals.namespaces_show_kinds_count, shown, shown),
                    style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight),
                )
            }
        }
    }
}

@Composable
private fun KindGroupHeader(title: String, state: ToggleableState, onToggle: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .triStateToggleable(state = state, role = Role.Checkbox, onClick = onToggle)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 16.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        TriStateCheckbox(state = state, onClick = null)
    }
}
