package dev.hridaya.kubenexus.presentation.common

import org.junit.Assert.assertEquals
import org.junit.Test

class JsonTreesTest {

    @Test
    fun `a tree survives being edited as JSON`() {
        val tree = mapOf(
            "text" to "80",
            "number" to 80L,
            "fraction" to 1.5,
            "flag" to true,
            "blank" to null,
            "list" to listOf(mapOf("name" to "web"), "yes"),
        )

        assertEquals(tree, tree.toJson().toTree())
    }
}
