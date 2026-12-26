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

/** One Kubernetes status condition; the icon says whether it holds. */
@Composable
fun ConditionRow(
    type: String,
    status: String,
    reason: String?,
    changedAtMillis: Long?,
    modifier: Modifier = Modifier,
) {
    val isTrue = status.equals("True", ignoreCase = true)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Icon(
            imageVector = if (isTrue) AppIcons.Outlined.CheckCircle else AppIcons.Outlined.ErrorOutline,
            contentDescription = status,
            tint = if (isTrue) statusColors.connected else MaterialTheme.colorScheme.error,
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
