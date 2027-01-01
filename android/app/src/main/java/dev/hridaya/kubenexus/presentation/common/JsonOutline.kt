package dev.hridaya.kubenexus.presentation.common

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Objects whose keys are names somebody chose, which are shown as written. */
private val VERBATIM_KEYS = setOf(
    "annotations", "data", "labels", "limits", "matchLabels", "nodeSelector", "requests",
    "selector", "stringData",
)

private const val NONE = "None"

/** Set but holding nothing, which Kubernetes often reads differently from unset. */
private const val EMPTY = "Empty"

/** A line of an object read as an outline. [path] tells it apart from every other line. */
sealed interface OutlineRow {
    val depth: Int
    val path: String

    /** Names what is indented under it. An [isList] heading only labels the items below it. */
    data class Heading(
        override val depth: Int,
        override val path: String,
        val label: String,
        val isList: Boolean = false,
    ) : OutlineRow

    /** [isVerbatim] when [label] is a key somebody chose rather than a humanized field name. */
    data class Value(
        override val depth: Int,
        override val path: String,
        val label: String,
        val value: String,
        val isVerbatim: Boolean = false,
    ) : OutlineRow

    /** A status condition. [status] is as reported; [changedAt] is its ISO timestamp. */
    data class Condition(
        override val depth: Int,
        override val path: String,
        val type: String,
        val status: String,
        val reason: String,
        val message: String,
        val changedAt: String,
    ) : OutlineRow
}

/** The rows under the field [name], without a heading for [name] itself. */
fun JsonElement.outline(name: String): List<OutlineRow> {
    val rows = mutableListOf<OutlineRow>()
    val title = friendlyName(name)
    when {
        this is JsonObject && isNotEmpty() -> rows.addFields(this, name, name, 0)
        this is JsonArray && isNotEmpty() -> rows.addField(title, name, name, this, 0)
        else -> rows += OutlineRow.Value(0, name, title, emptyText(this))
    }
    // A list at the top would otherwise repeat the section's own title.
    val first = rows.first()
    return if (this is JsonArray && first is OutlineRow.Heading && first.label == title) {
        rows.drop(1).map { it.outdented() }
    } else {
        rows
    }
}

internal fun OutlineRow.outdented(by: Int = 1): OutlineRow = when (this) {
    is OutlineRow.Heading -> copy(depth = depth - by)
    is OutlineRow.Value -> copy(depth = depth - by)
    is OutlineRow.Condition -> copy(depth = depth - by)
}

/** A top-level value that is not an object or list, as shown. */
fun JsonPrimitive.displayText(): String = when {
    this is JsonNull -> NONE
    content.isEmpty() -> EMPTY
    else -> content
}

private fun emptyText(value: JsonElement): String = when (value) {
    is JsonObject -> EMPTY
    is JsonPrimitive -> value.displayText()
    else -> NONE
}

internal fun fieldLabel(parent: String, key: String): String =
    if (parent in VERBATIM_KEYS) key else friendlyName(key)

private fun MutableList<OutlineRow>.addFields(
    fields: JsonObject,
    parent: String,
    path: String,
    depth: Int,
) {
    fields.forEach { (key, child) ->
        addField(fieldLabel(parent, key), key, "$path/$key", child, depth, parent in VERBATIM_KEYS)
    }
}

private fun MutableList<OutlineRow>.addField(
    label: String,
    key: String,
    path: String,
    value: JsonElement,
    depth: Int,
    verbatim: Boolean = false,
    list: Boolean = false,
) {
    when {
        value is JsonObject && value.isNotEmpty() -> addObject(label, key, path, value, depth, list)

        value !is JsonArray || value.isEmpty() ->
            add(OutlineRow.Value(depth, path, label, emptyText(value), verbatim))

        value.all { it is JsonPrimitive } -> {
            val lines = value.joinToString("\n") { (it as JsonPrimitive).displayText() }
            add(OutlineRow.Value(depth, path, label, lines, verbatim))
        }

        key == "conditions" && value.all { it is JsonObject && "type" in it && "status" in it } -> {
            add(OutlineRow.Heading(depth, path, label))
            value.forEachIndexed { index, item ->
                add(condition(item as JsonObject, "$path/$index", depth + 1))
            }
        }

        value.size == 1 -> {
            // The one item's name would be lost with its own heading, so this one carries it.
            val name = ((value.single() as? JsonObject)?.get("name") as? JsonPrimitive)?.contentOrNull
            val title = label + name?.let { ": $it" }.orEmpty()
            addField(title, key, "$path/0", value.single(), depth)
        }

        else -> {
            add(OutlineRow.Heading(depth, path, label, isList = true))
            value.forEachIndexed { index, item ->
                val fields = item as? JsonObject
                val title = listOf("name", "type", "kind")
                    .firstNotNullOfOrNull { (fields?.get(it) as? JsonPrimitive)?.contentOrNull }
                    ?: "$label ${index + 1}"
                addField(title, key, "$path/$index", item, depth + 1)
            }
        }
    }
}

/** An object holding only another object shares its heading, to save a level. */
private fun MutableList<OutlineRow>.addObject(
    label: String,
    key: String,
    path: String,
    value: JsonObject,
    depth: Int,
    list: Boolean = false,
) {
    var title = label
    var parent = key
    var fields = value
    var at = path
    while (fields.size == 1) {
        val (childKey, child) = fields.entries.single()
        if (child !is JsonObject || child.isEmpty()) break
        title = "$title \u203a ${fieldLabel(parent, childKey)}"
        parent = childKey
        fields = child
        at = "$at/$childKey"
    }
    add(OutlineRow.Heading(depth, path, title, list))
    addFields(fields, parent, at, depth + 1)
}

private fun condition(fields: JsonObject, path: String, depth: Int): OutlineRow {
    fun field(name: String) = (fields[name] as? JsonPrimitive)
        ?.takeIf { it !is JsonNull }
        ?.content
        .orEmpty()

    val type = field("type")
    return OutlineRow.Condition(
        depth = depth,
        path = path,
        type = friendlyName(type),
        status = field("status"),
        reason = field("reason").takeIf { it != type }.orEmpty(),
        message = field("message"),
        changedAt = field("lastTransitionTime"),
    )
}

/** What a collapsed object or list holds: its items' names, or its first few fields. */
fun JsonElement.summary(): String {
    fun nameOf(element: JsonElement) = when (element) {
        is JsonObject -> (element["name"] as? JsonPrimitive)?.contentOrNull
        is JsonPrimitive -> element.contentOrNull
        else -> null
    }

    val parts = when (this) {
        is JsonObject -> nameOf(this)?.let(::listOf) ?: keys.map(::friendlyName)
        is JsonArray -> map {
            nameOf(it) ?: ((it as? JsonObject)?.values?.firstNotNullOfOrNull(::nameOf)) ?: "Item"
        }

        is JsonPrimitive -> listOf(content)
    }
    return if (parts.isEmpty()) "Empty" else parts.joinToString(", ")
}

private val CAMEL_CASE = Regex("[a-zA-Z][a-zA-Z0-9]*")
private val WORD_BREAK = Regex("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z]{2})")

/** `parentRefs` as "Parent refs". Anything that is not one identifier is left as written. */
internal fun friendlyName(key: String): String {
    if (!CAMEL_CASE.matches(key)) return key
    return key.split(WORD_BREAK)
        .mapIndexed { index, word ->
            when {
                word.length > 1 && word.take(2).all { it.isUpperCase() } -> word
                index == 0 -> word.replaceFirstChar { it.uppercase() }
                else -> word.lowercase()
            }
        }
        .joinToString(" ")
}
