package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButtonSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.explore.SchemaNode
import dev.hridaya.kubenexus.domain.explore.SchemaType
import dev.hridaya.kubenexus.presentation.common.JsonPath
import dev.hridaya.kubenexus.presentation.common.asType
import dev.hridaya.kubenexus.presentation.common.displayText
import dev.hridaya.kubenexus.presentation.common.emptyValue
import dev.hridaya.kubenexus.presentation.common.modify
import dev.hridaya.kubenexus.presentation.common.summary
import dev.hridaya.kubenexus.ui.icons.AppIcons
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/** Levels that are inset from their parent; deeper ones keep the width. */
private const val MAX_INSETS = 3

private class TreeActions(
    val open: (JsonNode) -> Unit,
    val add: (JsonNode) -> Unit,
    val replace: (JsonPath, JsonElement?) -> Unit,
)

/**
 * A JSON object to edit, read the way the detail screen reads it: a card for every object or
 * list, and a row for every value that opens to be changed on its own. [onChange] is handed
 * the whole new document. With a [schema], fields are offered by name and values by their type.
 */
@Composable
fun JsonTree(
    root: JsonObject,
    onChange: (JsonObject) -> Unit,
    modifier: Modifier = Modifier,
    schema: SchemaNode? = null,
) {
    val latestRoot by rememberUpdatedState(root)
    val latestOnChange by rememberUpdatedState(onChange)
    // Kept only while composed: the text being edited must never reach saved state.
    var editing by remember { mutableStateOf<JsonNode?>(null) }
    var addingTo by remember { mutableStateOf<JsonNode?>(null) }
    // A field on its way in, with where it goes; it joins the document once it has a value.
    var filling by remember { mutableStateOf<Pair<JsonNode, JsonNode>?>(null) }
    fun insert(parent: JsonNode, key: String, value: JsonElement) {
        val updated = latestRoot.modify(parent.path) { container ->
            when (container) {
                is JsonObject -> JsonObject(container + (key to value))
                is JsonArray -> JsonArray(container + value)
                else -> container
            }
        }
        (updated as? JsonObject)?.let { latestOnChange(it) }
    }

    fun add(parent: JsonNode, key: String, type: SchemaType) {
        val empty = type.emptyValue()
        if (empty != null) {
            insert(parent, key, empty)
        } else {
            val name = if (parent.value is JsonArray) "${parent.label} #${key.toInt() + 1}" else null
            val field = parent.child(key, JsonNull, name)
            filling = parent to field.copy(schema = field.schema.asType(type))
        }
    }

    val actions = remember {
        TreeActions(
            open = { editing = it },
            add = { node ->
                val itemType = node.schema?.items?.type?.takeIf { it != SchemaType.ANY }
                if (node.value is JsonArray && itemType != null) {
                    add(node, node.value.size.toString(), itemType)
                } else {
                    addingTo = node
                }
            },
            replace = { path, new ->
                (latestRoot.modify(path) { new } as? JsonObject)?.let { latestOnChange(it) }
            },
        )
    }

    val top = JsonNode(emptyList(), emptyList(), root, schema)
    val (sections, plain) = top.children()
        .partition { it.value is JsonObject || it.value is JsonArray }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = modifier.fillMaxWidth()) {
        if (plain.isNotEmpty()) {
            TreeCard { plain.forEach { key(it.label) { ValueRow(it, actions) } } }
        }
        sections.forEach { section ->
            key(section.path) { TreeCard { Section(section, actions) } }
        }
        TextButton(onClick = { addingTo = top }, shapes = ButtonDefaults.shapes()) {
            Icon(AppIcons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.common_add_section_or_field), modifier = Modifier.padding(start = 6.dp))
        }
    }

    editing?.let { node ->
        EditValueDialog(
            node = node,
            onDismiss = { editing = null },
            onDone = { new ->
                editing = null
                if (new != node.value) actions.replace(node.path, new)
            },
            onRemove = {
                editing = null
                actions.replace(node.path, null)
            },
        )
    }
    addingTo?.let { node ->
        AddEntryDialog(
            node = node,
            onDismiss = { addingTo = null },
            onAdd = { name, type ->
                addingTo = null
                add(node, name, type)
            },
        )
    }
    filling?.let { (parent, field) ->
        EditValueDialog(
            node = field,
            onDismiss = { filling = null },
            onDone = { value ->
                filling = null
                insert(parent, field.path.last(), value)
            },
            onRemove = null,
        )
    }
}

@Composable
private fun TreeCard(content: @Composable () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) { content() }
    }
}

@Composable
private fun Section(node: JsonNode, actions: TreeActions) {
    // Inside a container the inset already supplies the rest, so text and buttons line up
    // with the rows around it.
    val isNested = node.path.size > 1
    var isExpanded by rememberSaveable(node.path.joinToString("/")) {
        mutableStateOf(node.path.size <= 1)
    }
    var isMenuOpen by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "jsonSectionChevron",
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button) { isExpanded = !isExpanded }
                .padding(start = if (isNested) 8.dp else 16.dp, end = if (isNested) 4.dp else 12.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp),
            ) {
                Text(
                    text = node.label,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.semantics { heading() },
                )
                // Says what is inside, so a section need not be opened to find out.
                if (!isExpanded) {
                    Text(
                        text = node.value.summary(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            val leading = ButtonGroupDefaults.connectedLeadingButtonShapes()
            val trailing = ButtonGroupDefaults.connectedTrailingButtonShapes()
            // Wide enough that no touch-target padding splits the pair.
            val segment = Modifier.size(width = 48.dp, height = 32.dp)
            val segmentColors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                FilledTonalIconButton(
                    onClick = { isExpanded = !isExpanded },
                    shapes = IconButtonShapes(leading.shape, leading.pressedShape),
                    modifier = segment,
                    colors = segmentColors,
                ) {
                    Icon(
                        imageVector = AppIcons.Filled.KeyboardArrowDown,
                        contentDescription = if (isExpanded) {
                            stringResource(R.string.common_collapse_named, node.label)
                        } else {
                            stringResource(R.string.common_expand_named, node.label)
                        },
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(rotation),
                    )
                }
                Box {
                    FilledTonalIconButton(
                        onClick = { isMenuOpen = true },
                        shapes = IconButtonShapes(trailing.shape, trailing.pressedShape),
                        modifier = segment,
                        colors = segmentColors,
                    ) {
                        Icon(
                            imageVector = AppIcons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.common_options_for_named, node.label),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    OverflowMenu(
                        expanded = isMenuOpen,
                        onDismiss = { isMenuOpen = false },
                        items = listOfNotNull(
                            OverflowItem(
                                label = stringResource(
                                    if (node.value is JsonObject) {
                                        R.string.common_add_field
                                    } else {
                                        R.string.common_add_item
                                    },
                                ),
                                icon = AppIcons.Outlined.Add,
                                onClick = {
                                    isExpanded = true
                                    actions.add(node)
                                },
                            ),
                            // The server puts metadata back, so offering to remove it would mislead.
                            OverflowItem(
                                label = stringResource(R.string.common_remove),
                                icon = AppIcons.Outlined.Delete,
                                onClick = { actions.replace(node.path, null) },
                                isDestructive = true,
                            ).takeIf { node.path != listOf("metadata") },
                        ),
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
            exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        ) {
            Column {
                val children = node.children()
                children.forEachIndexed { index, child ->
                    key(child.path.last()) {
                        if (child.isContainer) {
                            // Neighboring entries sit together as one segmented group.
                            val before = children.take(index).takeLastWhile { it.isContainer }.size
                            val after = children.drop(index + 1).takeWhile { it.isContainer }.size
                            NestedSection(
                                child,
                                actions,
                                position = before,
                                count = before + 1 + after,
                            )
                        } else {
                            ValueRow(child, actions)
                        }
                    }
                }
            }
        }
    }
}

private val JsonNode.isContainer: Boolean
    get() = value is JsonObject || value is JsonArray

/** A section inside another, in its own accordion container. */
@Composable
private fun NestedSection(node: JsonNode, actions: TreeActions, position: Int, count: Int) {
    val inset = if (node.path.size <= MAX_INSETS + 1) 8.dp else 0.dp
    Surface(
        shape = ListItemDefaults.segmentedShapes(index = position, count = count).shape,
        // Alternates, so a container stands out from the one holding it.
        color = if (node.path.size % 2 == 0) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = inset)
            .padding(top = if (position == 0) 4.dp else ListItemDefaults.SegmentedGap)
            .padding(bottom = if (position == count - 1) 4.dp else 0.dp),
    ) {
        Section(node, actions)
    }
}

@Composable
private fun ValueRow(node: JsonNode, actions: TreeActions) {
    val value = node.value as JsonPrimitive
    val isChecked = value.booleanOrNull.takeUnless { value.isString }
    ListItem(
        // A yes/no value is shown by its buttons, so the name is all the text it needs.
        overlineContent = if (isChecked == null) {
            { Text(node.label) }
        } else {
            null
        },
        trailingContent = isChecked?.let {
            {
                SingleChoiceButtonGroup(
                    options = listOf(true, false),
                    selected = it,
                    label = { value -> value.toString() },
                    onSelect = { new -> actions.replace(node.path, JsonPrimitive(new)) },
                    buttonSize = ToggleButtonSize.ExtraSmall,
                    modifier = Modifier.width(144.dp),
                )
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(role = Role.Button) { actions.open(node) },
    ) {
        Text(
            text = if (isChecked == null) value.displayText() else node.label,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = if (isChecked == null) FontFamily.Monospace else null,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
