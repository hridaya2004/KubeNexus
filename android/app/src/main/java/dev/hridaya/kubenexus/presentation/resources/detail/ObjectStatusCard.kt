package dev.hridaya.kubenexus.presentation.resources.detail

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.domain.resources.ObjectStatus
import dev.hridaya.kubenexus.presentation.common.components.HeroCard
import dev.hridaya.kubenexus.presentation.common.components.StatusShape
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.common.timeAgo
import dev.hridaya.kubenexus.presentation.resources.kinds.detail
import dev.hridaya.kubenexus.presentation.resources.kinds.label
import dev.hridaya.kubenexus.presentation.resources.kinds.progress
import dev.hridaya.kubenexus.presentation.resources.kinds.tone
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

/** How the object is doing, large, over how far it has come where that can be counted. */
@Composable
internal fun ObjectStatusCard(
    status: ObjectStatus,
    createdAtMillis: Long?,
    modifier: Modifier = Modifier,
) {
    HeroCard(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.semantics(mergeDescendants = true) {},
        ) {
            StatusShape(
                tone = status.tone,
                label = null,
                size = 64.dp,
                prominent = true,
            )
            Column {
                Text(
                    text = status.label.text(),
                    style = MaterialTheme.typography.labelLarge,
                )
                status.detail?.let { detail ->
                    Text(
                        text = detail.text.text(),
                        style = MaterialTheme.typography.headlineLargeEmphasized,
                        fontFamily = FontFamily.Monospace.takeIf { detail.isMonospace },
                    )
                }
            }
        }
        status.progress?.let { target ->
            val progress by animateFloatAsState(
                targetValue = target,
                animationSpec = WavyProgressIndicatorDefaults.ProgressAnimationSpec,
                label = "status_progress",
            )
            LinearWavyProgressIndicator(
                progress = { progress },
                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp),
            )
        }
        createdAtMillis?.let { createdAt ->
            Text(
                text = timeAgo(createdAt),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ObjectStatusCardPreview() {
    KubeNexusTheme {
        ObjectStatusCard(ObjectStatus.Replicas(ready = 1, desired = 3), System.currentTimeMillis())
    }
}
