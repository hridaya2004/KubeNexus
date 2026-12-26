package dev.hridaya.kubenexus.presentation.common.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImagePageUrlTest {

    @Test
    fun `images without a registry are on Docker Hub`() {
        assertEquals("https://hub.docker.com/_/nginx", imagePageUrl("nginx:1.27"))
        assertEquals("https://hub.docker.com/_/nginx", imagePageUrl("docker.io/library/nginx"))
        assertEquals(
            "https://hub.docker.com/r/bitnami/redis",
            imagePageUrl("bitnami/redis:7@sha256:0123"),
        )
    }

    @Test
    fun `known registries link to their own page`() {
        assertEquals(
            "https://quay.io/repository/argoproj/argocd",
            imagePageUrl("quay.io/argoproj/argocd:v3"),
        )
        assertEquals("https://ghcr.io/dexidp/dex", imagePageUrl("ghcr.io/dexidp/dex@sha256:0123"))
        assertEquals(
            "https://hub.docker.com/r/gitea/gitea",
            imagePageUrl("docker.gitea.com/gitea:28.4.0-rootless"),
        )
    }

    @Test
    fun `a registry without pages gives no link`() {
        assertNull(imagePageUrl("registry.k8s.io/pause:3.10"))
        assertNull(imagePageUrl("registry.example.com:5000/team/api:1"))
        assertNull(imagePageUrl("localhost/api"))
    }
}
