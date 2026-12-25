package dev.hridaya.kubenexus.presentation.common

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/** A tree of maps, lists and plain values, as the domain keeps an object, as JSON. */
internal fun Map<String, Any?>.toJson(): JsonObject = JsonObject(mapValues { jsonOf(it.value) })

internal fun jsonOf(value: Any?): JsonElement = when (value) {
    null -> JsonNull
    is Map<*, *> -> JsonObject(value.entries.associate { (key, child) -> key.toString() to jsonOf(child) })
    is List<*> -> JsonArray(value.map(::jsonOf))
    is Number -> JsonPrimitive(value)
    is Boolean -> JsonPrimitive(value)
    else -> JsonPrimitive(value.toString())
}

/** The reverse of [toJson]. */
internal fun JsonObject.toTree(): Map<String, Any?> = mapValues { treeOf(it.value) }

private fun treeOf(element: JsonElement): Any? = when (element) {
    JsonNull -> null
    is JsonObject -> element.toTree()
    is JsonArray -> element.map(::treeOf)
    is JsonPrimitive -> if (element.isString) {
        element.content
    } else {
        element.booleanOrNull ?: element.longOrNull ?: element.doubleOrNull ?: element.content
    }
}
