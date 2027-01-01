package dev.hridaya.kubenexus.presentation.favorites

import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.defaultTileColors
import dev.hridaya.kubenexus.presentation.common.components.iconShape
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.resources.Favorite
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.ui.icons.AppIcons
import kotlinx.coroutines.launch

private val MIN_CELL_WIDTH = 76.dp
private val CELL_GAP = 4.dp
private val ROW_GAP = 16.dp
private val GRID_PADDING = 4.dp
private const val DRAG_SCALE = 1.1f

/**
 * Launcher-style grid: long-press an item for its menu, or long-press and drag it to a new slot
 * while the others slide out of the way. The new order is saved on release.
 */
@Composable
internal fun FavoritesGrid(
    favorites: List<Favorite>,
    onOpen: (Favorite) -> Unit,
    onRemoveFavorite: (Favorite) -> Unit,
    onMoveFavorite: (Favorite, toIndex: Int) -> Unit,
    onEdit: () -> Unit,
) {
    var order by remember(favorites) { mutableStateOf(favorites) }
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
                    .pointerInput(favorites, columns) {
                        val gap = CELL_GAP.toPx()
                        val rowGap = ROW_GAP.toPx()

                        // Every cell has the same size: the grid holds the favorites plus Edit.
                        fun cell(): Size {
                            val rows = (favorites.size + columns) / columns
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
                            var change = awaitHeldChange(longPress.id)
                            while (change != null) {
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
                                change = awaitHeldChange(longPress.id)
                            }

                            val toIndex = order.indexOf(dragged)
                            if (toIndex != favorites.indexOf(dragged)) {
                                onMoveFavorite(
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
                        FavoriteTile(
                            presentation = presentation,
                            menuExpanded = menuKey == itemKey,
                            dragging = dragKey == itemKey,
                            onShowMenu = { menuKey = itemKey },
                            onDismissMenu = { menuKey = null },
                            onOpen = { onOpen(presentation) },
                            onRemove = { onRemoveFavorite(presentation) },
                            onMoveLeft = if (index > 0) {
                                { onMoveFavorite(presentation, index - 1) }
                            } else {
                                null
                            },
                            onMoveRight = if (index < order.lastIndex) {
                                { onMoveFavorite(presentation, index + 1) }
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
 * The next change of the held pointer [id], or null once it lifts. Consumed in the initial pass,
 * before the item sees it, so releasing a held item never clicks it.
 */
private suspend fun AwaitPointerEventScope.awaitHeldChange(id: PointerId): PointerInputChange? =
    awaitPointerEvent(PointerEventPass.Initial).changes
        .firstOrNull { it.id == id }
        ?.apply { consume() }
        ?.takeIf { it.pressed }

/**
 * Tile with icon inside and title label below. [FavoritesGrid] handles long-press and
 * drag; the semantics give TalkBack the same menu and moves.
 */
@Composable
private fun FavoriteTile(
    presentation: Favorite,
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
                    onLongClick(label = resources.getString(R.string.favorites_show_options)) {
                        onShowMenu()
                        true
                    }
                    customActions = listOfNotNull(
                        onMoveLeft?.let {
                            CustomAccessibilityAction(resources.getString(R.string.favorites_move_left)) {
                                it()
                                true
                            }
                        },
                        onMoveRight?.let {
                            CustomAccessibilityAction(resources.getString(R.string.favorites_move_right)) {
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
                Icon(
                    imageVector = presentation.icon(),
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

        DropdownMenuPopup(expanded = menuExpanded, onDismissRequest = onDismissMenu) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
                DropdownMenuItem(
                    shape = MenuDefaults.itemShape(0, 1).shape,
                    text = { Text(stringResource(R.string.favorites_remove_from_favorites)) },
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

/** Edit tile; opens the sheet where favorites are ticked on and off. */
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
                    contentDescription = stringResource(R.string.favorites_edit_favorites),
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

@Composable
internal fun Favorite.icon(): ImageVector =
    (this as? ResourcePresentation<*>)?.icon ?: ImageVector.vectorResource(R.drawable.argocd_monochrome)
