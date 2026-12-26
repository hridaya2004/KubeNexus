package dev.hridaya.kubenexus.presentation.resources.detail

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.FakeNetworkMonitor
import dev.hridaya.kubenexus.domain.resources.GenericObjectDetails
import dev.hridaya.kubenexus.domain.resources.GenericObjectSummary
import dev.hridaya.kubenexus.domain.resources.ObjectLinks
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.presentation.testing.detailLoadersOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DetailLoaderTest {

    private val dispatcher = StandardTestDispatcher()
    private val resources = FakeResourceRepository()
    private val network = FakeNetworkMonitor()
    private val forbidden = "secrets \"db\" is forbidden: User cannot get resource"

    private val old = GenericObjectDetails(
        name = "db",
        namespace = "default",
        creationTimestampMillis = 1000L,
        labels = emptyMap(),
        annotations = emptyMap(),
        type = "Opaque",
        entries = emptyList(),
        isSensitive = true,
    )
    private val new = old.copy(type = "kubernetes.io/tls")

    private fun given(result: Result<GenericObjectDetails>) =
        resources.givenDescribe(ResourceKinds.Secrets, result)

    private fun TestScope.loader(
        withEvents: Boolean = false,
        onLoaded: suspend (String?, GenericObjectDetails) -> Unit = { _, _ -> },
    ) = detailLoadersOf(dispatcher, resources, network = network)
        .create(backgroundScope, ResourceKinds.Secrets, "default", "db", withEvents, onLoaded)

    @Test
    fun `loading ends with the object`() = runTest(dispatcher) {
        given(Result.Success(old))
        val loader = loader()

        loader.load()
        assertTrue(loader.state.value.isLoading)
        assertFalse("there is nothing to refresh yet", loader.state.value.isRefreshing)
        runCurrent()

        assertEquals(DetailState(details = old, isLoading = false), loader.state.value)
    }

    @Test
    fun `an object that cannot be read says why`() = runTest(dispatcher) {
        given(Result.Error(AppError.Forbidden(forbidden)))
        val loader = loader()

        loader.load()
        runCurrent()

        assertEquals(
            DetailState<GenericObjectDetails>(isLoading = false, error = forbidden),
            loader.state.value,
        )
    }

    @Test
    fun `a refresh that fails keeps the last good copy until one succeeds`() = runTest(dispatcher) {
        given(Result.Success(old))
        val loader = loader()
        loader.load()
        runCurrent()

        given(Result.Error(AppError.Network("timeout")))
        loader.load()
        assertTrue(loader.state.value.isRefreshing)
        runCurrent()
        assertEquals(DetailState(old, isLoading = false, error = "timeout"), loader.state.value)

        given(Result.Success(new))
        loader.load()
        runCurrent()
        assertEquals(DetailState(new, isLoading = false), loader.state.value)
    }

    @Test
    fun `the return of the network reads everything that is on screen again`() = runTest(dispatcher) {
        given(Result.Success(old))
        val loader = loader(withEvents = true)
        loader.load()
        loader.loadPods()
        runCurrent()

        network.isOnline.value = false
        runCurrent()
        given(Result.Success(new))
        network.isOnline.value = true
        runCurrent()

        assertEquals(new, loader.state.value.details)
        assertEquals(2, resources.eventsReads)
        assertEquals(2, resources.podsReads)
    }

    @Test
    fun `a followed object is read again when its row changes, without a sign of loading`() =
        runTest(dispatcher) {
            fun givenRow(links: ObjectLinks) = resources.givenCached(
                ResourceKinds.Secrets,
                listOf(GenericObjectSummary("default_db", "db", "default", 1000L, links)),
            )
            given(Result.Success(old))
            givenRow(ObjectLinks())
            val loader = loader()
            loader.load()
            backgroundScope.launch { loader.follow() }
            runCurrent()
            given(Result.Success(new))
            assertEquals(old, loader.state.value.details)

            val shown = mutableListOf<DetailState<GenericObjectDetails>>()
            backgroundScope.launch { loader.state.toList(shown) }
            givenRow(ObjectLinks(uid = "changed"))
            runCurrent()

            assertEquals(new, shown.last().details)
            assertTrue(shown.none { it.isLoading })
        }

    @Test
    fun `events and pods are read only when they are shown, and pods once`() = runTest(dispatcher) {
        val loader = loader()

        loader.load()
        runCurrent()
        assertEquals(0, resources.eventsReads)
        assertNull(loader.state.value.pods)

        repeat(2) {
            loader.loadPods()
            runCurrent()
        }
        assertEquals(1, resources.podsReads)
        assertEquals(Result.Success(emptyList<Nothing>()), loader.state.value.pods)
    }

    @Test
    fun `a new load cancels what followed the last one`() = runTest(dispatcher) {
        given(Result.Success(old))
        var cancelled = 0
        val loader = loader { _, _ ->
            try {
                awaitCancellation()
            } finally {
                cancelled++
            }
        }
        loader.load()
        runCurrent()

        loader.load()
        runCurrent()

        assertEquals(1, cancelled)
    }
}
