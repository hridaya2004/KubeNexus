package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import javax.inject.Inject

/**
 * Saves the edits made to an object that holds key/value data. Only the keys that changed are
 * sent, so a concurrent edit to another key is not overwritten.
 */
class UpdateDataObjectUseCase @Inject constructor(
    private val changes: ResourceChangeRepository,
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
        return changes.patch(clusterId, kind, original.namespace, original.name, patch)
    }
}
