package dev.hridaya.kubenexus.presentation.common

import dev.hridaya.kubenexus.domain.explore.SchemaNode
import dev.hridaya.kubenexus.domain.explore.SchemaType
import dev.hridaya.kubenexus.domain.explore.read
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** The types whose values are typed in, rather than switched or built up from entries. */
internal val TYPED_IN = setOf(
    SchemaType.TEXT,
    SchemaType.INTEGER,
    SchemaType.NUMBER,
    SchemaType.INTEGER_OR_TEXT,
)

/** This node, or one of the [type] the user chose where the cluster does not say. */
internal fun SchemaNode?.asType(type: SchemaType): SchemaNode =
    this?.takeIf { it.type == type } ?: SchemaNode(type, this?.description.orEmpty())

/** What a new field of this type starts as, or null when its value has to be typed in first. */
internal fun SchemaType.emptyValue(): JsonElement? = when (this) {
    SchemaType.BOOLEAN -> JsonPrimitive(false)
    SchemaType.OBJECT -> JsonObject(emptyMap())
    SchemaType.LIST -> JsonArray(emptyList())
    else -> null
}

/** [text] as a value of this type, or null when it is not one. */
internal fun SchemaType.parse(text: String): JsonPrimitive? =
    read(text)?.let(::jsonOf) as? JsonPrimitive
