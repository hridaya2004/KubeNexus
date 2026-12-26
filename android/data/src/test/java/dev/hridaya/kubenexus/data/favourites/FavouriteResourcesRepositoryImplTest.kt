package dev.hridaya.kubenexus.data.favourites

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
class FavouriteResourcesRepositoryImplTest {

    @get:Rule
    val tmpFolder: TemporaryFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)

    private lateinit var repository: FavouriteResourcesRepositoryImpl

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
            FavouriteResourcesRepositoryImpl(dataStore, TestDispatcherProvider(testDispatcher))
    }

    @Test
    fun `favourites default to the kinds Home listed`() = testScope.runTest {
        assertEquals(listOf(pods, deployments, services), repository.getFavouritesStream().first())
    }

    @Test
    fun `removing every favourite leaves none instead of the defaults`() = testScope.runTest {
        repository.removeFavourite(pods)
        repository.removeFavourite(deployments)
        repository.removeFavourite(services)

        assertEquals(emptyList<String>(), repository.getFavouritesStream().first())
    }

    @Test
    fun `added favourites keep the order they were added in`() = testScope.runTest {
        repository.removeFavourite(pods)
        repository.addFavourite(pods)

        assertEquals(listOf(deployments, services, pods), repository.getFavouritesStream().first())
    }

    @Test
    fun `adding an existing favourite changes nothing`() = testScope.runTest {
        repository.addFavourite(deployments)

        assertEquals(listOf(pods, deployments, services), repository.getFavouritesStream().first())
    }

    @Test
    fun `moving a favourite reorders it and a stray key changes nothing`() = testScope.runTest {
        repository.moveFavourite(services, 0)
        assertEquals(listOf(services, pods, deployments), repository.getFavouritesStream().first())

        repository.moveFavourite(services, 99)
        assertEquals(listOf(pods, deployments, services), repository.getFavouritesStream().first())

        repository.moveFavourite("example.com/v1/gone", 0)
        assertEquals(listOf(pods, deployments, services), repository.getFavouritesStream().first())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a key that cannot be stored is refused`() = testScope.runTest {
        repository.addFavourite("apps/v1/deployments,v1/pods")
    }
}
