package dev.hridaya.kubenexus.presentation.pods.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.time.K8sTime
import dev.hridaya.kubenexus.domain.resources.PodDetails
import dev.hridaya.kubenexus.presentation.common.components.Fact
import dev.hridaya.kubenexus.presentation.common.components.FactGrid
import dev.hridaya.kubenexus.presentation.common.components.HeroCard
import dev.hridaya.kubenexus.presentation.common.components.StatusShape
import dev.hridaya.kubenexus.presentation.common.formatDateTime
import dev.hridaya.kubenexus.presentation.resources.kinds.label
import dev.hridaya.kubenexus.presentation.resources.kinds.tone

/** The pod's status, large, over where it runs. */
@Composable
internal fun PodStatusCard(details: PodDetails, modifier: Modifier = Modifier) {
    HeroCard(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.semantics(mergeDescendants = true) {},
        ) {
            StatusShape(
                tone = details.status.tone(allReady = details.containers.all { it.isReady }),
                label = null,
                size = 64.dp,
                prominent = true,
            )
            Column {
                Text(text = stringResource(R.string.pods_status), style = MaterialTheme.typography.labelLarge)
                Text(
                    text = details.status.label,
                    style = MaterialTheme.typography.headlineLargeEmphasized,
                )
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        FactGrid(
            facts = listOf(
                Fact(stringResource(R.string.pods_node), details.node ?: stringResource(R.string.pods_not_assigned)),
                Fact(
                    stringResource(R.string.pods_start_time),
                    K8sTime.parseTimestampMillis(details.startTime)?.let { formatDateTime(it) }
                        ?: stringResource(R.string.pods_pending),
                ),
                Fact(
                    stringResource(R.string.pods_pod_ip),
                    details.ip ?: stringResource(R.string.pods_pending),
                    isMonospace = true,
                ),
                Fact(
                    stringResource(R.string.pods_host_ip),
                    details.hostIp ?: stringResource(R.string.pods_pending),
                    isMonospace = true,
                ),
                Fact(stringResource(R.string.pods_restart_policy), details.restartPolicy ?: "Always"),
            ),
        )
    }
}
