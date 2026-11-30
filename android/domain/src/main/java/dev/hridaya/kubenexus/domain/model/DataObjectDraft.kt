package dev.hridaya.kubenexus.domain.model

import dev.hridaya.kubenexus.core.common.util.K8sNames

data class DataEntryDraft(val key: String, val value: String)

/**
 * User input for creating or editing an object that holds key/value data, such as a ConfigMap
 * or a Secret. [validate] returns one message per invalid field: "name", "namespace",
 * "entries", or "entry:<index>" for one row. An empty map means the draft can be sent.
 *
 * [reservedKeys] are keys the object already holds as binary data, which the form cannot show
 * or change, so a text entry may not reuse them.
 */
data class DataObjectDraft(
    val namespace: String = "",
    val name: String = "",
    val type: String = "",
    val entries: List<DataEntryDraft> = emptyList(),
) {

    fun validate(reservedKeys: Set<String> = emptySet()): Map<String, String> {
        val errors = mutableMapOf<String, String>()

        when {
            name.isBlank() -> errors["name"] = "Name is required"
            !K8sNames.isValidDnsSubdomain(name) ->
                errors["name"] =
                    "Use lowercase letters, numbers, '-' and '.' (up to 253 characters)"
        }

        when {
            namespace.isBlank() -> errors["namespace"] = "Namespace is required"
            !K8sNames.isValidDnsLabel(namespace) ->
                errors["namespace"] = "Use lowercase letters, numbers and '-'"
        }

        val seen = mutableSetOf<String>()
        entries.forEachIndexed { index, entry ->
            val message = when {
                entry.key.isBlank() -> "Key is required"
                entry.key.length > MAX_KEY_LENGTH -> "Must be $MAX_KEY_LENGTH characters or fewer"
                entry.key == "." || entry.key == ".." || !KEY.matches(entry.key) ->
                    "Use letters, numbers, '-', '_' and '.'"

                entry.key in reservedKeys -> "This key holds binary data and cannot be edited here"
                !seen.add(entry.key) -> "Duplicate key"
                else -> null
            }
            if (message != null) errors["entry:$index"] = message
        }

        val size = entries.sumOf { it.key.toByteArray().size + it.value.toByteArray().size }
        if (size > MAX_TOTAL_BYTES) errors["entries"] = "The data is over 1 MiB in total"

        return errors
    }

    companion object {
        const val MAX_KEY_LENGTH = 253
        const val MAX_TOTAL_BYTES = 1024 * 1024
        private val KEY = Regex("^[-._a-zA-Z0-9]+$")
    }
}
