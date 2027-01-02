package dev.hridaya.kubenexus.domain.resources

import dev.hridaya.kubenexus.core.common.result.Result

/** Saves an edited manifest, sending only what differs from the original. */
class UpdateManifestUseCase(
    private val changes: ResourceChangeRepository,
) {
    suspend operator fun invoke(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
        edit: ManifestEdit,
    ): Result<Unit> =
        changes.patchManifest(clusterId, kind, namespace, name, edit)
}
