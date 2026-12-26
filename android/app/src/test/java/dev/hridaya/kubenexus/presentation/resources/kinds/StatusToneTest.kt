package dev.hridaya.kubenexus.presentation.resources.kinds

import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.PodStatus
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import org.junit.Assert.assertEquals
import org.junit.Test

class StatusToneTest {

    @Test
    fun `a deployment warns while some replicas are ready and fails with none`() {
        assertEquals(
            DeploymentHealth.Healthy,
            DeploymentHealth.of(desired = 3, ready = 3, available = 3),
        )
        assertEquals(
            DeploymentHealth.Degraded,
            DeploymentHealth.of(desired = 3, ready = 3, available = 2),
        )
        assertEquals(
            DeploymentHealth.Degraded,
            DeploymentHealth.of(desired = 3, ready = 1, available = 1),
        )
        assertEquals(
            DeploymentHealth.Unhealthy,
            DeploymentHealth.of(desired = 3, ready = 0, available = 0),
        )
        assertEquals(
            DeploymentHealth.ScaledDown,
            DeploymentHealth.of(desired = 0, ready = 0, available = 0),
        )
    }

    @Test
    fun `a pod warns while it crashes or is not fully ready`() {
        assertEquals(StatusTone.Healthy, tone(PodStatus.RUNNING, ready = 2, total = 2))
        assertEquals(StatusTone.Warning, tone(PodStatus.RUNNING, ready = 1, total = 2))
        assertEquals(StatusTone.Warning, tone(PodStatus.CRASH_LOOP, ready = 0, total = 1))
        assertEquals(StatusTone.Failed, tone(PodStatus.FAILED, ready = 0, total = 1))
    }

    private fun tone(status: PodStatus, ready: Int, total: Int) = PodsPresentation.row(
        Pod(
            id = "id",
            name = "web",
            namespace = "default",
            status = status,
            readyContainers = ready,
            totalContainers = total,
        ),
    ).status
}
