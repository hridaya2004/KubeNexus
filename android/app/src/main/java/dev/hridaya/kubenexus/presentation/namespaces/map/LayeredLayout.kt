package dev.hridaya.kubenexus.presentation.namespaces.map

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import dev.hridaya.kubenexus.domain.resources.ResourceEdge
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.sqrt

/** The size of every card on the map, in units of one dp at the user's font scale. */
internal val CARD = Size(204f, 88f)

private const val COLUMN_GAP = 32f
private const val ROW_GAP = 12f

/** A column longer than this is folded, or a ReplicaSet of hundreds of pods would be a thread. */
private const val MAX_ROWS = 12
private const val ORDERING_PASSES = 4

/** From the top of a row to the middle of its card. */
private const val HALF_ROW = 0.5f

/** Where each card of a connected group sits, relative to the group's own corner. */
data class LayeredLayout(val cards: Map<String, Rect>, val size: Size)

/**
 * Lays a graph out from left to right: every edge leads to a later column, except those that
 * close a circle, and cards sit near what they connect to.
 */
internal fun layoutLayered(ids: List<String>, edges: List<ResourceEdge>): LayeredLayout {
    val columns = orderedColumns(ids, edges).map { it.chunked(rowsFor(it.size)) }
    val height = columns.maxOfOrNull { it.first().size }?.let(::columnHeight) ?: 0f

    val cards = HashMap<String, Rect>()
    var x = 0f
    columns.forEach { folds ->
        folds.forEachIndexed { index, fold ->
            if (index > 0) x += CARD.width + ROW_GAP
            val top = (height - columnHeight(folds.first().size)) / 2
            fold.forEachIndexed { row, id ->
                cards[id] = Rect(Offset(x, top + row * (CARD.height + ROW_GAP)), CARD)
            }
        }
        x += CARD.width + COLUMN_GAP
    }
    return LayeredLayout(cards, Size(max(0f, x - COLUMN_GAP), height))
}

private fun columnHeight(rows: Int) = rows * CARD.height + (rows - 1) * ROW_GAP

private fun rowsFor(count: Int): Int =
    if (count <= MAX_ROWS) count else max(MAX_ROWS, ceil(2 * sqrt(count.toFloat())).toInt())

private fun orderedColumns(ids: List<String>, edges: List<ResourceEdge>): List<List<String>> {
    val columnOf = columnOf(ids, edges)
    val columns = ids.groupBy { columnOf.getValue(it) }.toSortedMap().values.toMutableList()
    val before = edges.groupBy({ it.to }, { it.from })
    val after = edges.groupBy({ it.from }, { it.to })

    /** How far down its own column each card is, from 0 to 1. */
    val depth = HashMap<String, Float>()
    fun place(column: List<String>) =
        column.forEachIndexed { row, id -> depth[id] = (row + HALF_ROW) / column.size }
    columns.forEach(::place)

    fun sortBy(index: Int, neighbors: Map<String, List<String>>) {
        columns[index] = columns[index].sortedBy { id ->
            neighbors[id]?.map { neighbor -> depth.getValue(neighbor) }?.average()?.toFloat() ?: depth.getValue(id)
        }
        place(columns[index])
    }
    repeat(ORDERING_PASSES) {
        columns.indices.forEach { index -> sortBy(index, before) }
        columns.indices.reversed().forEach { index -> sortBy(index, after) }
    }
    return columns
}

/**
 * As far left as what comes before a card allows, then as close as possible to what comes after,
 * so a ConfigMap sits beside its pod rather than beside the Deployment.
 */
private fun columnOf(ids: List<String>, edges: List<ResourceEdge>): Map<String, Int> {
    val after = edges.groupBy({ it.from }, { it.to })
    val waitingFor = ids.associateWithTo(LinkedHashMap()) { 0 }
    edges.forEach { waitingFor.merge(it.to, 1, Int::plus) }

    val position = LinkedHashMap<String, Int>()
    val ready = ArrayDeque(ids.filter { waitingFor[it] == 0 })
    while (position.size < ids.size) {
        // Only a circle leaves nothing ready; entering it anywhere breaks it.
        val id = ready.removeFirstOrNull() ?: waitingFor.minBy { it.value }.key
        waitingFor -= id
        position[id] = position.size
        after[id].orEmpty().forEach { next ->
            if (waitingFor.computeIfPresent(next) { _, count -> count - 1 } == 0) ready += next
        }
    }

    fun later(id: String) =
        after[id].orEmpty().filter { position.getValue(it) > position.getValue(id) }

    val column = ids.associateWithTo(HashMap()) { 0 }
    position.keys.forEach { id ->
        later(id).forEach { column[it] = max(column.getValue(it), column.getValue(id) + 1) }
    }
    position.keys.reversed().forEach { id ->
        later(id).minOfOrNull { column.getValue(it) }?.let { column[id] = it - 1 }
    }
    return column
}
