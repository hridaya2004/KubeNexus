package dev.hridaya.kubenexus.presentation.argocd.detail.components

import android.text.format.DateUtils
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.argocd.ApplicationDeployment
import dev.hridaya.kubenexus.domain.argocd.ArgoApplicationId
import dev.hridaya.kubenexus.domain.argocd.HealthStatus
import dev.hridaya.kubenexus.domain.argocd.ManagedResource
import dev.hridaya.kubenexus.domain.argocd.SyncStatus
import dev.hridaya.kubenexus.presentation.argocd.label
import dev.hridaya.kubenexus.presentation.argocd.shortRevisions
import dev.hridaya.kubenexus.presentation.argocd.tone
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.presentation.common.components.segmentedListItemColors
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import dev.hridaya.kubenexus.presentation.resources.RowDetail
import dev.hridaya.kubenexus.presentation.resources.detail.AccordionSection
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceCard
import dev.hridaya.kubenexus.ui.icons.AppIcons

/**
 * What the application is made of, the ones that need attention first. Tapping one opens it, in
 * [activeCluster] unless it is an application itself. One that does not exist yet is compared instead.
 */
@Composable
internal fun ApplicationResourcesAccordion(
    resources: List<ManagedResource>,
    /** The one whose comparison is being loaded. */
    comparing: ManagedResource?,
    activeCluster: String?,
    onCompare: (ManagedResource) -> Unit,
    onOpenApplication: (ArgoApplicationId) -> Unit,
    onOpenResource: (ManagedResource) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val sorted = remember(resources) { resources.sortedByDescending { it.needsAttention } }
    val outOfSync = resources.count { it.sync == SyncStatus.OutOfSync }
    AccordionSection(
        title = stringResource(R.string.common_resources),
        subtitle = pluralStringResource(R.plurals.common_resources_count, resources.size, resources.size) +
                (if (outOfSync > 0) stringResource(R.string.argocd_out_of_sync_suffix, outOfSync) else "") +
                // Argo CD may deploy to another cluster than the one the app shows.
                (if (activeCluster != null) stringResource(R.string.argocd_opened_in, activeCluster) else ""),
        icon = AppIcons.Outlined.Layers,
        expanded = expanded,
        onToggle = { expanded = !expanded },
        count = sorted.size,
        loadedEmpty = resources.isEmpty(),
        modifier = modifier,
    ) { index, shape ->
        val resource = sorted[index]
        ResourceCard(
            row = resource.toRow(),
            showNamespace = true,
            onClick = when {
                resource.health == HealthStatus.Missing -> ({ onCompare(resource) })
                resource.isApplication ->
                    ({ onOpenApplication(ArgoApplicationId(resource.namespace, resource.name)) })

                activeCluster != null -> ({ onOpenResource(resource) })
                else -> null
            },
            shape = shape,
            trailing = when {
                resource == comparing -> ({ AppLoadingIndicator(modifier = Modifier.size(24.dp)) })
                resource.sync != SyncStatus.Synced -> ({ CompareButton { onCompare(resource) } })

                else -> null
            },
        )
    }
}

@Composable
private fun CompareButton(onClick: () -> Unit) {
    TextButton(onClick = onClick, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.argocd_compare)) }
}

private val ManagedResource.isApplication: Boolean
    get() = group == "argoproj.io" && kind == "Application"

internal val ManagedResource.needsAttention: Boolean
    get() = sync == SyncStatus.OutOfSync ||
            (health != null && health != HealthStatus.Healthy && health != HealthStatus.Suspended)

internal fun ManagedResource.toRow(): ResourceRow = ResourceRow(
    id = "$group/$kind/$namespace/$name",
    name = name,
    namespace = namespace,
    status = health?.tone
        ?: if (sync == SyncStatus.OutOfSync) StatusTone.Warning else StatusTone.Completed,
    statusLabel = uiText(health?.name ?: sync.label),
    badge = if (requiresPruning) uiText(R.string.argocd_needs_pruning) else uiText(sync.label),
    details = listOf(RowDetail(kind)),
)

/** Past syncs, newest first, each with a way back to it. */
@Composable
internal fun ApplicationHistoryAccordion(
    history: List<ApplicationDeployment>,
    isAutoSynced: Boolean,
    enabled: Boolean,
    onRollback: (ApplicationDeployment) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    AccordionSection(
        title = stringResource(R.string.argocd_history),
        subtitle = when {
            history.isEmpty() -> stringResource(R.string.argocd_never_synced)
            isAutoSynced -> stringResource(R.string.argocd_automated_sync_rules_out_a)
            else -> pluralStringResource(R.plurals.common_deployments_count, history.size, history.size)
        },
        icon = AppIcons.Outlined.Schedule,
        expanded = expanded,
        onToggle = { expanded = !expanded },
        count = history.size,
        loadedEmpty = history.isEmpty(),
        modifier = modifier,
    ) { index, _ ->
        val deployment = history[index]
        SegmentedListItem(
            shapes = ListItemDefaults.segmentedShapes(index = index + 1, count = history.size + 1),
            colors = segmentedListItemColors(),
            supportingContent = {
                val origin = listOfNotNull(
                    deployment.deployedAtMillis
                        ?.let { DateUtils.getRelativeTimeSpanString(it).toString() },
                    deployment.startedBy,
                )
                Text(text = origin.joinToString(" \u00b7 "))
            },
            trailingContent = {
                // The newest one is what runs now.
                if (index == 0) {
                    Text(text = stringResource(R.string.argocd_current), style = MaterialTheme.typography.labelMedium)
                } else if (!isAutoSynced) {
                    TextButton(
                        onClick = { onRollback(deployment) },
                        enabled = enabled,
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(R.string.argocd_roll_back)) }
                }
            },
        ) {
            Text(
                text = shortRevisions(deployment.revisions),
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}
