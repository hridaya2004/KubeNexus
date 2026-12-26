package dev.hridaya.kubenexus.presentation.main

import dev.hridaya.kubenexus.domain.argocd.ManagedResource
import dev.hridaya.kubenexus.domain.argocd.SyncStatus
import dev.hridaya.kubenexus.domain.explore.ApiResource
import dev.hridaya.kubenexus.presentation.navigation.Screen
import dev.hridaya.kubenexus.presentation.resources.genericPresentations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScreenOfResourceTest {

    private val allKinds = genericPresentations(
        listOf(
            api("namespaces", "Namespace", "v1"),
            api("secrets", "Secret", "v1"),
            api("clusterroles", "ClusterRole", "rbac.authorization.k8s.io/v1"),
            api("clusters", "Cluster", "postgresql.cnpg.io/v1"),
        ),
    )

    private fun api(name: String, kind: String, groupVersion: String) = ApiResource(
        name = name,
        kind = kind,
        groupVersion = groupVersion,
        isNamespaced = true,
        verbs = listOf("get", "list"),
    )

    private fun screenOf(group: String, kind: String, namespace: String = "") = screenOf(
        ManagedResource(group, kind, namespace, "x", SyncStatus.Synced, null, false),
        allKinds,
    )

    @Test
    fun `a resource opens on the screen of its kind`() {
        assertEquals(Screen.NamespaceResources("x"), screenOf("", "Namespace"))
        assertEquals(Screen.ResourceDetail("apps/v1/deployments", "web", "x"), screenOf("apps", "Deployment", "web"))
        assertEquals(Screen.ResourceDetail("v1/secrets", "web", "x"), screenOf("", "Secret", "web"))
        assertEquals(
            Screen.ResourceDetail("rbac.authorization.k8s.io/v1/clusterroles", "", "x"),
            screenOf("rbac.authorization.k8s.io", "ClusterRole"),
        )
        assertEquals(
            Screen.ResourceDetail("postgresql.cnpg.io/v1/clusters", "web", "x"),
            screenOf("postgresql.cnpg.io", "Cluster", "web"),
        )
    }

    @Test
    fun `a kind the cluster does not have opens nothing`() {
        assertNull(screenOf("example.com", "Cluster"))
    }
}
