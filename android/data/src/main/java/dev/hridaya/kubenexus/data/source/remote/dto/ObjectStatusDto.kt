package dev.hridaya.kubenexus.data.source.remote.dto

import kotlinx.serialization.Serializable

/** The list projection of a ReplicaSet or StatefulSet: its metadata and replica counts. */
@Serializable
internal data class ReplicatedDto(
    override val metadata: ObjectMetaDto = ObjectMetaDto(),
    val spec: ReplicatedSpecDto = ReplicatedSpecDto(),
    val status: ReplicatedStatusDto = ReplicatedStatusDto(),
) : KubeObjectDto

@Serializable
internal data class ReplicatedSpecDto(val replicas: Int = 1)

@Serializable
internal data class ReplicatedStatusDto(val readyReplicas: Int = 0)

@Serializable
internal data class DaemonSetDto(
    override val metadata: ObjectMetaDto = ObjectMetaDto(),
    val status: DaemonSetStatusDto = DaemonSetStatusDto(),
) : KubeObjectDto

@Serializable
internal data class DaemonSetStatusDto(
    val desiredNumberScheduled: Int = 0,
    val numberReady: Int = 0,
)

@Serializable
internal data class JobDto(
    override val metadata: ObjectMetaDto = ObjectMetaDto(),
    val spec: JobSpecDto = JobSpecDto(),
    val status: JobStatusDto = JobStatusDto(),
) : KubeObjectDto

@Serializable
internal data class JobSpecDto(
    val completions: Int? = null,
    val suspend: Boolean = false,
)

@Serializable
internal data class JobStatusDto(
    val active: Int = 0,
    val succeeded: Int = 0,
    val conditions: List<JobConditionDto> = emptyList(),
)

@Serializable
internal data class JobConditionDto(val type: String = "", val status: String = "")

@Serializable
internal data class CronJobDto(
    override val metadata: ObjectMetaDto = ObjectMetaDto(),
    val spec: CronJobSpecDto = CronJobSpecDto(),
    val status: CronJobStatusDto = CronJobStatusDto(),
) : KubeObjectDto

@Serializable
internal data class CronJobSpecDto(
    val schedule: String = "",
    val suspend: Boolean = false,
)

@Serializable
internal data class CronJobStatusDto(val active: List<ObjectNameDto> = emptyList())

@Serializable
internal data class VolumeClaimDto(
    override val metadata: ObjectMetaDto = ObjectMetaDto(),
    val spec: VolumeClaimSpecDto = VolumeClaimSpecDto(),
    val status: VolumeClaimStatusDto = VolumeClaimStatusDto(),
) : KubeObjectDto

@Serializable
internal data class VolumeClaimSpecDto(
    val resources: VolumeClaimResourcesDto = VolumeClaimResourcesDto(),
)

@Serializable
internal data class VolumeClaimResourcesDto(val requests: StorageDto = StorageDto())

@Serializable
internal data class VolumeClaimStatusDto(
    val phase: String = "",
    val capacity: StorageDto = StorageDto(),
)

@Serializable
internal data class StorageDto(val storage: String? = null)
