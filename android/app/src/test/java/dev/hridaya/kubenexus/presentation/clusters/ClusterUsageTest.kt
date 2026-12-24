package dev.hridaya.kubenexus.presentation.clusters

import dev.hridaya.kubenexus.domain.clusters.ClusterInfo
import dev.hridaya.kubenexus.presentation.testing.english
import org.junit.Assert.assertEquals
import org.junit.Test

class ClusterUsageTest {

    @Test
    fun `sums the nodes that report a value`() {
        val info = ClusterInfo(
            nodes = listOf(
                testNode(cpuUsed = 1.0, cpuTotal = 4.0, pods = 10, podCapacity = 100),
                testNode(cpuUsed = 2.0, cpuTotal = 4.0, pods = 20, podCapacity = 100),
                testNode(cpuUsed = null, cpuTotal = 8.0, pods = null, podCapacity = 100),
            ),
            metricsAvailable = true,
        )

        val stats = info.usageStats()

        assertEquals(listOf("CPU", "Pods"), stats.map { english(it.label) })
        assertEquals(listOf("37%", "15%"), stats.map { it.percent })
        assertEquals("30 of 200", stats.last().detail.english)
    }

    @Test
    fun `usage above the allocatable amount stops at 100 percent`() {
        val info =
            ClusterInfo(listOf(testNode(cpuUsed = 5.0, cpuTotal = 4.0)), metricsAvailable = true)

        assertEquals("100%", info.usageStats().single().percent)
    }

    @Test
    fun `nothing is shown when no node reports usage`() {
        val info =
            ClusterInfo(listOf(testNode(cpuUsed = null, cpuTotal = 4.0)), metricsAvailable = true)

        assertEquals(emptyList<UsageStat>(), info.usageStats())
    }
}
