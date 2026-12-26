package dev.hridaya.kubenexus.presentation.clusters.components

import org.junit.Assert.assertEquals
import org.junit.Test

class TradePlacesTest {

    @Test
    fun `the new active cluster swaps with the old one and the rest stay put`() {
        val first = tradePlaces(emptyList(), setOf("a", "b", "c"), "a")
        assertEquals(listOf("a", "b", "c"), first)

        val second = tradePlaces(first, setOf("a", "b", "c"), "c")
        assertEquals(listOf("c", "b", "a"), second)
        assertEquals(second, tradePlaces(second, setOf("a", "b", "c"), "c"))
    }

    @Test
    fun `added clusters go last and removed ones drop out`() {
        assertEquals(
            listOf("a", "c", "d"),
            tradePlaces(listOf("a", "b", "c"), setOf("a", "c", "d"), "a"),
        )
        assertEquals(listOf("b", "c"), tradePlaces(listOf("a", "b", "c"), setOf("b", "c"), null))
    }
}
