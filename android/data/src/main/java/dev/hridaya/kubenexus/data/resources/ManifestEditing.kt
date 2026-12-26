package dev.hridaya.kubenexus.data.resources

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.data.source.remote.dto.K8sJson
import dev.hridaya.kubenexus.domain.resources.EditableManifest
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Turns an object into JSON text to edit, and an edit back into a JSON merge patch (RFC 7386).
 *
 * The patch is the difference between the text that was shown and the text that was saved, so
 * what the editor hides (status, uid, timestamps) is never sent and never removed.
 */
internal object ManifestEditing {

    private val PRETTY = Json { prettyPrint = true }
    private const val METADATA = "metadata"
    private const val ANNOTATIONS = "annotations"
    private const val RESOURCE_VERSION = "resourceVersion"

    /** Where `kubectl apply` keeps its copy of the whole manifest. */
    const val LAST_APPLIED = "kubectl.kubernetes.io/last-applied-configuration"

    private val SERVER_FIELDS =
        setOf(
            "uid",
            "creationTimestamp",
            "generation",
            RESOURCE_VERSION,
            "selfLink",
            "managedFields",
        )

    fun editable(objectJson: String): Result<EditableManifest> {
        val root = parse(objectJson) ?: return Result.Error(
            AppError.Unknown("Could not read the object the cluster returned"),
        )
        val metadata = root[METADATA] as? JsonObject ?: JsonObject(emptyMap())
        val annotations = (metadata[ANNOTATIONS] as? JsonObject)?.minus(LAST_APPLIED)
        val cleanMetadata = JsonObject(
            (metadata - SERVER_FIELDS - ANNOTATIONS) +
                (
                    annotations?.takeIf { it.isNotEmpty() }
                        ?.let { mapOf(ANNOTATIONS to JsonObject(it)) }
                        .orEmpty()
                    ),
        )
        val clean = JsonObject(root - "status" - METADATA + (METADATA to cleanMetadata))
        return Result.Success(
            EditableManifest(
                text = PRETTY.encodeToString(JsonObject.serializer(), clean),
                resourceVersion = (metadata[RESOURCE_VERSION] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            ),
        )
    }

    /** The merge patch for [editedText], or null when it equals the original. */
    fun patch(original: EditableManifest, editedText: String): Result<String?> {
        val before = parse(original.text)
            ?: return Result.Error(AppError.Unknown("Could not read the original"))
        val after = try {
            K8sJson.parseToJsonElement(editedText) as? JsonObject
                ?: return invalid("The manifest must be one JSON object")
        } catch (e: SerializationException) {
            return invalid(
                "The manifest is not valid JSON: ${
                    e.message?.lineSequence()?.firstOrNull().orEmpty()
                }",
            )
        }
        val diff = diff(before, keepingHidden(before, after))
        if (diff.isEmpty()) return Result.Success(null)
        val metadata = (diff[METADATA] as? JsonObject).orEmpty()
        val guarded = if (original.resourceVersion.isEmpty()) {
            diff
        } else {
            JsonObject(
                diff +
                    (METADATA to JsonObject(metadata + (RESOURCE_VERSION to JsonPrimitive(original.resourceVersion)))),
            )
        }
        return Result.Success(guarded.toString())
    }

    /**
     * [after] with the parts it may not drop wholesale. No metadata means none was edited, and
     * removing every annotation must delete only the ones shown, not the hidden ones too.
     */
    private fun keepingHidden(before: JsonObject, after: JsonObject): JsonObject {
        val old = before[METADATA] as? JsonObject ?: return after
        var new = after[METADATA] as? JsonObject ?: old
        if (ANNOTATIONS in old && ANNOTATIONS !in new) {
            new = JsonObject(new + (ANNOTATIONS to JsonObject(emptyMap())))
        }
        return JsonObject(after + (METADATA to new))
    }

    private fun JsonObject?.orEmpty(): JsonObject = this ?: JsonObject(emptyMap())

    private fun diff(before: JsonObject, after: JsonObject): JsonObject {
        val changes = LinkedHashMap<String, JsonElement>()
        for (key in before.keys - after.keys) changes[key] = JsonNull
        for ((key, value) in after) {
            val old = before[key]
            when {
                old == value -> Unit
                old is JsonObject && value is JsonObject -> changes[key] = diff(old, value)
                else -> changes[key] = value
            }
        }
        return JsonObject(changes)
    }

    private fun parse(text: String): JsonObject? =
        try {
            K8sJson.parseToJsonElement(text) as? JsonObject
        } catch (_: SerializationException) {
            null
        }

    private fun invalid(message: String): Result<String?> =
        Result.Error(AppError.Validation(message))
}
