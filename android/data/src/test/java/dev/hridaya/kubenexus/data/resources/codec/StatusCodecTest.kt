package dev.hridaya.kubenexus.data.resources.codec

import dev.hridaya.kubenexus.domain.resources.ClaimPhase
import dev.hridaya.kubenexus.domain.resources.JobPhase
import dev.hridaya.kubenexus.domain.resources.ObjectStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class StatusCodecTest {

    private fun StatusCodec<*>.statusOf(fields: String) =
        decodeObject("""{"metadata":{"name":"a"},$fields}""").summary.status

    @Test
    fun `replicas are counted, and default to one as on the server`() {
        assertEquals(
            ObjectStatus.Replicas(ready = 1, desired = 3),
            StatusCodec.StatefulSets.statusOf(""""spec":{"replicas":3},"status":{"readyReplicas":1}"""),
        )
        assertEquals(
            ObjectStatus.Replicas(ready = 0, desired = 1),
            StatusCodec.ReplicaSets.statusOf(""""spec":{},"status":{"replicas":1}"""),
        )
        assertEquals(
            ObjectStatus.Replicas(ready = 4, desired = 5),
            StatusCodec.DaemonSets.statusOf(""""status":{"desiredNumberScheduled":5,"numberReady":4}"""),
        )
    }

    @Test
    fun `an object's page tells the same as its row`() {
        val json = """{"metadata":{"name":"db"},"spec":{"replicas":3},"status":{"readyReplicas":1}}"""

        assertEquals(
            ObjectStatus.Replicas(ready = 1, desired = 3),
            StatusCodec.StatefulSets.toDetails(json, emptyList()).status,
        )
    }

    @Test
    fun `a job is in the state its conditions say, before what is still running`() {
        fun phaseOf(fields: String) = (StatusCodec.Jobs.statusOf(fields) as ObjectStatus.Job).phase

        assertEquals(
            JobPhase.Failed,
            phaseOf(""""status":{"active":1,"conditions":[{"type":"Failed","status":"True"}]}"""),
        )
        assertEquals(
            JobPhase.Running,
            phaseOf(""""status":{"active":1,"conditions":[{"type":"Failed","status":"False"}]}"""),
        )
        assertEquals(
            JobPhase.Complete,
            phaseOf(""""status":{"conditions":[{"type":"Complete","status":"True"}]}"""),
        )
        assertEquals(JobPhase.Suspended, phaseOf(""""spec":{"suspend":true}"""))
        assertEquals(JobPhase.Pending, phaseOf(""""status":{}"""))
    }

    @Test
    fun `a cron job tells its schedule and what it is running`() {
        assertEquals(
            ObjectStatus.Schedule("0 2 * * *", isSuspended = true, runningJobs = 1),
            StatusCodec.CronJobs.statusOf(
                """"spec":{"schedule":"0 2 * * *","suspend":true},"status":{"active":[{"name":"a-1"}]}""",
            ),
        )
    }

    @Test
    fun `a node tells its roles, its version and whether it takes pods`() {
        val node = StatusCodec.Nodes.decodeObject(
            """
            {"metadata":{"name":"n1","labels":{"node-role.kubernetes.io/control-plane":"true","a":"b"}},
             "spec":{"unschedulable":true},
             "status":{"conditions":[{"type":"MemoryPressure","status":"False"},{"type":"Ready","status":"True"}],
               "nodeInfo":{"kubeletVersion":"v1.35.0"}}}
            """.trimIndent(),
        ).summary

        assertEquals("", node.namespace)
        assertEquals(
            ObjectStatus.Node(isReady = true, isSchedulable = false, listOf("control-plane"), "v1.35.0"),
            node.status,
        )
    }

    @Test
    fun `a claim shows what it asked for until it holds something`() {
        val spec = """"spec":{"resources":{"requests":{"storage":"1Gi"}}}"""

        assertEquals(
            ObjectStatus.Claim(ClaimPhase.Pending, "1Gi"),
            StatusCodec.PersistentVolumeClaims.statusOf("""$spec,"status":{"phase":"Pending"}"""),
        )
        assertEquals(
            ObjectStatus.Claim(ClaimPhase.Bound, "5Gi"),
            StatusCodec.PersistentVolumeClaims.statusOf(
                """$spec,"status":{"phase":"Bound","capacity":{"storage":"5Gi"}}""",
            ),
        )
    }
}
