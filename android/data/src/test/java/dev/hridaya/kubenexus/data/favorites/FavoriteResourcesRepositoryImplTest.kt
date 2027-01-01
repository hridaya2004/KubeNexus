package dev.hridaya.kubenexus.data.favorites

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class FavoriteResourcesRepositoryImplTest {

    @get:Rule
    val tmpFolder: TemporaryFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)

    private lateinit var repository: FavoriteResourcesRepositoryImpl

    private val pods = ResourceKinds.Pods.type.key
    private val deployments = ResourceKinds.Deployments.type.key
    private val services = ResourceKinds.Services.type.key

    @Before
    fun setUp() {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = testScope,
            produceFile = { File(tmpFolder.root, "test_app_prefs.preferences_pb") },
        )
        repository =
            FavoriteResourcesRepositoryImpl(dataStore, TestDispatcherProvider(testDispatcher))
    }

    @Test
    fun `favorites default to the kinds Home listed`() = testScope.runTest {
        assertEquals(listOf(pods, deployments, services), repository.getFavoritesStream().first())
    }

    @Test
    fun `removing every favorite leaves none instead of the defaults`() = testScope.runTest {
        repository.removeFavorite(pods)
        repository.removeFavorite(deployments)
        repository.removeFavorite(services)

        assertEquals(emptyList<String>(), repository.getFavoritesStream().first())
    }

    @Test
    fun `added favorites keep the order they were added in`() = testScope.runTest {
        repository.removeFavorite(pods)
        repository.addFavorite(pods)

        assertEquals(listOf(deployments, services, pods), repository.getFavoritesStream().first())
    }

    @Test
    fun `adding an existing favorite changes nothing`() = testScope.runTest {
        repository.addFavorite(deployments)

        assertEquals(listOf(pods, deployments, services), repository.getFavoritesStream().first())
    }

    @Test
    fun `moving a favorite reorders it and a stray key changes nothing`() = testScope.runTest {
        repository.moveFavorite(services, 0)
        assertEquals(listOf(services, pods, deployments), repository.getFavoritesStream().first())

        repository.moveFavorite(services, 99)
        assertEquals(listOf(pods, deployments, services), repository.getFavoritesStream().first())

        repository.moveFavorite("example.com/v1/gone", 0)
        assertEquals(listOf(pods, deployments, services), repository.getFavoritesStream().first())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a key that cannot be stored is refused`() = testScope.runTest {
        repository.addFavorite("apps/v1/deployments,v1/pods")
    }
}
