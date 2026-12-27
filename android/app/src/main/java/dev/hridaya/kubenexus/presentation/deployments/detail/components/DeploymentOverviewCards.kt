package dev.hridaya.kubenexus.presentation.deployments.detail.components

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.resources.DeploymentDetails
import dev.hridaya.kubenexus.presentation.common.components.Fact
import dev.hridaya.kubenexus.presentation.common.components.FactGrid
import dev.hridaya.kubenexus.presentation.common.components.HeroCard
import dev.hridaya.kubenexus.presentation.common.components.ImageName
import dev.hridaya.kubenexus.presentation.common.components.SegmentedColumn
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection
import dev.hridaya.kubenexus.presentation.common.components.StatusShape
import dev.hridaya.kubenexus.presentation.common.timeAgo
import dev.hridaya.kubenexus.presentation.resources.kinds.DeploymentHealth

/** How many replicas are ready, large, over the rollout's progress. */
@Composable
internal fun DeploymentStatusCard(
    deployment: DeploymentDetails,
    modifier: Modifier = Modifier,
) {
    val desired = deployment.desiredReplicas
    val ready = deployment.readyReplicas
    val health = DeploymentHealth.of(desired, ready, deployment.availableReplicas)
    val scheme = MaterialTheme.colorScheme

    HeroCard(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.semantics(mergeDescendants = true) {},
        ) {
            StatusShape(
                tone = health.tone,
                label = null,
                size = 64.dp,
                prominent = true,
            )
            Column {
                Text(
                    text = stringResource(health.label),
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = stringResource(R.string.deployments_ready, ready, desired),
                    style = MaterialTheme.typography.headlineLargeEmphasized,
                )
            }
        }
        val progress by animateFloatAsState(
            targetValue = if (desired > 0) ready.toFloat() / desired else 0f,
            animationSpec = WavyProgressIndicatorDefaults.ProgressAnimationSpec,
            label = "ready_replicas",
        )
        LinearWavyProgressIndicator(
            progress = { progress },
            trackColor = scheme.onPrimaryContainer.copy(alpha = 0.2f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
        )
        FactGrid(
            facts = listOf(
                Fact(stringResource(R.string.deployments_desired), "$desired"),
                Fact(stringResource(R.string.common_ready), "$ready"),
                Fact(stringResource(R.string.deployments_available), "${deployment.availableReplicas}"),
                Fact(stringResource(R.string.deployments_updated), "${deployment.updatedReplicas}"),
            ),
            minColumnWidth = 60.dp,
        )
        Text(
            text = timeAgo(deployment.creationTimestampMillis),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}

@Composable
internal fun DeploymentImagesCard(images: List<String>, modifier: Modifier = Modifier) {
    SegmentedListSection(title = stringResource(R.string.deployments_images), modifier = modifier) {
        SegmentedColumn(items = images) { image ->
            ImageName(image = image, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
