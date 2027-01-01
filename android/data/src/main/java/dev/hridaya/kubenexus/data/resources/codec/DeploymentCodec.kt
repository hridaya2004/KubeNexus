package dev.hridaya.kubenexus.data.resources.codec

import dev.hridaya.kubenexus.data.resources.JsonResourceCodec
import dev.hridaya.kubenexus.data.source.remote.dto.DeploymentDto
import dev.hridaya.kubenexus.data.source.remote.dto.EventDto
import dev.hridaya.kubenexus.data.source.remote.dto.K8sJson
import dev.hridaya.kubenexus.domain.resources.DeploymentDetails
import dev.hridaya.kubenexus.domain.resources.DeploymentSummary
import dev.hridaya.kubenexus.domain.resources.ResourceKinds

internal object DeploymentCodec : JsonResourceCodec<DeploymentDto, DeploymentSummary, DeploymentDetails>(
    ResourceKinds.Deployments,
    DeploymentDto.serializer(),
) {

    override fun toSummary(dto: DeploymentDto): DeploymentSummary = dto.toDeploymentSummary()

    override fun toDetails(objectJson: String, events: List<EventDto>?): DeploymentDetails =
        K8sJson.decodeFromString(DeploymentDto.serializer(), objectJson).toDeploymentDetails(events)
}
