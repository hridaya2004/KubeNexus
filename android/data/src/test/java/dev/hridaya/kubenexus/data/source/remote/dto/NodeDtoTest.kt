package dev.hridaya.kubenexus.data.source.remote.dto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NodeDtoTest {

    private val nodes = """
        {"items":[
          {"metadata":{"name":"cp-1","labels":{"node-role.kubernetes.io/control-plane":""}},
           "spec":{"unschedulable":true},
           "status":{
             "conditions":[
               {"type":"MemoryPressure","status":"True"},
               {"type":"DiskPressure","status":"False"},
               {"type":"Ready","status":"True"}],
             "addresses":[{"type":"Hostname","address":"cp-1"},{"type":"InternalIP","address":"10.0.0.1"}],
             "allocatable":{"cpu":"3920m","memory":"7Gi","pods":"110"},
             "nodeInfo":{"kubeletVersion":"v1.30.0","osImage":"Ubuntu","containerRuntimeVersion":"containerd://1.7","architecture":"arm64"}}},
          {"metadata":{"name":"w-1"},"status":{"conditions":[{"type":"Ready","status":"False"}]}}
        ]}
    """.trimIndent()

    private val metrics = """
        {"items":[{"metadata":{"name":"cp-1"},"usage":{"cpu":"980m","memory":"3Gi"}}]}
    """.trimIndent()

    private val pods = """
        {"items":[
          {"spec":{"nodeName":"cp-1"},"status":{"phase":"Running"}},
          {"spec":{"nodeName":"cp-1"},"status":{"phase":"Pending"}},
          {"spec":{"nodeName":"cp-1"},"status":{"phase":"Succeeded"}},
          {"spec":{"nodeName":""},"status":{"phase":"Pending"}}
        ]}
    """.trimIndent()

    @Test
    fun `node details come from labels, conditions and status`() {
        val info = buildClusterInfo(nodes, metrics, pods)

        val node = info.nodes.first()
        assertEquals(listOf("control-plane"), node.roles)
        assertTrue(node.isReady)
        assertFalse(node.isSchedulable)
        assertEquals(listOf("MemoryPressure"), node.pressures)
        assertEquals("10.0.0.1", node.internalIp)
        assertEquals("v1.30.0", node.kubeletVersion)
        assertEquals(3.92, node.cpuAllocatableCores!!, 0.0001)
        assertEquals(110, node.podCapacity)
    }

    @Test
    fun `usage and finished pods are matched to their node`() {
        val info = buildClusterInfo(nodes, metrics, pods)

        assertTrue(info.hasMetrics)
        val node = info.nodes.first()
        assertEquals(0.98, node.cpuUsageCores!!, 0.0001)
        assertEquals(3L * 1024 * 1024 * 1024, node.memoryUsageBytes)
        assertEquals(2, node.podCount)
        assertEquals(0, info.nodes.last().podCount)
        assertNull(info.nodes.last().cpuUsageCores)
        assertFalse(info.nodes.last().isReady)
    }

    @Test
    fun `figures stay unknown when metrics or pods could not be listed`() {
        val info = buildClusterInfo(nodes, metricsJson = null, podsJson = null)

        assertFalse(info.hasMetrics)
        assertNull(info.nodes.first().cpuUsageCores)
        assertNull(info.nodes.first().podCount)
    }
}
