package dev.hridaya.kubenexus.data.resources.codec

import dev.hridaya.kubenexus.data.resources.JsonResourceCodec
import dev.hridaya.kubenexus.data.source.remote.dto.EventDto
import dev.hridaya.kubenexus.data.source.remote.dto.K8sJson
import dev.hridaya.kubenexus.data.source.remote.dto.PodDto
import dev.hridaya.kubenexus.domain.resources.Pod
import dev.hridaya.kubenexus.domain.resources.PodDetails
import dev.hridaya.kubenexus.domain.resources.ResourceKinds

internal object PodCodec :
    JsonResourceCodec<PodDto, Pod, PodDetails>(ResourceKinds.Pods, PodDto.serializer()) {

    override fun toSummary(dto: PodDto): Pod = dto.toDomain()

    override fun toDetails(objectJson: String, events: List<EventDto>?): PodDetails =
        K8sJson.decodeFromString(PodDto.serializer(), objectJson).toDetails(events)
}
