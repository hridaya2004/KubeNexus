package dev.hridaya.kubenexus.domain.create

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.resources.ResourceRepository
import dev.hridaya.kubenexus.domain.resources.ResourceType
import javax.inject.Inject

/**
 * Creates the object that a [ManifestDraft] describes, in two steps on purpose: [invoke] takes the
 * manifest the user reviewed rather than the draft, so the cluster can never receive anything
 * other than what they confirmed.
 */
class CreateResourceUseCase @Inject constructor(
    private val resourceRepository: ResourceRepository,
) {
    /** The manifest of [draft] to review. Only a draft without errors has one. */
    fun preview(draft: ManifestDraft): Result<String> {
        val errors = draft.validate()
        if (errors.isNotEmpty()) {
            return Result.Error(AppError.Validation(errors.values.first()))
        }
        return Result.Success(draft.manifest())
    }

    /** What the cluster would answer to [manifest], without creating anything. */
    suspend fun check(
        clusterId: String?,
        manifest: String,
        customType: ResourceType? = null,
    ): Result<Unit> = resourceRepository.checkCreate(clusterId, manifest, customType)

    /** Applies the reviewed [manifest]. */
    suspend operator fun invoke(
        clusterId: String?,
        manifest: String,
        customType: ResourceType? = null,
    ): Result<Unit> = resourceRepository.create(clusterId, manifest, customType)
}
