package dev.hridaya.kubenexus.presentation.resources.kinds

import dev.hridaya.kubenexus.domain.resources.DeploymentSummary
import dev.hridaya.kubenexus.presentation.resources.shortImageName
import dev.hridaya.kubenexus.presentation.testing.english
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeploymentsPresentationTest {

    @Test
    fun `image names lose their registry and digest but keep the tag`() {
        assertEquals("nginx:1.27", shortImageName("nginx:1.27"))
        assertEquals("api:2.14.0", shortImageName("registry.example.com:5000/team/api:2.14.0"))
        assertEquals("api", shortImageName("ghcr.io/team/api@sha256:0123abcd"))
    }

    @Test
    fun `a shortened row still says and finds everything`() {
        val row = DeploymentsPresentation.row(
            DeploymentSummary(
                id = "id",
                name = "api",
                namespace = "default",
                desiredReplicas = 1000,
                readyReplicas = 1000,
                availableReplicas = 1000,
                images = listOf("registry.example.com/team/api:1"),
                creationTimestampMillis = 0L,
            ),
        )

        assertEquals("Healthy", row.statusLabel?.english)
        assertEquals("1000/1000 ready", row.details.first().text.english)
        assertEquals("registry.example.com/team/api:1", row.details.last().spokenText)
        assertTrue(row.matches("registry.example"))
    }
}
