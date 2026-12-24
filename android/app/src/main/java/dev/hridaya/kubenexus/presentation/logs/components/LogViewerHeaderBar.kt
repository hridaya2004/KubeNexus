package dev.hridaya.kubenexus.presentation.logs.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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

@Composable
internal fun LogViewerHeaderBar(
    isStreaming: Boolean,
    visibleCount: Int,
    isConnected: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .background(TerminalHeaderBg)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        if (isStreaming) TerminalGreen else TerminalYellow,
                        shape = MaterialTheme.shapes.full,
                    ),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(if (isStreaming) R.string.logs_live_logs else R.string.logs_logs_caps),
                style = MaterialTheme.typography.bodySmallEmphasized.copy(
                    fontFamily = FontFamily.Monospace,
                ),
                color = TerminalText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isConnected) "($visibleCount)" else stringResource(R.string.logs_offline, visibleCount),
                maxLines = 1,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                ),
                color = TerminalGutter,
            )
        }
    }
}
