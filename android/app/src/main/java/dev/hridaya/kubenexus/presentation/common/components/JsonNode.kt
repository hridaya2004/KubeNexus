package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.runtime.key
import dev.hridaya.kubenexus.domain.explore.SchemaNode
import dev.hridaya.kubenexus.presentation.common.JsonPath
import dev.hridaya.kubenexus.presentation.common.fieldLabel
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * What the server will not let change, or sets itself. They stay in the document; only their
 * rows are left out, and they are not offered to add.
 */
internal val FIXED_PATHS = setOf(
    listOf("apiVersion"),
    listOf("kind"),
    listOf("metadata", "name"),
    listOf("metadata", "namespace"),
    listOf("status"),
) + listOf(
    "creationTimestamp", "deletionGracePeriodSeconds", "deletionTimestamp", "generateName",
    "generation", "managedFields", "resourceVersion", "selfLink", "uid",
).map { listOf("metadata", it) }

/** A node of the document, with the readable names leading to it. */
internal data class JsonNode(
    val path: JsonPath,
    val names: List<String>,
    val value: JsonElement,
    /** What the cluster allows here, or null when it does not say. */
    val schema: SchemaNode?,
) {
    val label: String get() = names.lastOrNull().orEmpty()

    fun child(key: String, value: JsonElement, name: String? = null) = JsonNode(
        path = path + key,
        names = names + (name ?: fieldLabel(path.lastOrNull().orEmpty(), key)),
        value = value,
        schema = schema?.child(key),
    )
}

internal fun JsonNode.children(): List<JsonNode> = when (value) {
    is JsonObject -> value.map { (childKey, child) -> child(childKey, child) }

    is JsonArray -> value.mapIndexed { index, child ->
        val name = ((child as? JsonObject)?.get("name") as? JsonPrimitive)?.content
        child(index.toString(), child, name ?: "$label #${index + 1}")
    }

    else -> emptyList()
}.filter { it.path !in FIXED_PATHS }
