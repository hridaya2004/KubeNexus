package dev.hridaya.kubenexus.presentation.resources.edit

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.resource.DataEntry
import dev.hridaya.kubenexus.domain.model.resource.GenericKind
import dev.hridaya.kubenexus.domain.model.resource.GenericObjectDetails
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import dev.hridaya.kubenexus.domain.usecase.CreateDataObjectUseCase
import dev.hridaya.kubenexus.domain.usecase.DescribeResourceUseCase
import dev.hridaya.kubenexus.domain.usecase.UpdateDataObjectUseCase
import dev.hridaya.kubenexus.presentation.testing.FakeResourceRepository
import dev.hridaya.kubenexus.presentation.testing.TestDispatcherProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DataObjectEditorViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val resources = FakeResourceRepository()

    private val existing = GenericObjectDetails(
        name = "app",
        namespace = "prod",
        creationTimestampMillis = null,
        labels = emptyMap(),
        annotations = emptyMap(),
        type = null,
        entries = listOf(
            DataEntry("level", "debug", 5),
            DataEntry("cert", value = null, sizeBytes = 900),
        ),
        sensitive = false,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(kind: GenericKind, editName: String? = null) =
        DataObjectEditorViewModel(
            kind = kind,
            clusterId = "c-1",
            initialNamespace = "prod",
            availableNamespaces = listOf("default", "prod", "All Namespaces"),
            editName = editName,
            describeResource = DescribeResourceUseCase(resources),
            createDataObject = CreateDataObjectUseCase(resources),
            updateDataObject = UpdateDataObjectUseCase(resources),
            dispatcherProvider = TestDispatcherProvider(testDispatcher),
        )

    @Test
    fun `a new object starts with one empty row in the chosen namespace`() {
        val state = createViewModel(ResourceKinds.ConfigMaps).uiState.value

        assertEquals("prod", state.namespace)
        assertEquals(listOf("default", "prod"), state.availableNamespaces)
        assertEquals(1, state.entries.size)
        assertFalse(state.isEdit)
    }

    @Test
    fun `a new secret defaults to the Opaque type`() {
        assertEquals("Opaque", createViewModel(ResourceKinds.Secrets).uiState.value.type)
    }

    @Test
    fun `invalid input is reported per field and nothing is sent`() = runTest(testDispatcher) {
        val viewModel = createViewModel(ResourceKinds.ConfigMaps)
        viewModel.onAction(DataObjectEditorUiAction.NameChanged("Bad Name"))

        viewModel.onAction(DataObjectEditorUiAction.Save)
        advanceUntilIdle()

        val errors = viewModel.uiState.value.fieldErrors
        assertEquals(setOf("name", "entry:0"), errors.keys)
        assertTrue(resources.createCalls.isEmpty())
    }

    @Test
    fun `saving a new object creates it and reports it`() = runTest(testDispatcher) {
        val viewModel = createViewModel(ResourceKinds.ConfigMaps)
        val entryId = viewModel.uiState.value.entries.single().id
        viewModel.onAction(DataObjectEditorUiAction.NameChanged("app"))
        viewModel.onAction(DataObjectEditorUiAction.KeyChanged(entryId, "level"))
        viewModel.onAction(DataObjectEditorUiAction.ValueChanged(entryId, "debug"))

        viewModel.onAction(DataObjectEditorUiAction.Save)
        advanceUntilIdle()

        assertEquals(1, resources.createCalls.size)
        assertTrue("\"level\":\"debug\"" in resources.createCalls.single().manifest)
        val effect = viewModel.effects.first()
        assertEquals(DataObjectEditorUiEffect.Saved("ConfigMap 'app' created"), effect)
    }

    @Test
    fun `a failed save keeps the form and shows the reason`() = runTest(testDispatcher) {
        resources.createResult = Result.Error(AppError.Network("configmaps \"app\" already exists"))
        val viewModel = createViewModel(ResourceKinds.ConfigMaps)
        val entryId = viewModel.uiState.value.entries.single().id
        viewModel.onAction(DataObjectEditorUiAction.NameChanged("app"))
        viewModel.onAction(DataObjectEditorUiAction.KeyChanged(entryId, "level"))

        viewModel.onAction(DataObjectEditorUiAction.Save)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("configmaps \"app\" already exists", state.errorMessage)
        assertFalse(state.isSaving)
        assertEquals("app", state.name)
    }

    @Test
    fun `editing loads the object and keeps binary entries out of the form`() =
        runTest(testDispatcher) {
            resources.givenDescribe(ResourceKinds.ConfigMaps, Result.Success(existing))

            val viewModel = createViewModel(ResourceKinds.ConfigMaps, editName = "app")
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertTrue(state.isEdit)
            assertFalse(state.isLoading)
            assertEquals(listOf("level" to "debug"), state.entries.map { it.key to it.value })
            assertEquals(listOf("cert"), state.binaryEntries.map { it.key })
        }

    @Test
    fun `saving an edit patches only what changed, leaves binary data alone and stays quiet`() =
        runTest(testDispatcher) {
            resources.givenDescribe(ResourceKinds.ConfigMaps, Result.Success(existing))
            val viewModel = createViewModel(ResourceKinds.ConfigMaps, editName = "app")
            advanceUntilIdle()
            val id = viewModel.uiState.value.entries.single().id
            viewModel.onAction(DataObjectEditorUiAction.ValueChanged(id, "info"))

            viewModel.onAction(DataObjectEditorUiAction.Save)
            advanceUntilIdle()

            val call = resources.patchCalls.single()
            assertEquals("prod", call.namespace)
            assertEquals("app", call.name)
            assertEquals("""{"data":{"level":"info"}}""", call.mergePatch)
            assertTrue(resources.createCalls.isEmpty())
            assertEquals(DataObjectEditorUiEffect.Saved(null), viewModel.effects.first())
        }

    @Test
    fun `a failed load offers a retry and blocks saving`() = runTest(testDispatcher) {
        resources.givenDescribe(
            ResourceKinds.Secrets,
            Result.Error(AppError.Network("secrets \"db\" is forbidden")),
        )

        val viewModel = createViewModel(ResourceKinds.Secrets, editName = "db")
        advanceUntilIdle()
        viewModel.onAction(DataObjectEditorUiAction.Save)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.loadFailed)
        assertEquals("secrets \"db\" is forbidden", state.errorMessage)
        assertTrue(resources.patchCalls.isEmpty())
        assertTrue(resources.createCalls.isEmpty())
    }
}
