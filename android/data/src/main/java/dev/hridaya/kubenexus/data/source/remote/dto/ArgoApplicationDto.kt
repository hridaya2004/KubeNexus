package dev.hridaya.kubenexus.data.source.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** An Argo CD Application, with only what the app shows of it. */
@Serializable
internal data class ArgoApplicationDto(
    val metadata: ObjectMetaDto = ObjectMetaDto(),
    val spec: ArgoApplicationSpecDto = ArgoApplicationSpecDto(),
    val status: ArgoApplicationStatusDto = ArgoApplicationStatusDto(),
    /** A sync that was asked for and that Argo CD has not finished; only its presence matters. */
    val operation: JsonObject? = null,
)

@Serializable
internal data class ArgoApplicationSpecDto(
    val project: String = "",
    val source: ArgoSourceDto? = null,
    /** Used instead of [source] by an application that has several. */
    val sources: List<ArgoSourceDto> = emptyList(),
    val destination: ArgoDestinationDto = ArgoDestinationDto(),
    val syncPolicy: ArgoSyncPolicyDto = ArgoSyncPolicyDto(),
)

@Serializable
internal data class ArgoSourceDto(
    @SerialName("repoURL")
    val repoUrl: String = "",
    val path: String = "",
    val chart: String = "",
    val targetRevision: String = "",
)

/** The cluster is given by its address or by its name, never both. */
@Serializable
internal data class ArgoDestinationDto(
    val server: String = "",
    val name: String = "",
    val namespace: String = "",
)

@Serializable
internal data class ArgoSyncPolicyDto(val automated: ArgoAutomatedSyncDto? = null)

/** Being there turns automated sync on, unless [enabled] says otherwise. */
@Serializable
internal data class ArgoAutomatedSyncDto(val enabled: Boolean? = null)

@Serializable
internal data class ArgoApplicationStatusDto(
    val sync: ArgoSyncStatusDto = ArgoSyncStatusDto(),
    val health: ArgoHealthDto = ArgoHealthDto(),
    val operationState: ArgoOperationStateDto? = null,
    val resources: List<ArgoResourceDto> = emptyList(),
    val history: List<ArgoHistoryDto> = emptyList(),
    val conditions: List<ArgoConditionDto> = emptyList(),
)

@Serializable
internal data class ArgoSyncStatusDto(
    val status: String = "",
    val revision: String = "",
    val revisions: List<String> = emptyList(),
)

@Serializable
internal data class ArgoHealthDto(val status: String = "", val message: String = "")

@Serializable
internal data class ArgoOperationStateDto(
    val phase: String = "",
    val message: String = "",
    val startedAt: String? = null,
    val finishedAt: String? = null,
    val operation: ArgoOperationDto = ArgoOperationDto(),
)

@Serializable
internal data class ArgoOperationDto(val initiatedBy: ArgoInitiatorDto = ArgoInitiatorDto())

@Serializable
internal data class ArgoInitiatorDto(val username: String = "", val automated: Boolean = false)

@Serializable
internal data class ArgoResourceDto(
    val group: String = "",
    val kind: String = "",
    val namespace: String = "",
    val name: String = "",
    val status: String = "",
    val health: ArgoHealthDto? = null,
    val requiresPruning: Boolean = false,
)

@Serializable
internal data class ArgoHistoryDto(
    val id: Long = 0,
    val revision: String = "",
    val revisions: List<String> = emptyList(),
    val deployedAt: String? = null,
    val initiatedBy: ArgoInitiatorDto = ArgoInitiatorDto(),
)

@Serializable
internal data class ArgoConditionDto(
    val type: String = "",
    val message: String = "",
    val lastTransitionTime: String? = null,
)

/** The states are JSON in a string; one that does not exist is "null" or left out. */
@Serializable
internal data class ArgoResourceDiffDto(
    val targetState: String = "",
    val liveState: String = "",
    val normalizedLiveState: String = "",
    val predictedLiveState: String = "",
)
