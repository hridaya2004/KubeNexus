package dev.hridaya.kubenexus.domain.create

import dev.hridaya.kubenexus.core.common.util.renderK8sManifest
import dev.hridaya.kubenexus.domain.common.fieldErrors
import dev.hridaya.kubenexus.domain.common.imageError
import dev.hridaya.kubenexus.domain.common.nameError
import dev.hridaya.kubenexus.domain.common.namespaceError
import dev.hridaya.kubenexus.domain.explore.SchemaType
import dev.hridaya.kubenexus.domain.explore.read
import dev.hridaya.kubenexus.domain.resources.ResourceType

/** A value the user has to give, at [path]: an object's key or a list's index at each level. */
data class Question(val path: List<String>, val type: SchemaType) {
    /** What an error about it is filed under. */
    val field: String get() = path.joinToString("/")

    /**
     * The value [text] stands for, or [text] itself while it is none. A fraction counts only
     * once it reads back as typed, so that "1." does not turn into "1.0" under the cursor.
     */
    internal fun read(text: String): Any =
        type.read(text)?.takeIf { it !is Double || it.toString() == text } ?: text
}

/**
 * An object of any kind while it is being written, as a tree of maps, lists and plain values.
 * It opens as the kind's starter (see [startDraft]), whose blanks are the [questions].
 */
data class ManifestDraft(
    val type: ResourceType,
    val root: Map<String, Any?>,
    val questions: List<Question>,
    /** Where the object's name is repeated, such as in a selector and the label it selects. */
    private val namePaths: List<List<String>>,
) : CreateDraft {

    override val kind get() = type.kind
    override val name get() = root.leaf(NAME)?.toString().orEmpty()
    override val namespace get() = root.leaf(NAMESPACE)?.toString().orEmpty()

    override fun inNamespace(namespace: String) = copy(root = root.with(NAMESPACE, namespace))

    /** Renames the object, and what repeated its name unless that was changed by hand. */
    fun named(name: String): ManifestDraft {
        val old = this.name
        return copy(
            root = namePaths.filter { root.leaf(it) == old }
                .fold(root) { tree, path -> tree.with(path, name) },
        )
    }

    /** The text given for [question], or null when its field has since been removed. */
    fun answerTo(question: Question): String? =
        root.leaves().firstOrNull { it.first == question.path }?.let { it.second?.toString().orEmpty() }

    /** Text that is no number is kept where one is due, so that [validate] can point at it. */
    fun answer(question: Question, text: String) = copy(
        root = root.with(question.path, question.read(text)),
    )

    override fun validate(requireAll: Boolean) = fieldErrors(requireAll) {
        check("name", name, ::nameError)
        if (type.namespaced) check("namespace", namespace, ::namespaceError)
        for (question in questions) {
            val answer = answerTo(question) ?: continue
            check(question.field, answer) {
                when {
                    it.isBlank() -> "This is required"
                    question.type == SchemaType.INTEGER && question.read(it) is String ->
                        "Must be a whole number"

                    question.type == SchemaType.NUMBER && question.read(it) is String ->
                        "Must be a number"

                    question.path.last() == "image" -> imageError(it)
                    else -> null
                }
            }
        }
    }

    override fun manifest() = renderK8sManifest(root)

    private companion object {
        val NAME = listOf("metadata", "name")
        val NAMESPACE = listOf("metadata", "namespace")
    }
}

private fun Any?.leaf(path: List<String>): Any? = path.fold(this) { node, step ->
    when (node) {
        is Map<*, *> -> node[step]
        is List<*> -> step.toIntOrNull()?.let(node::getOrNull)
        else -> null
    }
}

/** Every plain value below this one, with the path to it. */
internal fun Any?.leaves(path: List<String> = emptyList()): List<Pair<List<String>, Any?>> =
    when (this) {
        is Map<*, *> -> entries.flatMap { (key, value) -> value.leaves(path + key.toString()) }
        is List<*> -> flatMapIndexed { index, value -> value.leaves(path + index.toString()) }
        else -> listOf(path to this)
    }

internal fun Map<String, Any?>.with(path: List<String>, value: Any?): Map<String, Any?> =
    mapValues { (key, child) ->
        if (key == path.first()) child.replaced(path.drop(1), value) else child
    }

private fun Any?.replaced(path: List<String>, value: Any?): Any? = when {
    path.isEmpty() -> value
    this is Map<*, *> -> mapValues { (key, child) ->
        if (key == path.first()) child.replaced(path.drop(1), value) else child
    }

    this is List<*> -> mapIndexed { index, child ->
        if (index.toString() == path.first()) child.replaced(path.drop(1), value) else child
    }

    else -> this
}
