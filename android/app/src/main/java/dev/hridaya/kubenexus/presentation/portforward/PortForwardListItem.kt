package dev.hridaya.kubenexus.presentation.portforward

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.portforward.ActivePortForwardSession
import dev.hridaya.kubenexus.domain.portforward.PortForwardSessionStatus
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.segmentedListItemColors
import dev.hridaya.kubenexus.ui.icons.AppIcons

/**
 * One tunnel as a segmented list row: a status icon, the local address (tap to copy) and
 * where it goes. A stopped row offers [onRestart].
 */
@Composable
internal fun PortForwardListItem(
    session: ActivePortForwardSession,
    onRestart: () -> Unit,
    shapes: ListItemShapes,
    modifier: Modifier = Modifier,
    overline: String? = null,
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val address = "127.0.0.1:${session.localPort}"
    val target = "${session.podName}:${session.podPort}"
    val failure = session.message

    SegmentedListItem(
        onClick = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(
                ClipData.newPlainText(resources.getString(R.string.portforward_port_forward), address),
            )
        },
        shapes = shapes,
        colors = segmentedListItemColors(MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = {
            when {
                failure != null -> Icon(
                    imageVector = AppIcons.Outlined.ErrorOutline,
                    contentDescription = stringResource(R.string.common_failed),
                    tint = MaterialTheme.colorScheme.error,
                )

                session.status == PortForwardSessionStatus.STARTING ->
                    AppLoadingIndicator(modifier = Modifier.size(24.dp))

                session.isStopped ->
                    Icon(AppIcons.Outlined.PowerSettingsNew, contentDescription = null)

                else -> Icon(
                    imageVector = AppIcons.Outlined.SettingsEthernet,
                    contentDescription = stringResource(R.string.common_open),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        },
        overlineContent = overline?.let {
            { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        },
        supportingContent = {
            Text(
                text = failure ?: when (session.status) {
                    PortForwardSessionStatus.STARTING -> stringResource(R.string.portforward_connecting_named, target)
                    PortForwardSessionStatus.READY -> target
                    PortForwardSessionStatus.ERROR -> stringResource(R.string.portforward_failed_named, target)
                    PortForwardSessionStatus.STOPPED -> stringResource(R.string.portforward_stopped_named, target)
                },
                color = if (failure != null) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                // Pod names are one long word, so cut their middle and keep the port.
                maxLines = if (failure != null) 2 else 1,
                overflow = if (failure != null) TextOverflow.Ellipsis else TextOverflow.MiddleEllipsis,
            )
        },
        trailingContent = if (session.isStopped) {
            {
                TextButton(onClick = onRestart, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(if (failure == null) R.string.common_undo else R.string.common_retry))
                }
            }
        } else {
            null
        },
    ) {
        Text(
            text = address,
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodyLargeEmphasized,
        )
    }
}
