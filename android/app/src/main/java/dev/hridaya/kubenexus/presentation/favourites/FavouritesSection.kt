package dev.hridaya.kubenexus.presentation.favourites

import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.ResourceGroupHeader
import dev.hridaya.kubenexus.presentation.common.components.ResourcePreferenceCard
import dev.hridaya.kubenexus.presentation.common.components.defaultTileColors
import dev.hridaya.kubenexus.presentation.common.components.iconShape
import dev.hridaya.kubenexus.presentation.common.components.segmentedListItemColors
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.resources.Favourite
import dev.hridaya.kubenexus.presentation.resources.ResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.groupsWith
import dev.hridaya.kubenexus.presentation.resources.kinds.GenericPresentation
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import kotlinx.coroutines.launch

private val MIN_CELL_WIDTH = 76.dp
private val CELL_GAP = 4.dp
private val ROW_GAP = 16.dp
private val GRID_PADDING = 4.dp
private const val DRAG_SCALE = 1.1f

/** Home category of favourites. Shows nothing while [favourites] is null (not loaded yet). */
@Composable
fun FavouritesSection(
    favourites: List<Favourite>?,
    customResources: List<GenericPresentation>,
    lastRefreshedAt: Long?,
    onOpen: (Favourite) -> Unit,
    onAddFavourite: (Favourite) -> Unit,
    onRemoveFavourite: (Favourite) -> Unit,
    onMoveFavourite: (Favourite, toIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (favourites == null) return
    var showsEditSheet by rememberSaveable { mutableStateOf(false) }

    if (showsEditSheet) {
        EditFavouritesSheet(
            favourites = favourites,
            customResources = customResources,
            onAddFavourite = onAddFavourite,
            onRemoveFavourite = onRemoveFavourite,
            onDismiss = { showsEditSheet = false },
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ResourceGroupHeader(title = stringResource(R.string.favourites_favourite), lastRefreshedAt = lastRefreshedAt)
        if (favourites.isEmpty()) {
            EmptyFavouritesView(onAdd = { showsEditSheet = true })
        } else {
            FavouritesGrid(
                favourites = favourites,
                onOpen = onOpen,
                onRemoveFavourite = onRemoveFavourite,
                onMoveFavourite = onMoveFavourite,
                onEdit = { showsEditSheet = true },
            )
        }
    }
}

/**
 * Launcher-style grid: long-press an item for its menu, or long-press and drag it to a new slot
 * while the others slide out of the way. The new order is saved on release.
 */
@Composable
private fun FavouritesGrid(
    favourites: List<Favourite>,
    onOpen: (Favourite) -> Unit,
    onRemoveFavourite: (Favourite) -> Unit,
    onMoveFavourite: (Favourite, toIndex: Int) -> Unit,
    onEdit: () -> Unit,
) {
    var order by remember(favourites) { mutableStateOf(favourites) }
    var menuKey by rememberSaveable { mutableStateOf<String?>(null) }
    var dragKey by remember { mutableStateOf<String?>(null) }
    val dragOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val minCellWidth = MIN_CELL_WIDTH * density.fontScale.coerceAtLeast(1f)
        val columns =
            ((maxWidth - GRID_PADDING * 2 + CELL_GAP) / (minCellWidth + CELL_GAP)).toInt()
                .coerceAtLeast(1)
        val cellWidth = with(density) {
            ((maxWidth - GRID_PADDING * 2 - CELL_GAP * (columns - 1)).toPx() / columns).toInt()
                .toDp()
        }
        LookaheadScope {
            FlowRow(
                maxItemsInEachRow = columns,
                horizontalArrangement = Arrangement.spacedBy(CELL_GAP),
                verticalArrangement = Arrangement.spacedBy(ROW_GAP),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(GRID_PADDING)
                    .pointerInput(favourites, columns) {
                        val gap = CELL_GAP.toPx()
                        val rowGap = ROW_GAP.toPx()

                        // Every cell has the same size: the grid holds the favourites plus Edit.
                        fun cell(): Size {
                            val rows = (favourites.size + columns) / columns
                            return Size(
                                (size.width - gap * (columns - 1)) / columns,
                                (size.height - rowGap * (rows - 1)) / rows,
                            )
                        }

                        fun slotAt(position: Offset): Int {
                            val cell = cell()
                            val col =
                                (position.x / (cell.width + gap)).toInt().coerceIn(0, columns - 1)
                            val row = (position.y / (cell.height + rowGap)).toInt().coerceAtLeast(0)
                            return row * columns + col
                        }

                        fun origin(slot: Int): Offset {
                            val cell = cell()
                            return Offset(
                                slot % columns * (cell.width + gap),
                                slot / columns * (cell.height + rowGap),
                            )
                        }

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val longPress =
                                awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                            val startSlot = slotAt(longPress.position)
                            val dragged = order.getOrNull(startSlot) ?: return@awaitEachGesture
                            val grab = longPress.position - origin(startSlot)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            menuKey = dragged.key
                            dragKey = dragged.key
                            scope.launch { dragOffset.snapTo(Offset.Zero) }

                            var hasMoved = false
                            while (true) {
                                // Initial pass: consumed before the item sees it, so releasing a held item never clicks it.
                                val change = awaitPointerEvent(PointerEventPass.Initial).changes
                                    .firstOrNull { it.id == longPress.id } ?: break
                                change.consume()
                                if (!change.pressed) break
                                if (!hasMoved &&
                                    (change.position - longPress.position).getDistance() > viewConfiguration.touchSlop
                                ) {
                                    hasMoved = true
                                    menuKey = null
                                }
                                if (hasMoved) {
                                    val target =
                                        slotAt(change.position).coerceAtMost(order.lastIndex)
                                    val from = order.indexOf(dragged)
                                    if (target != from) {
                                        order = order.toMutableList()
                                            .apply { add(target, removeAt(from)) }
                                    }
                                    val offset = change.position - grab - origin(target)
                                    scope.launch { dragOffset.snapTo(offset) }
                                }
                            }

                            val toIndex = order.indexOf(dragged)
                            if (toIndex != favourites.indexOf(dragged)) {
                                onMoveFavourite(
                                    dragged,
                                    toIndex,
                                )
                            }
                            scope.launch {
                                dragOffset.animateTo(Offset.Zero)
                                dragKey = null
                            }
                        }
                    },
            ) {
                order.forEachIndexed { index, presentation ->
                    val itemKey = presentation.key
                    key(itemKey) {
                        FavouriteTile(
                            presentation = presentation,
                            menuExpanded = menuKey == itemKey,
                            dragging = dragKey == itemKey,
                            onShowMenu = { menuKey = itemKey },
                            onDismissMenu = { menuKey = null },
                            onOpen = { onOpen(presentation) },
                            onRemove = { onRemoveFavourite(presentation) },
                            onMoveLeft = if (index > 0) {
                                { onMoveFavourite(presentation, index - 1) }
                            } else {
                                null
                            },
                            onMoveRight = if (index < order.lastIndex) {
                                { onMoveFavourite(presentation, index + 1) }
                            } else {
                                null
                            },
                            modifier = Modifier
                                .width(cellWidth)
                                .then(
                                    if (dragKey == itemKey) {
                                        Modifier
                                            .zIndex(1f)
                                            .graphicsLayer {
                                                translationX = dragOffset.value.x
                                                translationY = dragOffset.value.y
                                                scaleX = DRAG_SCALE
                                                scaleY = DRAG_SCALE
                                            }
                                    } else {
                                        Modifier.animateBounds(this@LookaheadScope)
                                    },
                                ),
                        )
                    }
                }
                EditTile(onClick = onEdit, modifier = Modifier.width(cellWidth))
            }
        }
    }
}

/**
 * Tile with icon inside and title label below. [FavouritesGrid] handles long-press and
 * drag; the semantics give TalkBack the same menu and moves.
 */
@Composable
private fun FavouriteTile(
    presentation: Favourite,
    menuExpanded: Boolean,
    dragging: Boolean,
    onShowMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
    onMoveLeft: (() -> Unit)?,
    onMoveRight: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val tile = defaultTileColors()
    val interactionSource = remember { MutableInteractionSource() }
    Box(modifier = modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(interactionSource, indication = null, onClick = onOpen)
                .semantics {
                    onLongClick(label = resources.getString(R.string.favourites_show_options)) {
                        onShowMenu()
                        true
                    }
                    customActions = listOfNotNull(
                        onMoveLeft?.let {
                            CustomAccessibilityAction(resources.getString(R.string.favourites_move_left)) {
                                it()
                                true
                            }
                        },
                        onMoveRight?.let {
                            CustomAccessibilityAction(resources.getString(R.string.favourites_move_right)) {
                                it()
                                true
                            }
                        },
                    )
                }
                .padding(vertical = 4.dp),
        ) {
            FilledTonalIconButton(
                modifier = Modifier.size(64.dp),
                shape = iconShape(interactionSource, held = menuExpanded || dragging),
                interactionSource = interactionSource,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = tile.container,
                    contentColor = tile.content,
                ),
                onClick = onOpen,
            ) {
                if (presentation is ResourcePresentation<*>) {
                    Icon(
                        imageVector = presentation.icon,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                    )
                } else {
                    ArgoCdLogo()
                }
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

        DropdownMenuPopup(expanded = menuExpanded, onDismissRequest = onDismissMenu) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                DropdownMenuItem(
                    shape = MenuDefaults.itemShape(0, 1).shape,
                    text = { Text(stringResource(R.string.favourites_remove_from_favourites)) },
                    leadingIcon = {
                        Icon(
                            AppIcons.Outlined.DeleteOutline,
                            contentDescription = null,
                        )
                    },
                    onClick = {
                        onDismissMenu()
                        onRemove()
                    },
                )
            }
        }
    }
}

/** Edit tile; opens the sheet where favourites are ticked on and off. */
@Composable
private fun EditTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(interactionSource, indication = null, onClick = onClick)
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            OutlinedIconButton(
                modifier = Modifier.size(64.dp),
                shape = iconShape(interactionSource),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                interactionSource = interactionSource,
                onClick = onClick,
            ) {
                Icon(
                    imageVector = AppIcons.Outlined.Edit,
                    contentDescription = stringResource(R.string.favourites_edit_favourites),
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.common_edit),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Every resource kind and integration with a checkbox: ticked ones are favourites. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditFavouritesSheet(
    favourites: List<Favourite>,
    customResources: List<GenericPresentation>,
    onAddFavourite: (Favourite) -> Unit,
    onRemoveFavourite: (Favourite) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    val favouriteKeys = favourites.mapTo(HashSet()) { it.key }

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
                text = stringResource(R.string.favourites_edit_favourites),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            SheetMessage(stringResource(R.string.favourites_selected, favourites.size))
            val groups = ResourceCatalog.groupsWith(customResources).map { stringResource(it.title) to it.resources } +
                (stringResource(R.string.common_integration) to listOf(ArgoCdFavourite))
            groups.forEach { (title, items) ->
                EditableGroup(
                    title = title,
                    items = items,
                    favouriteKeys = favouriteKeys,
                    onToggle = { presentation, isFavourite ->
                        if (isFavourite) {
                            onRemoveFavourite(presentation)
                        } else {
                            onAddFavourite(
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
    items: List<Favourite>,
    favouriteKeys: Set<String>,
    onToggle: (Favourite, isFavourite: Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        ResourceGroupHeader(title = title, lastRefreshedAt = null)
        items.forEachIndexed { index, presentation ->
            val isFavourite = presentation.key in favouriteKeys
            ResourcePreferenceCard(
                title = presentation.title,
                subtitle = presentation.description.text(),
                icon = (presentation as? ResourcePresentation<*>)?.icon,
                leading = if (presentation is ResourcePresentation<*>) null else ({ ArgoCdLogo() }),
                colors = segmentedListItemColors(MaterialTheme.colorScheme.surfaceContainerHigh),
                onClick = { onToggle(presentation, isFavourite) },
                shapes = ListItemDefaults.segmentedShapes(
                    index = index,
                    count = items.size,
                ),
                modifier = Modifier.fillMaxWidth(),
                trailing = {
                    Checkbox(checked = isFavourite, onCheckedChange = null)
                },
            )
        }
    }
}

/** Never tinted, see legal/TRADEMARK-NOTICE.md. */
@Composable
private fun ArgoCdLogo() {
    Image(
        painter = painterResource(R.drawable.argocd),
        contentDescription = null,
        modifier = Modifier.size(40.dp),
    )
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
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.full,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppIcons.Outlined.StarBorder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(44.dp),
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = stringResource(R.string.favourites_no_favourites_yet),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(onClick = onAdd, shapes = ButtonDefaults.shapes()) {
                Icon(
                    imageVector = AppIcons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.common_add))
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
            customResources = emptyList(),
            lastRefreshedAt = System.currentTimeMillis(),
            onOpen = {},
            onAddFavourite = {},
            onRemoveFavourite = {},
            onMoveFavourite = { _, _ -> },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun FavouritesSectionEmptyPreview() {
    KubeNexusTheme {
        FavouritesSection(
            favourites = emptyList(),
            customResources = emptyList(),
            lastRefreshedAt = null,
            onOpen = {},
            onAddFavourite = {},
            onRemoveFavourite = {},
            onMoveFavourite = { _, _ -> },
        )
    }
}
