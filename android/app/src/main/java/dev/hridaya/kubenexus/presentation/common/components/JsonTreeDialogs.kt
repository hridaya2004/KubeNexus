package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.explore.SchemaType
import dev.hridaya.kubenexus.presentation.common.TYPED_IN
import dev.hridaya.kubenexus.presentation.common.displayText
import dev.hridaya.kubenexus.presentation.common.parse
import dev.hridaya.kubenexus.ui.icons.AppIcons
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/** How the value is typed in, by the schema or else by what it is now; null when it is not. */
private fun JsonNode.inputType(): SchemaType? {
    val primitive = value as? JsonPrimitive
    return schema?.type?.takeIf { it in TYPED_IN } ?: when {
        primitive == null || primitive is JsonNull -> null
        primitive.isString -> SchemaType.TEXT
        primitive.booleanOrNull != null -> null
        else -> SchemaType.NUMBER
    }
}

/**
 * Changes one value, or gives a new field its first when there is no [onRemove]. Nothing
 * reaches the document until Done.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditValueDialog(
    node: JsonNode,
    onDismiss: () -> Unit,
    onDone: (JsonElement) -> Unit,
    onRemove: (() -> Unit)?,
) {
    val value = node.value as JsonPrimitive
    val initial = if (value is JsonNull) "" else value.content
    var text by remember(node.path) { mutableStateOf(initial) }
    val type = node.inputType()
    val isNumber = type == SchemaType.INTEGER || type == SchemaType.NUMBER
    val choices = node.schema?.choices.orEmpty()
    // Text left as it was keeps the original element, so a number is never reformatted.
    val result = when {
        text == initial && onRemove != null -> value
        choices.isNotEmpty() && text !in choices -> null
        else -> type?.parse(text)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        // A stray tap must not throw away what has been typed.
        properties = DialogProperties(dismissOnClickOutside = false),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(
                        if (onRemove != null) {
                            R.string.common_edit_value
                        } else {
                            R.string.common_add_field
                        },
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                if (onRemove != null) {
                    IconButton(onClick = onRemove, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            imageVector = AppIcons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.common_remove_field),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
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
                if (choices.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        choices.forEach { choice ->
                            FilterChip(
                                selected = text == choice,
                                onClick = { text = choice },
                                label = { Text(choice.ifEmpty { "\"\"" }) },
                                shapes = FilterChipDefaults.shapes(),
                            )
                        }
                    }
                } else if (type != null) {
                    AppTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text(stringResource(R.string.common_value)) },
                        isError = result == null && text != initial,
                        singleLine = isNumber,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = when (type) {
                                SchemaType.INTEGER -> KeyboardType.Number
                                SchemaType.NUMBER -> KeyboardType.Decimal
                                else -> KeyboardType.Text
                            },
                        ),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text(text = value.displayText(), fontFamily = FontFamily.Monospace)
                }
                node.schema?.description?.takeIf { it.isNotEmpty() }?.let {
                    Spacer(modifier = Modifier.height(16.dp))
                    ExplainDescriptionText(text = it, style = MaterialTheme.typography.bodySmall)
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

private val NEW_VALUE_TYPES = listOf(
    SchemaType.TEXT to R.string.common_text,
    SchemaType.NUMBER to R.string.common_number,
    SchemaType.BOOLEAN to R.string.common_yes_no,
    SchemaType.OBJECT to R.string.common_object,
    SchemaType.LIST to R.string.common_list,
)

/**
 * Names a new entry, picking from the fields the cluster knows where it says which there are.
 * The type is only asked for when the cluster does not give it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddEntryDialog(
    node: JsonNode,
    onDismiss: () -> Unit,
    onAdd: (key: String, type: SchemaType) -> Unit,
) {
    var key by remember { mutableStateOf("") }
    var chosenType by remember { mutableStateOf(SchemaType.TEXT) }
    val existing = node.value as? JsonObject
    val fields = remember(node) {
        node.schema?.fields.orEmpty()
            .filterKeys { it !in existing.orEmpty() && node.path + it !in FIXED_PATHS }
    }
    val keyError = when {
        existing == null -> null
        key.isBlank() -> stringResource(R.string.common_required)
        key in existing -> stringResource(R.string.common_already_there)
        else -> null
    }
    val knownType = node.schema?.child(key)?.type?.takeIf { it != SchemaType.ANY }
    val matches = fields.filterKeys { it.contains(key.trim(), ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (existing != null) R.string.common_add_field else R.string.common_add_item))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (existing != null) {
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
                if (knownType == null && (key.isNotBlank() || fields.isEmpty())) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NEW_VALUE_TYPES.forEach { (type, label) ->
                            FilterChip(
                                selected = chosenType == type,
                                onClick = { chosenType = type },
                                label = { Text(stringResource(label)) },
                                shapes = FilterChipDefaults.shapes(),
                            )
                        }
                    }
                }
                if (matches.isNotEmpty()) {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(matches.entries.toList(), key = { it.key }) { (name, field) ->
                            FieldOption(
                                name = name,
                                description = field.description,
                                onClick = {
                                    // A field of unknown type stays here to be given one.
                                    if (field.type == SchemaType.ANY) key = name else onAdd(name, field.type)
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val name = if (node.value is JsonArray) node.value.size.toString() else key
                    onAdd(name, knownType ?: chosenType)
                },
                enabled = keyError == null,
                shapes = ButtonDefaults.shapes(),
            ) { Text(stringResource(R.string.common_add)) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shapes = ButtonDefaults.shapes(),
            ) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}

@Composable
private fun FieldOption(name: String, description: String, onClick: () -> Unit) {
    ListItem(
        supportingContent = if (description.isEmpty()) {
            null
        } else {
            { Text(description, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
    ) {
        Text(text = name, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
    }
}
