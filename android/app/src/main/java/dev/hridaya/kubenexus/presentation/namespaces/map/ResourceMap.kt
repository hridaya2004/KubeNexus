package dev.hridaya.kubenexus.presentation.namespaces.map

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.ResourceEdge
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.groupConnected
import dev.hridaya.kubenexus.domain.resources.withoutSuperseded
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.presentation.namespaces.NamespaceSection
import dev.hridaya.kubenexus.presentation.resources.ResourceGroup
import dev.hridaya.kubenexus.presentation.resources.ResourcePresentation
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import kotlin.math.max
import kotlin.math.min

private const val GROUP_GAP = 12f
private const val GROUP_PADDING = 12f
internal const val GROUP_HEADER = 48f

/** Never smaller unless asked for, so names stay readable without zooming. */
internal const val READABLE_SCALE = 0.8f

/** Worst first, so a collapsed group shows the member that needs attention. */
private val SEVERITY = listOf(
    StatusTone.Failed,
    StatusTone.Warning,
    StatusTone.Pending,
    StatusTone.Unknown,
    StatusTone.Healthy,
    StatusTone.Completed,
)

@Immutable
data class MapNode(
    val id: String,
    val presentation: ResourcePresentation<*>,
    val row: ResourceRow,
    /** A pod's containers; empty for every other kind. */
    val containers: List<String> = emptyList(),
) {
    val isEmptyReplicaSet: Boolean
        get() = presentation.kind == ResourceKinds.ReplicaSets && row.status == StatusTone.Unknown
}

/** Connected objects, named after their [main] workload, or one object connected to nothing. */
@Immutable
data class MapGroup(
    val main: MapNode,
    val nodes: List<MapNode>,
    val edges: List<ResourceEdge>,
    val layout: LayeredLayout,
) {
    val id: String get() = main.id
    val isSingle: Boolean get() = nodes.size == 1

    /**
     * The member in the worst state, or null when none of them has one. The empty ReplicaSets
     * that every rollout leaves behind say nothing about the group.
     */
    val worst: MapNode? = nodes.filter { it.row.status != null && !it.isEmptyReplicaSet }
        .minByOrNull { SEVERITY.indexOf(it.row.status) }
}

@Immutable
data class ResourceMapUiState(
    /** Null until the map has been shown and built. */
    val groups: List<MapGroup>? = null,
    /** The kinds to choose from. */
    val kinds: List<ResourceGroup> = emptyList(),
    val hiddenKinds: Set<String> = emptySet(),
    /** Leaves out the ReplicaSets that a newer one has replaced. */
    val showsLatestOnly: Boolean = false,
    /** Titles of the kinds the cluster would not list, whose connections are missing. */
    val missingKinds: List<String> = emptyList(),
    val expandedGroups: Set<String> = emptySet(),
    val selectedId: String? = null,
) {
    /** Null too once the selected object is gone or its kind is hidden. */
    val selected: MapNode? =
        selectedId?.let { id -> groups?.firstNotNullOfOrNull { group -> group.nodes.find { it.id == id } } }

    /** The selected object and what it connects to directly; empty when nothing is selected. */
    val related: Set<String> = selected?.let { node ->
        groups.orEmpty().flatMap { it.edges }
            .filter { it.from == node.id || it.to == node.id }
            .flatMapTo(mutableSetOf(node.id)) { listOf(it.from, it.to) }
    }.orEmpty()
}

/**
 * Connects and lays out the objects of [sections], leaving out [hiddenKinds] and, for [latestOnly],
 * superseded ReplicaSets.
 */
internal fun buildMap(
    sections: List<NamespaceSection>,
    hiddenKinds: Set<String>,
    latestOnly: Boolean,
): List<MapGroup> {
    val shown = sections.filter { it.presentation.key !in hiddenKinds }
        .associateBy { it.presentation.kind.type }
    val rows = shown.mapValues { (_, section) -> section.rows.associateBy { it.id } }
    // Hidden kinds still decide what is superseded: a pod keeps its ReplicaSet either way.
    val listed = sections.associate { it.presentation.kind.type to it.objects }
    val objects = (if (latestOnly) withoutSuperseded(listed) else listed).filterKeys { it in shown }
    return groupConnected(objects).map { group ->
        val nodes = group.nodes.associate { node ->
            node.id to MapNode(
                id = node.id,
                presentation = shown.getValue(node.type).presentation,
                row = rows.getValue(node.type).getValue(node.summary.id),
                containers = (node.summary as? Pod)?.containerNames.orEmpty(),
            )
        }
        MapGroup(
            main = nodes.getValue(group.main.id),
            nodes = nodes.values.toList(),
            edges = group.edges,
            layout = layoutLayered(nodes.keys.toList(), group.edges),
        )
    }
}

internal data class PlacedNode(val node: MapNode, val bounds: Rect)

internal data class PlacedGroup(val group: MapGroup, val bounds: Rect, val isExpanded: Boolean)

/** An edge from the right of one card to the left of another. */
internal data class PlacedEdge(val edge: ResourceEdge, val start: Offset, val end: Offset)

internal data class PlacedMap(
    val size: Size,
    /** Groups of several objects; [nodes] has the cards of the expanded ones and the singles. */
    val groups: List<PlacedGroup>,
    val nodes: List<PlacedNode>,
    val edges: List<PlacedEdge>,
)

/** How wide the map may be on a screen of [width]: zoomed out to fit two cards if they stay readable. */
internal fun mapWidth(width: Float): Float =
    max(width, min(2 * CARD.width + 3 * GROUP_GAP, width / READABLE_SCALE))

/** Places [groups] in rows no wider than [maxWidth], except for an expanded group that is wider. */
internal fun placeMap(groups: List<MapGroup>, expanded: Set<String>, maxWidth: Float): PlacedMap {
    val placedGroups = mutableListOf<PlacedGroup>()
    val nodes = mutableListOf<PlacedNode>()
    val edges = mutableListOf<PlacedEdge>()
    var corner = Offset(GROUP_GAP, GROUP_GAP)
    var rowHeight = 0f
    var width = 0f

    groups.forEach { group ->
        val isExpanded = !group.isSingle && group.id in expanded
        val size = if (isExpanded) group.expandedSize else CARD
        if (corner.x > GROUP_GAP && corner.x + size.width + GROUP_GAP > maxWidth) {
            corner = Offset(GROUP_GAP, corner.y + rowHeight + GROUP_GAP)
            rowHeight = 0f
        }
        val bounds = Rect(corner, size)
        if (group.isSingle) {
            nodes += PlacedNode(group.main, bounds)
        } else {
            placedGroups += PlacedGroup(group, bounds, isExpanded)
        }
        if (isExpanded) {
            val inside = corner + Offset(GROUP_PADDING, GROUP_HEADER)
            val cards = group.layout.cards.mapValues { (_, card) -> card.translate(inside) }
            group.nodes.mapTo(nodes) { PlacedNode(it, cards.getValue(it.id)) }
            group.edges.mapTo(edges) {
                PlacedEdge(it, cards.getValue(it.from).centerRight, cards.getValue(it.to).centerLeft)
            }
        }
        rowHeight = max(rowHeight, size.height)
        width = max(width, bounds.right + GROUP_GAP)
        corner = corner.copy(x = bounds.right + GROUP_GAP)
    }
    val height = if (groups.isEmpty()) 0f else corner.y + rowHeight + GROUP_GAP
    return PlacedMap(Size(width, height), placedGroups, nodes, edges)
}

private val MapGroup.expandedSize: Size
    get() = Size(
        layout.size.width + 2 * GROUP_PADDING,
        layout.size.height + GROUP_HEADER + GROUP_PADDING,
    )
