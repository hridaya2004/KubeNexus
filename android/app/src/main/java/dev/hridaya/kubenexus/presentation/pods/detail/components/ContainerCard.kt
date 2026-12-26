package dev.hridaya.kubenexus.presentation.pods.detail.components

import androidx.annotation.StringRes
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.resources.ContainerDetail
import dev.hridaya.kubenexus.presentation.common.components.Fact
import dev.hridaya.kubenexus.presentation.common.components.FactGrid
import dev.hridaya.kubenexus.presentation.common.components.IconTile
import dev.hridaya.kubenexus.presentation.common.components.ImageName
import dev.hridaya.kubenexus.presentation.common.components.Tag
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import dev.hridaya.kubenexus.ui.theme.statusColors

/**
 * Kubernetes reports a finished init container as ready, and one still at work as not ready, so
 * readiness is only shown where it means something.
 */
internal fun ContainerDetail.badge(isInitContainer: Boolean): ContainerBadge? = when {
    state == "Terminated (exit 0)" -> ContainerBadge.Completed
    state.startsWith("Terminated") -> ContainerBadge.Failed
    isReady -> ContainerBadge.Ready
    isInitContainer -> null
    else -> ContainerBadge.NotReady
}

internal enum class ContainerBadge(@param:StringRes val label: Int) {
    Ready(R.string.common_ready),
    NotReady(R.string.pods_not_ready),
    Completed(R.string.pods_completed),
    Failed(R.string.common_failed),
}

@Composable
fun ContainerCard(
    container: ContainerDetail,
    onViewLogsClick: () -> Unit,
    onOpenTerminalClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    isInitContainer: Boolean = false,
    isOnline: Boolean = true,
) {
    val isAttachable =
        isOnline && container.state.equals("Running", ignoreCase = true)

    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconTile(icon = AppIcons.Outlined.Layers)
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = container.name, style = MaterialTheme.typography.titleMedium)
                    ImageName(
                        image = container.image,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (isInitContainer) {
                    Tag(
                        text = stringResource(R.string.pods_init),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                container.badge(isInitContainer)?.let { badge ->
                    val scheme = MaterialTheme.colorScheme
                    val (background, content) = when (badge) {
                        ContainerBadge.Ready -> statusColors.successContainer to statusColors.onSuccessContainer
                        ContainerBadge.Completed -> scheme.surfaceContainerHighest to scheme.onSurface
                        ContainerBadge.NotReady, ContainerBadge.Failed ->
                            scheme.errorContainer to scheme.onErrorContainer
                    }
                    Tag(text = stringResource(badge.label), containerColor = background, contentColor = content)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            FactGrid(
                facts = listOf(
                    Fact(stringResource(R.string.pods_state), container.state),
                    Fact(stringResource(R.string.pods_restarts), "${container.restartCount}"),
                ),
                minColumnWidth = 80.dp,
            )

            Spacer(modifier = Modifier.height(16.dp))
            ButtonGroup(
                overflowIndicator = {},
                modifier = Modifier.fillMaxWidth(),
            ) {
                customItem(
                    buttonGroupContent = {
                        val interactionSource = remember { MutableInteractionSource() }
                        FilledTonalButton(
                            onClick = onViewLogsClick,
                            interactionSource = interactionSource,
                            modifier = Modifier
                                .weight(1f)
                                .animateWidth(interactionSource),
                            shapes = ButtonDefaults.shapes(),
                        ) {
                            Icon(
                                imageVector = AppIcons.Outlined.Description,
                                contentDescription = null,
                                modifier = Modifier.size(ButtonDefaults.IconSize),
                            )
                            Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
                            Text(stringResource(R.string.common_logs))
                        }
                    },
                    menuContent = { state ->
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.common_logs)) },
                            onClick = {
                                state.dismiss()
                                onViewLogsClick()
                            },
                        )
                    },
                )
                customItem(
                    buttonGroupContent = {
                        val interactionSource = remember { MutableInteractionSource() }
                        FilledTonalButton(
                            onClick = onOpenTerminalClick,
                            enabled = isAttachable,
                            interactionSource = interactionSource,
                            modifier = Modifier
                                .weight(1f)
                                .animateWidth(interactionSource),
                            shapes = ButtonDefaults.shapes(),
                        ) {
                            Icon(
                                imageVector = AppIcons.Outlined.Terminal,
                                contentDescription = null,
                                modifier = Modifier.size(ButtonDefaults.IconSize),
                            )
                            Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
                            Text(stringResource(if (isAttachable) R.string.pods_terminal else R.string.pods_detached))
                        }
                    },
                    menuContent = { state ->
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.pods_terminal)) },
                            enabled = isAttachable,
                            onClick = {
                                state.dismiss()
                                onOpenTerminalClick()
                            },
                        )
                    },
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ContainerCardPreview() {
    KubeNexusTheme {
        ContainerCard(
            container = ContainerDetail(
                name = "nginx",
                image = "nginx:alpine",
                isReady = true,
                restartCount = 0,
                state = "Running",
            ),
            onViewLogsClick = {},
            onOpenTerminalClick = {},
            isInitContainer = false,
            isOnline = true,
        )
    }
}
