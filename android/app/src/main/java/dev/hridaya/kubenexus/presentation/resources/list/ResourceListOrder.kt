package dev.hridaya.kubenexus.presentation.resources.list

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.presentation.resources.ResourceRow

enum class ResourceSort(@param:StringRes val label: Int) {
    Name(R.string.common_name),
    Newest(R.string.resources_newest_first),
    WorstStatus(R.string.resources_needs_attention_first),
}

/** One status to limit a list to; [tone] is null once no row has it any more. */
@Immutable
data class StatusOption(val label: String, val tone: StatusTone?, val count: Int)

/**
 * The statuses of [rows], worst first. A [selected] one stays an option after the last row left
 * it, so a pod that keeps restarting does not keep changing what the list shows.
 */
internal fun statusOptions(
    rows: List<ResourceRow>,
    selected: String?,
    resources: Resources,
): List<StatusOption> {
    val present = rows.filter { it.status != null }
        .groupBy { it.statusLabel?.resolve(resources).orEmpty() }
        .map { (label, sharing) -> StatusOption(label, sharing.first().status, sharing.size) }
        .sortedWith(compareBy({ it.tone }, { it.label }))
    val isGone = selected != null && present.none { it.label == selected }
    return if (isGone) present + StatusOption(selected, tone = null, count = 0) else present
}

/** The rows that match [query] and [status], in the order of [sort]; ties keep theirs. */
internal fun List<ResourceRow>.arranged(
    query: String,
    status: String?,
    sort: ResourceSort,
    resources: Resources,
): List<ResourceRow> {
    val matching = filter { row ->
        row.matches(query) && (status == null || row.statusLabel?.resolve(resources) == status)
    }
    return when (sort) {
        ResourceSort.Name -> matching
        ResourceSort.Newest -> matching.sortedByDescending { it.createdAtMillis ?: 0L }
        ResourceSort.WorstStatus -> matching.sortedWith(nullsLast(compareBy { it.status }))
    }
}
