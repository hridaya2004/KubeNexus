package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class RestartWorkloadUseCaseTest {

    @Test
    fun `a restart notes the time where kubectl does`() = runTest {
        val resources = FakeResourceRepository()

        RestartWorkloadUseCase(resources)("c1", ResourceKinds.DaemonSets, "shop", "log-agent")

        val annotation = """"kubectl\.kubernetes\.io/restartedAt":"\d{4}-\d\d-\d\dT\d\d:\d\d:\d\dZ""""
        val patch = Regex("""\{"spec":\{"template":\{"metadata":\{"annotations":\{$annotation}}}}}""")
        assertTrue(resources.patchCalls.single().mergePatch.matches(patch))
    }
}
