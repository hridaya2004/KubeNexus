package dev.hridaya.kubenexus.data.resources

import dev.hridaya.kubenexus.core.common.result.Result
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ManifestEditingTest {

    private val job = """
        {"apiVersion":"batch/v1","kind":"Job",
         "metadata":{"name":"j","namespace":"ns","uid":"u","resourceVersion":"7",
           "creationTimestamp":"t","labels":{"a":"1","b":"2"},
           "annotations":{"kubectl.kubernetes.io/last-applied-configuration":"{}"}},
         "spec":{"parallelism":1,"suspend":false,"template":{"spec":{"restartPolicy":"Never"}}},
         "status":{"active":1}}
    """.trimIndent()

    private fun editable() = (ManifestEditing.editable(job) as Result.Success).data

    private fun patchOf(edit: (String) -> String): JsonObject? {
        val original = editable()
        val result = ManifestEditing.patch(original, edit(original.text))
        return (result as Result.Success).data?.let { Json.parseToJsonElement(it) as JsonObject }
    }

    @Test
    fun `hides what the server owns`() {
        val manifest = editable()

        assertEquals("7", manifest.resourceVersion)
        for (hidden in listOf(
            "status",
            "uid",
            "creationTimestamp",
            "resourceVersion",
            "last-applied",
        )) {
            assertTrue(hidden, hidden !in manifest.text)
        }
    }

    @Test
    fun `an unchanged manifest sends nothing`() {
        assertNull(patchOf { it })
    }

    @Test
    fun `sends only the changed field, guarded by the version it was read at`() {
        val patch = patchOf { it.replace("\"suspend\": false", "\"suspend\": true") }

        assertEquals(
            Json.parseToJsonElement("""{"spec":{"suspend":true},"metadata":{"resourceVersion":"7"}}"""),
            patch,
        )
    }

    @Test
    fun `a removed key becomes null so it is deleted`() {
        val patch =
            patchOf { it.replace("\"b\": \"2\"", "").replace("\"a\": \"1\",", "\"a\": \"1\"") }

        assertEquals(
            Json.parseToJsonElement("""{"metadata":{"labels":{"b":null},"resourceVersion":"7"}}"""),
            patch,
        )
    }

    @Test
    fun `text that is not a json object is rejected`() {
        assertTrue(ManifestEditing.patch(editable(), "[1]") is Result.Error)
        assertTrue(ManifestEditing.patch(editable(), "{") is Result.Error)
    }

    @Test
    fun `removing every annotation keeps the hidden one, and dropping metadata removes nothing`() {
        val annotated = job.replace("\"annotations\":{", "\"annotations\":{\"x\":\"1\",")
        val original = (ManifestEditing.editable(annotated) as Result.Success).data
        val shown = Json.parseToJsonElement(original.text) as JsonObject
        val metadata = shown.getValue("metadata") as JsonObject

        val edited = JsonObject(shown + ("metadata" to JsonObject(metadata - "annotations")))
        assertEquals(
            Result.Success(
                """{"metadata":{"annotations":{"x":null},"resourceVersion":"7"}}""",
            ),
            ManifestEditing.patch(original, edited.toString()),
        )
        assertEquals(
            Result.Success(null),
            ManifestEditing.patch(original, JsonObject(shown - "metadata").toString()),
        )
    }
}
