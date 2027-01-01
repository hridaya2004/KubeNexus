package dev.hridaya.kubenexus.data.resources

import dev.hridaya.kubenexus.data.resources.codec.PodCodec
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TypedCodecTest {

    private val podList = """{"items":[{"metadata":{"name":"web","namespace":"prod"}}]}"""

    @Test
    fun `decodes the summaries its kind declares`() {
        val codec = TypedCodec(ResourceKinds.Pods, PodCodec)

        assertEquals("web", codec.decodeSummaries(podList).single().name)
        assertEquals("web", codec.decodeList(podList).objects.single().summary.name)
    }

    @Test
    fun `a codec of another kind fails where it decodes`() {
        val codec = TypedCodec(ResourceKinds.Services, PodCodec)

        assertThrows(ClassCastException::class.java) { codec.decodeSummaries(podList) }
        assertThrows(ClassCastException::class.java) { codec.decodeList(podList) }
    }
}
