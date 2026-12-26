package dev.hridaya.kubenexus.presentation.resources.kinds

import dev.hridaya.kubenexus.domain.resources.ClaimPhase
import dev.hridaya.kubenexus.domain.resources.JobPhase
import dev.hridaya.kubenexus.domain.resources.ObjectStatus
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.presentation.testing.english
import org.junit.Assert.assertEquals
import org.junit.Test

class ObjectStatusPresentationTest {

    private fun ObjectStatus.shown() = Triple(tone, label.english, detail?.text?.english)

    @Test
    fun `each status shows a tone, a name and its numbers`() {
        val expected = mapOf(
            ObjectStatus.Replicas(2, 2) to Triple(StatusTone.Healthy, "Healthy", "2/2 ready"),
            ObjectStatus.Replicas(1, 2) to Triple(StatusTone.Warning, "Degraded", "1/2 ready"),
            ObjectStatus.Replicas(0, 1) to Triple(StatusTone.Failed, "Unhealthy", "0/1 ready"),
            ObjectStatus.Replicas(0, 0) to Triple(StatusTone.Unknown, "Scaled to zero", "0/0 ready"),
            ObjectStatus.Job(JobPhase.Failed, 0, 1) to Triple(StatusTone.Failed, "Failed", "0/1 completed"),
            ObjectStatus.Job(JobPhase.Complete, 3, null) to Triple(StatusTone.Completed, "Complete", "3 completed"),
            ObjectStatus.Schedule("0 2 * * *", isSuspended = false, runningJobs = 0) to
                Triple(StatusTone.Healthy, "Scheduled", "0 2 * * *"),
            ObjectStatus.Schedule("0 2 * * *", isSuspended = false, runningJobs = 1) to
                Triple(StatusTone.Healthy, "Running", "0 2 * * *"),
            ObjectStatus.Schedule("0 2 * * *", isSuspended = true, runningJobs = 0) to
                Triple(StatusTone.Unknown, "Suspended", "0 2 * * *"),
            ObjectStatus.Claim(ClaimPhase.Pending, "1Gi") to Triple(StatusTone.Pending, "Pending", "1Gi"),
            ObjectStatus.Claim(ClaimPhase.Lost, null) to Triple(StatusTone.Failed, "Lost", null),
            ObjectStatus.Node(isReady = true, isSchedulable = false, listOf("worker"), "v1.35.0") to
                Triple(StatusTone.Unknown, "Cordoned", "v1.35.0"),
            ObjectStatus.Node(isReady = false, isSchedulable = false, emptyList(), "v1.35.0") to
                Triple(StatusTone.Failed, "Not ready", "v1.35.0"),
        )

        assertEquals(expected, expected.mapValues { (status, _) -> status.shown() })
    }
}
