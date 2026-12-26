package dev.hridaya.kubenexus.presentation.resources.list.components

import android.text.format.DateUtils
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.StatusShape
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.presentation.common.components.Tag
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import dev.hridaya.kubenexus.presentation.resources.RowDetail
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

/** One list row of any resource kind. Without [onClick] it only shows. */
@Composable
fun ResourceCard(
    row: ResourceRow,
    showNamespace: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
    onLongClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onClick == null) {
                        Modifier
                    } else {
                        Modifier.combinedClickable(
                            onClick = onClick,
                            onLongClick = onLongClick,
                            onLongClickLabel = onLongClick?.let { stringResource(R.string.resources_show_actions) },
                        )
                    },
                )
                .padding(16.dp),
        ) {
            row.status?.let { tone ->
                StatusShape(tone = tone, label = row.statusLabel?.text())
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = row.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                )
                row.details.forEach { detail -> DetailLine(detail) }
                FooterLine(row = row, showNamespace = showNamespace)
            }
            trailing?.invoke()
        }
    }
}

/** Tags and age; they wrap instead of squeezing the name. */
@Composable
private fun FooterLine(row: ResourceRow, showNamespace: Boolean) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        row.badge?.let { badge ->
            Tag(
                text = badge.text(),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (showNamespace && row.namespace.isNotEmpty()) {
            Tag(
                text = row.namespace,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        row.createdAtMillis?.let { createdAt ->
            Text(
                text = DateUtils.getRelativeTimeSpanString(createdAt).toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DetailLine(detail: RowDetail) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        detail.label?.let { label ->
            Text(
                text = label.text(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = detail.text.text(),
            style = when {
                !detail.isMonospace -> MaterialTheme.typography.bodyMedium
                // Image names are long, and a line break inside a version is hard to read.
                detail.label == null -> MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                else -> MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
            },
            color = if (detail.label != null) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics {
                detail.spokenText?.let { contentDescription = it }
            },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ResourceCardPreview() {
    KubeNexusTheme {
        ResourceCard(
            row = ResourceRow(
                id = "default_web",
                name = "web-frontend",
                namespace = "default",
                status = StatusTone.Healthy,
                badge = uiText("ClusterIP"),
                details = listOf(
                    RowDetail("10.96.0.42", label = uiText("IP:"), isMonospace = true),
                    RowDetail("80:8080/TCP"),
                ),
                createdAtMillis = System.currentTimeMillis(),
            ),
            showNamespace = true,
            onClick = {},
        )
    }
}
