package dev.hridaya.kubenexus.data.resources

import dev.hridaya.kubenexus.data.resources.codec.DeploymentCodec
import dev.hridaya.kubenexus.data.resources.codec.PodCodec
import dev.hridaya.kubenexus.data.resources.codec.ServiceCodec
import dev.hridaya.kubenexus.data.source.remote.dto.K8sJson
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A watch event carries one object where a list carries many, so every codec must
 * decode both into exactly the same summary.
 */
class ResourceCodecsTest {

    private fun loadFixture(name: String): String =
        checkNotNull(javaClass.classLoader?.getResourceAsStream(name)) {
            "fixture $name not found on the test classpath"
        }.bufferedReader().use { it.readText() }

    private fun listOf(objectFixture: String): String =
        """{"metadata":{"resourceVersion":"7"},"items":[${loadFixture(objectFixture)}]}"""

    private fun assertListAndObjectAgree(
        codec: ResourceCodec<*, *>,
        listJson: String,
        objectJson: String,
    ) {
        val live = codec.decodeSummaries(listJson)
        val listed = codec.decodeList(listJson)

        assertTrue("fixture decoded to nothing", live.isNotEmpty())
        assertEquals(live, listed.objects.map { it.summary })
        assertEquals(live.first(), codec.decodeObject(objectJson).summary)
        assertEquals(live.map { it.name }, listed.objects.map { it.name })
        assertEquals(live.map { it.namespace }, listed.objects.map { it.namespace })
    }

    @Test
    fun `a pod decodes the same from a list and from an event`() {
        val list = loadFixture("pod-list.json")
        val first = K8sJson.parseToJsonElement(list).jsonObject.getValue("items").jsonArray.first()
        assertListAndObjectAgree(PodCodec, list, first.toString())
    }

    @Test
    fun `a deployment decodes the same from a list and from an event`() =
        assertListAndObjectAgree(
            DeploymentCodec,
            listOf("deployment-detail.json"),
            loadFixture("deployment-detail.json"),
        )

    @Test
    fun `a service decodes the same from a list and from an event`() =
        assertListAndObjectAgree(
            ServiceCodec,
            listOf("service-detail.json"),
            loadFixture("service-detail.json"),
        )

    @Test
    fun `a list keeps the version a watch resumes from`() {
        val listed = ServiceCodec.decodeList(listOf("service-detail.json"))

        assertEquals("7", listed.resourceVersion)
    }

    @Test
    fun `an object keeps its own version`() {
        val live = PodCodec.decodeObject(
            """{"metadata":{"name":"web-1","namespace":"web","resourceVersion":"12"}}""",
        )

        assertEquals("12", live.resourceVersion)
        assertEquals("web/web-1", live.key)
    }
}
