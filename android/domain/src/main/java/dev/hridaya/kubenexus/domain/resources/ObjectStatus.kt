package dev.hridaya.kubenexus.domain.resources

/** How an object of a [GenericKind] is doing, for the kinds that report it. */
sealed interface ObjectStatus {

    data class Replicas(val ready: Int, val desired: Int) : ObjectStatus

    /** [completions] is null for a Job whose Pods decide among themselves when it is done. */
    data class Job(val phase: JobPhase, val succeeded: Int, val completions: Int?) : ObjectStatus

    data class Schedule(val cron: String, val isSuspended: Boolean, val runningJobs: Int) : ObjectStatus

    /** [size] is what the volume holds once bound, and what was asked for until then. */
    data class Claim(val phase: ClaimPhase, val size: String?) : ObjectStatus

    /** A Node that is not [isSchedulable] keeps its Pods but takes no new ones. */
    data class Node(
        val isReady: Boolean,
        val isSchedulable: Boolean,
        val roles: List<String>,
        val version: String,
    ) : ObjectStatus
}

enum class JobPhase { Pending, Running, Suspended, Complete, Failed }

enum class ClaimPhase { Pending, Bound, Lost, Unknown }
