package dev.hridaya.kubenexus.presentation.resources.list.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.NamespaceChipRow
import dev.hridaya.kubenexus.presentation.common.components.NamespaceFilterButton
import dev.hridaya.kubenexus.presentation.common.components.NamespaceFilterSheet
import dev.hridaya.kubenexus.presentation.common.components.SearchField
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.list.ResourceListUiAction
import dev.hridaya.kubenexus.presentation.resources.list.ResourceListUiState

/** The search box and, for a namespaced kind, the choice of namespaces. */
@Composable
fun ResourceListFilters(
    presentation: ResourcePresentation<*>,
    uiState: ResourceListUiState,
    searchQuery: String,
    onSearch: (String) -> Unit,
    onAction: (ResourceListUiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showsNamespaceSheet by rememberSaveable { mutableStateOf(false) }
    if (showsNamespaceSheet) {
        NamespaceFilterSheet(
            namespaces = uiState.namespaces,
            selected = uiState.selectedNamespaces,
            pinned = uiState.pinnedNamespaces,
            showSystem = uiState.showsSystemNamespaces,
            offline = uiState.isOffline,
            onTogglePinned = { onAction(ResourceListUiAction.TogglePinned(it)) },
            onShowSystemChange = { onAction(ResourceListUiAction.SetShowSystemNamespaces(it)) },
            onApply = { onAction(ResourceListUiAction.SetNamespaces(it)) },
            onDismiss = { showsNamespaceSheet = false },
        )
    }

    Column(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            SearchField(
                query = searchQuery,
                onQueryChange = onSearch,
                placeholder = stringResource(R.string.common_search),
                modifier = Modifier.weight(1f),
            )
            if (presentation.isNamespaced) {
                NamespaceFilterButton(
                    selected = uiState.selectedNamespaces,
                    onOpenPicker = { showsNamespaceSheet = true },
                )
            }
        }
        if (presentation.isNamespaced) {
            NamespaceChipRow(
                selected = uiState.selectedNamespaces,
                pinned = uiState.pinnedNamespaces,
                onToggleNamespace = { onAction(ResourceListUiAction.ToggleNamespace(it)) },
                onClearSelection = { onAction(ResourceListUiAction.SetNamespaces(emptySet())) },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}
