package dev.hridaya.kubenexus.presentation.namespaces.map

import androidx.compose.ui.geometry.Rect
import dev.hridaya.kubenexus.domain.resources.GenericObjectSummary
import dev.hridaya.kubenexus.domain.resources.ObjectLinks
import dev.hridaya.kubenexus.domain.resources.ObjectStatus
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.PodStatus
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.namespaces.NamespaceSection
import dev.hridaya.kubenexus.presentation.resources.kinds.GenericPresentation
import dev.hridaya.kubenexus.presentation.resources.kinds.PodsPresentation
import dev.hridaya.kubenexus.ui.icons.AppIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResourceMapTest {

    private fun pod(name: String, owner: String? = null, status: PodStatus = PodStatus.RUNNING) = Pod(
        id = "shop_$name",
        name = name,
        namespace = "shop",
        status = status,
        readyContainers = 1,
        totalContainers = 1,
        links = ObjectLinks(uid = name, ownerUids = listOfNotNull(owner)),
    )

    private fun mapOf(vararg pods: Pod) = buildMap(
        listOf(NamespaceSection(PodsPresentation, pods.map(PodsPresentation::row), pods.toList())),
        hiddenKinds = emptySet(),
        latestOnly = false,
    )

    private fun assertNoOverlap(bounds: List<Rect>) = bounds.forEachIndexed { index, one ->
        bounds.drop(index + 1).forEach { assertFalse("$one overlaps $it", one.overlaps(it)) }
    }

    @Test
    fun `a group shows its worst member`() {
        val group = mapOf(
            pod("a"),
            pod("b", owner = "a", status = PodStatus.PENDING),
            pod("c", owner = "a", status = PodStatus.FAILED),
        ).single()

        assertEquals("a", group.main.row.name)
        assertEquals("c", group.worst?.row?.name)
    }

    @Test
    fun `the empty replica sets of past rollouts do not speak for a group`() {
        val replicaSets = GenericPresentation(ResourceKinds.ReplicaSets, "", uiText(""), AppIcons.Outlined.Layers)
        val retired = GenericObjectSummary(
            id = "shop_old",
            name = "old",
            namespace = "shop",
            creationTimestampMillis = 0L,
            links = ObjectLinks(uid = "old", ownerUids = listOf("a")),
            status = ObjectStatus.Replicas(ready = 0, desired = 0),
        )
        val owner = pod("a")
        val group = buildMap(
            listOf(
                NamespaceSection(PodsPresentation, listOf(PodsPresentation.row(owner)), listOf(owner)),
                NamespaceSection(replicaSets, listOf(replicaSets.row(retired)), listOf(retired)),
            ),
            hiddenKinds = emptySet(),
            latestOnly = false,
        ).single()

        assertEquals("a", group.worst?.row?.name)
    }

    @Test
    fun `a collapsed group is one card and a single object is a card of its own`() {
        val placed = placeMap(mapOf(pod("a"), pod("b", owner = "a"), pod("alone")), emptySet(), 400f)

        assertEquals(listOf("a"), placed.groups.map { it.group.main.row.name })
        assertEquals(listOf("alone"), placed.nodes.map { it.node.row.name })
        assertTrue(placed.edges.isEmpty())
    }

    @Test
    fun `cards wrap to the width, two beside each other on a small phone`() {
        val groups = mapOf(pod("a"), pod("b"), pod("c"))
        listOf(360f, 412f).forEach { screen ->
            val placed = placeMap(groups, emptySet(), mapWidth(screen))

            assertEquals(2, placed.nodes.map { it.bounds.top }.distinct().size)
            assertTrue(placed.size.width * READABLE_SCALE <= screen)
            assertNoOverlap(placed.nodes.map { it.bounds })
        }
    }

    @Test
    fun `cards too large for two beside each other stay at full size in one column`() {
        val screen = 412f / 1.6f
        val placed = placeMap(mapOf(pod("a"), pod("b")), emptySet(), mapWidth(screen))

        assertEquals(1, placed.nodes.map { it.bounds.left }.distinct().size)
        assertTrue(placed.size.width <= screen)
    }

    @Test
    fun `an expanded group holds its cards and pushes the others aside`() {
        val groups = mapOf(pod("a"), pod("b", owner = "a"), pod("c", owner = "a"), pod("alone"))
        val placed = placeMap(groups, setOf(groups.first().id), 360f)

        val frame = placed.groups.single().bounds
        val (inside, outside) = placed.nodes.partition { it.node.row.name != "alone" }
        assertEquals(3, inside.size)
        inside.forEach {
            assertTrue(it.bounds.left >= frame.left && it.bounds.right <= frame.right)
            assertTrue(it.bounds.top >= frame.top + GROUP_HEADER && it.bounds.bottom <= frame.bottom)
        }
        assertFalse(frame.overlaps(outside.single().bounds))
        assertEquals(2, placed.edges.size)
        placed.edges.forEach { assertTrue(it.start.x < it.end.x) }
    }
}
