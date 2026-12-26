package dev.hridaya.kubenexus.presentation.common

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * One value that differs between two versions of an object. [trail] is where it sits, in
 * readable names; [before] is null for something added and [after] for something removed.
 */
data class FieldChange(
    val trail: List<String>,
    val before: JsonElement?,
    val after: JsonElement?,
    /** The field's own name, which decides whether the keys under it are shown as written. */
    val key: String = "",
) {
    val label: String get() = trail.lastOrNull().orEmpty()
    val group: String get() = trail.dropLast(1).joinToString(" \u203a ")
}

/**
 * The leaf-level differences from [before] to [after]. Lists are matched on their equal ends
 * first, so removing one item reads as one removal and not as every later item changing.
 */
fun diffJson(before: JsonElement, after: JsonElement): List<FieldChange> =
    diff(before, after, emptyList(), "")

private fun diff(
    before: JsonElement,
    after: JsonElement,
    trail: List<String>,
    key: String,
): List<FieldChange> = when {
    before == after -> emptyList()

    before is JsonObject && after is JsonObject ->
        (before.keys + after.keys).flatMap { child ->
            val path = trail + fieldLabel(key, child)
            val old = before[child]
            val new = after[child]
            if (old == null || new == null) {
                listOf(FieldChange(path, old, new, child))
            } else {
                diff(old, new, path, child)
            }
        }

    before is JsonArray && after is JsonArray -> diffLists(before, after, trail, key)

    else -> listOf(FieldChange(trail, before, after, key))
}

private fun diffLists(
    before: JsonArray,
    after: JsonArray,
    trail: List<String>,
    key: String,
): List<FieldChange> {
    val shorter = minOf(before.size, after.size)
    var start = 0
    while (start < shorter && before[start] == after[start]) start++
    var end = 0
    while (end < shorter - start && before[before.lastIndex - end] == after[after.lastIndex - end]) end++

    return (start until maxOf(before.size, after.size) - end).flatMap { index ->
        val old = before.getOrNull(index).takeIf { index < before.size - end }
        val new = after.getOrNull(index).takeIf { index < after.size - end }
        val name = (((new ?: old) as? JsonObject)?.get("name") as? JsonPrimitive)?.content
        val item = trail.lastOrNull().orEmpty() + (name?.let { ": $it" } ?: " #${index + 1}")
        val path = trail.dropLast(1) + item
        if (old == null || new == null) {
            listOf(FieldChange(path, old, new, key))
        } else {
            diff(old, new, path, key)
        }
    }
}

/** A value as the review shows it: strings unquoted, objects and lists as an outline. */
private fun JsonElement.shown(key: String): String = when (this) {
    is JsonPrimitive -> displayText()
    else -> outline(key).joinToString("\n") { row ->
        "  ".repeat(row.depth) + when (row) {
            is OutlineRow.Heading -> row.label
            is OutlineRow.Value -> "${row.label}: ${row.value}"
            is OutlineRow.Condition -> "${row.type}: ${row.status}"
        }
    }
}

/**
 * The two sides as text. When they would read the same, such as null and "None" or 1 and "1",
 * both are shown as JSON, so a change never looks like nothing changed.
 */
fun FieldChange.sides(): Pair<String?, String?> {
    val old = before?.shown(key)
    val new = after?.shown(key)
    val hasTypeChanged = before is JsonPrimitive && after is JsonPrimitive &&
        before.isString != after.isString
    return if (before != null && after != null && (old == new || hasTypeChanged)) {
        before.toString() to after.toString()
    } else {
        old to new
    }
}

/** Where [text] differs from [other]: what is left once their common ends are taken off. */
fun differingRange(text: String, other: String): IntRange {
    val start = text.commonPrefixWith(other).length
    val end = text.substring(start).commonSuffixWith(other.substring(start)).length
    return start until text.length - end
}
