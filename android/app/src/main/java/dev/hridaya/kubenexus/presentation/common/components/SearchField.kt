package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

/**
 * The search bar at the top of a list. It filters in place, so it never expands into a results
 * overlay.
 */
@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val textState = rememberSyncedTextFieldState(query, onQueryChange)
    val searchBarState = rememberSearchBarState()

    // Not SearchBar: with nothing to expand into, tapping it does not bring up the keyboard.
    Surface(
        shape = SearchBarDefaults.inputFieldShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        SearchBarDefaults.InputField(
            textFieldState = textState,
            searchBarState = searchBarState,
            onSearch = { focusManager.clearFocus() },
            placeholder = { Text(text = placeholder) },
            leadingIcon = {
                Icon(
                    imageVector = AppIcons.Outlined.Search,
                    contentDescription = stringResource(R.string.common_search),
                    modifier = iconModifier,
                )
            },
            trailingIcon = {
                if (textState.text.isNotEmpty()) {
                    IconButton(
                        onClick = { textState.clearText() },
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            imageVector = AppIcons.Outlined.Clear,
                            contentDescription = stringResource(R.string.common_clear_search),
                        )
                    }
                }
            },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SearchFieldPreview() {
    KubeNexusTheme {
        SearchField(
            query = "nginx",
            onQueryChange = {},
            placeholder = "Search",
            modifier = Modifier.padding(16.dp),
        )
    }
}
