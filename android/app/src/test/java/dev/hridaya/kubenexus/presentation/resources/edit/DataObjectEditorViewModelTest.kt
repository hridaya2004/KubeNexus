package dev.hridaya.kubenexus.presentation.resources.edit

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.namespaces.GetNamespacesUseCase
import dev.hridaya.kubenexus.domain.resources.CreateDataObjectUseCase
import dev.hridaya.kubenexus.domain.resources.DataEntry
import dev.hridaya.kubenexus.domain.resources.DescribeResourceUseCase
import dev.hridaya.kubenexus.domain.resources.GenericKind
import dev.hridaya.kubenexus.domain.resources.GenericObjectDetails
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.UpdateDataObjectUseCase
import dev.hridaya.kubenexus.domain.testing.FakeNamespaceRepository
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.common.FieldChange
import dev.hridaya.kubenexus.presentation.testing.english
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DataObjectEditorViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val resources = FakeResourceRepository()
    private val activeCluster = activeClusterOf(testDispatcher)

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
        isSensitive = false,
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
            editNamespace = editName?.let { "prod" },
            editName = editName,
            activeCluster = activeCluster,
            getNamespaces = GetNamespacesUseCase(FakeNamespaceRepository(listOf("default", "prod"))),
            describeResource = DescribeResourceUseCase(resources),
            createDataObject = CreateDataObjectUseCase(resources),
            updateDataObject = UpdateDataObjectUseCase(resources),
            dispatcherProvider = TestDispatcherProvider(testDispatcher),
        )

    @Test
    fun `a new object starts with one empty row in the default namespace`() = runTest(testDispatcher) {
        val viewModel = createViewModel(ResourceKinds.ConfigMaps)
        advanceUntilIdle()
        val state = viewModel.uiState.value

        assertEquals("default", state.namespace)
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
        assertEquals("ConfigMap \"app\" created", (effect as DataObjectEditorUiEffect.Saved).message?.english)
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
            viewModel.onAction(DataObjectEditorUiAction.ConfirmReview)
            advanceUntilIdle()

            val call = resources.patchCalls.single()
            assertEquals("prod", call.namespace)
            assertEquals("app", call.name)
            assertEquals("""{"data":{"level":"info"}}""", call.mergePatch)
            assertTrue(resources.createCalls.isEmpty())
            assertEquals(DataObjectEditorUiEffect.Saved(null), viewModel.effects.first())
        }

    @Test
    fun `saving an edit first shows what will change and sends nothing until confirmed`() =
        runTest(testDispatcher) {
            resources.givenDescribe(ResourceKinds.ConfigMaps, Result.Success(existing))
            val viewModel = createViewModel(ResourceKinds.ConfigMaps, editName = "app")
            advanceUntilIdle()
            val id = viewModel.uiState.value.entries.single().id
            viewModel.onAction(DataObjectEditorUiAction.ValueChanged(id, "info"))

            viewModel.onAction(DataObjectEditorUiAction.Save)
            advanceUntilIdle()

            assertEquals(
                listOf(
                    FieldChange(
                        listOf("Data", "level"),
                        JsonPrimitive("debug"),
                        JsonPrimitive("info"),
                        "level",
                    ),
                ),
                viewModel.uiState.value.review,
            )
            assertTrue(resources.patchCalls.isEmpty())

            viewModel.onAction(DataObjectEditorUiAction.DismissReview)
            assertNull(viewModel.uiState.value.review)
            assertTrue(resources.patchCalls.isEmpty())
        }

    @Test
    fun `an edit can be saved only while it differs from what was loaded`() =
        runTest(testDispatcher) {
            resources.givenDescribe(ResourceKinds.ConfigMaps, Result.Success(existing))
            val viewModel = createViewModel(ResourceKinds.ConfigMaps, editName = "app")
            advanceUntilIdle()
            assertFalse(viewModel.uiState.value.hasChanges)
            val id = viewModel.uiState.value.entries.single().id

            viewModel.onAction(DataObjectEditorUiAction.ValueChanged(id, "info"))
            assertTrue(viewModel.uiState.value.hasChanges)

            viewModel.onAction(DataObjectEditorUiAction.ValueChanged(id, "debug"))
            assertFalse(viewModel.uiState.value.hasChanges)
        }

    @Test
    fun `a new object can always be saved`() = runTest(testDispatcher) {
        assertTrue(createViewModel(ResourceKinds.ConfigMaps).uiState.value.hasChanges)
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
        assertTrue(state.hasLoadFailed)
        assertEquals("secrets \"db\" is forbidden", state.errorMessage)
        assertTrue(resources.patchCalls.isEmpty())
        assertTrue(resources.createCalls.isEmpty())
    }
}
