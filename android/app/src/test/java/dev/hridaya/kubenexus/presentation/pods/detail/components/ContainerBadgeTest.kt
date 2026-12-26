package dev.hridaya.kubenexus.presentation.pods.detail.components

import dev.hridaya.kubenexus.domain.resources.ContainerDetail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContainerBadgeTest {

    @Test
    fun `a finished container is completed even though Kubernetes calls it ready`() {
        assertEquals(
            ContainerBadge.Completed,
            badge("Terminated (exit 0)", ready = true, init = true),
        )
        assertEquals(
            ContainerBadge.Completed,
            badge("Terminated (exit 0)", ready = false, init = false),
        )
    }

    @Test
    fun `an init container that has not finished is not called unready`() {
        assertNull(badge("Running", ready = false, init = true))
        assertEquals(
            ContainerBadge.Failed,
            badge("Terminated (exit 1)", ready = false, init = true),
        )
    }

    @Test
    fun `a running container shows its readiness`() {
        assertEquals(ContainerBadge.Ready, badge("Running", ready = true, init = false))
        assertEquals(ContainerBadge.NotReady, badge("Running", ready = false, init = false))
    }

    private fun badge(state: String, ready: Boolean, init: Boolean) =
        ContainerDetail(
            name = "c",
            image = "i",
            isReady = ready,
            restartCount = 0,
            state = state,
        ).badge(init)
}
