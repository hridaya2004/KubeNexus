package dev.hridaya.kubenexus.presentation.resources

import androidx.compose.runtime.Immutable
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.presentation.common.uiText

/**
 * What a list shows for one object, whatever its kind.
 *
 * Each kind's [ResourcePresentation] maps its summary into this small, fixed
 * vocabulary, so one card and one list screen render every kind.
 */
@Immutable
data class ResourceRow(
    val id: String,
    val name: String,
    /** Empty for cluster-scoped objects. */
    val namespace: String,
    /** Drawn as a shape before the name; null for kinds without a health notion. */
    val status: StatusTone? = null,
    /** What the shape means, for screen readers. */
    val statusLabel: UiText? = null,
    /** A short label beside the name, such as a Service's type. */
    val badge: UiText? = null,
    val details: List<RowDetail> = emptyList(),
    val createdAtMillis: Long? = null,
    /** Text the search box matches besides [name] and [namespace]. */
    val searchTerms: List<String> = emptyList(),
    /** The kind of object this row opens, where that is another than the listed one. */
    val opens: ObjectKind? = null,
) {
    fun matches(query: String): Boolean {
        val needle = query.trim()
        if (needle.isEmpty()) return true
        return sequenceOf(name, namespace).plus(searchTerms)
            .any { it.contains(needle, ignoreCase = true) }
    }
}

@Immutable
data class ObjectKind(val group: String, val kind: String)

/** One line under a row's name, optionally led by a [label] such as "IP:". */
@Immutable
data class RowDetail(
    val text: UiText,
    val label: UiText? = null,
    /** For addresses, images and other machine values. */
    val isMonospace: Boolean = false,
    /** Read out instead of [text] when that is shortened. */
    val spokenText: String? = null,
) {
    constructor(
        text: String,
        label: UiText? = null,
        isMonospace: Boolean = false,
        spokenText: String? = null,
    ) : this(uiText(text), label, isMonospace, spokenText)
}

/** `registry.example.com/team/api:1.2` as `api:1.2`, without any digest. */
fun shortImageName(image: String): String {
    val name = image.substringBefore('@')
    return name.substringAfterLast('/')
}
