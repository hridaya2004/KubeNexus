package dev.hridaya.kubenexus.presentation.resources.kinds

import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.resources.ClaimPhase
import dev.hridaya.kubenexus.domain.resources.JobPhase
import dev.hridaya.kubenexus.domain.resources.ObjectStatus
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.resources.RowDetail

val ObjectStatus.tone: StatusTone
    get() = when (this) {
        is ObjectStatus.Replicas -> health.tone

        is ObjectStatus.Job -> when (phase) {
            JobPhase.Pending -> StatusTone.Pending
            JobPhase.Running -> StatusTone.Healthy
            JobPhase.Suspended -> StatusTone.Unknown
            JobPhase.Complete -> StatusTone.Completed
            JobPhase.Failed -> StatusTone.Failed
        }

        is ObjectStatus.Schedule -> if (isSuspended) StatusTone.Unknown else StatusTone.Healthy

        is ObjectStatus.Claim -> when (phase) {
            ClaimPhase.Pending -> StatusTone.Pending
            ClaimPhase.Bound -> StatusTone.Healthy
            ClaimPhase.Lost -> StatusTone.Failed
            ClaimPhase.Unknown -> StatusTone.Unknown
        }
    }

val ObjectStatus.label: UiText
    get() = when (this) {
        is ObjectStatus.Replicas -> uiText(health.label)

        is ObjectStatus.Job -> uiText(phase.name)

        is ObjectStatus.Schedule -> when {
            isSuspended -> uiText(R.string.resources_suspended)
            runningJobs > 0 -> uiText(R.string.resources_running)
            else -> uiText(R.string.resources_scheduled)
        }

        is ObjectStatus.Claim -> uiText(phase.name)
    }

/** What the status adds in numbers; null when it has none to give. */
val ObjectStatus.detail: RowDetail?
    get() = when (this) {
        is ObjectStatus.Replicas -> RowDetail(uiText(R.string.resources_ready, "$ready/$desired"))

        is ObjectStatus.Job -> RowDetail(
            uiText(R.string.resources_completed, if (completions == null) "$succeeded" else "$succeeded/$completions"),
        )

        is ObjectStatus.Schedule -> RowDetail(cron, isMonospace = true)

        is ObjectStatus.Claim -> size?.let { RowDetail(it) }
    }

/** How much of the wanted Pods are there, or null where there is no number to reach. */
val ObjectStatus.progress: Float?
    get() = when (this) {
        is ObjectStatus.Replicas -> if (desired > 0) ready.toFloat() / desired else 0f
        is ObjectStatus.Job -> completions?.takeIf { it > 0 }?.let { succeeded.toFloat() / it }
        is ObjectStatus.Schedule, is ObjectStatus.Claim -> null
    }

private val ObjectStatus.Replicas.health: DeploymentHealth
    get() = DeploymentHealth.of(desired, ready, available = ready)
