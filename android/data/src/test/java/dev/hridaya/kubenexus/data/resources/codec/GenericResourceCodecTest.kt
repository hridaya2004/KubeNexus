package dev.hridaya.kubenexus.data.resources.codec

import dev.hridaya.kubenexus.data.resources.ResourceCodecRegistry
import dev.hridaya.kubenexus.domain.resources.DataEntry
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class GenericResourceCodecTest {

    private val configMaps = GenericResourceCodec(ResourceKinds.ConfigMaps)
    private val secrets = GenericResourceCodec(ResourceKinds.Secrets)

    private fun b64(text: String) = Base64.getEncoder().encodeToString(text.toByteArray())

    private val lastApplied = "kubectl.kubernetes.io/last-applied-configuration"

    private val blobBase64 = Base64.getEncoder().encodeToString(byteArrayOf(0xC3.toByte(), 0x28))

    private val secretJson = """
        {
          "metadata": {
            "name": "db", "namespace": "prod", "creationTimestamp": "2024-05-01T10:00:00Z",
            "labels": {"app": "db"},
            "annotations": {"$lastApplied": "{\"data\":{\"password\":\"${b64("hunter2")}\"}}", "owner": "team-a"}
          },
          "type": "Opaque",
          "data": {
            "password": "${b64("hunter2")}",
            "blob": "$blobBase64"
          },
          "stringData": {"token": "s3cr3t-token"}
        }
    """.trimIndent()

    @Test
    fun `a listed secret decodes to its metadata, never its values`() {
        val listed = secrets.decodeList("""{"items":[$secretJson]}""").objects.single()

        assertEquals("db", listed.name)
        assertEquals("prod", listed.namespace)
        assertEquals(
            listed.summary,
            secrets.decodeSummaries("""{"items":[$secretJson]}""").single(),
        )
        assertEquals(listed.summary, secrets.decodeObject(secretJson).summary)
        for (leaked in listOf("hunter2", b64("hunter2"), "s3cr3t-token", blobBase64)) {
            assertFalse("$leaked was kept", leaked in listed.summary.toString())
        }
    }

    @Test
    fun `secret details decode values, flag binary ones and drop the last-applied annotation`() {
        val details = secrets.toDetails(secretJson, emptyList())

        assertTrue(details.isSensitive)
        assertEquals("Opaque", details.type)
        assertEquals(
            listOf(
                DataEntry("blob", value = null, sizeBytes = 2, encoded = blobBase64),
                DataEntry("password", value = "hunter2", sizeBytes = 7, encoded = b64("hunter2")),
            ),
            details.entries,
        )
        assertEquals(mapOf("owner" to "team-a"), details.annotations)
        assertEquals(mapOf("app" to "db"), details.labels)
    }

    @Test
    fun `configmap details keep text as is and show binary data as a size`() {
        val json = """
            {
              "metadata": {"name": "app", "namespace": "default"},
              "data": {"level": "debug"},
              "binaryData": {"cert": "${b64("abc")}"}
            }
        """.trimIndent()

        val details = configMaps.toDetails(json, emptyList())

        assertFalse(details.isSensitive)
        assertNull(details.type)
        assertEquals(
            listOf(
                DataEntry("cert", value = null, sizeBytes = 3),
                DataEntry("level", value = "debug", sizeBytes = 5),
            ),
            details.entries,
        )
    }

    @Test
    fun `an object without data describes as empty`() {
        val details = configMaps.toDetails("""{"metadata":{"name":"empty"}}""", emptyList())

        assertTrue(details.entries.isEmpty())
    }

    @Test
    fun `a malformed secret is reported without quoting it`() {
        val broken = """{"metadata":{"name":"db"},"data":{"password":"${b64("hunter2")}""""

        try {
            secrets.toDetails(broken, emptyList())
            fail("expected a failure")
        } catch (e: IllegalStateException) {
            assertFalse(b64("hunter2") in e.message.orEmpty())
            assertNull(e.cause)
        }
    }

    @Test
    fun `generic kinds are registered beside the typed ones`() {
        val registry = ResourceCodecRegistry(setOf(configMaps, secrets))

        assertEquals(configMaps, registry.codecFor(ResourceKinds.ConfigMaps))
        assertEquals(
            ResourceKinds.Secrets.type,
            registry.typeOf("v1", "Secret"),
        )
    }

    private val widgetJson = """
        {
          "apiVersion": "example.com/v1", "kind": "Widget",
          "metadata": {"name": "w1", "namespace": "prod"},
          "spec": {"size": 3},
          "status": {"phase": "Ready"}
        }
    """.trimIndent()

    @Test
    fun `a custom resource shows its spec and status as fields`() {
        val fields = configMaps.toDetails(widgetJson, emptyList()).fields

        assertTrue(fields!!.contains("\"size\": 3"))
        assertTrue(fields.contains("\"phase\": \"Ready\""))
        assertFalse(fields.contains("metadata"))
    }

    @Test
    fun `an object with nothing beyond metadata and data has no fields`() {
        val json = """{"metadata":{"name":"c"},"data":{"k":"v"}}"""

        assertNull(configMaps.toDetails(json, emptyList()).fields)
    }

    @Test
    fun `a secret never exposes fields`() {
        assertNull(secrets.toDetails(secretJson, emptyList()).fields)
    }
}
