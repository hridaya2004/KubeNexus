package dev.hridaya.kubenexus.presentation.deployments.logs

import androidx.lifecycle.viewModelScope
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.resources.DeploymentDetails
import dev.hridaya.kubenexus.domain.resources.DescribeResourceUseCase
import dev.hridaya.kubenexus.domain.resources.ListResourcesUseCase
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.logs.LogsUiState
import dev.hridaya.kubenexus.presentation.testing.FakePodRepository
import dev.hridaya.kubenexus.presentation.testing.english
import dev.hridaya.kubenexus.presentation.testing.logReadersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** What is read for a Deployment. How it is read is up to the log reader, which has its own test. */
@OptIn(ExperimentalCoroutinesApi::class)
class DeploymentLogsViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val resources = FakeResourceRepository()
    private val pods = FakePodRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        givenDeployment(selector = mapOf("app" to "web"))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `every container of every pod is read, tagged with where a line comes from`() {
        givenPods(
            Pod("1", "web-5d9-aaaaa", "default", containerNames = listOf("app")),
            Pod("2", "web-5d9-bbbbb", "default", containerNames = listOf("app", "proxy")),
        )
        assertEquals(
            listOf(
                "[aaaaa] app one",
                "[aaaaa] app two",
                "[bbbbb/app] app one",
                "[bbbbb/app] app two",
                "[bbbbb/proxy] proxy one",
                "[bbbbb/proxy] proxy two",
            ),
            openedLogs().lines,
        )
    }

    @Test
    fun `a single container's lines are left untagged`() {
        givenPods(Pod("1", "web-5d9-aaaaa", "default", containerNames = listOf("app")))

        assertEquals(listOf("app one", "app two"), openedLogs().lines)
    }

    @Test
    fun `an empty selector reads no pods instead of the whole namespace`() {
        givenDeployment(selector = emptyMap())

        assertEquals(listOf("There are no pods to read logs from"), openedLogs().notices.map { it.english })
        assertTrue(resources.listCalls.isEmpty())
    }

    @Test
    fun `a deployment that cannot be read says why`() {
        resources.givenDescribe(
            ResourceKinds.Deployments,
            Result.Error(AppError.Forbidden("deployments is forbidden")),
        )

        assertEquals(
            listOf("Error reading logs: deployments is forbidden"),
            openedLogs().notices.map { it.english },
        )
    }

    private fun givenPods(vararg listed: Pod) =
        resources.givenList(ResourceKinds.Pods, Result.Success(listed.toList()))

    private fun givenDeployment(selector: Map<String, String>) = resources.givenDescribe(
        ResourceKinds.Deployments,
        Result.Success(
            DeploymentDetails(
                name = "web",
                namespace = "default",
                creationTimestampMillis = 0L,
                desiredReplicas = 2,
                readyReplicas = 2,
                availableReplicas = 2,
                updatedReplicas = 2,
                strategyType = "RollingUpdate",
                minReadySeconds = 0,
                selectorMatchLabels = selector,
                labels = emptyMap(),
                annotations = emptyMap(),
                conditions = emptyList(),
                images = emptyList(),
                events = emptyList(),
            ),
        ),
    )

    /** What the screen shows once it has been opened and everything has answered. */
    private fun openedLogs(): LogsUiState {
        lateinit var shown: LogsUiState
        runTest(dispatcher) {
            val activeCluster = activeClusterOf(dispatcher)
            val viewModel = DeploymentLogsViewModel(
                deploymentName = "web",
                namespace = "default",
                activeCluster = activeCluster,
                logReaders = logReadersOf(dispatcher, activeCluster, pods),
                describeResource = DescribeResourceUseCase(resources),
                listResources = ListResourcesUseCase(resources),
            )
            advanceTimeBy(1_000)
            shown = viewModel.logs.state.value
            viewModel.viewModelScope.cancel()
        }
        return shown
    }
}
