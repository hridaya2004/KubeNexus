package dev.hridaya.kubenexus.presentation.pods.components.terminal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.ui.icons.AppIcons

@Composable
internal fun TerminalDetachedPlaceholder(
    isOnline: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp),
        ) {
            Icon(
                imageVector = AppIcons.Outlined.Terminal,
                contentDescription = null,
                tint = GhosttyGutter,
                modifier = Modifier.size(40.dp),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.pods_terminal_detached),
                style = MaterialTheme.typography.labelMediumEmphasized.copy(
                    fontFamily = FontFamily.Monospace,
                ),
                color = GhosttyText,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isOnline) {
                    stringResource(R.string.pods_tap_play_to_attach)
                } else {
                    stringResource(R.string.pods_youre_offline)
                },
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                ),
                color = GhosttyGutter,
                textAlign = TextAlign.Center,
            )
        }
    }
}
