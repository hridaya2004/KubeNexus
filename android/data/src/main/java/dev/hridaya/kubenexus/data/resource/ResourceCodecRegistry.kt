package dev.hridaya.kubenexus.data.resource

import dev.hridaya.kubenexus.data.resource.codec.GenericResourceCodec
import dev.hridaya.kubenexus.domain.model.resource.GenericKind
import dev.hridaya.kubenexus.domain.model.resource.KubeObjectSummary
import dev.hridaya.kubenexus.domain.model.resource.ResourceKind
import dev.hridaya.kubenexus.domain.model.resource.ResourceType
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Looks up the [ResourceCodec] for a kind, or for a manifest's apiVersion and kind.
 *
 * Codecs are contributed into a Hilt set (see `ResourceCodecModule`), so adding
 * a kind never edits this class.
 */
@Singleton
class ResourceCodecRegistry @Inject constructor(
    codecs: Set<@JvmSuppressWildcards ResourceCodec<*, *>>,
) {

    private val codecsByType: Map<ResourceType, ResourceCodec<*, *>> =
        codecs.associateBy { it.kind.type }

    private val typesByManifestKind: Map<ManifestKind, ResourceType> =
        codecsByType.keys.associateBy { ManifestKind(it.apiVersion, it.kind) }

    init {
        require(codecsByType.size == codecs.size) {
            "More than one codec is registered for the same resource type"
        }
    }

    /** Kinds discovered at runtime, such as custom resources, which no module registered. */
    private val discoveredCodecs = ConcurrentHashMap<ResourceType, ResourceCodec<*, *>>()

    /**
     * The codec for [kind]. A [GenericKind] nobody registered, such as a custom resource found
     * on a cluster, gets a [GenericResourceCodec] of its own.
     *
     * The cast is safe because codecs are keyed by [ResourceType] and a
     * [ResourceKind] is identified by its type alone: the registered codec's kind
     * is the very kind that declared [Summary] and [Details].
     */
    @Suppress("UNCHECKED_CAST")
    fun <Summary : KubeObjectSummary, Details : Any> codecFor(
        kind: ResourceKind<Summary, Details>,
    ): ResourceCodec<Summary, Details> =
        checkNotNull(codecsByType[kind.type] ?: discoveredCodecFor(kind)) {
            "No codec is registered for $kind"
        } as ResourceCodec<Summary, Details>

    private fun discoveredCodecFor(kind: ResourceKind<*, *>): ResourceCodec<*, *>? =
        (kind as? GenericKind)?.let { discoveredCodecs.getOrPut(it.type) { GenericResourceCodec(it) } }

    /** The resource a manifest of [apiVersion] and [kind] creates, if the app models it. */
    fun typeOf(apiVersion: String, kind: String): ResourceType? =
        typesByManifestKind[ManifestKind(apiVersion, kind)]

    private data class ManifestKind(val apiVersion: String, val kind: String)
}
