package dev.hridaya.kubenexus.domain.common

import dev.hridaya.kubenexus.core.common.util.K8sNames

internal val PORTS = 1..65535

/** Collects one message per invalid field of a form. */
internal class FieldErrors(private val shouldRequireAll: Boolean) {
    val messages = mutableMapOf<String, String>()

    fun check(field: String, text: String, rule: (String) -> String?) {
        if (text.isBlank() && !shouldRequireAll) return
        rule(text)?.let { messages[field] = it }
    }
}

/** What [checks] find wrong. With [requireAll] false, fields that are still empty are skipped. */
internal fun fieldErrors(requireAll: Boolean, checks: FieldErrors.() -> Unit): Map<String, String> =
    FieldErrors(requireAll).apply(checks).messages

internal fun nameError(name: String): String? = when {
    name.isBlank() -> "Name is required"
    name.length > K8sNames.MAX_LABEL_LENGTH -> TOO_LONG
    !K8sNames.isValidDns1035Label(name) ->
        "Use lowercase letters, numbers and '-' (start with a letter)"

    else -> null
}

internal fun namespaceError(namespace: String): String? = when {
    namespace.isBlank() -> "Namespace is required"
    namespace.length > K8sNames.MAX_LABEL_LENGTH -> TOO_LONG
    !K8sNames.isValidDnsLabel(namespace) -> "Use lowercase letters, numbers and '-'"
    else -> null
}

internal fun imageError(image: String): String? = when {
    image.isBlank() -> "Image is required"
    image.any(Char::isWhitespace) -> "Image cannot contain spaces"
    else -> null
}

internal fun numberError(label: String, text: String, range: IntRange): String? {
    val number = text.trim().toIntOrNull()
    return when {
        text.isBlank() -> "$label is required"
        number == null -> "$label must be a whole number"
        number !in range -> "$label must be between ${range.first} and ${range.last}"
        else -> null
    }
}

private const val TOO_LONG = "Must be ${K8sNames.MAX_LABEL_LENGTH} characters or fewer"
