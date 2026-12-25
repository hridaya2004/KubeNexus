package dev.hridaya.kubenexus.domain.create

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.testing.FakeResourceRepository
import org.junit.Assert.assertEquals
import org.junit.Test

class CreateResourceUseCaseTest {

    private val createResource = CreateResourceUseCase(FakeResourceRepository())
    private val valid = startDraft(ResourceKinds.Pods.type).named("web")
        .run { answer(questions.single(), "nginx") }

    @Test
    fun `a draft without errors has a manifest to review`() {
        assertEquals(Result.Success(valid.manifest()), createResource.preview(valid))
    }

    @Test
    fun `a draft with errors gives its first error instead of a manifest`() {
        val invalid = valid.named("Web")

        assertEquals(
            Result.Error(AppError.Validation(invalid.validate().getValue("name"))),
            createResource.preview(invalid),
        )
    }
}
