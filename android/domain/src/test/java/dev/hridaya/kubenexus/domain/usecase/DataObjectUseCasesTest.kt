package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.fake.FakeResourceRepository
import dev.hridaya.kubenexus.domain.model.DataEntryDraft
import dev.hridaya.kubenexus.domain.model.DataObjectDraft
import dev.hridaya.kubenexus.domain.model.resource.DataEntry
import dev.hridaya.kubenexus.domain.model.resource.GenericObjectDetails
import dev.hridaya.kubenexus.domain.model.resource.ResourceKinds
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DataObjectUseCasesTest {

    private val repository = FakeResourceRepository()
    private val create = CreateDataObjectUseCase(repository)
    private val update = UpdateDataObjectUseCase(repository)

    private val original = GenericObjectDetails(
        name = "app",
        namespace = "prod",
        creationTimestampMillis = null,
        labels = emptyMap(),
        annotations = emptyMap(),
        type = null,
        entries = listOf(
            DataEntry("text", "old", 3),
            DataEntry("cert", value = null, sizeBytes = 10),
        ),
        sensitive = false,
    )

    private fun draft(vararg entries: Pair<String, String>) = DataObjectDraft(
        namespace = "prod",
        name = "app",
        entries = entries.map { DataEntryDraft(it.first, it.second) },
    )

    @Test
    fun `an invalid draft is not created`() = runTest {
        val result = create("c1", ResourceKinds.ConfigMaps, draft("bad key" to "x"))

        assertTrue((result as Result.Error).error is AppError.Validation)
        assertTrue(repository.createdManifests.isEmpty())
    }

    @Test
    fun `a valid draft is created as one manifest`() = runTest {
        val result = create("c1", ResourceKinds.ConfigMaps, draft("level" to "debug"))

        assertTrue(result is Result.Success)
        assertEquals(1, repository.createdManifests.size)
    }

    @Test
    fun `an edit sends only the changed keys to the object it started from`() = runTest {
        val result = update("c1", ResourceKinds.ConfigMaps, original, draft("text" to "new"))

        assertTrue(result is Result.Success)
        val call = repository.patchCalls.single()
        assertEquals("prod", call.namespace)
        assertEquals("app", call.name)
        assertEquals("""{"data":{"text":"new"}}""", call.mergePatch)
    }

    @Test
    fun `an edit with no changes sends nothing`() = runTest {
        val result = update("c1", ResourceKinds.ConfigMaps, original, draft("text" to "old"))

        assertTrue(result is Result.Success)
        assertTrue(repository.patchCalls.isEmpty())
    }

    @Test
    fun `an edit may not reuse a binary key`() = runTest {
        val result =
            update("c1", ResourceKinds.ConfigMaps, original, draft("text" to "old", "cert" to "x"))

        assertTrue((result as Result.Error).error is AppError.Validation)
        assertTrue(repository.patchCalls.isEmpty())
    }
}
