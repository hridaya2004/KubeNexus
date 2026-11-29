package dev.hridaya.kubenexus.domain.usecase

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.model.DataObjectDraft
import dev.hridaya.kubenexus.domain.model.resource.GenericKind
import dev.hridaya.kubenexus.domain.model.resource.GenericObjectDetails
import dev.hridaya.kubenexus.domain.repository.ResourceRepository
import dev.hridaya.kubenexus.domain.util.DataObjectManifests
import javax.inject.Inject

/**
 * Saves the edits made to an object that holds key/value data. Only the keys that changed are
 * sent, so a concurrent edit to another key is not overwritten.
 */
class UpdateDataObjectUseCase @Inject constructor(
    private val resourceRepository: ResourceRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        kind: GenericKind,
        original: GenericObjectDetails,
        draft: DataObjectDraft,
    ): Result<Unit> {
        val binaryKeys = original.entries.filter { it.value == null }.map { it.key }.toSet()
        val errors = draft.validate(reservedKeys = binaryKeys)
        if (errors.isNotEmpty()) {
            return Result.Error(AppError.Validation(errors.values.first()))
        }
        val patch = DataObjectManifests.patch(kind, original, draft) ?: return Result.Success(Unit)
        return resourceRepository.patch(clusterId, kind, original.namespace, original.name, patch)
    }
}
