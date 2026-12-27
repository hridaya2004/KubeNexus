package dev.hridaya.kubenexus.presentation.create.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.create.ManifestDraft
import dev.hridaya.kubenexus.domain.create.Question
import dev.hridaya.kubenexus.domain.explore.SchemaNode
import dev.hridaya.kubenexus.domain.explore.SchemaType
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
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
    isLoading: Boolean,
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
        if (draft.type.isNamespaced) namespacePicker()
        draft.questions.forEach { question ->
            val answer = draft.answerTo(question) ?: return@forEach
            val label = questionLabel(question, draft.questions)
            val error = errors[question.field]
            val choices = question.path.fold(schema) { node, step -> node?.child(step) }?.choices.orEmpty()
            if (choices.isNotEmpty()) {
                ChoiceField(label, choices, answer, error) { onChange(draft.answer(question, it)) }
            } else {
                FormTextField(
                    label = label,
                    value = answer,
                    error = error,
                    onValueChange = { onChange(draft.answer(question, it)) },
                    placeholder = EXAMPLES[question.path.last()],
                    keyboardType = when (question.type) {
                        SchemaType.INTEGER -> KeyboardType.Number
                        SchemaType.NUMBER -> KeyboardType.Decimal
                        else -> KeyboardType.Unspecified
                    },
                )
            }
        }
        if (isLoading) AppLoadingIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
    }

    SectionTitle(text = stringResource(R.string.create_all_fields))
    JsonTree(
        root = remember(draft.root) { draft.root.toJson() },
        onChange = { onChange(draft.copy(root = it.toTree())) },
        schema = schema,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceField(
    label: String,
    choices: List<String>,
    selected: String,
    error: String?,
    onSelect: (String) -> Unit,
) {
    Column {
        Text(text = label, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            choices.forEach { choice ->
                FilterChip(
                    selected = choice == selected,
                    onClick = { onSelect(choice) },
                    label = { Text(choice) },
                    shapes = FilterChipDefaults.shapes(),
                )
            }
        }
        error?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/**
 * "Image", or with what it belongs to where the last word alone says too little, or is asked
 * for more than once: "Port number".
 */
internal fun questionLabel(question: Question, all: List<Question>): String {
    fun names(of: Question) = of.path.filter { it.toIntOrNull() == null }
    val names = names(question)
    val last = names.last()
    val isVague = last == "name" || last == "number" || last == "app" ||
        all.count { names(it).last() == last } > 1
    val owner = names.getOrNull(names.lastIndex - 1)
    return if (isVague && owner != null) {
        "${friendlyName(owner)} ${friendlyName(last).replaceFirstChar { it.lowercase() }}"
    } else {
        friendlyName(last)
    }
}
