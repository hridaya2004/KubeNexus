package dev.hridaya.kubenexus.presentation.explore.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.domain.explore.ApiResource
import dev.hridaya.kubenexus.presentation.common.components.IconTile
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun ApiResourceCard(
    resource: ApiResource,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Card(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            IconTile(
                icon = if (resource.isNamespaced) AppIcons.Outlined.Folder else AppIcons.Outlined.Layers,
                interactionSource = interactionSource,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildString {
                        append(resource.name)
                        if (resource.shortNames.isNotEmpty()) {
                            append(" (${resource.shortNames.joinToString(", ")})")
                        }
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${resource.groupVersion} · ${resource.kind}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ApiResourceCardPreview() {
    KubeNexusTheme {
        ApiResourceCard(
            resource = ApiResource(
                name = "pods",
                singularName = "pod",
                isNamespaced = true,
                kind = "Pod",
                verbs = listOf("get", "list", "watch", "create", "delete"),
                group = "",
                version = "v1",
                shortNames = listOf("po"),
            ),
            onClick = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
