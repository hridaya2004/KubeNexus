package dev.hridaya.kubenexus.presentation.favorites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.ResourceGroupHeader
import dev.hridaya.kubenexus.presentation.common.components.ResourcePreferenceCard
import dev.hridaya.kubenexus.presentation.common.components.segmentedListItemColors
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.resources.Favorite
import dev.hridaya.kubenexus.presentation.resources.ResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.groupsWith
import dev.hridaya.kubenexus.presentation.resources.kinds.GenericPresentation
import kotlinx.coroutines.launch

/** Every resource kind and integration with a checkbox: ticked ones are favorites. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditFavoritesSheet(
    favorites: List<Favorite>,
    customResources: List<GenericPresentation>,
    onAddFavorite: (Favorite) -> Unit,
    onRemoveFavorite: (Favorite) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    val favoriteKeys = favorites.mapTo(HashSet()) { it.key }

    ModalBottomSheet(
        onDismissRequest = {
            scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
        },
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.favorites_edit_favorites),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            SheetMessage(stringResource(R.string.favorites_selected, favorites.size))
            val groups = ResourceCatalog.groupsWith(customResources).map { stringResource(it.title) to it.resources } +
                (stringResource(R.string.common_integration) to listOf(ArgoCdFavorite))
            groups.forEach { (title, items) ->
                EditableGroup(
                    title = title,
                    items = items,
                    favoriteKeys = favoriteKeys,
                    onToggle = { presentation, isFavorite ->
                        if (isFavorite) {
                            onRemoveFavorite(presentation)
                        } else {
                            onAddFavorite(
                                presentation,
                            )
                        }
                    },
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun EditableGroup(
    title: String,
    items: List<Favorite>,
    favoriteKeys: Set<String>,
    onToggle: (Favorite, isFavorite: Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        ResourceGroupHeader(title = title, lastRefreshedAt = null)
        items.forEachIndexed { index, presentation ->
            val isFavorite = presentation.key in favoriteKeys
            ResourcePreferenceCard(
                title = presentation.title,
                subtitle = presentation.description.text(),
                icon = presentation.icon(),
                colors = segmentedListItemColors(MaterialTheme.colorScheme.surfaceContainerHigh),
                onClick = { onToggle(presentation, isFavorite) },
                shapes = ListItemDefaults.segmentedShapes(
                    index = index,
                    count = items.size,
                ),
                modifier = Modifier.fillMaxWidth(),
                trailing = {
                    Checkbox(checked = isFavorite, onCheckedChange = null)
                },
            )
        }
    }
}

@Composable
private fun SheetMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 8.dp),
    )
}
