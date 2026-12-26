package dev.hridaya.kubenexus.presentation.navigation

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenTest {

    private val screens: List<Screen> = listOf(
        Screen.TopLevel,
        Screen.ResourceList(typeKey = "apps/v1/deployments"),
        Screen.ResourceDetail(
            typeKey = "v1/pods",
            namespace = "kube-system",
            name = "coredns-7db6d8ff4d-x2v9k",
        ),
        Screen.CreateResource(typeKey = "v1/services"),
        Screen.EditResource(typeKey = "v1/secrets", namespace = "prod", name = "db"),
        Screen.ManageClusters,
        Screen.ApiResources,
        Screen.ArgoApplications,
        Screen.ArgoApplication(namespace = "argocd", name = "guestbook"),
        Screen.Logcat,
        Screen.OpenSourceLicenses,
    )

    @Test
    fun `every screen survives being saved and restored`() {
        val restored = screens.map { screen ->
            Json.decodeFromString(
                Screen.serializer(),
                Json.encodeToString(Screen.serializer(), screen),
            )
        }

        assertEquals(screens, restored)
    }

    @Test
    fun `only screens that show the cluster's data are bound to it`() {
        val bound = screens.filter { it.isClusterBound }

        assertEquals(
            listOf(
                Screen.ResourceList("apps/v1/deployments"),
                Screen.ResourceDetail("v1/pods", "kube-system", "coredns-7db6d8ff4d-x2v9k"),
                Screen.CreateResource("v1/services"),
                Screen.EditResource("v1/secrets", "prod", "db"),
            ),
            bound,
        )
        assertFalse(Screen.TopLevel.isClusterBound)
        assertTrue(Screen.ResourceList("x").isClusterBound)
    }
}
