package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.DataObjectDraft
import dev.hridaya.kubenexus.domain.model.resource.GenericKind
import dev.hridaya.kubenexus.domain.repository.ResourceRepository
import dev.hridaya.kubenexus.domain.util.DataObjectManifests
import javax.inject.Inject

/** Creates an object that holds key/value data, such as a ConfigMap or a Secret. */
class CreateDataObjectUseCase @Inject constructor(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        kind: GenericKind,
        draft: DataObjectDraft,
    ): Result<Unit> {
        val errors = draft.validate()
        if (errors.isNotEmpty()) {
            return Result.Error(AppError.Validation(errors.values.first()))
        }
        return resourceRepository.create(clusterId, DataObjectManifests.create(kind, draft))
    }
}
