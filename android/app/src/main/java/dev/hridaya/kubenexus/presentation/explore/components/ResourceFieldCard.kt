package dev.hridaya.kubenexus.presentation.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.explore.ResourceField
import dev.hridaya.kubenexus.presentation.common.components.ExplainDescriptionText
import dev.hridaya.kubenexus.presentation.common.components.Tag
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

/** One field as `kubectl explain` lists it. */
@Composable
fun ResourceFieldCard(
    field: ResourceField,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = field.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Tag(
                    text = "<${field.type}>",
                    containerColor = if (field.isObject) colors.tertiaryContainer else colors.secondaryContainer,
                    contentColor = if (field.isObject) colors.onTertiaryContainer else colors.onSecondaryContainer,
                    fontFamily = FontFamily.Monospace,
                    maxLines = Int.MAX_VALUE,
                )
                if (field.isRequired) {
                    Tag(
                        text = stringResource(R.string.common_required),
                        containerColor = colors.errorContainer,
                        contentColor = colors.onErrorContainer,
                    )
                }
            }
            if (field.description.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                ExplainDescriptionText(text = field.description)
            }
        }
    }
}

/** Object types are capitalised (`PodSpec`, `[]Container`), plain ones are not (`string`). */
private val ResourceField.isObject: Boolean
    get() = type.substringAfterLast(']').firstOrNull()?.isUpperCase() == true

@Preview(showBackground = true)
@Composable
private fun ResourceFieldCardPreview() {
    KubeNexusTheme {
        ResourceFieldCard(
            field = ResourceField(
                name = "spec",
                type = "PodSpec",
                description = "Specification of the desired behavior of the pod.",
                isRequired = true,
            ),
            modifier = Modifier.padding(16.dp),
        )
    }
}
