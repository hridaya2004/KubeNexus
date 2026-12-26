package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.FieldChange
import dev.hridaya.kubenexus.presentation.common.differingRange
import dev.hridaya.kubenexus.presentation.common.sides

/**
 * What a save is about to change, to confirm or back out of. Used by every screen that edits
 * an existing object: give it the [changes] from [dev.hridaya.kubenexus.presentation.common.diffJson]
 * or any other source. With [maskValues] the values are hidden and only the names are shown,
 * for credentials.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangeReviewSheet(
    changes: List<FieldChange>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    maskValues: Boolean = false,
    confirmLabel: String = stringResource(R.string.common_save),
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        modifier = modifier,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
        ) {
            Text(
                text = pluralStringResource(R.plurals.common_review_changes_count, changes.size, changes.size),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                // Takes what is left, so the buttons stay on screen on a short display.
                modifier = Modifier.weight(1f, fill = false),
            ) {
                items(
                    changes.groupBy { it.group }.entries.toList(),
                    key = { it.key },
                ) { (group, inGroup) ->
                    ChangeCard(group, inGroup, maskValues)
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.common_back)) }
                Button(
                    onClick = onConfirm,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f),
                ) { Text(confirmLabel) }
            }
        }
    }
}

/** The [changes] that sit under one [group], each with its value before and after. */
@Composable
internal fun ChangeCard(group: String, changes: List<FieldChange>, maskValues: Boolean) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            if (group.isNotEmpty()) {
                Text(
                    text = group,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.semantics { heading() },
                )
            }
            changes.forEach { ChangeRow(it, maskValues) }
        }
    }
}

@Composable
private fun ChangeRow(change: FieldChange, maskValues: Boolean) {
    val (old, new) = change.sides()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = change.label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f, fill = false),
            )
            // Said in words, so the meaning never rests on colour.
            if (old == null) {
                Tag(
                    text = stringResource(R.string.common_added),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            } else if (new == null) {
                Tag(
                    text = stringResource(R.string.common_removed),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
        when {
            maskValues -> if (old != null && new != null) {
                ValueText(
                    AnnotatedString(stringResource(R.string.common_value_changed)),
                )
            }

            old == null -> ValueText(AnnotatedString(new.orEmpty()))
            new == null -> ValueText(AnnotatedString(old), muted = true)
            '\n' in old || '\n' in new -> LineChanges(old, new)
            old.length + new.length <= INLINE_LENGTH -> ValueText(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                        append(tinted(old, new))
                    }
                    append("  \u2192  ")
                    append(tinted(new, old))
                },
            )

            else -> {
                ValueText(tinted(old, new), muted = true)
                ValueText(AnnotatedString("\u2193"), muted = true)
                ValueText(tinted(new, old))
            }
        }
    }
}

/** [text] with only the part that [other] does not share tinted. */
@Composable
private fun tinted(text: String, other: String): AnnotatedString {
    val range = differingRange(text, other)
    val tint = MaterialTheme.colorScheme.tertiaryContainer
    return buildAnnotatedString {
        append(text)
        if (!range.isEmpty()) addStyle(SpanStyle(background = tint), range.first, range.last + 1)
    }
}

/** A long value's changed lines, with one line of context and a count of the rest. */
@Composable
private fun LineChanges(old: String, new: String) {
    val before = old.split('\n')
    val after = new.split('\n')
    val shorter = minOf(before.size, after.size)
    var start = 0
    while (start < shorter && before[start] == after[start]) start++
    var end = 0
    while (end < shorter - start && before[before.lastIndex - end] == after[after.lastIndex - end]) end++

    if (start > 1) ValueText(AnnotatedString(stringResource(R.string.common_unchanged_lines, start - 1)), muted = true)
    if (start > 0) ValueText(AnnotatedString("  ${before[start - 1]}"), muted = true)
    before.subList(start, before.size - end)
        .forEach { ValueText(AnnotatedString("\u2212 $it"), muted = true) }
    after.subList(start, after.size - end).forEach { ValueText(AnnotatedString("+ $it")) }
    if (end > 0) ValueText(AnnotatedString("  ${before[before.size - end]}"), muted = true)
    if (end > 1) ValueText(AnnotatedString(stringResource(R.string.common_unchanged_lines, end - 1)), muted = true)
}

@Composable
private fun ValueText(text: AnnotatedString, muted: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        fontFamily = FontFamily.Monospace,
        color = if (muted) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            MaterialTheme.colorScheme.onSurface
        },
    )
}

private const val INLINE_LENGTH = 40
