package dev.hridaya.kubenexus.data.argocd

import dev.hridaya.kubenexus.data.source.remote.dto.ArgoApplicationDto
import dev.hridaya.kubenexus.data.source.remote.dto.ArgoResourceDiffDto
import dev.hridaya.kubenexus.data.source.remote.dto.K8sJson
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationId
import dev.hridaya.kubenexus.domain.argocd.HealthStatus
import dev.hridaya.kubenexus.domain.argocd.SyncStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArgoApplicationMapperTest {

    private val fixture = K8sJson.decodeFromString<ArgoApplicationDto>(
        checkNotNull(javaClass.classLoader?.getResourceAsStream("argocd-application.json"))
            .bufferedReader().use { it.readText() },
    )

    @Test
    fun `maps an application with a chart and a repository`() {
        val details = fixture.toArgoApplicationDetails()
        val application = details.application

        assertEquals(ArgoApplicationId("argocd", "cert-manager"), application.id)
        assertEquals(HealthStatus.Healthy, application.health)
        assertEquals(SyncStatus.OutOfSync, application.sync)
        assertFalse(application.isSyncing)
        assertEquals(listOf("cert-manager", null), application.sources.map { it.chart })
        assertEquals(listOf(null, "add-ons/cert-manager"), application.sources.map { it.path })
        assertEquals("https://kubernetes.default.svc", details.destinationCluster)
        assertEquals(listOf("v1.22.0", "41847a3fefff0a8686b088cb749e45dbdaa53f5c"), details.revisions)
        assertTrue(details.isAutoSynced)
        assertEquals("Automated sync", details.operation?.startedBy)
    }

    @Test
    fun `history is newest first and a kind without health has none`() {
        val details = fixture.toArgoApplicationDetails()

        assertEquals(listOf(15L, 14L), details.history.map { it.historyId })
        assertEquals(listOf(null, HealthStatus.Healthy), details.resources.map { it.health })
        assertTrue(details.resources.first().requiresPruning)
    }

    @Test
    fun `a sync counts as running from when it is asked for until it is done`() {
        fun isSyncing(json: String) =
            K8sJson.decodeFromString<ArgoApplicationDto>(json).toArgoApplication().isSyncing

        assertTrue(isSyncing("""{"operation":{"sync":{}}}"""))
        assertTrue(isSyncing("""{"status":{"operationState":{"phase":"Running"}}}"""))
        assertTrue(isSyncing("""{"status":{"operationState":{"phase":"Terminating"}}}"""))
        assertFalse(isSyncing("""{"status":{"operationState":{"phase":"Succeeded"}}}"""))
    }

    @Test
    fun `automated sync can be configured but switched off`() {
        fun isAutoSynced(policy: String) =
            K8sJson.decodeFromString<ArgoApplicationDto>("""{"spec":{"syncPolicy":$policy}}""")
                .toArgoApplicationDetails().isAutoSynced

        assertTrue(isAutoSynced("""{"automated":{}}"""))
        assertFalse(isAutoSynced("""{"automated":{"enabled":false}}"""))
        assertFalse(isAutoSynced("""{"syncOptions":["CreateNamespace=true"]}"""))
        assertFalse(isAutoSynced("null"))
    }

    @Test
    fun `a state that does not exist is not compared`() {
        val onlyLive = ArgoResourceDiffDto(
            targetState = "null",
            liveState = "{}",
            normalizedLiveState = "{}",
            predictedLiveState = "null",
        ).toDomain()

        assertEquals("{}", onlyLive.live)
        assertNull(onlyLive.desired)
    }
}
