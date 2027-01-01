package dev.hridaya.kubenexus.presentation.create

import androidx.lifecycle.viewModelScope
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.testing.TestDispatcherProvider
import dev.hridaya.kubenexus.domain.create.CreateResourceUseCase
import dev.hridaya.kubenexus.domain.create.ManifestDraft
import dev.hridaya.kubenexus.domain.create.startDraft
import dev.hridaya.kubenexus.domain.explore.GetResourceSchemaUseCase
import dev.hridaya.kubenexus.domain.explore.SchemaNode
import dev.hridaya.kubenexus.domain.explore.SchemaType
import dev.hridaya.kubenexus.domain.namespaces.CreateNamespaceUseCase
import dev.hridaya.kubenexus.domain.namespaces.GetNamespacesUseCase
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ResourceType
import dev.hridaya.kubenexus.domain.testing.FakeClusterRepository
import dev.hridaya.kubenexus.domain.testing.FakeExploreRepository
import dev.hridaya.kubenexus.domain.testing.FakeNamespaceRepository
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import dev.hridaya.kubenexus.domain.testing.activeClusterOf
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.testing.english
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CreateResourceViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val cluster = FakeClusterRepository.DEFAULT_CLUSTER
    private val resources = FakeResourceRepository()
    private val namespaces = FakeNamespaceRepository(listOf("default", "team-a"))
    private val explore = FakeExploreRepository()
    private val activeCluster =
        activeClusterOf(testDispatcher, resources = resources, namespaces = namespaces)

    private val pod = startDraft(ResourceKinds.Pods.type)
    private val image = pod.questions.single()
    private val filledIn =
        pod.named("web-app").inNamespace("team-a").answer(image, "nginx:1.27")

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun flowTest(
        draft: ManifestDraft = pod,
        blank: ManifestDraft = pod,
        block: suspend TestScope.(CreateResourceViewModel) -> Unit,
    ) = runTest(testDispatcher) {
        val viewModel = CreateResourceViewModel(
            blank = blank,
            activeCluster = activeCluster,
            getNamespaces = GetNamespacesUseCase(namespaces),
            createNewNamespace = CreateNamespaceUseCase(namespaces),
            createResource = CreateResourceUseCase(resources),
            getResourceSchema = GetResourceSchemaUseCase(explore),
            dispatcherProvider = TestDispatcherProvider(testDispatcher),
        )
        if (draft != blank) viewModel.onAction(CreateResourceUiAction.DraftChanged(draft))
        advanceUntilIdle()
        block(viewModel)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `the form starts empty and names the cluster and its namespaces`() = flowTest { viewModel ->
        val state = viewModel.uiState.value

        assertEquals(pod, state.draft)
        assertEquals(cluster.name, state.clusterName)
        assertEquals(listOf("default", "team-a"), state.namespaces)
        assertEquals(CreateStep.FORM, state.step)
        assertTrue(state.fieldErrors.isEmpty())
    }

    @Test
    fun `empty fields are reported from the first preview on`() = flowTest { viewModel ->
        viewModel.onAction(CreateResourceUiAction.PreviewSubmitted)

        assertEquals(setOf("name", image.field), viewModel.uiState.value.fieldErrors.keys)
        assertEquals("Fix the highlighted fields to continue", viewModel.uiState.value.errorMessage?.english)
        assertEquals(CreateStep.FORM, viewModel.uiState.value.step)

        viewModel.onAction(CreateResourceUiAction.DraftChanged(pod.named("web-app")))
        assertEquals(setOf(image.field), viewModel.uiState.value.fieldErrors.keys)
    }

    @Test
    fun `what was typed is checked at once and kept while it is wrong`() {
        val invalid = pod.named("Invalid_Name").answer(image, "my image")
        flowTest(invalid) { viewModel ->
            assertEquals(invalid, viewModel.uiState.value.draft)
            assertEquals(
                setOf("name", image.field),
                viewModel.uiState.value.fieldErrors.keys,
            )

            viewModel.onAction(CreateResourceUiAction.PreviewSubmitted)
            assertEquals(CreateStep.FORM, viewModel.uiState.value.step)

            viewModel.onAction(CreateResourceUiAction.DraftChanged(filledIn))
            assertTrue(viewModel.uiState.value.fieldErrors.isEmpty())
        }
    }

    @Test
    fun `the reviewed text is applied exactly as it was edited`() = flowTest(filledIn) { viewModel ->
        viewModel.onAction(CreateResourceUiAction.PreviewSubmitted)
        assertEquals(CreateStep.REVIEW, viewModel.uiState.value.step)
        assertEquals(filledIn.manifest(), viewModel.uiState.value.reviewedYaml)

        val edited = filledIn.manifest() + "# tuned by hand"
        viewModel.onAction(CreateResourceUiAction.ReviewedYamlChanged(edited))
        viewModel.onAction(CreateResourceUiAction.ApplySubmitted)
        viewModel.onAction(CreateResourceUiAction.ApplySubmitted)
        advanceUntilIdle()

        assertEquals(
            listOf(FakeResourceRepository.CreateCall(cluster.id, edited, ResourceKinds.Pods.type)),
            resources.createCalls,
        )
        assertEquals(
            "Pod \"web-app\" created",
            (viewModel.effects.first() as CreateResourceUiEffect.Created).message.english,
        )
    }

    @Test
    fun `closing the flow does not stop the refresh that follows`() = flowTest(filledIn) { viewModel ->
        launch {
            viewModel.effects.first()
            viewModel.viewModelScope.cancel()
        }
        viewModel.onAction(CreateResourceUiAction.PreviewSubmitted)
        viewModel.onAction(CreateResourceUiAction.ApplySubmitted)
        advanceUntilIdle()

        assertEquals(listOf<Any>(ResourceKinds.Pods), resources.syncCalls.map { it.kind })
    }

    @Test
    fun `any kind is created from its starter, with the schema to edit it by`() {
        val schema = SchemaNode(SchemaType.OBJECT)
        explore.schemaResult = Result.Success(schema)
        val blank = startDraft(ResourceKinds.Jobs.type)
        val job = blank.named("backup").answer(blank.questions.single(), "busybox")
        flowTest(job, blank) { viewModel ->
            assertEquals(schema, viewModel.uiState.value.schema)

            viewModel.onAction(CreateResourceUiAction.PreviewSubmitted)
            viewModel.onAction(CreateResourceUiAction.ApplySubmitted)
            advanceUntilIdle()

            assertEquals(listOf(job.manifest()), resources.createCalls.map { it.manifest })
            assertEquals(ResourceKinds.Jobs.type, resources.createCalls.single().formType)
        }
    }

    @Test
    fun `a custom resource asks for what its schema requires once that is known`() {
        val widgets = ResourceType("acme.io", "v1", "widgets", "Widget")
        val spec = SchemaNode(
            SchemaType.OBJECT,
            required = setOf("size"),
            fields = { mapOf("size" to SchemaNode(SchemaType.INTEGER)) },
        )
        explore.schemaResult =
            Result.Success(SchemaNode(SchemaType.OBJECT, fields = { mapOf("spec" to spec) }))
        val blank = startDraft(widgets)
        flowTest(blank.named("w"), blank) { viewModel ->
            val draft = viewModel.uiState.value.draft
            assertFalse(viewModel.uiState.value.isLoadingFields)
            assertEquals("w", draft.name)

            viewModel.onAction(
                CreateResourceUiAction.DraftChanged(draft.answer(draft.questions.single(), "3")),
            )
            viewModel.onAction(CreateResourceUiAction.PreviewSubmitted)
            viewModel.onAction(CreateResourceUiAction.ApplySubmitted)
            advanceUntilIdle()

            assertEquals(widgets, resources.createCalls.single().formType)
            assertTrue(resources.createCalls.single().manifest.endsWith("spec:\n  size: 3\n"))
        }
    }

    @Test
    fun `a custom resource without a schema can still be written`() {
        explore.schemaResult = Result.Error(AppError.Network("offline"))
        val blank = startDraft(ResourceType("acme.io", "v1", "widgets", "Widget"))
        flowTest(blank.named("w"), blank) { viewModel ->
            assertFalse(viewModel.uiState.value.isLoadingFields)
            viewModel.onAction(CreateResourceUiAction.PreviewSubmitted)
            assertEquals(CreateStep.REVIEW, viewModel.uiState.value.step)
        }
    }

    @Test
    fun `what the cluster would refuse is shown in the review, which can still be applied`() =
        flowTest(filledIn) { viewModel ->
            resources.checkResult = Result.Error(AppError.Validation("unknown field"))
            viewModel.onAction(CreateResourceUiAction.PreviewSubmitted)
            advanceUntilIdle()

            assertEquals(CreateStep.REVIEW, viewModel.uiState.value.step)
            assertEquals("Cluster check: unknown field", viewModel.uiState.value.errorMessage?.english)
            assertTrue(resources.createCalls.isEmpty())

            viewModel.onAction(CreateResourceUiAction.ApplySubmitted)
            advanceUntilIdle()
            assertEquals(1, resources.createCalls.size)
        }

    @Test
    fun `an answer about a manifest that has since changed is dropped`() =
        flowTest(filledIn) { viewModel ->
            resources.checkResult = Result.Error(AppError.Validation("unknown field"))
            viewModel.onAction(CreateResourceUiAction.PreviewSubmitted)
            viewModel.onAction(CreateResourceUiAction.BackToFormClicked)
            advanceUntilIdle()

            assertNull(viewModel.uiState.value.errorMessage)
        }

    @Test
    fun `an emptied manifest is not applied`() = flowTest(filledIn) { viewModel ->
        viewModel.onAction(CreateResourceUiAction.PreviewSubmitted)
        viewModel.onAction(CreateResourceUiAction.ReviewedYamlChanged("   \n  "))
        viewModel.onAction(CreateResourceUiAction.ApplySubmitted)
        advanceUntilIdle()

        assertTrue(resources.createCalls.isEmpty())
        assertFalse(viewModel.uiState.value.isSubmitting)
    }

    @Test
    fun `a failed apply keeps everything for another try`() = flowTest(filledIn) { viewModel ->
        resources.createResult = Result.Error(AppError.Forbidden("pods is forbidden"))
        viewModel.onAction(CreateResourceUiAction.PreviewSubmitted)
        val edited = filledIn.manifest() + "# keep this edit"
        viewModel.onAction(CreateResourceUiAction.ReviewedYamlChanged(edited))
        viewModel.onAction(CreateResourceUiAction.ApplySubmitted)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("pods is forbidden", state.errorMessage?.english)
        assertEquals(CreateStep.REVIEW, state.step)
        assertEquals(edited, state.reviewedYaml)
        assertEquals(filledIn, state.draft)
        assertFalse(state.isSubmitting)

        viewModel.onAction(CreateResourceUiAction.BackToFormClicked)
        assertEquals(CreateStep.FORM, viewModel.uiState.value.step)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `a new namespace's name is checked while it is typed`() = flowTest { viewModel ->
        fun errorOf(name: String): String? {
            viewModel.onAction(CreateResourceUiAction.NewNamespaceNameChanged(name))
            return viewModel.uiState.value.newNamespace?.error?.english
        }
        viewModel.onAction(CreateResourceUiAction.CreateNamespaceClicked)

        listOf("Team_A", "-leading").forEach { assertNotNull(it, errorOf(it)) }
        assertEquals("Must be 63 characters or fewer", errorOf("a".repeat(64)))
        assertNull(errorOf("team-b"))
    }

    @Test
    fun `a new namespace is offered and chosen`() = flowTest(filledIn) { viewModel ->
        viewModel.onAction(CreateResourceUiAction.CreateNamespaceClicked)
        viewModel.onAction(CreateResourceUiAction.NewNamespaceNameChanged("team-b"))
        viewModel.onAction(CreateResourceUiAction.CreateNamespaceSubmitted)
        viewModel.onAction(CreateResourceUiAction.DismissCreateNamespaceClicked)
        assertNotNull(viewModel.uiState.value.newNamespace)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.newNamespace)
        assertEquals(listOf("default", "team-a", "team-b"), state.namespaces)
        assertEquals(filledIn.inNamespace("team-b"), state.draft)
        assertEquals(
            "Namespace created",
            (viewModel.effects.first() as CreateResourceUiEffect.NamespaceCreated).message.english,
        )
        assertEquals(listOf(cluster.id to "team-b"), namespaces.created)
    }

    @Test
    fun `a refused namespace keeps the dialog and says why`() = flowTest(filledIn) { viewModel ->
        namespaces.createResult = Result.Error(AppError.Conflict("already exists"))
        viewModel.onAction(CreateResourceUiAction.CreateNamespaceClicked)
        viewModel.onAction(CreateResourceUiAction.NewNamespaceNameChanged("team-b"))
        viewModel.onAction(CreateResourceUiAction.CreateNamespaceSubmitted)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(NewNamespaceUiState("team-b", error = uiText("already exists")), state.newNamespace)
        assertEquals(filledIn, state.draft)

        viewModel.onAction(CreateResourceUiAction.DismissCreateNamespaceClicked)
        assertNull(viewModel.uiState.value.newNamespace)
    }
}
