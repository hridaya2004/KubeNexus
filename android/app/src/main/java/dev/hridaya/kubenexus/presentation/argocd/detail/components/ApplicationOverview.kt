package dev.hridaya.kubenexus.presentation.argocd.detail.components

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.argocd.ApplicationCondition
import dev.hridaya.kubenexus.domain.argocd.ApplicationSource
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationDetails
import dev.hridaya.kubenexus.domain.argocd.SyncOperation
import dev.hridaya.kubenexus.presentation.argocd.label
import dev.hridaya.kubenexus.presentation.argocd.shortRevisions
import dev.hridaya.kubenexus.presentation.argocd.tone
import dev.hridaya.kubenexus.presentation.common.components.AnimatedPresence
import dev.hridaya.kubenexus.presentation.common.components.ConditionRow
import dev.hridaya.kubenexus.presentation.common.components.Fact
import dev.hridaya.kubenexus.presentation.common.components.FactGrid
import dev.hridaya.kubenexus.presentation.common.components.HeroCard
import dev.hridaya.kubenexus.presentation.common.components.SegmentedColumn
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection
import dev.hridaya.kubenexus.presentation.common.components.StatusShape

/** Whether the application is well and matches its source, large, over where it deploys. */
@Composable
internal fun ApplicationStatusCard(details: ArgoApplicationDetails, modifier: Modifier = Modifier) {
    val application = details.application
    HeroCard(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.semantics(mergeDescendants = true) {},
        ) {
            StatusShape(tone = application.health.tone, label = null, size = 64.dp, prominent = true)
            Column {
                Text(text = application.health.name, style = MaterialTheme.typography.labelLarge)
                Text(
                    text = if (application.isSyncing) {
                        stringResource(R.string.argocd_syncing)
                    } else {
                        application.sync.label
                    },
                    style = MaterialTheme.typography.headlineLargeEmphasized,
                )
            }
        }
        AnimatedPresence(Unit.takeIf { application.isSyncing }) {
            LinearWavyProgressIndicator(
                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp),
            )
        }
        details.healthMessage?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
        FactGrid(
            facts = listOfNotNull(
                Fact(stringResource(R.string.argocd_project), application.project),
                Fact(stringResource(R.string.common_namespace), details.destinationNamespace).takeIf {
                    it.value.isNotBlank()
                },
                Fact(stringResource(R.string.common_cluster), details.destinationCluster),
                Fact(stringResource(R.string.argocd_revision), shortRevisions(details.revisions), isMonospace = true)
                    .takeIf { details.revisions.isNotEmpty() },
                Fact(
                    stringResource(R.string.argocd_automated_sync),
                    stringResource(if (details.isAutoSynced) R.string.argocd_on else R.string.argocd_off),
                ),
            ),
            modifier = Modifier.padding(top = 20.dp),
        )
    }
}

/** What Argo CD warns about. Shows nothing when all is well. */
@Composable
internal fun ApplicationConditionsSection(
    conditions: List<ApplicationCondition>,
    modifier: Modifier = Modifier,
) {
    if (conditions.isEmpty()) return
    SegmentedListSection(title = stringResource(R.string.common_warnings), modifier = modifier) {
        SegmentedColumn(items = conditions) {
            ConditionRow(it.type, status = stringResource(R.string.common_warning), it.message, it.changedAtMillis)
        }
    }
}

@Composable
internal fun ApplicationOperationSection(operation: SyncOperation, modifier: Modifier = Modifier) {
    SegmentedListSection(title = stringResource(R.string.argocd_last_sync), modifier = modifier) {
        SegmentedColumn(items = listOf(operation)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = it.phase,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (it.hasFailed) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                it.message?.let { message ->
                    SelectionContainer {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                val origin = listOfNotNull(
                    it.startedBy,
                    (it.finishedAtMillis ?: it.startedAtMillis)
                        ?.let { time -> DateUtils.getRelativeTimeSpanString(time).toString() },
                )
                if (origin.isNotEmpty()) {
                    Text(
                        text = origin.joinToString(" \u00b7 "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
internal fun ApplicationSourcesSection(sources: List<ApplicationSource>, modifier: Modifier = Modifier) {
    SegmentedListSection(
        title = stringResource(if (sources.size == 1) R.string.argocd_source else R.string.argocd_sources),
        modifier = modifier,
    ) {
        SegmentedColumn(items = sources) { source ->
            FactGrid(
                facts = listOfNotNull(
                    Fact(stringResource(R.string.argocd_repository), source.repoUrl),
                    source.path?.let { Fact(stringResource(R.string.argocd_path), it, isMonospace = true) },
                    source.chart?.let { Fact(stringResource(R.string.argocd_chart), it) },
                    source.targetRevision?.let {
                        Fact(stringResource(R.string.argocd_target_revision), it, isMonospace = true)
                    },
                ),
            )
        }
    }
}
