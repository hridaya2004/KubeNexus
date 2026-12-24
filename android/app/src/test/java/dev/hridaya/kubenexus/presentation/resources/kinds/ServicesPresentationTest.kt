package dev.hridaya.kubenexus.presentation.resources.kinds

import dev.hridaya.kubenexus.domain.resources.ServicePortDetail
import dev.hridaya.kubenexus.domain.resources.ServiceSummary
import dev.hridaya.kubenexus.presentation.testing.english
import org.junit.Assert.assertEquals
import org.junit.Test

class ServicesPresentationTest {

    @Test
    fun `a port shows the pod port it leads to, by name when it has one`() {
        fun port(port: Int, target: Int, targetName: String? = null) =
            ServicePortDetail(port, target, nodePort = null, protocol = "TCP", name = null, targetName)

        val row = ServicesPresentation.row(
            ServiceSummary(
                id = "id",
                name = "web",
                namespace = "default",
                type = "ClusterIP",
                clusterIP = "10.96.0.1",
                ports = listOf(port(80, 8080), port(443, 443), port(9090, -1, "metrics")),
                creationTimestampMillis = 0L,
            ),
        )

        assertEquals("80:8080/TCP, 443/TCP, 9090:metrics/TCP", row.details.last().text.english)
    }
}
