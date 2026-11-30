package dev.hridaya.kubenexus.presentation.resources

import dev.hridaya.kubenexus.domain.model.APIResource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomResourcesTest {

    private val verbs = listOf("get", "list", "watch")

    private fun api(
        name: String,
        kind: String,
        groupVersion: String,
        namespaced: Boolean = true,
        verbs: List<String> = this.verbs,
        group: String = "",
        version: String = "",
    ) = APIResource(
        name = name,
        kind = kind,
        groupVersion = groupVersion,
        namespaced = namespaced,
        verbs = verbs,
        group = group,
        version = version,
    )

    @Test
    fun `built-in kinds and subresources are not custom resources`() {
        val presentations = customResourcePresentations(
            listOf(
                api("pods", "Pod", "v1"),
                api("deployments", "Deployment", "apps/v1", group = "apps", version = "v1"),
                api("ingresses", "Ingress", "networking.k8s.io/v1"),
                api("widgets/status", "Widget", "example.com/v1"),
            ),
        )

        assertTrue(presentations.isEmpty())
    }

    @Test
    fun `a resource from another group becomes a custom resource, even without a stored group and version`() {
        val presentation = customResourcePresentations(
            listOf(api("applications", "Application", "argoproj.io/v1alpha1", namespaced = true)),
        ).single()

        val type = presentation.kind.type
        assertEquals("argoproj.io", type.group)
        assertEquals("v1alpha1", type.version)
        assertEquals("argoproj.io/v1alpha1/applications", type.key)
        assertEquals("Application", type.kind)
        assertEquals("Application", presentation.title)
        assertEquals("applications", presentation.description)
        assertFalse(presentation.creatable)
    }

    @Test
    fun `cluster-scoped custom resources stay cluster-scoped`() {
        val type = customResourcePresentations(
            listOf(
                api(
                    "clusterissuers",
                    "ClusterIssuer",
                    "cert-manager.io/v1",
                    namespaced = false
                )
            ),
        ).single().kind.type

        assertFalse(type.namespaced)
    }

    @Test
    fun `resources that cannot be listed are left out, and the rest are sorted by kind`() {
        val presentations = customResourcePresentations(
            listOf(
                api("zebras", "Zebra", "example.com/v1"),
                api("write-onlys", "WriteOnly", "example.com/v1", verbs = listOf("create")),
                api("apples", "Apple", "example.com/v1"),
            ),
        )

        assertEquals(listOf("Apple", "Zebra"), presentations.map { it.kind.type.kind })
    }
}
