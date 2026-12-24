package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.util.JsonFormatter
import dev.hridaya.kubenexus.presentation.common.share.ClipboardHelper
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

/**
 * Metadata key/value row for Kubernetes labels and annotations.
 *
 * If [value] is structured JSON (an object or array), this component makes the value
 * collapsible:
 * - When collapsed: displays the key, a "JSON" badge, an animated toggle chevron,
 *   and a compact single-line preview.
 * - When expanded: displays the full, pretty-printed JSON inside a scrollable and
 *   selectable code block container with a one-tap copy button.
 *
 * For non-JSON values, standard monospace key and value rows are rendered.
 */
@Composable
fun MetadataKeyValueRow(
    key: String,
    value: String,
    modifier: Modifier = Modifier,
    initialExpanded: Boolean = false,
    keyFontFamily: FontFamily? = FontFamily.Monospace,
    collapsedLines: Int = COLLAPSED_LINES,
) {
    val formattedJson = remember(value) { JsonFormatter.formatIfJson(value) }

    if (formattedJson == null) {
        NonJsonMetadataRow(
            key = key,
            value = value,
            keyFontFamily = keyFontFamily,
            collapsedLines = collapsedLines,
            modifier = modifier,
        )
    } else {
        CollapsibleJsonMetadataRow(
            key = key,
            rawJson = value,
            formattedJson = formattedJson,
            initialExpanded = initialExpanded,
            modifier = modifier,
        )
    }
}

/** A plain value, cut to [COLLAPSED_LINES] lines with a toggle when it is longer than that. */
@Composable
private fun NonJsonMetadataRow(
    key: String,
    value: String,
    keyFontFamily: FontFamily?,
    collapsedLines: Int,
    modifier: Modifier = Modifier,
) {
    var isExpanded by rememberSaveable(key) { mutableStateOf(false) }
    var overflows by remember(value) { mutableStateOf(false) }
    val chevronRotation = animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "valueChevronRotation",
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .then(
                if (overflows) {
                    Modifier.clickable(role = Role.Button) { isExpanded = !isExpanded }
                } else {
                    Modifier
                },
            )
            // Inset from the rounded clip, which would otherwise cut the corners of the text.
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = key,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = keyFontFamily,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            if (overflows) {
                Icon(
                    imageVector = AppIcons.Filled.KeyboardArrowDown,
                    contentDescription = if (isExpanded) {
                        stringResource(R.string.common_collapse_named, key)
                    } else {
                        stringResource(R.string.common_expand_named, key)
                    },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = chevronRotation.value },
                )
            }
        }
        if (value.isNotEmpty()) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (isExpanded) Int.MAX_VALUE else collapsedLines,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!isExpanded) overflows = it.hasVisualOverflow },
                modifier = Modifier
                    .padding(start = 12.dp)
                    .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()),
            )
        }
    }
}

private const val COLLAPSED_LINES = 3

@Composable
private fun CollapsibleJsonMetadataRow(
    key: String,
    rawJson: String,
    formattedJson: String,
    initialExpanded: Boolean,
    modifier: Modifier = Modifier,
) {
    var isExpanded by rememberSaveable(key) { mutableStateOf(initialExpanded) }
    val chevronRotation = animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "jsonChevronRotation",
    )
    val context = LocalContext.current

    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable(
                    role = Role.Button,
                    onClick = { isExpanded = !isExpanded },
                )
                .padding(vertical = 2.dp),
        ) {
            Text(
                text = key,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Tag(
                text = "JSON",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                fontFamily = FontFamily.Monospace,
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = AppIcons.Filled.KeyboardArrowDown,
                contentDescription = if (isExpanded) {
                    stringResource(R.string.common_collapse_json, key)
                } else {
                    stringResource(R.string.common_expand_json, key)
                },
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = chevronRotation.value },
            )
        }

        if (!isExpanded) {
            Text(
                text = rawJson.replace("\n", " ").trim(),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = 12.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .clickable(role = Role.Button) { isExpanded = true },
            )
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                    fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
            exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) +
                    fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, top = 4.dp),
            ) {
                Column(
                    modifier = Modifier.padding(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = {
                                // Annotations such as last-applied-configuration can carry secrets.
                                ClipboardHelper.copy(context, key, formattedJson, sensitive = true)
                            },
                            shapes = IconButtonDefaults.shapes(),
                        ) {
                            Icon(
                                imageVector = AppIcons.Outlined.ContentCopy,
                                contentDescription = stringResource(R.string.common_copy_json, key),
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    SelectionContainer {
                        Text(
                            text = formattedJson,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MetadataKeyValueRowPlainPreview() {
    KubeNexusTheme {
        MetadataKeyValueRow(
            key = "app.kubernetes.io/name",
            value = "kubenexus-backend",
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun MetadataKeyValueRowJsonCollapsedPreview() {
    KubeNexusTheme {
        MetadataKeyValueRow(
            key = "kubectl.kubernetes.io/last-applied-configuration",
            value = """{"apiVersion":"apps/v1","kind":"Deployment","metadata":{"name":"nginx"}}""",
            modifier = Modifier.padding(16.dp),
            initialExpanded = false,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun MetadataKeyValueRowJsonExpandedPreview() {
    KubeNexusTheme {
        MetadataKeyValueRow(
            key = "kubectl.kubernetes.io/last-applied-configuration",
            value = """{"apiVersion":"apps/v1","kind":"Deployment","metadata":{"name":"nginx"}}""",
            modifier = Modifier.padding(16.dp),
            initialExpanded = true,
        )
    }
}
