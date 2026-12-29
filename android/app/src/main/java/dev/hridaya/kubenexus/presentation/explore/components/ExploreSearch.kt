package dev.hridaya.kubenexus.presentation.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.ExpandedFullScreenSearchBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarState
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.explore.ApiResource
import dev.hridaya.kubenexus.presentation.common.components.CollapsingHeader
import dev.hridaya.kubenexus.presentation.common.components.HeaderAction
import dev.hridaya.kubenexus.presentation.common.components.HeaderIcon
import dev.hridaya.kubenexus.presentation.common.components.SearchButton
import dev.hridaya.kubenexus.presentation.common.components.fadingWith
import dev.hridaya.kubenexus.presentation.common.components.headerIcon
import dev.hridaya.kubenexus.presentation.common.components.segmentedShape
import dev.hridaya.kubenexus.ui.icons.AppIcons
import kotlinx.coroutines.launch

/** The input shared by the collapsed search bar and the full-screen search view. */
@Composable
fun ExploreSearchInput(
    searchBarState: SearchBarState,
    textState: TextFieldState,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    SearchBarDefaults.InputField(
        textFieldState = textState,
        searchBarState = searchBarState,
        modifier = modifier,
        onSearch = { focusManager.clearFocus() },
        placeholder = { Text(stringResource(R.string.explore_search_resources)) },
        leadingIcon = {
            if (searchBarState.targetValue == SearchBarValue.Expanded) {
                IconButton(
                    onClick = { scope.launch { searchBarState.animateToCollapsed() } },
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        AppIcons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.explore_close_search),
                    )
                }
            } else {
                Icon(AppIcons.Outlined.Search, contentDescription = null, modifier = iconModifier)
            }
        },
        trailingIcon = {
            if (textState.text.isNotEmpty()) {
                IconButton(
                    onClick = { textState.clearText() },
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(AppIcons.Outlined.Clear, contentDescription = stringResource(R.string.common_clear_search))
                }
            }
        },
    )
}

/** The search bar, which gives way to [ExploreSearchAction] as [header] slides away. */
@Composable
internal fun ExploreSearchBar(
    header: CollapsingHeader,
    searchBarState: SearchBarState,
    textState: TextFieldState,
) {
    SearchBar(
        state = originState(searchBarState, isOrigin = !header.isCollapsed),
        inputField = {
            ExploreSearchInput(
                searchBarState = searchBarState,
                textState = textState,
                iconModifier = Modifier.headerIcon(header, HeaderIcon.Search),
            )
        },
        modifier = Modifier
            .fadingWith(header)
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/** Opens the search from the app bar. */
@Composable
internal fun ExploreSearchAction(header: CollapsingHeader, searchBarState: SearchBarState) {
    val scope = rememberCoroutineScope()
    HeaderAction(header, HeaderIcon.Search) {
        // A search bar, and not only a button, so that the search view grows out of it. The view
        // keeps this height for its own input.
        SearchBar(
            state = originState(searchBarState, isOrigin = header.isCollapsed),
            colors = SearchBarDefaults.colors(containerColor = Color.Transparent),
            inputField = {
                Box(contentAlignment = Alignment.Center) {
                    SearchButton(
                        onClick = { scope.launch { searchBarState.animateToExpanded() } },
                        label = stringResource(R.string.explore_search_resources),
                    )
                }
            },
            modifier = Modifier.height(SearchBarDefaults.InputFieldHeight),
        )
    }
}

/**
 * [state], or a stand-in for the search bar that is not the [isOrigin]. The search view grows out
 * of the one that last reported its place.
 */
@Composable
private fun originState(state: SearchBarState, isOrigin: Boolean): SearchBarState {
    val standIn = rememberSearchBarState()
    return if (isOrigin) state else standIn
}

@Composable
fun ExploreSearchView(
    searchBarState: SearchBarState,
    textState: TextFieldState,
    query: String,
    results: List<ApiResource>,
    listState: LazyListState,
    onSelect: (ApiResource) -> Unit,
) {
    ExpandedFullScreenSearchBar(
        state = searchBarState,
        inputField = { ExploreSearchInput(searchBarState, textState) },
    ) {
        val focusManager = LocalFocusManager.current
        // Coming back from a resource must not reopen the keyboard over the results. Waits a
        // frame because the search bar asks for focus itself.
        LaunchedEffect(Unit) {
            if (query.isNotEmpty()) {
                withFrameNanos { }
                focusManager.clearFocus()
            }
        }
        if (results.isEmpty()) {
            Text(
                text = stringResource(R.string.explore_no_resources_match, query),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
            )
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(
                    results,
                    key = { _, resource -> "${resource.groupVersion}/${resource.name}" },
                ) { index, resource ->
                    ApiResourceCard(
                        shape = segmentedShape(index, results.size),
                        resource = resource,
                        onClick = { onSelect(resource) },
                    )
                }
            }
        }
    }
}
