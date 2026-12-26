package dev.hridaya.kubenexus.domain.resources

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PodOwnersTest {
    @Test
    fun `custom groups under k8s io own pods and built-in groups do not`() {
        assertNotNull(ResourceType("jobset.x-k8s.io", "v1", "jobsets", "JobSet").podIntermediates)
        assertNull(ResourceType("networking.k8s.io", "v1", "ingresses", "Ingress").podIntermediates)
    }

    @Test
    fun `pods are offered for what owns or refers to them`() {
        assertTrue(ResourceKinds.Ingresses.type.canLeadToPods)
        assertTrue(
            ResourceType("gateway.networking.k8s.io", "v1", "httproutes", "HTTPRoute").canLeadToPods,
        )
        assertFalse(ResourceKinds.ConfigMaps.type.canLeadToPods)
    }
}
