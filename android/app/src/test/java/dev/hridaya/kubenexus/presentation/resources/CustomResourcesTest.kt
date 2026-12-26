package dev.hridaya.kubenexus.presentation.resources

import dev.hridaya.kubenexus.domain.explore.ApiResource
import dev.hridaya.kubenexus.presentation.testing.english
import dev.hridaya.kubenexus.ui.icons.AppIcons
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
    ) = ApiResource(
        name = name,
        kind = kind,
        groupVersion = groupVersion,
        isNamespaced = namespaced,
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
    fun `only custom resources can be deleted, not the built-in kinds beside them`() {
        val deletable = genericPresentations(
            listOf(
                api("nodes", "Node", "v1", namespaced = false, verbs = verbs + "delete"),
                api("applications", "Application", "argoproj.io/v1alpha1", verbs = verbs + "delete"),
                api("reports", "Report", "example.com/v1"),
            ),
        ).filter { it.isDeletable }

        assertEquals(listOf("Application"), deletable.map { it.title })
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
        assertEquals("applications", presentation.description.english)
        assertFalse(presentation.isCreatable)
    }

    @Test
    fun `a custom resource can be created when the cluster allows it`() {
        val presentation = customResourcePresentations(
            listOf(api("widgets", "Widget", "example.com/v1", verbs = verbs + "create")),
        ).single()

        assertTrue(presentation.isCreatable)
    }

    @Test
    fun `cluster-scoped custom resources stay cluster-scoped`() {
        val type = customResourcePresentations(
            listOf(
                api(
                    "clusterissuers",
                    "ClusterIssuer",
                    "cert-manager.io/v1",
                    namespaced = false,
                ),
            ),
        ).single().kind.type

        assertFalse(type.isNamespaced)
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

    @Test
    fun `gateway api kinds join Networking with their own icons`() {
        val discovered = customResourcePresentations(
            listOf(
                api("httproutes", "HTTPRoute", "gateway.networking.k8s.io/v1"),
                api("gateways", "Gateway", "gateway.networking.k8s.io/v1"),
                api("widgets", "Widget", "example.com/v1"),
            ),
        )

        val networking = ResourceCatalog.groupsWith(discovered).single { english(it.title) == "Networking" }

        assertEquals(
            listOf("Gateway", "HTTPRoute"),
            networking.resources.takeLast(2).map { it.kind.type.kind },
        )
        assertTrue(
            discovered.filter { it.isGatewayApi }
                .none { it.icon == AppIcons.Outlined.Extension },
        )
    }
}
