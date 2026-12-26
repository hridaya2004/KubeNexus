package dev.hridaya.kubenexus.presentation.pods.components.terminal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailUiState

@Composable
internal fun TerminalHeaderBar(
    uiState: PodDetailUiState,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .background(GhosttySurface)
            .padding(12.dp),
    ) {
        val dotColor = when {
            !uiState.isOnline -> GhosttyRed
            uiState.isTerminalActive -> GhosttyGreen
            else -> GhosttyGutter
        }
        val statusTitle = when {
            !uiState.isOnline -> stringResource(R.string.pods_offline_caps)
            uiState.isTerminalActive -> stringResource(R.string.pods_attached)
            else -> stringResource(R.string.pods_detached_caps)
        }
        val statusSubtitle = when {
            !uiState.isOnline -> stringResource(R.string.pods_disconnected)
            uiState.isTerminalActive -> {
                val container = uiState.selectedContainer ?: stringResource(R.string.pods_default_container)
                "(${uiState.activeShellCommand} · $container)"
            }

            else -> stringResource(R.string.pods_inactive)
        }

        Box(
            modifier = Modifier
                .size(8.dp)
                .background(dotColor, MaterialTheme.shapes.full),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = statusTitle,
            style = MaterialTheme.typography.bodySmallEmphasized.copy(
                fontFamily = FontFamily.Monospace,
            ),
            color = dotColor,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = statusSubtitle,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
            ),
            color = GhosttyGutter,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
