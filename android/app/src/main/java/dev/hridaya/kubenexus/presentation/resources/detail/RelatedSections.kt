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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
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
            modifier = Modifier.padding(16.dp),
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
                stringResource(R.string.resources_times, event.count).takeIf { event.count > 1 },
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
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    val items = events?.getOrNull().orEmpty()
    val warnings = items.count { it.isWarning }
    val subtitle = when {
        events == null -> stringResource(R.string.common_loading_ellipsis)
        events is Result.Error -> stringResource(R.string.resources_couldnt_load)
        items.isEmpty() -> stringResource(R.string.common_no_recent_events)
        else -> pluralStringResource(R.plurals.common_events_count, items.size, items.size) +
            if (warnings > 0) {
                ", ${pluralStringResource(R.plurals.common_warnings_count, warnings, warnings)}"
            } else {
                ""
            }
    }
    AccordionSection(
        title = stringResource(R.string.common_events),
        subtitle = subtitle,
        icon = AppIcons.Outlined.Event,
        expanded = isExpanded,
        onToggle = { isExpanded = !isExpanded },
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
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    // Also covers a group restored as open, whose pods were never loaded.
    LaunchedEffect(isExpanded) { if (isExpanded) onLoad() }
    val items = pods?.getOrNull().orEmpty()
    val subtitle = when {
        pods == null -> stringResource(
            if (isExpanded) R.string.resources_looking else R.string.resources_show_the_pods_it_leads,
        )

        pods is Result.Error -> stringResource(R.string.resources_couldnt_load)
        items.isEmpty() -> stringResource(R.string.resources_no_linked_pods_found)
        else -> pluralStringResource(R.plurals.common_pods_count, items.size, items.size)
    }
    AccordionSection(
        title = stringResource(R.string.common_pods),
        subtitle = subtitle,
        icon = AppIcons.Outlined.Layers,
        expanded = isExpanded,
        onToggle = { isExpanded = !isExpanded },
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
        val isExpandable = !loadedEmpty
        val isOpen = expanded && isExpandable
        val total = if (isOpen) count + 1 else 1
        AccordionHeader(
            title = title,
            subtitle = subtitle,
            expanded = isOpen,
            onClick = onToggle,
            expandable = isExpandable,
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = total),
            icon = icon,
        )
        if (isOpen) {
            if (error != null) {
                Text(text = error, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onRetry, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.common_retry))
                }
            }
            repeat(count) { index -> item(index, segmentedShape(index + 1, total)) }
        }
    }
}
