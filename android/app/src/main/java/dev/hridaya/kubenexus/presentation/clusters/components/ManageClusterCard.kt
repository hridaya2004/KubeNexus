package dev.hridaya.kubenexus.presentation.clusters.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.presentation.clusters.ClusterTestStatus
import dev.hridaya.kubenexus.presentation.clusters.serverAddress
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.SpoilerText
import dev.hridaya.kubenexus.presentation.common.components.Tag
import dev.hridaya.kubenexus.presentation.common.components.TileColors
import dev.hridaya.kubenexus.presentation.common.components.fading
import dev.hridaya.kubenexus.presentation.common.components.morphingShape
import dev.hridaya.kubenexus.presentation.common.formatDateTime
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import dev.hridaya.kubenexus.ui.theme.statusColors
import java.time.Instant

@Composable
fun ManageClusterCard(
    cluster: Cluster,
    onSelectActive: () -> Unit,
    onTestConnection: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    testStatus: ClusterTestStatus = ClusterTestStatus.IDLE,
) {
    val isActive = cluster.isActive
    val scheme = MaterialTheme.colorScheme
    val isExpired = cluster.accessExpiresAt?.isBefore(Instant.now()) == true
    val isFailing =
        testStatus == ClusterTestStatus.UNHEALTHY || cluster.areCredentialsUnavailable || isExpired
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) {
                scheme.primaryContainer
            } else {
                scheme.surfaceContainer
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ClusterIcon(
                    colors = when {
                        isFailing || cluster.shouldSkipTlsVerify ->
                            TileColors(scheme.errorContainer, scheme.onErrorContainer)

                        isActive -> TileColors(scheme.primary, scheme.onPrimary)
                        else -> TileColors(scheme.secondaryContainer, scheme.onSecondaryContainer)
                    },
                    size = 52.dp,
                    failing = isFailing,
                    insecure = cluster.shouldSkipTlsVerify,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = cluster.name,
                        style = if (isActive) {
                            MaterialTheme.typography.headlineSmallEmphasized
                        } else {
                            MaterialTheme.typography.titleMedium
                        },
                        maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis,
                    )
                    CompositionLocalProvider(
                        LocalContentColor provides
                            if (isActive) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                    ) {
                        ClusterDetails(cluster)
                    }
                }
                ClusterOverflowMenu(onEdit = onEdit, onDelete = onDelete)
            }

            if (cluster.areCredentialsUnavailable) {
                CredentialsWarning(stringResource(R.string.clusters_cant_read_saved_credentials_delete))
            } else if (isExpired) {
                CredentialsWarning(stringResource(R.string.clusters_access_expired))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusPills(
                    active = isActive,
                    insecure = cluster.shouldSkipTlsVerify,
                    testStatus = testStatus,
                    modifier = Modifier.weight(1f),
                )
                PrimaryAction(
                    active = isActive,
                    testStatus = testStatus,
                    onSelectActive = onSelectActive,
                    onTestConnection = onTestConnection,
                )
            }
        }
    }
}

@Composable
private fun ClusterDetails(cluster: Cluster) {
    val address = remember(cluster.serverUrl) { serverAddress(cluster.serverUrl) }
    DetailLine(stringResource(address.label)) {
        SpoilerText(
            text = address.host,
            hiddenDescription = stringResource(R.string.common_server_address_hidden),
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        )
    }
    address.port?.let { DetailLine(stringResource(R.string.common_port), it.toString()) }
    DetailLine(stringResource(R.string.clusters_context), cluster.contextName)
    cluster.accessExpiresAt?.let { expiresAt ->
        val date = remember(expiresAt) { formatDateTime(expiresAt.toEpochMilli()) }
        DetailLine(stringResource(R.string.clusters_access_until), date)
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    DetailLine(label) {
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DetailLine(label: String, value: @Composable () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.semantics(mergeDescendants = true) {},
    ) {
        Text(text = "$label:", style = MaterialTheme.typography.bodySmall)
        value()
    }
}

/**
 * A cluster's scalloped mark. [failing] turns it spiky and [insecure] swaps the cloud for an alert,
 * so trouble shows without color. [turn] rotates the shape in degrees, while the icon on it stays
 * upright.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ClusterIcon(
    colors: TileColors,
    size: Dp,
    failing: Boolean = false,
    insecure: Boolean = false,
    turn: () -> Float = { 0f },
) {
    val shape = morphingShape(if (failing) MaterialShapes.SoftBurst else MaterialShapes.Cookie9Sided)
    val shown = colors.fading()
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { rotationZ = turn() }
                .background(shown.container, shape),
        )
        Icon(
            imageVector = when {
                failing -> AppIcons.Outlined.CloudOff
                insecure -> AppIcons.Outlined.WarningAmber
                else -> AppIcons.Outlined.CloudQueue
            },
            contentDescription = null,
            tint = shown.content,
            modifier = Modifier.size(size * 0.55f),
        )
    }
}

@Composable
private fun ClusterOverflowMenu(onEdit: () -> Unit, onDelete: () -> Unit) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { isExpanded = true },
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(
                imageVector = AppIcons.Outlined.MoreVert,
                contentDescription = stringResource(R.string.clusters_more_options),
            )
        }
        ClusterActionsMenu(
            expanded = isExpanded,
            onDismiss = { isExpanded = false },
            onEdit = onEdit,
            onDelete = onDelete,
        )
    }
}

/**
 * Rename and Delete for one cluster, shown from its overflow button or a long press. [onInfo]
 * adds a Cluster information entry on top.
 */
@Composable
internal fun ClusterActionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onInfo: (() -> Unit)? = null,
) {
    val count = if (onInfo != null) 3 else 2
    val first = count - 2
    DropdownMenuPopup(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 1)) {
            if (onInfo != null) {
                DropdownMenuItem(
                    shape = MenuDefaults.itemShape(0, count).shape,
                    text = { Text(stringResource(R.string.clusters_info)) },
                    leadingIcon = { Icon(AppIcons.Outlined.Info, contentDescription = null) },
                    onClick = {
                        onDismiss()
                        onInfo()
                    },
                )
            }
            DropdownMenuItem(
                shape = MenuDefaults.itemShape(first, count).shape,
                text = { Text(stringResource(R.string.clusters_rename)) },
                leadingIcon = { Icon(AppIcons.Outlined.Edit, contentDescription = null) },
                onClick = {
                    onDismiss()
                    onEdit()
                },
            )
            DropdownMenuItem(
                shape = MenuDefaults.itemShape(first + 1, count).shape,
                text = { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                    Icon(
                        imageVector = AppIcons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
                onClick = {
                    onDismiss()
                    onDelete()
                },
            )
        }
    }
}

@Composable
private fun StatusPills(
    active: Boolean,
    insecure: Boolean,
    testStatus: ClusterTestStatus,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (active) {
            Tag(
                text = stringResource(R.string.clusters_active),
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        }
        if (insecure) {
            Tag(
                text = stringResource(R.string.clusters_insecure),
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
        when (testStatus) {
            ClusterTestStatus.HEALTHY -> Tag(
                text = stringResource(R.string.clusters_reachable),
                containerColor = statusColors.successContainer,
                contentColor = statusColors.onSuccessContainer,
            )

            ClusterTestStatus.UNHEALTHY -> Tag(
                text = stringResource(R.string.clusters_unreachable),
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            )

            ClusterTestStatus.IDLE, ClusterTestStatus.TESTING -> Unit
        }
    }
}

@Composable
private fun CredentialsWarning(text: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(12.dp)) {
            Icon(
                imageVector = AppIcons.Outlined.WarningAmber,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun PrimaryAction(
    active: Boolean,
    testStatus: ClusterTestStatus,
    onSelectActive: () -> Unit,
    onTestConnection: () -> Unit,
) {
    if (!active) {
        FilledTonalButton(onClick = onSelectActive, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.clusters_set_active))
        }
        return
    }

    val isTesting = testStatus == ClusterTestStatus.TESTING
    val onCard = MaterialTheme.colorScheme.onPrimaryContainer
    OutlinedButton(
        onClick = onTestConnection,
        enabled = !isTesting,
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = onCard,
            disabledContentColor = onCard,
        ),
        border = BorderStroke(1.dp, onCard),
    ) {
        if (isTesting) {
            AppLoadingIndicator(
                modifier = Modifier.size(ButtonDefaults.IconSize),
                color = LocalContentColor.current,
            )
            Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
        }
        Text(
            when (testStatus) {
                ClusterTestStatus.IDLE -> stringResource(R.string.clusters_test_connection)
                ClusterTestStatus.TESTING -> stringResource(R.string.clusters_testing)
                ClusterTestStatus.HEALTHY, ClusterTestStatus.UNHEALTHY -> stringResource(R.string.clusters_test_again)
            },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ManageClusterCardPreview() {
    KubeNexusTheme {
        Column(
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            ManageClusterCard(
                cluster = Cluster(
                    id = "1",
                    name = "production-cluster",
                    serverUrl = "https://k8s.example.com:6443",
                    contextName = "prod-context",
                    shouldSkipTlsVerify = true,
                    userName = "admin",
                    namespace = "default",
                    isActive = true,
                ),
                testStatus = ClusterTestStatus.HEALTHY,
                onSelectActive = {},
                onTestConnection = {},
                onEdit = {},
                onDelete = {},
            )
            ManageClusterCard(
                cluster = Cluster(
                    id = "2",
                    name = "staging",
                    serverUrl = "https://192.168.2.5:16443",
                    contextName = "staging",
                    areCredentialsUnavailable = true,
                ),
                onSelectActive = {},
                onTestConnection = {},
                onEdit = {},
                onDelete = {},
            )
        }
    }
}
