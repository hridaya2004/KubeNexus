package dev.hridaya.kubenexus.presentation.resources.edit

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.explore.GetResourceSchemaUseCase
import dev.hridaya.kubenexus.domain.explore.SchemaNode
import dev.hridaya.kubenexus.domain.explore.SchemaType
import dev.hridaya.kubenexus.domain.resources.EditableManifest
import dev.hridaya.kubenexus.domain.resources.GetEditableManifestUseCase
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.UpdateManifestUseCase
import dev.hridaya.kubenexus.domain.testing.FakeExploreRepository
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.testing.english
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** A save that fails because the object moved on is resent only when nothing shown has changed. */
@OptIn(ExperimentalCoroutinesApi::class)
class ManifestEditorViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeResourceRepository()
    private val explore = FakeExploreRepository()
    private val sent = mutableListOf<String>()

    private fun manifest(replicas: Int, version: String) =
        Result.Success(EditableManifest("""{"spec":{"replicas":$replicas}}""", version))

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun editor(
        latest: Result<EditableManifest>,
        refusal: AppError = AppError.Conflict("the object has been modified"),
    ): ManifestEditorViewModel {
        repository.manifestResult = manifest(1, "7")
        repository.onPatchManifest = { original ->
            sent += original.resourceVersion
            if (original.resourceVersion == "7") {
                repository.manifestResult = latest
                Result.Error(refusal)
            } else {
                Result.Success(Unit)
            }
        }
        return ManifestEditorViewModel(
            kind = ResourceKinds.Jobs,
            namespace = "ns",
            name = "j",
            activeCluster = activeClusterOf(dispatcher),
            getEditableManifest = GetEditableManifestUseCase(repository),
            updateManifest = UpdateManifestUseCase(repository),
            getResourceSchema = GetResourceSchemaUseCase(explore),
            dispatcherProvider = TestDispatcherProvider(dispatcher),
        )
    }

    private val edited = Json.parseToJsonElement("""{"spec":{"replicas":3}}""") as JsonObject

    private fun ManifestEditorViewModel.editAndSave() {
        onAction(ManifestEditorUiAction.Changed(edited))
        onAction(ManifestEditorUiAction.Save)
        onAction(ManifestEditorUiAction.ConfirmReview)
    }

    @Test
    fun `a newer version that reads the same is saved against`() = runTest(dispatcher) {
        val viewModel = editor(latest = manifest(1, "8"))
        advanceUntilIdle()

        viewModel.editAndSave()
        advanceUntilIdle()

        assertEquals(listOf("7", "8"), sent)
        assertEquals(null, viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `a newer version with other content is never overwritten`() = runTest(dispatcher) {
        val viewModel = editor(latest = manifest(2, "8"))
        advanceUntilIdle()

        viewModel.editAndSave()
        advanceUntilIdle()

        assertEquals(listOf("7"), sent)
        assertTrue(viewModel.uiState.value.isOutdated)
        assertEquals(edited, viewModel.uiState.value.root)
    }

    @Test
    fun `the schema of the kind reaches the editor`() = runTest(dispatcher) {
        val schema = SchemaNode(SchemaType.OBJECT)
        explore.schemaResult = Result.Success(schema)

        val viewModel = editor(manifest(1, "8"))
        advanceUntilIdle()

        assertEquals(schema, viewModel.uiState.value.schema)
    }

    @Test
    fun `an object can be edited without a schema`() = runTest(dispatcher) {
        explore.schemaResult = Result.Error(AppError.Network("offline"))

        val viewModel = editor(manifest(1, "8"))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(null, state.schema)
        assertEquals(null, state.errorMessage)
        assertEquals(false, state.isLoading || state.hasLoadFailed)
    }

    @Test
    fun `a save refused for any other reason is not sent again`() = runTest(dispatcher) {
        val viewModel = editor(manifest(1, "8"), AppError.Forbidden("jobs is forbidden"))
        advanceUntilIdle()

        viewModel.editAndSave()
        advanceUntilIdle()

        assertEquals(listOf("7"), sent)
        assertEquals("jobs is forbidden", viewModel.uiState.value.errorMessage?.english)
    }
}
