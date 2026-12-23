package dev.hridaya.kubenexus.presentation.argocd

import dev.hridaya.kubenexus.domain.argocd.ApplicationSource
import dev.hridaya.kubenexus.domain.argocd.HealthStatus
import dev.hridaya.kubenexus.domain.argocd.SyncStatus
import dev.hridaya.kubenexus.presentation.common.components.StatusTone

internal val HealthStatus.tone: StatusTone
    get() = when (this) {
        HealthStatus.Healthy -> StatusTone.Healthy
        HealthStatus.Progressing -> StatusTone.Pending
        HealthStatus.Missing -> StatusTone.Warning
        HealthStatus.Degraded -> StatusTone.Failed
        HealthStatus.Suspended, HealthStatus.Unknown -> StatusTone.Unknown
    }

internal val SyncStatus.label: String
    get() = if (this == SyncStatus.OutOfSync) "Out of sync" else name

/** `https://github.com/argoproj/argocd-example-apps.git` as `argoproj/argocd-example-apps`. */
internal fun shortRepoName(repoUrl: String): String =
    repoUrl.removeSuffix("/").removeSuffix(".git").split('/', ':').takeLast(2).joinToString("/")

/** What a source deploys: a chart by its name, a repository by the path in it. */
internal val ApplicationSource.title: String
    get() = chart ?: listOfNotNull(shortRepoName(repoUrl), path).joinToString("/")

private val COMMIT_SHA = Regex("[0-9a-f]{40}")
private const val SHORT_SHA_LENGTH = 7

/** Commits as Git shortens them; chart versions and tags as they are. */
internal fun shortRevisions(revisions: List<String>): String = revisions.joinToString {
    if (COMMIT_SHA.matches(it)) it.take(SHORT_SHA_LENGTH) else it
}
