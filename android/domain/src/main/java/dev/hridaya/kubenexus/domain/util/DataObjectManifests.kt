package dev.hridaya.kubenexus.domain.util

import dev.hridaya.kubenexus.domain.model.DataObjectDraft
import dev.hridaya.kubenexus.domain.model.resource.GenericKind
import dev.hridaya.kubenexus.domain.model.resource.GenericObjectDetails
import java.util.Base64

/**
 * Builds what is sent to the cluster for a [DataObjectDraft]. Both outputs are compact JSON:
 * a value holding newlines, quotes or a `---` line cannot split or break the document.
 * Values of a sensitive kind are base64, as the API expects in `data`.
 */
object DataObjectManifests {

    fun create(kind: GenericKind, draft: DataObjectDraft): String {
        val fields = mutableListOf(
            "\"apiVersion\":${quoted(kind.type.apiVersion)}",
            "\"kind\":${quoted(kind.type.kind)}",
            "\"metadata\":{\"name\":${quoted(draft.name)},\"namespace\":${quoted(draft.namespace)}}",
        )
        if (draft.type.isNotBlank()) fields += "\"type\":${quoted(draft.type)}"
        val data = draft.entries.map { quoted(it.key) to quoted(encoded(kind, it.value)) }
        fields += "\"data\":${objectOf(data)}"
        return "{${fields.joinToString(",")}}"
    }

    /**
     * A JSON merge patch that turns [original] into [draft], or null when nothing changed.
     * Only text entries are compared: binary entries are not in the form, so they are never
     * changed or removed.
     */
    fun patch(kind: GenericKind, original: GenericObjectDetails, draft: DataObjectDraft): String? {
        val before =
            original.entries.mapNotNull { entry -> entry.value?.let { entry.key to it } }.toMap()
        val after = draft.entries.associate { it.key to it.value }
        val removed = (before.keys - after.keys).map { quoted(it) to "null" }
        val changed = after.filter { (key, value) -> before[key] != value }
            .map { (key, value) -> quoted(key) to quoted(encoded(kind, value)) }
        if (removed.isEmpty() && changed.isEmpty()) return null
        return "{\"data\":${objectOf(removed + changed)}}"
    }

    private fun encoded(kind: GenericKind, value: String): String =
        if (kind.sensitive) Base64.getEncoder().encodeToString(value.toByteArray()) else value

    private fun objectOf(members: List<Pair<String, String>>): String =
        members.joinToString(
            prefix = "{",
            postfix = "}",
            separator = ","
        ) { (key, value) -> "$key:$value" }

    internal fun quoted(value: String): String = buildString {
        append('"')
        for (char in value) {
            when {
                char == '"' -> append("\\\"")
                char == '\\' -> append("\\\\")
                char == '\n' -> append("\\n")
                char == '\r' -> append("\\r")
                char == '\t' -> append("\\t")
                char < ' ' -> append("\\u%04x".format(char.code))
                else -> append(char)
            }
        }
        append('"')
    }
}
