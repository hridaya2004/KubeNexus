package dev.hridaya.kubenexus.presentation.favourites

import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.favourites.AddFavouriteResourceUseCase
import dev.hridaya.kubenexus.domain.favourites.FavouriteResourcesRepository
import dev.hridaya.kubenexus.domain.favourites.MoveFavouriteResourceUseCase
import dev.hridaya.kubenexus.domain.favourites.ObserveFavouriteResourcesUseCase
import dev.hridaya.kubenexus.domain.favourites.RemoveFavouriteResourceUseCase
import dev.hridaya.kubenexus.presentation.resources.kinds.DeploymentsPresentation
import dev.hridaya.kubenexus.presentation.resources.kinds.PodsPresentation
import dev.hridaya.kubenexus.presentation.resources.kinds.ServicesPresentation
import dev.hridaya.kubenexus.presentation.testing.customResourceCatalogOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FavouritesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val repository = FakeFavouriteResourcesRepository()
    private lateinit var viewModel: FavouritesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModel = favouritesViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun favouritesViewModel(repository: FavouriteResourcesRepository) = FavouritesViewModel(
        observeFavouriteResources = ObserveFavouriteResourcesUseCase(repository),
        addFavouriteResource = AddFavouriteResourceUseCase(repository),
        removeFavouriteResource = RemoveFavouriteResourceUseCase(repository),
        moveFavouriteResource = MoveFavouriteResourceUseCase(repository),
        customResourceCatalog = customResourceCatalogOf(testDispatcher),
        dispatcherProvider = TestDispatcherProvider(testDispatcher),
    )

    @Test
    fun `favourites are unknown until read, so an empty list really means none`() =
        runTest(testDispatcher) {
            val firstRead = MutableSharedFlow<List<String>>()
            val slowRepository = object : FavouriteResourcesRepository by repository {
                override fun getFavouritesStream(): Flow<List<String>> = firstRead
            }
            val viewModel = favouritesViewModel(slowRepository)
            advanceUntilIdle()
            assertNull(viewModel.favourites.value)

            firstRead.emit(emptyList())
            advanceUntilIdle()

            assertEquals(emptyList<Any>(), viewModel.favourites.value)
        }

    @Test
    fun `favourites keep the stored order and skip kinds the app no longer presents`() =
        runTest(testDispatcher) {
            repository.keys.value = listOf(
                ServicesPresentation.key,
                "example.com/v1/gone",
                PodsPresentation.key,
            )
            advanceUntilIdle()

            assertEquals(listOf(ServicesPresentation, PodsPresentation), viewModel.favourites.value)
        }

    @Test
    fun `adding a kind keeps it and removing it drops it`() = runTest(testDispatcher) {
        advanceUntilIdle()

        viewModel.onAction(FavouritesUiAction.AddFavourite(DeploymentsPresentation))
        advanceUntilIdle()
        assertEquals(listOf(DeploymentsPresentation), viewModel.favourites.value)

        viewModel.onAction(FavouritesUiAction.RemoveFavourite(DeploymentsPresentation))
        advanceUntilIdle()
        assertEquals(emptyList<Any>(), viewModel.favourites.value)
    }

    @Test
    fun `Argo CD can be a favourite beside resource kinds`() = runTest(testDispatcher) {
        repository.keys.value = listOf(PodsPresentation.key)
        advanceUntilIdle()

        viewModel.onAction(FavouritesUiAction.AddFavourite(ArgoCdFavourite))
        advanceUntilIdle()

        assertEquals(listOf(PodsPresentation, ArgoCdFavourite), viewModel.favourites.value)
    }

    private class FakeFavouriteResourcesRepository : FavouriteResourcesRepository {
        val keys = MutableStateFlow<List<String>>(emptyList())

        override fun getFavouritesStream(): Flow<List<String>> = keys

        override suspend fun addFavourite(typeKey: String) {
            if (typeKey !in keys.value) keys.value += typeKey
        }

        override suspend fun removeFavourite(typeKey: String) {
            keys.value -= typeKey
        }

        override suspend fun moveFavourite(typeKey: String, toIndex: Int) {
            keys.value = (keys.value - typeKey).toMutableList().apply { add(toIndex, typeKey) }
        }
    }
}
