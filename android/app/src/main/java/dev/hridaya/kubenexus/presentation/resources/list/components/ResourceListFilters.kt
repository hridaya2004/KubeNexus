package dev.hridaya.kubenexus.presentation.resources.list.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.Choice
import dev.hridaya.kubenexus.presentation.common.components.ChoiceMenu
import dev.hridaya.kubenexus.presentation.common.components.ChoiceRow
import dev.hridaya.kubenexus.presentation.common.components.CollapsingHeader
import dev.hridaya.kubenexus.presentation.common.components.HeaderAction
import dev.hridaya.kubenexus.presentation.common.components.HeaderIcon
import dev.hridaya.kubenexus.presentation.common.components.HeaderPart
import dev.hridaya.kubenexus.presentation.common.components.HeaderSearchField
import dev.hridaya.kubenexus.presentation.common.components.NamespaceChipRow
import dev.hridaya.kubenexus.presentation.common.components.NamespaceFilterAction
import dev.hridaya.kubenexus.presentation.common.components.NamespaceFilterButton
import dev.hridaya.kubenexus.presentation.common.components.StatusShape
import dev.hridaya.kubenexus.presentation.common.components.fadingWith
import dev.hridaya.kubenexus.presentation.common.components.headerIcon
import dev.hridaya.kubenexus.presentation.resources.list.ResourceListUiAction
import dev.hridaya.kubenexus.presentation.resources.list.ResourceListUiState
import dev.hridaya.kubenexus.presentation.resources.list.StatusOption
import dev.hridaya.kubenexus.ui.icons.AppIcons

/** "All", then each status with how many rows have it. Empty when there is nothing to choose. */
@Composable
internal fun statusChoices(options: List<StatusOption>, selected: String?): List<Choice<String?>> {
    if (options.size <= 1 && selected == null) return emptyList()
    return listOf(Choice<String?>(null, stringResource(R.string.common_all))) + options.map { option ->
        Choice(
            value = option.label,
            label = stringResource(R.string.resources_status_with_count, option.label, option.count),
            icon = option.tone?.let { tone ->
                { StatusShape(tone = tone, label = null, size = ToggleButtonDefaults.IconSize) }
            },
        )
    }
}

/**
 * The search box, the statuses and, for a kind that [isNamespaced], the choice of namespaces. The
 * statuses stay when [header] folds, unless they are the only filter and so fit the app bar.
 */
@Composable
internal fun ResourceListFilters(
    header: CollapsingHeader,
    isNamespaced: Boolean,
    uiState: ResourceListUiState,
    searchQuery: String,
    onSearch: (String) -> Unit,
    statuses: List<Choice<String?>>,
    status: String?,
    onSelectStatus: (String?) -> Unit,
    onOpenNamespaces: () -> Unit,
    onAction: (ResourceListUiAction) -> Unit,
) {
    val statusRow = @Composable {
        if (statuses.isNotEmpty()) {
            ChoiceRow(
                choices = statuses,
                selected = status,
                // Tapping the selected one clears it.
                onSelect = { tapped -> onSelectStatus(tapped.takeIf { it != status }) },
            )
        }
    }
    HeaderPart(header) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fadingWith(header)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                HeaderSearchField(
                    header = header,
                    query = searchQuery,
                    onQueryChange = onSearch,
                    placeholder = stringResource(R.string.common_search),
                    modifier = Modifier.weight(1f),
                )
                if (isNamespaced) {
                    NamespaceFilterButton(
                        selected = uiState.selectedNamespaces,
                        onOpenPicker = onOpenNamespaces,
                        iconModifier = Modifier.headerIcon(header, HeaderIcon.Namespaces),
                    )
                }
            }
            if (isNamespaced) {
                NamespaceChipRow(
                    selected = uiState.selectedNamespaces,
                    pinned = uiState.pinnedNamespaces,
                    onToggleNamespace = { onAction(ResourceListUiAction.ToggleNamespace(it)) },
                    onClearSelection = { onAction(ResourceListUiAction.SetNamespaces(emptySet())) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            } else {
                statusRow()
            }
        }
    }
    if (isNamespaced) statusRow()
}

/** The filter of [ResourceListFilters] that folds away, as an app bar button. */
@Composable
internal fun ResourceListFilterAction(
    header: CollapsingHeader,
    isNamespaced: Boolean,
    selectedNamespaces: Set<String>,
    statuses: List<Choice<String?>>,
    status: String?,
    onSelectStatus: (String?) -> Unit,
    onOpenNamespaces: () -> Unit,
) {
    if (!isNamespaced && statuses.isEmpty()) return
    HeaderAction(header, HeaderIcon.Namespaces.takeIf { isNamespaced }) {
        if (isNamespaced) {
            NamespaceFilterAction(selected = selectedNamespaces, onOpenPicker = onOpenNamespaces)
        } else {
            ChoiceMenu(
                icon = AppIcons.Outlined.FilterList,
                label = stringResource(
                    R.string.common_filter_named,
                    status ?: stringResource(R.string.common_all),
                ),
                choices = statuses,
                selected = status,
                onSelect = onSelectStatus,
                isActive = status != null,
            )
        }
    }
}
