package dev.hridaya.kubenexus.presentation.create.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.create.ManifestDraft
import dev.hridaya.kubenexus.domain.explore.SchemaNode
import dev.hridaya.kubenexus.presentation.common.components.JsonTree
import dev.hridaya.kubenexus.presentation.common.components.SectionTitle
import dev.hridaya.kubenexus.presentation.common.friendlyName
import dev.hridaya.kubenexus.presentation.common.toJson
import dev.hridaya.kubenexus.presentation.common.toTree

/** What a field usually looks like, by its name. */
private val EXAMPLES = mapOf(
    "host" to "example.com",
    "image" to "nginx:1.27",
    "schedule" to "0 3 * * *",
    "storage" to "1Gi",
)

/** The form of any kind: the questions its starter leaves open, then all of the object. */
@Composable
internal fun ManifestFields(
    draft: ManifestDraft,
    errors: Map<String, String>,
    schema: SchemaNode?,
    onChange: (ManifestDraft) -> Unit,
    namespacePicker: @Composable () -> Unit,
) {
    FormGroup {
        FormTextField(
            label = stringResource(R.string.common_name),
            value = draft.name,
            error = errors["name"],
            onValueChange = { onChange(draft.named(it)) },
        )
        if (draft.type.namespaced) namespacePicker()
        draft.questions.forEach { question ->
            val answer = draft.answerTo(question) ?: return@forEach
            FormTextField(
                label = questionLabel(question.path),
                value = answer,
                error = errors[question.field],
                onValueChange = { onChange(draft.answer(question, it)) },
                placeholder = EXAMPLES[question.path.last()],
                keyboardType = if (question.isNumber) KeyboardType.Number else KeyboardType.Unspecified,
            )
        }
    }

    SectionTitle(text = stringResource(R.string.create_all_fields))
    JsonTree(
        root = remember(draft.root) { draft.root.toJson() },
        onChange = { onChange(draft.copy(root = it.toTree())) },
        schema = schema,
    )
}

/** "Image", or with what it belongs to where the last word alone says too little: "Port number". */
internal fun questionLabel(path: List<String>): String {
    val last = path.last()
    return if (last == "name" || last == "number") {
        "${friendlyName(path[path.lastIndex - 1])} $last"
    } else {
        friendlyName(last)
    }
}
