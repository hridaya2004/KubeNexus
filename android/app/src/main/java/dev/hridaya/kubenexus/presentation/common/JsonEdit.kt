package dev.hridaya.kubenexus.presentation.common

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** Where a node sits in a document: an object's key or an array's index (as text) at each level. */
typealias JsonPath = List<String>

/**
 * This document with the node at [path] replaced by what [change] returns, or removed from its
 * parent when [change] returns null. The root cannot be removed, and a path that leads nowhere
 * changes nothing. Key order is kept.
 */
fun JsonElement.modify(path: JsonPath, change: (JsonElement) -> JsonElement?): JsonElement {
    if (path.isEmpty()) return change(this) ?: this
    val step = path.first()
    val rest = path.drop(1)
    return when (this) {
        is JsonObject -> {
            val child = this[step] ?: return this
            val updated = if (rest.isEmpty()) change(child) else child.modify(rest, change)
            JsonObject(if (updated == null) this - step else this + (step to updated))
        }

        is JsonArray -> {
            val index = step.toIntOrNull()?.takeIf { it in indices } ?: return this
            val updated =
                if (rest.isEmpty()) change(this[index]) else this[index].modify(rest, change)
            JsonArray(
                if (updated == null) {
                    filterIndexed { position, _ -> position != index }
                } else {
                    mapIndexed { position, old -> if (position == index) updated else old }
                },
            )
        }

        else -> this
    }
}
