package dev.hridaya.kubenexus.data.resources.codec

import dev.hridaya.kubenexus.data.resources.JsonResourceCodec
import dev.hridaya.kubenexus.data.source.remote.dto.EventDto
import dev.hridaya.kubenexus.domain.resources.EventSummary
import dev.hridaya.kubenexus.domain.resources.K8sEventSummary
import dev.hridaya.kubenexus.domain.resources.ResourceKinds

internal object EventCodec : JsonResourceCodec<EventDto, EventSummary, K8sEventSummary>(
    ResourceKinds.Events,
    EventDto.serializer(),
) {
    override val showsEvents: Boolean = false

    override fun toSummary(dto: EventDto): EventSummary = EventSummary(
        id = "${dto.metadata.namespace}_${dto.metadata.name}",
        name = dto.involvedObject.name,
        namespace = dto.metadata.namespace,
        involvedGroup = dto.involvedObject.group,
        event = dto.toEventSummary(),
    )

    override fun toDetails(objectJson: String, events: List<EventDto>?): K8sEventSummary =
        decodeObject(objectJson).summary.event
}
