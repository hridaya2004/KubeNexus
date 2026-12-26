package dev.hridaya.kubenexus.data.resources

import dev.hridaya.kubenexus.data.source.remote.dto.K8sJson
import dev.hridaya.kubenexus.data.source.remote.dto.K8sListDto
import dev.hridaya.kubenexus.data.source.remote.dto.KubeObjectDto
import dev.hridaya.kubenexus.domain.resources.KubeObjectSummary
import dev.hridaya.kubenexus.domain.resources.ResourceKind
import kotlinx.serialization.KSerializer

/**
 * A [ResourceCodec] whose list rows and watch events are decoded into a
 * kotlinx.serialization [ListDto] and mapped from there.
 *
 * A kind whose objects carry secrets keeps them out of [ListDto], so the
 * summaries held in memory for a list never contain them.
 */
internal abstract class JsonResourceCodec<ListDto : KubeObjectDto, Summary : KubeObjectSummary, Details : Any>(
    final override val kind: ResourceKind<Summary, Details>,
    private val listSerializer: KSerializer<ListDto>,
) : ResourceCodec<Summary, Details> {

    override val showsEvents: Boolean = true

    protected abstract fun toSummary(dto: ListDto): Summary

    final override fun decodeSummaries(listJson: String): List<Summary> =
        decodeItems(listJson).map(::toSummary)

    final override fun decodeList(listJson: String): LiveList<Summary> {
        val list = K8sJson.decodeFromString(K8sListDto.serializer(listSerializer), listJson)
        return LiveList(list.metadata.resourceVersion.orEmpty(), list.items.map(::toLive))
    }

    final override fun decodeObject(objectJson: String): LiveObject<Summary> =
        toLive(K8sJson.decodeFromString(listSerializer, objectJson))

    private fun toLive(dto: ListDto): LiveObject<Summary> =
        LiveObject(
            namespace = namespaceOf(dto),
            name = dto.metadata.name,
            resourceVersion = dto.metadata.resourceVersion.orEmpty(),
            summary = toSummary(dto),
        )

    private fun decodeItems(listJson: String): List<ListDto> =
        K8sJson.decodeFromString(K8sListDto.serializer(listSerializer), listJson).items

    /** Namespaced objects missing a namespace live in "default", as on the API server. */
    protected fun namespaceOf(dto: ListDto): String =
        if (kind.type.isNamespaced) dto.metadata.namespaceOrDefault else ""
}
