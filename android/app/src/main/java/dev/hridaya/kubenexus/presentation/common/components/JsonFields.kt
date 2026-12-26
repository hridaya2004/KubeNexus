package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.OutlineRow
import dev.hridaya.kubenexus.presentation.common.displayText
import dev.hridaya.kubenexus.presentation.common.friendlyName
import dev.hridaya.kubenexus.presentation.common.outdented
import dev.hridaya.kubenexus.presentation.common.outline
import dev.hridaya.kubenexus.presentation.common.timeAgo
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.LocalStatusColors
import java.time.Instant
import java.time.format.DateTimeParseException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Rows a section shows before asking; a large status would otherwise be laid out all at once. */
private const val VALUE_LINES = 10

/** Blocks a level shows before asking; hundreds would otherwise be laid out at once. */
private const val LEVEL_BLOCKS = 20
private const val MAX_INDENTS = 2
private val INDENT = 12.dp

/** How many accordions surround this one. */
private val LocalFoldNesting = compositionLocalOf { 0 }

/**
 * A JSON object read as cards: one for every object or list at the top, status first since it
 * says whether the thing works, and one for the plain values.
 */
@Composable
fun JsonFields(root: JsonObject, modifier: Modifier = Modifier) {
    val plain = root.entries.filter { it.value is JsonPrimitive }
    val sections = root.entries
        .filter { it.value !is JsonPrimitive }
        .sortedByDescending { it.key == "status" }
    val status = sections.firstOrNull { it.key == "status" }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = modifier.fillMaxWidth()) {
        status?.let { key(it.key) { SectionCard(it.key, it.value) } }
        if (plain.isNotEmpty()) {
            FieldCard {
                plain.forEach { (name, value) ->
                    MetadataKeyValueRow(
                        key = friendlyName(name),
                        value = (value as JsonPrimitive).displayText(),
                        keyFontFamily = null,
                    )
                }
            }
        }
        sections.filter { it.key != "status" }.forEach { (name, value) ->
            key(name) { SectionCard(name, value) }
        }
    }
}

@Composable
private fun FieldCard(content: @Composable () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun SectionCard(name: String, value: JsonElement) {
    val rows = remember(name, value) { value.outline(name) }

    FieldCard {
        Text(
            text = friendlyName(name),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        OutlineRows(rows)
    }
}

/** A heading with everything indented under it, or a single row on its own. */
private data class Block(val row: OutlineRow, val children: List<OutlineRow>)

private fun blocks(rows: List<OutlineRow>): List<Block> {
    val blocks = mutableListOf<Block>()
    var index = 0
    while (index < rows.size) {
        val row = rows[index]
        val children = if (row is OutlineRow.Heading) {
            rows.subList(index + 1, rows.size).takeWhile { it.depth > row.depth }
        } else {
            emptyList()
        }
        blocks += Block(row, children)
        index += 1 + children.size
    }
    return blocks
}

/** Conditions and list labels stay open; the rest fold. */
private val Block.isFoldable: Boolean
    get() = row is OutlineRow.Heading && !row.isList && children.none {
        it is OutlineRow.Condition && it.depth == row.depth + 1
    }

private val Block.isAccordion: Boolean
    get() = isFoldable || row is OutlineRow.Condition

@Composable
private fun OutlineRows(rows: List<OutlineRow>) {
    val all = remember(rows) { blocks(rows) }
    var showsAll by rememberSaveable(rows.firstOrNull()?.path) { mutableStateOf(false) }
    val blocks = if (showsAll) all else all.take(LEVEL_BLOCKS)
    var index = 0
    while (index < blocks.size) {
        val start = index
        if (blocks[start].isAccordion) {
            // Neighbouring accordions sit together as one segmented group.
            while (index < blocks.size && blocks[index].isAccordion) index++
            val run = blocks.subList(start, index)
            val canAnyOpen = run.any { block ->
                val row = block.row
                row !is OutlineRow.Condition || row.message.isNotEmpty() || row.changedAt.isNotEmpty()
            }
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                run.forEachIndexed { position, block ->
                    key(block.row.path) {
                        val row = block.row
                        if (row is OutlineRow.Condition) {
                            ConditionFold(row, position, run.size, canAnyOpen)
                        } else {
                            Fold(block, position, run.size, openAtFirst = all.size == 1)
                        }
                    }
                }
            }
        } else {
            val block = blocks[start]
            key(block.row.path) {
                OutlineLine(block.row)
                if (block.children.isNotEmpty()) OutlineRows(block.children)
            }
            index++
        }
    }
    if (blocks.size < all.size) {
        TextButton(onClick = { showsAll = true }, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.common_show_all))
        }
    }
}

/** A collapsible group whose header already says what is inside and whether it is healthy. */
@Composable
private fun Fold(block: Block, position: Int, count: Int, openAtFirst: Boolean) {
    val row = block.row as OutlineRow.Heading
    val conditions = block.children.filterIsInstance<OutlineRow.Condition>()
    val summary = if (conditions.isNotEmpty()) {
        // Healthy ones are covered by the mark; only those that need a look are named.
        conditions.filterNot { it.isGood }
            .joinToString { "${it.type}: ${it.status}" }
    } else {
        block.children.filterIsInstance<OutlineRow.Value>()
            .map { it.value.lineSequence().first() }
            // An item titled by its kind or name would otherwise say it twice.
            .filter { it != row.label }
            .joinToString()
    }

    Accordion(
        path = row.path,
        position = position,
        count = count,
        title = row.label,
        summary = summary,
        // Open, the group lists all of this itself.
        summaryWhenOpen = false,
        openAtFirst = openAtFirst,
        mark = {
            if (conditions.isNotEmpty() && conditions.all { it.isGood }) {
                StatusMark(isGood = true, description = stringResource(R.string.common_all_conditions_healthy))
            }
        },
    ) {
        // Indented from the group's own level, not from the top of the card.
        OutlineRows(block.children.map { it.outdented(row.depth + 1) })
    }
}

/**
 * One status condition. One that is not as it should be starts open, so its message is in view.
 */
@Composable
private fun ConditionFold(
    condition: OutlineRow.Condition,
    position: Int,
    count: Int,
    keepChevronSpace: Boolean,
) {
    val changedAt = remember(condition.changedAt) {
        try {
            Instant.parse(condition.changedAt).toEpochMilli()
        } catch (_: DateTimeParseException) {
            null
        }
    }
    val changed = changedAt?.let { timeAgo(it) } ?: condition.changedAt

    Accordion(
        path = condition.path,
        position = position,
        count = count,
        title = condition.type,
        summary = listOf(condition.status, condition.reason)
            .filter { it.isNotEmpty() }
            .joinToString(" \u00b7 "),
        openAtFirst = !condition.isGood,
        expandable = condition.message.isNotEmpty() || changed.isNotEmpty(),
        mark = { StatusMark(condition.isGood) },
        keepChevronSpace = keepChevronSpace,
    ) {
        if (condition.message.isNotEmpty()) {
            Text(
                text = condition.message,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        if (changed.isNotEmpty()) {
            Text(
                text = changed,
                modifier = Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val OutlineRow.Condition.isGood: Boolean
    get() = isConditionGood(type, status)

/**
 * Only a good condition gets the success mark. Another may still be harmless, as a kind can name
 * its conditions as it likes, so it is not painted as an error.
 */
@Composable
private fun StatusMark(isGood: Boolean, description: String? = null) {
    Icon(
        imageVector = if (isGood) AppIcons.Outlined.CheckCircle else AppIcons.Outlined.ErrorOutline,
        // Null where the status is already read out from the text beside it.
        contentDescription = description,
        tint = if (isGood) {
            LocalStatusColors.current.connected
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier.size(18.dp),
    )
}

/** One segment of an accordion group. */
@Composable
private fun Accordion(
    path: String,
    position: Int,
    count: Int,
    title: String,
    summary: String,
    openAtFirst: Boolean,
    mark: @Composable () -> Unit,
    summaryWhenOpen: Boolean = true,
    expandable: Boolean = true,
    keepChevronSpace: Boolean = true,
    content: @Composable () -> Unit,
) {
    val resources = LocalResources.current
    var isExpanded by rememberSaveable(path) { mutableStateOf(openAtFirst) }
    val rotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "foldChevron",
    )

    // Full width, so a group has the same margin on both sides; nesting shows by colour.
    val nesting = LocalFoldNesting.current
    Surface(
        shape = ListItemDefaults.segmentedShapes(index = position, count = count).shape,
        color = if (nesting % 2 == 0) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (expandable) {
                            Modifier
                                .clickable(role = Role.Button) { isExpanded = !isExpanded }
                                .semantics {
                                    stateDescription = resources.getString(
                                        if (isExpanded) R.string.common_expanded else R.string.common_collapsed,
                                    )
                                }
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, style = MaterialTheme.typography.labelLarge)
                    if (summary.isNotEmpty() && (summaryWhenOpen || !isExpanded)) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                mark()
                if (expandable) {
                    Icon(
                        imageVector = AppIcons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(rotation),
                    )
                } else if (keepChevronSpace) {
                    // Keeps the status marks of a group in one column.
                    Spacer(Modifier.size(20.dp))
                }
            }
            AnimatedVisibility(
                visible = isExpanded && expandable,
                enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                    fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
                exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                    fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                ) {
                    CompositionLocalProvider(LocalFoldNesting provides nesting + 1) { content() }
                }
            }
        }
    }
}

@Composable
private fun OutlineLine(row: OutlineRow) {
    val indent = Modifier.padding(start = INDENT * row.depth.coerceAtMost(MAX_INDENTS))
    when (row) {
        is OutlineRow.Heading -> Text(
            text = row.label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = indent
                .padding(start = 4.dp, top = 4.dp)
                .semantics { heading() },
        )

        is OutlineRow.Value -> MetadataKeyValueRow(
            key = row.label,
            value = row.value,
            keyFontFamily = if (row.isVerbatim) FontFamily.Monospace else null,
            collapsedLines = VALUE_LINES,
            modifier = indent,
        )

        // Drawn by OutlineRows as an accordion.
        is OutlineRow.Condition -> Unit
    }
}
