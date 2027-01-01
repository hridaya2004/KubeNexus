package dev.hridaya.kubenexus.data.resources

import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.common.result.flatMap
import dev.hridaya.kubenexus.core.common.result.map
import dev.hridaya.kubenexus.data.clusters.ClusterCallRunner
import dev.hridaya.kubenexus.data.nativebridge.KubeNexusNativeBridge
import dev.hridaya.kubenexus.domain.resources.EditableManifest
import dev.hridaya.kubenexus.domain.resources.GenericKind
import dev.hridaya.kubenexus.domain.resources.ManifestEdit
import dev.hridaya.kubenexus.domain.resources.ResourceChangeRepository
import dev.hridaya.kubenexus.domain.resources.ResourceKind
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ResourceType
import java.time.Instant
import javax.inject.Inject

/** The single [ResourceChangeRepository] implementation for every kind. */
internal class ResourceChangeRepositoryImpl @Inject constructor(
    private val clusterCalls: ClusterCallRunner,
    private val nativeBridge: KubeNexusNativeBridge,
    private val codecs: ResourceCodecRegistry,
) : ResourceChangeRepository {

    override suspend fun delete(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
    ): Result<Unit> =
        clusterCalls.run(clusterId, "Failed to delete ${kind.type.kind} '$name'") { cluster ->
            nativeBridge.deleteResource(cluster.kubeconfig, kind.type, namespace, name)
        }

    override suspend fun patch(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
        mergePatch: String,
    ): Result<Unit> =
        clusterCalls.run(clusterId, "Failed to update ${kind.type.kind} '$name'") { cluster ->
            nativeBridge.patchResource(cluster.kubeconfig, kind.type, namespace, name, mergePatch)
                .map { }
        }

    override suspend fun startCronJob(clusterId: String?, namespace: String, name: String): Result<String> =
        clusterCalls.run(clusterId, "Failed to run CronJob '$name'") { cluster ->
            // The controller names its Jobs in the same form, so the name stays within the limit.
            val jobName = "$name-${Instant.now().epochSecond}"
            nativeBridge.getResource(cluster.kubeconfig, ResourceKinds.CronJobs.type, namespace, name)
                .flatMap { json ->
                    jobOfCronJob(json, jobName)
                        ?.let { nativeBridge.createResource(cluster.kubeconfig, ResourceKinds.Jobs.type, it) }
                        ?: Result.Error(AppError.Unknown("Could not read the object the cluster returned"))
                }
                .map { jobName }
        }

    override suspend fun editableManifest(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
    ): Result<EditableManifest> {
        if ((kind as? GenericKind)?.isSensitive == true) {
            return Result.Error(AppError.Validation("${kind.type.kind} values can only be edited as entries"))
        }
        return clusterCalls.run(clusterId, "Failed to read ${kind.type.kind} '$name'") { cluster ->
            nativeBridge.getResource(cluster.kubeconfig, kind.type, namespace, name)
                .flatMap { ManifestEditing.editable(it) }
        }
    }

    override suspend fun patchManifest(
        clusterId: String?,
        kind: ResourceKind<*, *>,
        namespace: String,
        name: String,
        edit: ManifestEdit,
    ): Result<Unit> = when (val patch = ManifestEditing.patch(edit.original, edit.editedText)) {
        is Result.Error -> patch
        is Result.Success -> patch.data?.let { patch(clusterId, kind, namespace, name, it) }
            ?: Result.Success(Unit)
    }

    override suspend fun create(
        clusterId: String?,
        manifest: String,
        formType: ResourceType?,
    ): Result<Unit> =
        withTypedDocuments(manifest, formType) { documents ->
            clusterCalls.run(clusterId, "Failed to create resources") { cluster ->
                for ((index, pair) in documents.withIndex()) {
                    val (document, type) = pair
                    val created =
                        nativeBridge.createResource(cluster.kubeconfig, type, document.text)
                    if (created is Result.Error && index > 0) {
                        return@run Result.Error(
                            AppError.Unknown(
                                "Created ${documents.take(index).joinToString { it.first.label }}, " +
                                    "but ${document.label} failed: ${created.error.message}",
                            ),
                        )
                    }
                    if (created is Result.Error) return@run created
                }
                Result.Success(Unit)
            }
        }

    override suspend fun checkCreate(
        clusterId: String?,
        manifest: String,
        formType: ResourceType?,
    ): Result<Unit> =
        withTypedDocuments(manifest, formType) { documents ->
            clusterCalls.run(clusterId, "Failed to check the manifest") { cluster ->
                documents.firstNotNullOfOrNull { (document, type) ->
                    nativeBridge.checkResource(cluster.kubeconfig, type, document.text) as? Result.Error
                } ?: Result.Success(Unit)
            }
        }

    /** Hands [use] each document of [manifest] with the resource it is one of. */
    private suspend fun withTypedDocuments(
        manifest: String,
        formType: ResourceType?,
        use: suspend (List<Pair<ManifestDocument, ResourceType>>) -> Result<Unit>,
    ): Result<Unit> = ManifestParser.parse(manifest).flatMap { documents ->
        use(
            documents.map { document ->
                val type = codecs.typeOf(document.apiVersion, document.kind)
                    ?: formType?.takeIf {
                        it.apiVersion == document.apiVersion && it.kind == document.kind
                    }
                    ?: return@flatMap Result.Error(
                        AppError.Validation("Creating '${document.kind}' (${document.apiVersion}) is not supported"),
                    )
                document to type
            },
        )
    }
}
