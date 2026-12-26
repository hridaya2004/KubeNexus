package dev.hridaya.kubenexus.data.resources

import dev.hridaya.kubenexus.data.resources.codec.DeploymentCodec
import dev.hridaya.kubenexus.data.resources.codec.PodCodec
import dev.hridaya.kubenexus.data.resources.codec.ServiceCodec
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.PodDetails
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ResourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class ResourceCodecRegistryTest {

    private val registry = ResourceCodecRegistry(setOf(PodCodec, DeploymentCodec, ServiceCodec))

    @Test
    fun `finds the codec registered for a kind`() {
        assertSame(DeploymentCodec, registry.codecFor(ResourceKinds.Deployments))
    }

    @Test
    fun `resolves a manifest's apiVersion and kind to the resource type`() {
        assertEquals(ResourceKinds.Deployments.type, registry.typeOf("apps/v1", "Deployment"))
        assertEquals(ResourceKinds.Services.type, registry.typeOf("v1", "Service"))
    }

    @Test
    fun `does not resolve a kind under the wrong api group`() {
        assertNull(registry.typeOf("v1", "Deployment"))
    }

    @Test
    fun `a generic kind nobody registered, such as a custom resource, gets its own codec`() {
        val widgets = ResourceKinds.generic(
            ResourceType(
                group = "example.com",
                version = "v1",
                plural = "widgets",
                kind = "Widget",
            ),
        )

        val codec = registry.codecFor(widgets)

        assertEquals(widgets, codec.kind)
        assertSame(codec, registry.codecFor(widgets))
    }

    @Test(expected = IllegalStateException::class)
    fun `asking for an unregistered kind fails loudly`() {
        ResourceCodecRegistry(setOf(PodCodec)).codecFor(ResourceKinds.Services)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `two codecs for the same type are rejected`() {
        val impostor = object : ResourceCodec<Pod, PodDetails> by PodCodec {}
        ResourceCodecRegistry(setOf(PodCodec, impostor))
    }
}
