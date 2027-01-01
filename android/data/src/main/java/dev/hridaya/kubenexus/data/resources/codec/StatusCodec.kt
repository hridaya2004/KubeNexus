package dev.hridaya.kubenexus.data.resources.codec

import dev.hridaya.kubenexus.data.resources.JsonResourceCodec
import dev.hridaya.kubenexus.data.source.remote.dto.CronJobDto
import dev.hridaya.kubenexus.data.source.remote.dto.DaemonSetDto
import dev.hridaya.kubenexus.data.source.remote.dto.EventDto
import dev.hridaya.kubenexus.data.source.remote.dto.JobDto
import dev.hridaya.kubenexus.data.source.remote.dto.KubeObjectDto
import dev.hridaya.kubenexus.data.source.remote.dto.NodeDto
import dev.hridaya.kubenexus.data.source.remote.dto.ReplicatedDto
import dev.hridaya.kubenexus.data.source.remote.dto.VolumeClaimDto
import dev.hridaya.kubenexus.domain.resources.ClaimPhase
import dev.hridaya.kubenexus.domain.resources.GenericKind
import dev.hridaya.kubenexus.domain.resources.GenericObjectDetails
import dev.hridaya.kubenexus.domain.resources.GenericObjectSummary
import dev.hridaya.kubenexus.domain.resources.JobPhase
import dev.hridaya.kubenexus.domain.resources.ObjectStatus
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import kotlinx.serialization.KSerializer

/** A generic kind that also says how each object is doing. */
internal class StatusCodec<Dto : KubeObjectDto>(
    kind: GenericKind,
    serializer: KSerializer<Dto>,
    private val statusOf: (Dto) -> ObjectStatus,
) : JsonResourceCodec<Dto, GenericObjectSummary, GenericObjectDetails>(kind, serializer) {

    private val generic = GenericResourceCodec(kind)

    override val showsEvents: Boolean = generic.showsEvents

    override fun toSummary(dto: Dto): GenericObjectSummary =
        dto.metadata.toGenericSummary(namespaceOf(dto)).copy(status = statusOf(dto))

    override fun toDetails(objectJson: String, events: List<EventDto>?): GenericObjectDetails =
        generic.toDetails(objectJson, events).copy(status = decodeObject(objectJson).summary.status)

    companion object {

        val ReplicaSets = StatusCodec(ResourceKinds.ReplicaSets, ReplicatedDto.serializer(), ::replicasOf)

        val StatefulSets = StatusCodec(ResourceKinds.StatefulSets, ReplicatedDto.serializer(), ::replicasOf)

        val DaemonSets = StatusCodec(ResourceKinds.DaemonSets, DaemonSetDto.serializer()) {
            ObjectStatus.Replicas(it.status.numberReady, it.status.desiredNumberScheduled)
        }

        val Jobs = StatusCodec(ResourceKinds.Jobs, JobDto.serializer()) {
            ObjectStatus.Job(it.phase(), it.status.succeeded, it.spec.completions)
        }

        val CronJobs = StatusCodec(ResourceKinds.CronJobs, CronJobDto.serializer()) {
            ObjectStatus.Schedule(it.spec.schedule, it.spec.suspend, it.status.active.size)
        }

        val PersistentVolumeClaims =
            StatusCodec(ResourceKinds.PersistentVolumeClaims, VolumeClaimDto.serializer()) {
                ObjectStatus.Claim(
                    phase = ClaimPhase.entries.find { phase -> phase.name == it.status.phase }
                        ?: ClaimPhase.Unknown,
                    size = it.status.capacity.storage ?: it.spec.resources.requests.storage,
                )
            }

        val Nodes = StatusCodec(ResourceKinds.Nodes, NodeDto.serializer()) {
            ObjectStatus.Node(
                isReady = it.isReady,
                isSchedulable = !it.spec.unschedulable,
                roles = it.roles,
                version = it.status.nodeInfo.kubeletVersion,
            )
        }

        private fun replicasOf(dto: ReplicatedDto) =
            ObjectStatus.Replicas(dto.status.readyReplicas, dto.spec.replicas)

        private fun JobDto.phase(): JobPhase {
            fun isTrue(condition: String) = status.conditions.any { it.type == condition && it.status == "True" }
            return when {
                isTrue("Complete") -> JobPhase.Complete
                isTrue("Failed") -> JobPhase.Failed
                spec.suspend -> JobPhase.Suspended
                status.active > 0 -> JobPhase.Running
                else -> JobPhase.Pending
            }
        }
    }
}
