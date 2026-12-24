package dev.hridaya.kubenexus.presentation.namespaces.map

import dev.hridaya.kubenexus.domain.resources.ResourceEdge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LayeredLayoutTest {

    private fun layout(ids: List<String>, vararg edges: Pair<String, String>) =
        layoutLayered(ids, edges.map { (from, to) -> ResourceEdge(from, to) })

    private fun LayeredLayout.left(id: String) = cards.getValue(id).left

    private fun assertNoOverlap(layout: LayeredLayout) {
        val cards = layout.cards.values.toList()
        cards.forEachIndexed { index, card ->
            assertTrue(card.left >= 0 && card.right <= layout.size.width)
            assertTrue(card.top >= 0 && card.bottom <= layout.size.height)
            cards.drop(index + 1).forEach { assertFalse("$card overlaps $it", card.overlaps(it)) }
        }
    }

    @Test
    fun `owners run left to right and configuration sits beside its pod`() {
        val layout = layout(
            listOf("pod", "config", "replicas", "deployment"),
            "deployment" to "replicas",
            "replicas" to "pod",
            "config" to "pod",
        )

        assertTrue(layout.left("deployment") < layout.left("replicas"))
        assertTrue(layout.left("replicas") < layout.left("pod"))
        assertEquals(layout.left("replicas"), layout.left("config"))
        assertNoOverlap(layout)
    }

    @Test
    fun `a replica set without pods stays in the column of the others`() {
        val layout = layout(
            listOf("deployment", "old", "new", "pod"),
            "deployment" to "old",
            "deployment" to "new",
            "new" to "pod",
        )
        assertEquals(layout.left("new"), layout.left("old"))
    }

    @Test
    fun `cards are ordered to follow what they connect to`() {
        val layout = layout(
            listOf("a", "b", "c", "to-c", "to-b", "to-a"),
            "a" to "to-a",
            "b" to "to-b",
            "c" to "to-c",
        )
        listOf("a", "b", "c").forEach {
            assertEquals(layout.cards.getValue(it).top, layout.cards.getValue("to-$it").top)
        }
    }

    @Test
    fun `a circle is laid out like any other graph`() {
        val layout = layout(listOf("a", "b", "c"), "a" to "b", "b" to "c", "c" to "a")

        assertEquals(3, layout.cards.values.map { it.left }.distinct().size)
        assertNoOverlap(layout)
    }

    @Test
    fun `hundreds of pods fold into several columns`() {
        val pods = List(400) { "pod-$it" }
        val layout = layoutLayered(pods + "replicas", pods.map { ResourceEdge("replicas", it) })

        assertEquals(401, layout.cards.size)
        assertTrue(layout.size.height < 4000)
        assertTrue(pods.all { layout.left(it) > layout.left("replicas") })
        assertNoOverlap(layout)
    }
}
