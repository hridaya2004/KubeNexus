package dev.hridaya.kubenexus.presentation.common.components

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import dev.hridaya.kubenexus.ui.theme.statusColors

private val NAMES_OF_PROBLEMS =
    listOf("Fail", "Error", "Pressure", "Unavailable", "Unschedulable", "Degraded", "Stalled", "Disruption")

/**
 * Whether a condition is as it should be. Most should be True, but one named after a problem,
 * such as a Job's Failed or a Node's MemoryPressure, should be False. [type] may be spelled as
 * the page shows it: "Memory pressure".
 */
internal fun isConditionGood(type: String, status: String): Boolean {
    val isProblem = NAMES_OF_PROBLEMS.any { type.contains(it, ignoreCase = true) }
    val good = if (isProblem) "False" else "True"
    return status.equals(good, ignoreCase = true)
}

/** One Kubernetes status condition; the icon says whether it is as it should be. */
@Composable
fun ConditionRow(
    type: String,
    status: String,
    reason: String?,
    changedAtMillis: Long?,
    modifier: Modifier = Modifier,
) {
    val isGood = isConditionGood(type, status)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Icon(
            imageVector = if (isGood) AppIcons.Outlined.CheckCircle else AppIcons.Outlined.ErrorOutline,
            contentDescription = status,
            tint = if (isGood) statusColors.connected else MaterialTheme.colorScheme.error,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = type, style = MaterialTheme.typography.bodyLarge)
            if (!reason.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.common_reason_named, reason),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            changedAtMillis?.let {
                Text(
                    text = DateUtils.getRelativeTimeSpanString(it).toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ConditionRowPreview() {
    KubeNexusTheme {
        ConditionRow(
            type = "Ready",
            status = "False",
            reason = "PodCompleted",
            changedAtMillis = null,
        )
    }
}
