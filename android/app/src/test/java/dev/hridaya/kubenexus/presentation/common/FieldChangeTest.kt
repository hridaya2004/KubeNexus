package dev.hridaya.kubenexus.presentation.common

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class FieldChangeTest {

    private fun diff(before: String, after: String) =
        diffJson(Json.parseToJsonElement(before), Json.parseToJsonElement(after))

    private fun List<FieldChange>.lines() =
        map { "${it.trail.joinToString("/")}: ${it.sides().first} > ${it.sides().second}" }

    @Test
    fun `no changes when equal`() {
        assertEquals(emptyList<FieldChange>(), diff("""{"a":{"b":1}}""", """{"a":{"b":1}}"""))
    }

    @Test
    fun `reports changed, added and removed values under readable names`() {
        val changes = diff(
            """{"spec":{"backoffLimit":1},"metadata":{"labels":{"old":"x"}}}""",
            """{"spec":{"backoffLimit":2},"metadata":{"labels":{"new":"y"}}}""",
        )

        assertEquals(
            listOf(
                "Spec/Backoff limit: 1 > 2",
                "Metadata/Labels/old: x > null",
                "Metadata/Labels/new: null > y",
            ),
            changes.lines(),
        )
    }

    @Test
    fun `removing the first list item is one removal`() {
        val changes = diff(
            """{"containers":[{"name":"a"},{"name":"b"},{"name":"c"}]}""",
            """{"containers":[{"name":"b"},{"name":"c"}]}""",
        )

        assertEquals(listOf("Containers: a: Name: a > null"), changes.lines())
    }

    @Test
    fun `a change never reads the same on both sides`() {
        for ((before, after) in listOf(
            "1" to "\"1\"",
            "null" to "\"None\"",
            "\"\"" to "\"Empty\"",
            "{}" to "\"Empty\"",
        )) {
            val (old, new) = diff("""{"a":$before}""", """{"a":$after}""").single().sides()
            assertNotEquals(old, new)
        }
    }

    @Test
    fun `only the part that differs is picked out`() {
        assertEquals(9 until 10, differingRange("nginx:1.25", "nginx:1.27"))
        assertEquals("a", "aa".substring(differingRange("aa", "a")))
    }

    @Test
    fun `an added map keeps its keys as written`() {
        val change =
            diff("""{"metadata":{}}""", """{"metadata":{"labels":{"app":"web"}}}""").single()

        assertEquals("app: web", change.sides().second)
    }
}
