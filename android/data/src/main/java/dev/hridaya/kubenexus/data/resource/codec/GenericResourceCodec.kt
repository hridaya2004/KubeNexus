package dev.hridaya.kubenexus.data.resource.codec

import dev.hridaya.kubenexus.core.common.time.K8sTime
import dev.hridaya.kubenexus.data.resource.JsonResourceCodec
import dev.hridaya.kubenexus.data.source.remote.dto.EventDto
import dev.hridaya.kubenexus.data.source.remote.dto.K8sJson
import dev.hridaya.kubenexus.data.source.remote.dto.KubeObjectDto
import dev.hridaya.kubenexus.data.source.remote.dto.ObjectMetaDto
import dev.hridaya.kubenexus.domain.model.resource.DataEntry
import dev.hridaya.kubenexus.domain.model.resource.GenericObjectDetails
import dev.hridaya.kubenexus.domain.model.resource.GenericObjectSummary
import dev.hridaya.kubenexus.domain.model.resource.GenericKind
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.util.Base64

/** The list projection of a generic kind: metadata only, so nothing else is ever cached. */
@Serializable
data class GenericObjectDto(
    override val metadata: ObjectMetaDto = ObjectMetaDto(),
) : KubeObjectDto

/**
 * Codec for any kind shown as a [GenericObjectSummary] and [GenericObjectDetails]: a
 * ConfigMap, a Secret, or a kind discovered later. It reads the `data` and `binaryData`
 * maps when the object has them and ignores the rest.
 *
 * A sensitive kind ([GenericKind.sensitive]) holds credentials: its `data` is base64, its
 * values are marked for hiding by the UI, and, as the list DTO has no `data` field, they
 * never reach the cache.
 */
class GenericResourceCodec(
    private val genericKind: GenericKind,
) : JsonResourceCodec<GenericObjectDto, GenericObjectSummary, GenericObjectDetails>(
    genericKind,
    GenericObjectDto.serializer(),
) {

    private val secret: Boolean
        get() = genericKind.sensitive

    override val showsEvents: Boolean = false

    override fun toSummary(dto: GenericObjectDto): GenericObjectSummary {
        val metadata = dto.metadata
        val namespace =
            if (kind.type.namespaced) metadata.namespace.ifBlank { DEFAULT_NAMESPACE } else ""
        return GenericObjectSummary(
            id = "${namespace}_${metadata.name}",
            name = metadata.name,
            namespace = namespace,
            creationTimestampMillis = K8sTime.parseTimestampMillis(metadata.creationTimestamp),
        )
    }

    override fun toDetails(objectJson: String, events: List<EventDto>): GenericObjectDetails {
        val root = parseObject(objectJson)
        val metadata = metadataOf(root)
        val text = root.stringMap(DATA).map { (key, value) ->
            if (secret) decoded(key, value) else DataEntry(key, value, value.toByteArray().size)
        }
        val binary = root.stringMap(BINARY_DATA).map { (key, value) ->
            DataEntry(key, value = null, sizeBytes = decodeBase64(value)?.size ?: value.length)
        }
        return GenericObjectDetails(
            name = metadata.name,
            namespace = metadata.namespace,
            creationTimestampMillis = K8sTime.parseTimestampMillis(metadata.creationTimestamp),
            labels = metadata.labels,
            // The whole manifest of a `kubectl apply`, including a Secret's values.
            annotations = metadata.annotations - LAST_APPLIED_ANNOTATION,
            type = (root[TYPE] as? JsonPrimitive)?.contentOrNull,
            entries = (text + binary).sortedBy { it.key },
            sensitive = secret,
            fields = if (secret) null else fieldsOf(root),
        )
    }

    private fun fieldsOf(root: JsonObject): String? =
        JsonObject(root - NON_FIELD_KEYS).takeIf { it.isNotEmpty() }
            ?.let { PRETTY_JSON.encodeToString(JsonObject.serializer(), it) }

    /**
     * Parsing failures are rethrown without their cause: the serialization messages quote
     * the input, which for a Secret is its values, and this message reaches the screen.
     */
    private fun parseObject(objectJson: String): JsonObject =
        try {
            K8sJson.parseToJsonElement(objectJson) as? JsonObject
        } catch (_: SerializationException) {
            null
        } ?: error("Could not read the ${kind.type.kind} the cluster returned")

    private fun metadataOf(root: JsonObject): ObjectMetaDto =
        try {
            K8sJson.decodeFromJsonElement(
                ObjectMetaDto.serializer(),
                root[METADATA] ?: JsonObject(emptyMap()),
            )
        } catch (_: SerializationException) {
            error("Could not read the ${kind.type.kind}'s metadata")
        }

    private fun JsonObject.stringMap(field: String): Map<String, String> =
        (this[field] as? JsonObject).orEmpty().mapNotNull { (key, value) ->
            (value as? JsonPrimitive)?.contentOrNull?.let { key to it }
        }.toMap()

    private fun JsonObject?.orEmpty(): Map<String, JsonElement> = this ?: emptyMap()

    /** A Secret value is base64; anything that is not valid UTF-8 text is shown as a size. */
    private fun decoded(key: String, base64: String): DataEntry {
        val bytes = decodeBase64(base64)
            ?: return DataEntry(key, value = null, sizeBytes = base64.length, encoded = base64)
        return DataEntry(key, value = utf8OrNull(bytes), sizeBytes = bytes.size, encoded = base64)
    }

    private fun decodeBase64(value: String): ByteArray? =
        try {
            Base64.getDecoder().decode(value)
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun utf8OrNull(bytes: ByteArray): String? =
        try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (_: CharacterCodingException) {
            null
        }

    private companion object {
        const val DEFAULT_NAMESPACE = "default"
        const val METADATA = "metadata"
        const val DATA = "data"
        const val BINARY_DATA = "binaryData"
        const val TYPE = "type"
        val NON_FIELD_KEYS = setOf("apiVersion", "kind", METADATA, DATA, BINARY_DATA, TYPE)
        val PRETTY_JSON = Json { prettyPrint = true }
        const val LAST_APPLIED_ANNOTATION = "kubectl.kubernetes.io/last-applied-configuration"
    }
}
