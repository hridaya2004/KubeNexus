package dev.hridaya.kubenexus.data.resources.codec

import dev.hridaya.kubenexus.data.resources.JsonResourceCodec
import dev.hridaya.kubenexus.data.source.remote.dto.EventDto
import dev.hridaya.kubenexus.data.source.remote.dto.IngressDto
import dev.hridaya.kubenexus.domain.resources.GenericObjectDetails
import dev.hridaya.kubenexus.domain.resources.GenericObjectSummary
import dev.hridaya.kubenexus.domain.resources.ResourceKinds

/** A generic kind whose list also says which Services each Ingress sends traffic to. */
internal object IngressCodec :
    JsonResourceCodec<IngressDto, GenericObjectSummary, GenericObjectDetails>(
        ResourceKinds.Ingresses,
        IngressDto.serializer(),
    ) {

    private val generic = GenericResourceCodec(ResourceKinds.Ingresses)

    override val showsEvents: Boolean = generic.showsEvents

    override fun toSummary(dto: IngressDto): GenericObjectSummary {
        val summary = dto.metadata.toGenericSummary(namespaceOf(dto))
        return summary.copy(links = summary.links.copy(backends = dto.backends()))
    }

    override fun toDetails(objectJson: String, events: List<EventDto>?): GenericObjectDetails =
        generic.toDetails(objectJson, events)

    private fun IngressDto.backends(): Set<String> =
        (spec.rules.flatMap { it.http?.paths.orEmpty() }.map { it.backend } + spec.defaultBackend)
            .mapNotNullTo(mutableSetOf()) { it?.service?.name?.ifBlank { null } }
}
