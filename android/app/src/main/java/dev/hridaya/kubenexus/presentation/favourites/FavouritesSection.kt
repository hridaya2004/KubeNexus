package dev.hridaya.kubenexus.presentation.favourites

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.domain.model.MAX_FAVOURITE_RESOURCES
import dev.hridaya.kubenexus.presentation.home.components.ResourceGroupHeader
import dev.hridaya.kubenexus.presentation.home.components.ResourcePreferenceCard
import dev.hridaya.kubenexus.presentation.resources.ResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.ResourceGroup
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.ui.theme.FullShape
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import kotlinx.coroutines.launch

private val MIN_CELL_WIDTH = 84.dp
private val CELL_GAP = 8.dp

/** Home category of favourite resources. Shows nothing while [favourites] is null (not loaded yet). */
@Composable
fun FavouritesSection(
    favourites: List<ResourcePresentation<*>>?,
    lastRefreshedAt: Long?,
    onOpenResources: (ResourcePresentation<*>) -> Unit,
    onAddFavourite: (ResourcePresentation<*>) -> Unit,
    onRemoveFavourite: (ResourcePresentation<*>) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (favourites == null) return
    var showEditSheet by rememberSaveable { mutableStateOf(false) }

    if (showEditSheet) {
        EditFavouritesSheet(
            favourites = favourites,
            onAddFavourite = onAddFavourite,
            onRemoveFavourite = onRemoveFavourite,
            onDismiss = { showEditSheet = false },
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ResourceGroupHeader(title = "Favourite", lastRefreshedAt = lastRefreshedAt)
        if (favourites.isEmpty()) {
            EmptyFavouritesView(onAdd = { showEditSheet = true })
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columns =
                    ((maxWidth + CELL_GAP) / (MIN_CELL_WIDTH + CELL_GAP)).toInt().coerceAtLeast(1)
                FlowRow(
                    maxItemsInEachRow = columns,
                    horizontalArrangement = Arrangement.spacedBy(CELL_GAP),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                ) {
                    favourites.forEach { presentation ->
                        key(presentation.kind.type.key) {
                            FavouriteRoundButton(
                                presentation = presentation,
                                onOpen = { onOpenResources(presentation) },
                                onRemove = { onRemoveFavourite(presentation) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    EditRoundButton(
                        onClick = { showEditSheet = true },
                        modifier = Modifier.weight(1f)
                    )
                    repeat((columns - (favourites.size + 1) % columns) % columns) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** Round button with icon inside and title label below. Long-pressing offers to remove it. */
@Composable
private fun FavouriteRoundButton(
    presentation: ResourcePresentation<*>,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by rememberSaveable { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    Box(modifier = modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        menuExpanded = true
                    },
                    onLongClickLabel = "Show options",
                    onClick = onOpen,
                )
                .padding(vertical = 4.dp),
        ) {
            FilledTonalIconButton(
                modifier = Modifier.size(56.dp),
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
                onClick = onOpen,
            ) {
                Icon(
                    imageVector = presentation.icon,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = presentation.title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        DropdownMenuPopup(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                DropdownMenuItem(
                    shape = MenuDefaults.itemShape(0, 1).shape,
                    text = { Text("Remove from favourites") },
                    leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onRemove()
                    },
                )
            }
        }
    }
}

/** Round Edit button; opens the sheet where favourites are ticked on and off. */
@Composable
private fun EditRoundButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FilledTonalIconButton(
                modifier = Modifier.size(56.dp),
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
                onClick = onClick,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Edit favourites",
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Edit",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Every resource kind with a checkbox: ticked ones are favourites, up to [MAX_FAVOURITE_RESOURCES]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditFavouritesSheet(
    favourites: List<ResourcePresentation<*>>,
    onAddFavourite: (ResourcePresentation<*>) -> Unit,
    onRemoveFavourite: (ResourcePresentation<*>) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    val favouriteKeys = favourites.mapTo(HashSet()) { it.kind.type.key }
    val atLimit = favourites.size >= MAX_FAVOURITE_RESOURCES

    ModalBottomSheet(
        onDismissRequest = {
            scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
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
                text = "Edit favourites",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            SheetMessage("${favourites.size} of $MAX_FAVOURITE_RESOURCES selected")
            ResourceCatalog.groups.forEach { group ->
                EditableGroup(
                    group = group,
                    favouriteKeys = favouriteKeys,
                    atLimit = atLimit,
                    onToggle = { presentation, isFavourite ->
                        if (isFavourite) onRemoveFavourite(presentation) else onAddFavourite(
                            presentation
                        )
                    },
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun EditableGroup(
    group: ResourceGroup,
    favouriteKeys: Set<String>,
    atLimit: Boolean,
    onToggle: (ResourcePresentation<*>, isFavourite: Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        ResourceGroupHeader(title = group.title, lastRefreshedAt = null)
        group.resources.forEachIndexed { index, presentation ->
            val isFavourite = presentation.kind.type.key in favouriteKeys
            val enabled = isFavourite || !atLimit
            ResourcePreferenceCard(
                title = presentation.title,
                subtitle = presentation.description,
                icon = presentation.icon,
                onClick = { if (enabled) onToggle(presentation, isFavourite) },
                shapes = ListItemDefaults.segmentedShapes(
                    index = index,
                    count = group.resources.size
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (enabled) 1f else 0.5f),
                trailing = {
                    Checkbox(checked = isFavourite, onCheckedChange = null, enabled = enabled)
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

@Composable
private fun EmptyFavouritesView(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        shape = FullShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.StarBorder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp),
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "No favourites yet",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Add the resources you use most to keep them here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(onClick = onAdd, shapes = ButtonDefaults.shapes()) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Add")
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FavouritesSectionPreview() {
    KubeNexusTheme {
        FavouritesSection(
            favourites = ResourceCatalog.all,
            lastRefreshedAt = System.currentTimeMillis(),
            onOpenResources = {},
            onAddFavourite = {},
            onRemoveFavourite = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun FavouritesSectionEmptyPreview() {
    KubeNexusTheme {
        FavouritesSection(
            favourites = emptyList(),
            lastRefreshedAt = null,
            onOpenResources = {},
            onAddFavourite = {},
            onRemoveFavourite = {},
        )
    }
}
