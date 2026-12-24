package dev.hridaya.kubenexus.presentation.common.components

import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.JsonPath
import dev.hridaya.kubenexus.presentation.common.displayText
import dev.hridaya.kubenexus.presentation.common.fieldLabel
import dev.hridaya.kubenexus.presentation.common.modify
import dev.hridaya.kubenexus.presentation.common.summary
import dev.hridaya.kubenexus.ui.icons.AppIcons
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/** What the server will not let change. They stay in the document; only their rows are left out. */
private val FIXED_PATHS = setOf(
    listOf("apiVersion"),
    listOf("kind"),
    listOf("metadata", "name"),
    listOf("metadata", "namespace"),
)

/** Levels that are inset from their parent; deeper ones keep the width. */
private const val MAX_INSETS = 3

/** A node of the document, with the readable names leading to it. */
private data class Node(val path: JsonPath, val names: List<String>, val value: JsonElement) {
    val label: String get() = names.lastOrNull().orEmpty()
}

private fun Node.children(): List<Node> = when (value) {
    is JsonObject -> value.map { (childKey, child) ->
        Node(path + childKey, names + fieldLabel(path.lastOrNull().orEmpty(), childKey), child)
    }

    is JsonArray -> value.mapIndexed { index, child ->
        val name = ((child as? JsonObject)?.get("name") as? JsonPrimitive)?.content
        Node(path + index.toString(), names + (name ?: "$label #${index + 1}"), child)
    }

    else -> emptyList()
}.filter { it.path !in FIXED_PATHS }

private class TreeActions(
    val open: (Node) -> Unit,
    val add: (Node) -> Unit,
    val set: (JsonPath, JsonElement?) -> Unit,
)

/**
 * A JSON object to edit, read the way the detail screen reads it: a card for every object or
 * list, and a row for every value that opens to be changed on its own. [onChange] is handed
 * the whole new document.
 */
@Composable
fun JsonTree(
    root: JsonObject,
    onChange: (JsonObject) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestRoot by rememberUpdatedState(root)
    val latestOnChange by rememberUpdatedState(onChange)
    // Kept only while composed: the text being edited must never reach saved state.
    var editing by remember { mutableStateOf<Node?>(null) }
    var addingTo by remember { mutableStateOf<Node?>(null) }
    val actions = remember {
        TreeActions(
            open = { editing = it },
            add = { addingTo = it },
            set = { path, new ->
                (latestRoot.modify(path) { new } as? JsonObject)?.let { latestOnChange(it) }
            },
        )
    }

    val top = Node(emptyList(), emptyList(), root)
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
                if (new != node.value) actions.set(node.path, new)
            },
            onRemove = {
                editing = null
                actions.set(node.path, null)
            },
        )
    }
    addingTo?.let { node ->
        AddEntryDialog(
            existingKeys = (node.value as? JsonObject)?.keys,
            onDismiss = { addingTo = null },
            onAdd = { name, added ->
                addingTo = null
                val new = when (val container = node.value) {
                    is JsonObject -> JsonObject(container + (name to added))
                    is JsonArray -> JsonArray(container + added)
                    else -> container
                }
                if (node.path.isEmpty()) latestOnChange(new as JsonObject) else actions.set(
                    node.path,
                    new
                )
            },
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
private fun Section(node: Node, actions: TreeActions) {
    // Inside a container the inset already supplies the rest, so text and buttons line up
    // with the rows around it.
    val nested = node.path.size > 1
    var expanded by rememberSaveable(node.path.joinToString("/")) {
        mutableStateOf(node.path.size <= 1)
    }
    var menuOpen by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "jsonSectionChevron",
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button) { expanded = !expanded }
                .padding(start = if (nested) 8.dp else 16.dp, end = if (nested) 4.dp else 12.dp),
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
                if (!expanded) {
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
                    onClick = { expanded = !expanded },
                    shapes = IconButtonShapes(leading.shape, leading.pressedShape),
                    modifier = segment,
                    colors = segmentColors,
                ) {
                    Icon(
                        imageVector = AppIcons.Filled.KeyboardArrowDown,
                        contentDescription = if (expanded) {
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
                        onClick = { menuOpen = true },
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
                        expanded = menuOpen,
                        onDismiss = { menuOpen = false },
                        items = listOfNotNull(
                            OverflowItem(
                                label = stringResource(
                                    if (node.value is JsonObject) R.string.common_add_field
                                    else R.string.common_add_item,
                                ),
                                icon = AppIcons.Outlined.Add,
                                onClick = {
                                    expanded = true
                                    actions.add(node)
                                },
                            ),
                            // The server puts metadata back, so offering to remove it would mislead.
                            OverflowItem(
                                label = stringResource(R.string.common_remove),
                                icon = AppIcons.Outlined.Delete,
                                onClick = { actions.set(node.path, null) },
                                isDestructive = true,
                            ).takeIf { node.path != listOf("metadata") },
                        ),
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = expanded,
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
                            // Neighbouring entries sit together as one segmented group.
                            val before = children.take(index).takeLastWhile { it.isContainer }.size
                            val after = children.drop(index + 1).takeWhile { it.isContainer }.size
                            NestedSection(
                                child,
                                actions,
                                position = before,
                                count = before + 1 + after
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

private val Node.isContainer: Boolean
    get() = value is JsonObject || value is JsonArray

/** A section inside another, in its own accordion container. */
@Composable
private fun NestedSection(node: Node, actions: TreeActions, position: Int, count: Int) {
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
private fun ValueRow(node: Node, actions: TreeActions) {
    val value = node.value as JsonPrimitive
    val checked = value.booleanOrNull.takeUnless { value.isString }
    ListItem(
        // A yes/no value is shown by its buttons, so the name is all the text it needs.
        overlineContent = if (checked == null) {
            { Text(node.label) }
        } else {
            null
        },
        trailingContent = checked?.let {
            {
                SingleChoiceButtonGroup(
                    options = listOf(true, false),
                    selected = it,
                    label = { value -> value.toString() },
                    onSelect = { new -> actions.set(node.path, JsonPrimitive(new)) },
                    buttonSize = ToggleButtonSize.ExtraSmall,
                    modifier = Modifier.width(144.dp),
                )
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(role = Role.Button) { actions.open(node) },
    ) {
        Text(
            text = if (checked == null) value.displayText() else node.label,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = if (checked == null) FontFamily.Monospace else null,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Changes one value. Nothing reaches the document until Done. */
@Composable
private fun EditValueDialog(
    node: Node,
    onDismiss: () -> Unit,
    onDone: (JsonElement) -> Unit,
    onRemove: () -> Unit,
) {
    val value = node.value as JsonPrimitive
    val initial = if (value is JsonNull) "" else value.content
    var text by remember(node.path) { mutableStateOf(initial) }
    val isNumber = !value.isString && value !is JsonNull && value.booleanOrNull == null
    val editable = value.isString || isNumber
    // Text left as it was keeps the original element, so a number is never reformatted.
    val result = when {
        text == initial -> value
        value.isString -> JsonPrimitive(text)
        else -> parseNumber(text)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        // A stray tap must not throw away what has been typed.
        properties = DialogProperties(dismissOnClickOutside = false),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.common_edit_value),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRemove, shapes = IconButtonDefaults.shapes()) {
                    Icon(
                        imageVector = AppIcons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.common_remove_field),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        text = {
            // The key sits here rather than in the title, which does not scroll.
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (node.path.size > 1) {
                    Text(
                        text = node.path.dropLast(1).joinToString(" \u203a "),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = node.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(16.dp))
                if (editable) {
                    AppTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text(stringResource(R.string.common_value)) },
                        isError = result == null,
                        singleLine = isNumber,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (isNumber) KeyboardType.Decimal else KeyboardType.Text,
                        ),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text(text = value.displayText(), fontFamily = FontFamily.Monospace)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { result?.let(onDone) },
                enabled = result != null,
                shapes = ButtonDefaults.shapes(),
            ) { Text(stringResource(R.string.common_done)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}

private fun parseNumber(text: String): JsonPrimitive? =
    text.toLongOrNull()?.let(::JsonPrimitive)
        ?: text.toDoubleOrNull()?.takeIf { it.isFinite() }?.let(::JsonPrimitive)

private enum class NewValueType(@param:StringRes val label: Int, val default: () -> JsonElement) {
    Text(R.string.common_text, { JsonPrimitive("") }),
    Number(R.string.common_number, { JsonPrimitive(0) }),
    Switch(R.string.common_yes_no, { JsonPrimitive(false) }),
    Object(R.string.common_object, { JsonObject(emptyMap()) }),
    List(R.string.common_list, { JsonArray(emptyList()) }),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEntryDialog(
    existingKeys: Set<String>?,
    onDismiss: () -> Unit,
    onAdd: (key: String, value: JsonElement) -> Unit,
) {
    var key by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(NewValueType.Text) }
    val needsKey = existingKeys != null
    val keyError = when {
        !needsKey -> null
        key.isBlank() -> stringResource(R.string.common_required)
        key in existingKeys.orEmpty() -> stringResource(R.string.common_already_there)
        else -> null
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (needsKey) R.string.common_add_field else R.string.common_add_item)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (needsKey) {
                    AppTextField(
                        value = key,
                        onValueChange = { key = it },
                        label = { Text(stringResource(R.string.common_name)) },
                        isError = key.isNotEmpty() && keyError != null,
                        supportingText = if (key.isNotEmpty()) keyError?.let { { Text(it) } } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NewValueType.entries.forEach { option ->
                        FilterChip(
                            selected = type == option,
                            onClick = { type = option },
                            label = { Text(stringResource(option.label)) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAdd(key, type.default()) },
                enabled = keyError == null,
                shapes = ButtonDefaults.shapes()
            ) { Text(stringResource(R.string.common_add)) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shapes = ButtonDefaults.shapes()
            ) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}
