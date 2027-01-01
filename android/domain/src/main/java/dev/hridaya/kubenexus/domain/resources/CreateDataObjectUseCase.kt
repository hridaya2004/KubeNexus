package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

/** Creates an object that holds key/value data, such as a ConfigMap or a Secret. */
class CreateDataObjectUseCase @Inject constructor(
    private val changes: ResourceChangeRepository,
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
        return changes.create(clusterId, DataObjectManifests.create(kind, draft))
    }
}
