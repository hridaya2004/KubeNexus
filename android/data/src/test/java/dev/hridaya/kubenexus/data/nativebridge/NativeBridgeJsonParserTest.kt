package dev.hridaya.kubenexus.data.nativebridge

import dev.hridaya.kubenexus.domain.explore.SchemaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NativeBridgeJsonParserTest {

    private lateinit var parser: NativeBridgeJsonParser

    @Before
    fun setUp() {
        parser = NativeBridgeJsonParser()
    }

    private fun loadFixture(name: String): String =
        javaClass.classLoader?.getResourceAsStream(name)!!.bufferedReader().readText()

    private fun definitions(fixture: String) = parser.parseDefinitions(loadFixture(fixture))!!

    @Test
    fun `parseApiResources returns empty list for blank input`() {
        assertTrue(parser.parseApiResources("").isEmpty())
        assertTrue(parser.parseApiResources("   ").isEmpty())
    }

    @Test
    fun `parseApiResources splits groupVersion, dedupes and sorts core first`() {
        val resources = parser.parseApiResources(loadFixture("api-resources.json"))

        assertEquals(4, resources.size)

        // Core group first, then by group, names sorted inside each.
        assertEquals(
            listOf("v1/nodes", "v1/pods", "apps/v1/deployments", "apps/v1/pods"),
            resources.map { "${it.groupVersion}/${it.name}" },
        )
        assertEquals("apps", resources[2].group)
        assertEquals("v1", resources[2].version)

        val corePods = resources.first { it.name == "pods" }
        assertEquals("", corePods.group)
        assertEquals("v1", corePods.version)
        assertEquals("pod", corePods.singularName)
        assertTrue(corePods.isNamespaced)
        assertEquals(listOf("po"), corePods.shortNames)
        assertEquals(listOf("all"), corePods.categories)

        val nodes = resources.first { it.name == "nodes" }
        assertFalse(nodes.isNamespaced)
        assertEquals("Node", nodes.kind)
    }

    @Test
    fun `parseApiResources hides entries without verbs`() {
        val payload =
            """[{"groupVersion":"v1","resources":[{"name":"ghosts","kind":"Ghost","verbs":[]}]}]"""

        assertTrue(parser.parseApiResources(payload).isEmpty())
    }

    @Test
    fun `parseApiResources drops repeated entries within a group version`() {
        val payload = loadFixture("api-resources-duplicates.json")

        assertEquals(1, parser.parseApiResources(payload).size)
    }

    @Test
    fun `findDefinition matches singular and plural against schema GVKs`() {
        val schema = definitions("openapi-pod-schema.json")

        val pod = parser.findDefinition(schema, "pod", "", NOW)!!
        assertEquals("Pod", pod.kind)
        assertEquals("", pod.group)
        assertEquals("v1", pod.version)
        assertEquals("v1", pod.groupVersion)
        assertEquals("Pod is a collection of containers.", pod.description)
        assertEquals(NOW, pod.lastUpdated)

        // Fields come out sorted by name; $ref maps to its last path segment;
        // format rides along in parentheses; required comes from the schema.
        assertEquals(
            listOf("apiVersion", "restartPolicy", "status", "terminationGracePeriodSeconds"),
            pod.fields.map { it.name },
        )
        val status = pod.fields.first { it.name == "status" }
        assertEquals("PodStatus", status.type)
        assertFalse(status.isRequired)
        assertTrue(pod.fields.first { it.name == "apiVersion" }.isRequired)
        assertEquals(
            "integer (int64)",
            pod.fields.first { it.name == "terminationGracePeriodSeconds" }.type,
        )

        val podsPlural = parser.findDefinition(schema, "pods", "v1", NOW)!!
        assertEquals("Pod", podsPlural.kind)
    }

    @Test
    fun `findDefinitionByGvk matches exact GVK regardless of pluralization`() {
        val schema = definitions("openapi-schema-test.json")

        val policy = parser.findDefinitionByGvk(schema, "kyverno.io", "v1", "Policy", NOW)
        assertEquals("Policy", policy?.kind)
        assertEquals("Kyverno policy rule set.", policy?.description)

        // The heuristic finder only knows singular+s, so irregular plurals
        // require the discovery-driven GVK path.
        assertNull(parser.findDefinition(schema, "policies", "kyverno.io/v1", NOW))
    }

    @Test
    fun `findDefinition uses groupVersion to disambiguate`() {
        val schema = definitions("openapi-pod-multiversion.json")

        assertEquals(
            "Something pod.",
            parser.findDefinition(schema, "pod", "something/v2", NOW)!!.description,
        )
        assertEquals(
            "Core pod.",
            parser.findDefinition(schema, "pod", "v1", NOW)!!.description,
        )
    }

    @Test
    fun `parseDefinitions returns the definitions map or null`() {
        val schema = loadFixture("openapi-pod-schema.json")

        val definitions = parser.parseDefinitions(schema)
        assertNotNull(definitions)
        assertTrue(definitions!!.has("io.k8s.api.core.v1.Pod"))

        assertNull(parser.parseDefinitions(""))
        assertNull(parser.parseDefinitions("   "))
        assertNull(parser.parseDefinitions("""{"paths":{}}"""))
    }

    @Test
    fun `findSchema follows references, lists, maps and a schema that contains itself`() {
        val definitions = parser.parseDefinitions(
            """
            {"definitions": {
              "Widget": {
                "x-kubernetes-group-version-kind": [{"group": "acme.io", "version": "v1", "kind": "Widget"}],
                "properties": {
                  "spec": {"description": "What to run", "${'$'}ref": "#/definitions/Spec"},
                  "gone": {"${'$'}ref": "#/definitions/Missing"}
                }
              },
              "Spec": {
                "description": "A spec",
                "type": "object",
                "required": ["policy"],
                "properties": {
                  "policy": {"type": "string", "enum": ["Always", "Never"]},
                  "count": {"type": "integer", "format": "int32"},
                  "port": {"${'$'}ref": "#/definitions/IntOrString"},
                  "share": {"x-kubernetes-int-or-string": true},
                  "labels": {"type": "object", "additionalProperties": {"type": "string"}},
                  "nested": {"type": "array", "items": {"${'$'}ref": "#/definitions/Spec"}}
                }
              },
              "IntOrString": {"type": "string", "format": "int-or-string"}
            }}
            """.trimIndent(),
        )!!

        val widget = parser.findSchema(definitions, "acme.io", "v1", "Widget")!!
        val spec = widget.child("spec")!!

        assertEquals(SchemaType.OBJECT, widget.type)
        assertEquals("What to run", spec.description)
        assertEquals(setOf("policy"), spec.required)
        assertEquals(listOf("Always", "Never"), spec.child("policy")?.choices)
        assertEquals(SchemaType.INTEGER, spec.child("count")?.type)
        assertEquals(SchemaType.INTEGER_OR_TEXT, spec.child("port")?.type)
        assertEquals(SchemaType.INTEGER_OR_TEXT, spec.child("share")?.type)
        assertEquals(SchemaType.TEXT, spec.child("labels")?.child("app")?.type)
        assertEquals(
            SchemaType.INTEGER,
            spec.child("nested")?.child("0")?.child("nested")?.child("3")?.child("count")?.type,
        )
        assertEquals(SchemaType.ANY, widget.child("gone")?.type)
        assertNull(spec.child("unheardOf"))
        assertNull(parser.findSchema(definitions, "acme.io", "v2", "Widget"))
    }

    @Test
    fun `a definition the schema lacks is null`() {
        val definitions = definitions("openapi-pod-schema.json")

        assertNull(parser.findDefinitionByGvk(definitions, "acme.io", "v1", "Widget", NOW))
        assertNull(parser.findDefinition(definitions, "widgets", "acme.io/v1", NOW))
        // A blank kind cannot be resolved by GVK.
        assertNull(parser.findDefinitionByGvk(definitions, "", "v1", "", NOW))
    }

    private companion object {
        const val NOW = 1_700_000_000_000L
    }
}
