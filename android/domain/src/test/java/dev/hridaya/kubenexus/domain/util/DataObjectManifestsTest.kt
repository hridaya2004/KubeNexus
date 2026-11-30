package dev.hridaya.kubenexus.domain.util

import dev.hridaya.kubenexus.domain.model.DataEntryDraft
import dev.hridaya.kubenexus.domain.model.DataObjectDraft
import dev.hridaya.kubenexus.domain.model.resource.DataEntry
import dev.hridaya.kubenexus.domain.model.resource.GenericObjectDetails
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class DataObjectManifestsTest {

    private fun b64(text: String) = Base64.getEncoder().encodeToString(text.toByteArray())

    private fun draft(vararg entries: Pair<String, String>, type: String = "") = DataObjectDraft(
        namespace = "prod",
        name = "app",
        type = type,
        entries = entries.map { DataEntryDraft(it.first, it.second) },
    )

    private fun details(vararg entries: DataEntry) = GenericObjectDetails(
        name = "app",
        namespace = "prod",
        creationTimestampMillis = null,
        labels = emptyMap(),
        annotations = emptyMap(),
        type = null,
        entries = entries.toList(),
        sensitive = false,
    )

    @Test
    fun `a configmap is created with its values as they are`() {
        val json = DataObjectManifests.create(ResourceKinds.ConfigMaps, draft("level" to "debug"))

        assertEquals(
            """{"apiVersion":"v1","kind":"ConfigMap","metadata":{"name":"app","namespace":"prod"},"data":{"level":"debug"}}""",
            json,
        )
    }

    @Test
    fun `a secret is created with base64 values and its type`() {
        val json = DataObjectManifests.create(
            ResourceKinds.Secrets,
            draft("password" to "hunter2", type = "Opaque"),
        )

        assertEquals(
            """{"apiVersion":"v1","kind":"Secret","metadata":{"name":"app","namespace":"prod"},"type":"Opaque","data":{"password":"${
                b64(
                    "hunter2"
                )
            }"}}""",
            json,
        )
    }

    @Test
    fun `values with quotes, newlines and document separators stay one json line`() {
        val value = "a \"quoted\" \\ value\nsecond: line\n---\nthird\ttab\u0001"

        val json =
            DataObjectManifests.create(ResourceKinds.ConfigMaps, draft("config.yaml" to value))

        assertFalse('\n' in json)
        assertTrue("""\"quoted\"""" in json)
        assertTrue("""\n---\n""" in json)
        assertTrue("""\u0001""" in json)
    }

    @Test
    fun `a patch sets changed keys, removes dropped ones and skips the rest`() {
        val original = details(
            DataEntry("keep", "same", 4),
            DataEntry("edit", "old", 3),
            DataEntry("drop", "gone", 4),
        )

        val patch = DataObjectManifests.patch(
            ResourceKinds.ConfigMaps,
            original,
            draft("keep" to "same", "edit" to "new", "add" to "fresh"),
        )

        assertEquals("""{"data":{"drop":null,"edit":"new","add":"fresh"}}""", patch)
    }

    @Test
    fun `a patch is null when nothing changed`() {
        val original = details(DataEntry("a", "1", 1))

        assertNull(DataObjectManifests.patch(ResourceKinds.ConfigMaps, original, draft("a" to "1")))
    }

    @Test
    fun `binary entries are never changed or removed`() {
        val original = details(
            DataEntry("text", "old", 3),
            DataEntry("cert", value = null, sizeBytes = 1200),
        )

        val patch =
            DataObjectManifests.patch(ResourceKinds.ConfigMaps, original, draft("text" to "new"))

        assertEquals("""{"data":{"text":"new"}}""", patch)
        assertFalse("cert" in patch.orEmpty())
    }

    @Test
    fun `a secret patch carries base64 values`() {
        val original = details(DataEntry("password", "old", 3))

        val patch =
            DataObjectManifests.patch(ResourceKinds.Secrets, original, draft("password" to "new"))

        assertEquals("""{"data":{"password":"${b64("new")}"}}""", patch)
    }
}
