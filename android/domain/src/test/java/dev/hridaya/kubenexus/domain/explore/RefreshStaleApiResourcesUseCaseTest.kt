package dev.hridaya.kubenexus.domain.explore

import dev.hridaya.kubenexus.domain.testing.FakeExploreRepository
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RefreshStaleApiResourcesUseCaseTest {

    private val explore = FakeExploreRepository()
    private val refreshStale = RefreshStaleApiResourcesUseCase(explore)

    @Test
    fun `the list is fetched again only once it is older than six hours`() = runTest {
        val sixHours = 6.hours.inWholeMilliseconds
        explore.lastRefreshedFlow.value = 0

        refreshStale("c1", nowMillis = sixHours)
        assertEquals(0, explore.fetchCount)

        refreshStale("c1", nowMillis = sixHours + 1)
        assertEquals(1, explore.fetchCount)
    }

    @Test
    fun `a list that was never fetched is fetched`() = runTest {
        explore.lastRefreshedFlow.value = null

        refreshStale("c1", nowMillis = 0)

        assertEquals(1, explore.fetchCount)
    }
}
