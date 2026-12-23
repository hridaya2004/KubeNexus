package dev.hridaya.kubenexus.presentation.resources.detail

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.resources.K8sEventSummary
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.presentation.common.components.AccordionHeader
import dev.hridaya.kubenexus.presentation.common.components.segmentedShape
import dev.hridaya.kubenexus.presentation.resources.kinds.PodsPresentation
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceCard
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.LocalStatusColors

val K8sEventSummary.isWarning: Boolean
    get() = type.equals("Warning", ignoreCase = true)

/** One event, read out as a whole. [showObject] names what it is about, for mixed lists. */
@Composable
fun EventCard(
    event: K8sEventSummary,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    showObject: Boolean = false,
) {
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            // The word, not only the colour, says that something is wrong.
            Text(
                text = listOfNotNull("Warning".takeIf { event.isWarning }, event.reason)
                    .joinToString(" \u00b7 "),
                style = MaterialTheme.typography.labelLarge,
                color = if (event.isWarning) {
                    LocalStatusColors.current.connecting
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            if (showObject) {
                Text(
                    text = listOfNotNull(event.involvedKind, event.involvedName).joinToString(" "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            event.message?.let { Text(text = it, style = MaterialTheme.typography.bodySmall) }
            val seen = listOfNotNull(
                event.lastTimestampMillis?.let {
                    DateUtils.getRelativeTimeSpanString(it).toString()
                },
                "${event.count} times".takeIf { event.count > 1 },
            )
            if (seen.isNotEmpty()) {
                Text(
                    text = seen.joinToString(" \u00b7 "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** An object's events, folded under a header that says whether anything is wrong. */
@Composable
fun EventsAccordion(
    events: Result<List<K8sEventSummary>>?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val items = events?.getOrNull().orEmpty()
    val warnings = items.count { it.isWarning }
    val subtitle = when {
        events == null -> "Loading\u2026"
        events is Result.Error -> "Couldn't load"
        items.isEmpty() -> "No recent events"
        else -> counted(items.size, "event") +
                if (warnings > 0) ", ${counted(warnings, "warning")}" else ""
    }
    AccordionSection(
        title = "Events",
        subtitle = subtitle,
        icon = AppIcons.Outlined.Event,
        expanded = expanded,
        onToggle = { expanded = !expanded },
        count = items.size,
        loadedEmpty = events is Result.Success && items.isEmpty(),
        error = (events as? Result.Error)?.error?.message,
        onRetry = onRetry,
        modifier = modifier,
    ) { index, shape -> EventCard(items[index], shape = shape) }
}

/** The pods an object leads to, asked for with [onLoad] when the group is opened or to retry. */
@Composable
fun PodsAccordion(
    pods: Result<List<Pod>>?,
    onLoad: () -> Unit,
    onOpen: (Pod) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    // Also covers a group restored as open, whose pods were never loaded.
    LaunchedEffect(expanded) { if (expanded) onLoad() }
    val items = pods?.getOrNull().orEmpty()
    val subtitle = when {
        pods == null -> if (expanded) "Looking\u2026" else "Show the pods it leads to"
        pods is Result.Error -> "Couldn't load"
        items.isEmpty() -> "No linked pods found"
        else -> counted(items.size, "pod")
    }
    AccordionSection(
        title = "Pods",
        subtitle = subtitle,
        icon = AppIcons.Outlined.Layers,
        expanded = expanded,
        onToggle = { expanded = !expanded },
        count = items.size,
        loadedEmpty = pods is Result.Success && items.isEmpty(),
        error = (pods as? Result.Error)?.error?.message,
        onRetry = onLoad,
        modifier = modifier,
    ) { index, shape ->
        val pod = items[index]
        ResourceCard(
            row = PodsPresentation.row(pod),
            showNamespace = false,
            onClick = { onOpen(pod) },
            shape = shape,
        )
    }
}

/** A group of rows folded under a header, with room for why they could not be loaded. */
@Composable
internal fun AccordionSection(
    title: String,
    subtitle: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    count: Int,
    loadedEmpty: Boolean,
    modifier: Modifier = Modifier,
    error: String? = null,
    onRetry: () -> Unit = {},
    item: @Composable (index: Int, shape: Shape) -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        modifier = modifier.fillMaxWidth(),
    ) {
        // Nothing to open once it is known to be empty; a failure still opens, for Retry.
        val expandable = !loadedEmpty
        val open = expanded && expandable
        val total = if (open) count + 1 else 1
        AccordionHeader(
            title = title,
            subtitle = subtitle,
            expanded = open,
            onClick = onToggle,
            expandable = expandable,
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = total),
            icon = icon,
        )
        if (open) {
            if (error != null) {
                Text(text = error, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onRetry, shapes = ButtonDefaults.shapes()) { Text("Retry") }
            }
            repeat(count) { index -> item(index, segmentedShape(index + 1, total)) }
        }
    }
}

internal fun counted(count: Int, noun: String) = if (count == 1) "1 $noun" else "$count ${noun}s"
