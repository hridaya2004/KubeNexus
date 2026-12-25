package dev.hridaya.kubenexus.domain.explore

enum class SchemaType {
    TEXT,
    INTEGER,
    NUMBER,

    /** A port or percentage: a number where it reads as one, and text otherwise. */
    INTEGER_OR_TEXT,
    BOOLEAN,
    OBJECT,
    LIST,

    /** The cluster does not say. */
    ANY,
}

/** [text] as a value of this type, or null when it is not one. */
fun SchemaType.read(text: String): Any? = when (this) {
    SchemaType.TEXT -> text
    SchemaType.INTEGER -> text.toLongOrNull()
    SchemaType.NUMBER -> text.toLongOrNull() ?: text.toDoubleOrNull()?.takeIf { it.isFinite() }
    SchemaType.INTEGER_OR_TEXT -> text.toLongOrNull() ?: text.takeIf { it.isNotBlank() }
    else -> null
}

/**
 * What a cluster says may stand at one place of an object. What lies below is only worked out
 * when asked for, since a schema can contain itself.
 */
class SchemaNode(
    val type: SchemaType,
    val description: String = "",
    /** The only values allowed, or empty when any value of [type] is. */
    val choices: List<String> = emptyList(),
    /** The names of the [fields] that must be given. */
    val required: Set<String> = emptySet(),
    fields: () -> Map<String, SchemaNode> = { emptyMap() },
    items: () -> SchemaNode? = { null },
) {
    val fields: Map<String, SchemaNode> by lazy(fields)

    /** Every item of a list, or every value of an object whose keys are free to choose. */
    val items: SchemaNode? by lazy(items)

    /** What stands under [key], which is an index in a list, or null when the schema is silent. */
    fun child(key: String): SchemaNode? = fields[key] ?: items
}
