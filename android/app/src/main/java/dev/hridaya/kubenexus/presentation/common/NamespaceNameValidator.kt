package dev.hridaya.kubenexus.presentation.common

import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.util.K8sNames
import dev.hridaya.kubenexus.presentation.common.uiText

/**
 * Single source of truth for new-namespace-name validation. Returns the UX error message
 * for an invalid name, or null when the name may be submitted.
 */
object NamespaceNameValidator {

    fun errorFor(value: String): UiText? {
        val trimmed = value.trim()
        return when {
            trimmed.isEmpty() -> uiText(R.string.common_enter_a_namespace_name)
            trimmed.length > K8sNames.MAX_LABEL_LENGTH ->
                uiText(R.string.common_must_be_characters_or_fewer, K8sNames.MAX_LABEL_LENGTH)

            !K8sNames.isValidDnsLabel(trimmed) ->
                uiText(R.string.common_use_lowercase_letters_numbers_and)

            else -> null
        }
    }
}
