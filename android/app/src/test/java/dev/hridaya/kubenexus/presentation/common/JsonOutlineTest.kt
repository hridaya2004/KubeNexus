package dev.hridaya.kubenexus.presentation.common

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonOutlineTest {

    private fun outline(name: String, json: String) = Json.parseToJsonElement(json).outline(name)

    /** Each row as its indent and text, which is what is read off the screen. */
    private fun List<OutlineRow>.lines() = map { row ->
        "  ".repeat(row.depth) + when (row) {
            is OutlineRow.Heading -> row.label
            is OutlineRow.Value -> "${row.label}: ${row.value}"
            is OutlineRow.Condition -> "${row.type} = ${row.status}/${row.reason}"
        }
    }

    @Test
    fun `a value still to be given is not summed up as null`() {
        val ports = Json.parseToJsonElement("""[{"name":null,"port":null},{"port":80}]""")

        assertEquals("Item, 80", ports.summary())
    }

    @Test
    fun `lists and objects become headings and names, not paths`() {
        val rows = outline(
            "spec",
            """{"hostnames":["a.dev","b.dev"],"matches":[{"path":{"type":"Exact"}}],
                "kinds":[{"group":"g","kind":"HTTPRoute"},{"kind":"GRPCRoute"}],
                "listeners":[{"name":"http","tls":{"mode":"x"}},{"port":81,"tls":{}}],
                "selector":{"app":"web"},
                "podSelector":{},"ports":[],"group":""}""",
        )

        assertEquals(
            listOf(
                "Hostnames: a.dev\nb.dev",
                "Matches \u203a Path",
                "  Type: Exact",
                "Kinds",
                "  HTTPRoute",
                "    Group: g",
                "    Kind: HTTPRoute",
                "  GRPCRoute",
                "    Kind: GRPCRoute",
                "Listeners",
                "  http",
                "    Name: http",
                "    Tls",
                "      Mode: x",
                "  Listeners 2",
                "    Port: 81",
                "    Tls: Empty",
                "Selector",
                "  app: web",
                "Pod selector: Empty",
                "Ports: None",
                "Group: Empty",
            ),
            rows.lines(),
        )
        assertEquals(rows.size, rows.distinctBy { it.path }.size)
    }

    @Test
    fun `a field named like its parent keeps every row indented from zero`() {
        val rows = outline("status", """{"status":{"a":1,"b":2},"x":1}""")

        assertTrue(rows.all { it.depth >= 0 })
        assertEquals("Status", rows.lines().first())
    }

    @Test
    fun `a condition is one row`() {
        val rows = outline(
            "status",
            """{"conditions":[{"type":"ResolvedRefs","status":"True","reason":"ResolvedRefs",
                "message":"","observedGeneration":3}]}""",
        )

        assertEquals(listOf("Conditions", "  Resolved refs = True/"), rows.lines())
    }

    @Test
    fun `names keep their acronyms, and keys that are not identifiers stay as written`() {
        assertEquals("Cluster IP", friendlyName("clusterIP"))
        assertEquals("TLS config", friendlyName("TLSConfig"))
        assertEquals("app.kubernetes.io/name", friendlyName("app.kubernetes.io/name"))
    }
}
