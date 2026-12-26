package dev.hridaya.kubenexus.data.namespaces

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class NamespaceFilterRepositoryImplTest {

    @get:Rule
    val tmpFolder: TemporaryFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)

    private lateinit var repository: NamespaceFilterRepositoryImpl

    @Before
    fun setUp() {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = testScope,
            produceFile = { File(tmpFolder.root, "test_app_prefs.preferences_pb") },
        )
        repository =
            NamespaceFilterRepositoryImpl(dataStore, TestDispatcherProvider(testDispatcher))
    }

    @Test
    fun `a new cluster has nothing selected or pinned and hides system namespaces`() =
        testScope.runTest {
            val filter = repository.observe("c-1").first()

            assertTrue(filter.selected.isEmpty())
            assertTrue(filter.pinned.isEmpty())
            assertFalse(filter.showsSystem)
        }

    @Test
    fun `pins and the system switch are kept per cluster`() = testScope.runTest {
        repository.setPinned("c-1", "argocd", true)
        repository.setPinned("c-1", "monitoring", true)
        repository.setPinned("c-1", "argocd", false)
        repository.setShowSystem("c-1", true)

        val first = repository.observe("c-1").first()
        assertEquals(setOf("monitoring"), first.pinned)
        assertTrue(first.showsSystem)
        assertTrue(repository.observe("c-2").first().pinned.isEmpty())
    }

    @Test
    fun `the selection is shared by every observer of the cluster`() = testScope.runTest {
        repository.select("c-1", setOf("argocd"))

        assertEquals(setOf("argocd"), repository.observe("c-1").first().selected)
        assertTrue(repository.observe("c-2").first().selected.isEmpty())
    }
}
