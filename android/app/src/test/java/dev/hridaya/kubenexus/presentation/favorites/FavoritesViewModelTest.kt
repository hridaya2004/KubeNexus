package dev.hridaya.kubenexus.presentation.favorites

import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.favorites.AddFavoriteResourceUseCase
import dev.hridaya.kubenexus.domain.favorites.FavoriteResourcesRepository
import dev.hridaya.kubenexus.domain.favorites.MoveFavoriteResourceUseCase
import dev.hridaya.kubenexus.domain.favorites.ObserveFavoriteResourcesUseCase
import dev.hridaya.kubenexus.domain.favorites.RemoveFavoriteResourceUseCase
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
class FavoritesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val repository = FakeFavoriteResourcesRepository()
    private lateinit var viewModel: FavoritesViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModel = favoritesViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun favoritesViewModel(repository: FavoriteResourcesRepository) = FavoritesViewModel(
        observeFavoriteResources = ObserveFavoriteResourcesUseCase(repository),
        addFavoriteResource = AddFavoriteResourceUseCase(repository),
        removeFavoriteResource = RemoveFavoriteResourceUseCase(repository),
        moveFavoriteResource = MoveFavoriteResourceUseCase(repository),
        customResourceCatalog = customResourceCatalogOf(testDispatcher),
        dispatcherProvider = TestDispatcherProvider(testDispatcher),
    )

    @Test
    fun `favorites are unknown until read, so an empty list really means none`() =
        runTest(testDispatcher) {
            val firstRead = MutableSharedFlow<List<String>>()
            val slowRepository = object : FavoriteResourcesRepository by repository {
                override fun getFavoritesStream(): Flow<List<String>> = firstRead
            }
            val viewModel = favoritesViewModel(slowRepository)
            advanceUntilIdle()
            assertNull(viewModel.favorites.value)

            firstRead.emit(emptyList())
            advanceUntilIdle()

            assertEquals(emptyList<Any>(), viewModel.favorites.value)
        }

    @Test
    fun `favorites keep the stored order and skip kinds the app no longer presents`() =
        runTest(testDispatcher) {
            repository.keys.value = listOf(
                ServicesPresentation.key,
                "example.com/v1/gone",
                PodsPresentation.key,
            )
            advanceUntilIdle()

            assertEquals(listOf(ServicesPresentation, PodsPresentation), viewModel.favorites.value)
        }

    @Test
    fun `adding a kind keeps it and removing it drops it`() = runTest(testDispatcher) {
        advanceUntilIdle()

        viewModel.onAction(FavoritesUiAction.AddFavorite(DeploymentsPresentation))
        advanceUntilIdle()
        assertEquals(listOf(DeploymentsPresentation), viewModel.favorites.value)

        viewModel.onAction(FavoritesUiAction.RemoveFavorite(DeploymentsPresentation))
        advanceUntilIdle()
        assertEquals(emptyList<Any>(), viewModel.favorites.value)
    }

    @Test
    fun `Argo CD can be a favorite beside resource kinds`() = runTest(testDispatcher) {
        repository.keys.value = listOf(PodsPresentation.key)
        advanceUntilIdle()

        viewModel.onAction(FavoritesUiAction.AddFavorite(ArgoCdFavorite))
        advanceUntilIdle()

        assertEquals(listOf(PodsPresentation, ArgoCdFavorite), viewModel.favorites.value)
    }

    private class FakeFavoriteResourcesRepository : FavoriteResourcesRepository {
        val keys = MutableStateFlow<List<String>>(emptyList())

        override fun getFavoritesStream(): Flow<List<String>> = keys

        override suspend fun addFavorite(typeKey: String) {
            if (typeKey !in keys.value) keys.value += typeKey
        }

        override suspend fun removeFavorite(typeKey: String) {
            keys.value -= typeKey
        }

        override suspend fun moveFavorite(typeKey: String, toIndex: Int) {
            keys.value = (keys.value - typeKey).toMutableList().apply { add(toIndex, typeKey) }
        }
    }
}
