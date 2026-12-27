package dev.hridaya.kubenexus.presentation.widget

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.argocd.ArgoCdServer
import dev.hridaya.kubenexus.domain.argocd.ArgoCdSession
import dev.hridaya.kubenexus.domain.argocd.GetArgoApplicationsUseCase
import dev.hridaya.kubenexus.domain.argocd.HealthStatus
import dev.hridaya.kubenexus.domain.argocd.ObserveArgoCdSessionUseCase
import dev.hridaya.kubenexus.domain.argocd.SyncStatus
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.domain.clusters.ClusterInfo
import dev.hridaya.kubenexus.domain.clusters.GetActiveClusterUseCase
import dev.hridaya.kubenexus.domain.clusters.GetClusterInfoUseCase
import dev.hridaya.kubenexus.domain.namespaces.ObserveNamespaceFilterUseCase
import dev.hridaya.kubenexus.domain.resources.ListResourcesUseCase
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.PodStatus
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.settings.ObserveThemeSettingsUseCase
import dev.hridaya.kubenexus.domain.settings.ThemeMode
import dev.hridaya.kubenexus.domain.settings.ThemePreferencesRepository
import dev.hridaya.kubenexus.domain.testing.FakeArgoCdRepository
import dev.hridaya.kubenexus.domain.testing.FakeClusterRepository
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.presentation.argocd.argoApplication
import dev.hridaya.kubenexus.presentation.clusters.testNode
import dev.hridaya.kubenexus.presentation.testing.FakeNamespaceFilterRepository
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetSourcesTest {

    private val cluster =
        Cluster(id = "a", name = "prod", serverUrl = "https://a:6443", contextName = "a", isActive = true)
    private val clusters = FakeClusterRepository(listOf(cluster))
    private val resources = FakeResourceRepository()
    private val namespaceFilter = FakeNamespaceFilterRepository()
    private val argoCd = FakeArgoCdRepository()
    private val theme = ObserveThemeSettingsUseCase(
        object : ThemePreferencesRepository {
            override fun getThemeModeStream() = flowOf(ThemeMode.SYSTEM)
            override fun getAmoledDarkStream() = flowOf(false)
            override fun getDynamicColorStream() = flowOf(false)
            override suspend fun setThemeMode(mode: ThemeMode) = Unit
            override suspend fun setAmoledDark(enabled: Boolean) = Unit
            override suspend fun setDynamicColor(enabled: Boolean) = Unit
        },
    )

    private val getActiveCluster = GetActiveClusterUseCase(clusters)
    private val podsSource = ClusterPodsSource(
        getActiveCluster,
        ObserveNamespaceFilterUseCase(namespaceFilter),
        ListResourcesUseCase(resources),
        theme,
    )
    private val usageSource = ClusterUsageSource(getActiveCluster, GetClusterInfoUseCase(clusters), theme)
    private val argoCdSource =
        ArgoCdSource(ObserveArgoCdSessionUseCase(argoCd), GetArgoApplicationsUseCase(argoCd), theme)

    private val <T> WidgetSource<T>.content: T get() = checkNotNull(state.value).content

    private fun signIn(isSignedIn: Boolean = true) {
        argoCd.session.value = ArgoCdSession(ArgoCdServer("argo.example.com"), "admin", isSignedIn)
    }

    @Test
    fun `unwell pods of the chosen namespaces are shown, worst first`() = runTest {
        resources.givenList(
            ResourceKinds.Pods,
            Result.Success(
                listOf(
                    Pod("1", "queue", "shop", PodStatus.PENDING),
                    Pod("2", "import", "shop", PodStatus.COMPLETED),
                    Pod("3", "payments", "shop", PodStatus.FAILED),
                    Pod("4", "proxy", "kube-system", PodStatus.FAILED),
                ),
            ),
        )
        namespaceFilter.select("a", setOf("shop"))

        podsSource.refresh()
        val content = podsSource.content

        assertEquals("prod", content.cluster?.name)
        assertEquals(listOf("payments", "queue"), content.troubled?.map { it.name })
    }

    @Test
    fun `a cluster that does not answer is not shown as healthy or empty`() = runTest {
        resources.givenList(ResourceKinds.Pods, Result.Error(AppError.Network("timeout")))
        clusters.infoResult = Result.Error(AppError.Network("timeout"))

        podsSource.refresh()
        assertEquals(ClusterPods(cluster, troubled = null), podsSource.content)
        usageSource.refresh()
        assertEquals(ClusterUsage(cluster, nodes = null), usageSource.content)
    }

    @Test
    fun `without an active cluster nothing is read`() = runTest {
        clusters.clustersFlow.value = emptyList()

        podsSource.refresh()
        assertNull(podsSource.content.cluster)
        usageSource.refresh()
        assertNull(usageSource.content.cluster)
        assertEquals(emptyList<Any>(), resources.listCalls)
    }

    @Test
    fun `usage counts the nodes that are ready`() = runTest {
        val node = testNode(cpuUsed = 1.0, cpuTotal = 4.0)
        clusters.infoResult = Result.Success(ClusterInfo(listOf(node, node.copy(isReady = false)), hasMetrics = true))

        usageSource.refresh()
        val content = usageSource.content

        assertEquals(ReadyNodes(ready = 1, total = 2), content.nodes)
        assertEquals(listOf("25%"), content.stats.map { it.percent })
    }

    @Test
    fun `applications that are unhealthy or not in sync are shown, worst first`() = runTest {
        signIn()
        argoCd.applicationsResult = Result.Success(
            listOf(
                argoApplication("fine"),
                argoApplication("paused", HealthStatus.Suspended),
                argoApplication("rolling", HealthStatus.Progressing),
                argoApplication("drifted", sync = SyncStatus.OutOfSync),
                argoApplication("broken", HealthStatus.Degraded),
            ),
        )

        argoCdSource.refresh()
        val content = argoCdSource.content as ArgoCdContent.Troubled

        assertEquals(listOf("broken", "drifted", "rolling"), content.applications.map { it.id.name })
    }

    @Test
    fun `Argo CD is only read when signed in, and says when it did not answer`() = runTest {
        argoCdSource.refresh()
        assertEquals(ArgoCdContent.SignedOut, argoCdSource.content)
        signIn(isSignedIn = false)
        argoCdSource.refresh()
        assertEquals(ArgoCdContent.SignedOut, argoCdSource.content)
        assertEquals(0, argoCd.applicationsReads)

        signIn()
        argoCd.applicationsResult = Result.Error(AppError.Network("timeout"))
        argoCdSource.refresh()
        assertEquals(ArgoCdContent.Unreachable, argoCdSource.content)
    }
}
