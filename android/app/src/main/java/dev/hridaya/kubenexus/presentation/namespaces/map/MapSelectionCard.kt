package dev.hridaya.kubenexus.presentation.namespaces.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.IconTile
import dev.hridaya.kubenexus.presentation.common.components.StatusShape
import dev.hridaya.kubenexus.presentation.common.components.Tag
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.ui.icons.AppIcons

/** What is known about the selected object without asking the cluster again. */
@Composable
internal fun MapSelectionCard(
    node: MapNode,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val row = node.row
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconTile(node.presentation.icon)
                Column(
                    Modifier
                        .weight(1f)
                        .semantics(mergeDescendants = true) {
                            heading()
                            liveRegion = LiveRegionMode.Polite
                        },
                ) {
                    Text(
                        text = node.presentation.singularTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = row.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onClose, shapes = IconButtonDefaults.shapes()) {
                    Icon(
                        AppIcons.Outlined.Close,
                        contentDescription = stringResource(R.string.namespaces_clear_selection),
                    )
                }
            }
            row.status?.let { tone ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatusShape(tone = tone, label = null, size = 24.dp)
                    Text(row.statusLabel?.text().orEmpty(), style = MaterialTheme.typography.titleSmall)
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.badge?.let { MapFact(it.text()) }
                row.details.forEach { detail ->
                    MapFact(
                        text = listOfNotNull(detail.label?.text(), detail.text.text()).joinToString(" "),
                        monospace = detail.isMonospace,
                    )
                }
                node.containers.forEach { MapFact(stringResource(R.string.namespaces_container_named, it)) }
            }
            Button(
                onClick = onOpen,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.align(Alignment.End),
            ) { Text(stringResource(R.string.common_open)) }
        }
    }
}

@Composable
private fun MapFact(text: String, monospace: Boolean = false) = Tag(
    text = text,
    containerColor = MaterialTheme.colorScheme.secondaryContainer,
    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    fontFamily = if (monospace) FontFamily.Monospace else null,
)
