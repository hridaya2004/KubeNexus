package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
private fun namespaceFilterDescription(selected: Set<String>): String {
    val first = selected.minOrNull()
    return when {
        first == null -> stringResource(R.string.common_namespace_filter_all_namespaces)
        selected.size == 1 -> stringResource(R.string.common_namespace_filter_named, first)
        else -> stringResource(R.string.common_namespace_filter_and_more, first, selected.size - 1)
    }
}

/**
 * Opens the namespace picker. The badge counts the selected namespaces, and the button takes the
 * primary container colour while a filter is active. An empty [selected] means every namespace.
 */
@Composable
fun NamespaceFilterButton(
    selected: Set<String>,
    onOpenPicker: () -> Unit,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val description = namespaceFilterDescription(selected)
    val isActive = selected.isNotEmpty()

    FilledTonalIconButton(
        onClick = onOpenPicker,
        shapes = IconButtonDefaults.shapes(
            shape = IconButtonDefaults.mediumRoundShape,
            pressedShape = IconButtonDefaults.mediumPressedShape,
        ),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = if (isActive) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
            contentColor = if (isActive) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            },
        ),
        modifier = modifier
            .size(IconButtonDefaults.mediumContainerSize())
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick(label = resources.getString(R.string.common_change_namespaces)) {
                    onOpenPicker()
                    true
                }
            },
    ) {
        BadgedBox(
            modifier = iconModifier,
            badge = {
                if (isActive) {
                    Badge(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) { Text(selected.size.toString()) }
                }
            },
        ) {
            Icon(
                imageVector = AppIcons.Outlined.Folder,
                contentDescription = null,
                modifier = Modifier.size(IconButtonDefaults.mediumIconSize),
            )
        }
    }
}

/** [NamespaceFilterButton] as an app bar action. */
@Composable
internal fun NamespaceFilterAction(selected: Set<String>, onOpenPicker: () -> Unit) {
    ButtonTooltip(stringResource(R.string.common_change_namespaces), isInAppBar = true) {
        IconButton(onClick = onOpenPicker, shapes = IconButtonDefaults.shapes()) {
            BadgedBox(
                badge = {
                    if (selected.isNotEmpty()) {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.clearAndSetSemantics {},
                        ) { Text(selected.size.toString()) }
                    }
                },
            ) {
                Icon(
                    imageVector = AppIcons.Outlined.Folder,
                    contentDescription = namespaceFilterDescription(selected),
                )
            }
        }
    }
}

/**
 * "All", then the selected and pinned namespaces in alphabetical order, so a chip keeps its place
 * when it is selected. Tapping a namespace adds it to or removes it from the selection, and "All"
 * clears the selection. Nothing is drawn while there is nothing selected or pinned.
 */
@Composable
fun NamespaceChipRow(
    selected: Set<String>,
    pinned: Set<String>,
    onToggleNamespace: (String) -> Unit,
    onClearSelection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (selected.isEmpty() && pinned.isEmpty()) return
    val chips = remember(selected, pinned) { (selected + pinned).sorted() }
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        item(key = ALL_CHIP_KEY, contentType = "all") {
            Box(Modifier.itemMotion()) {
                NamespaceChip(
                    label = stringResource(R.string.common_all),
                    isSelected = selected.isEmpty(),
                    onClick = onClearSelection,
                )
            }
        }
        items(chips, key = { it }, contentType = { "namespace" }) { namespace ->
            Box(Modifier.itemMotion()) {
                NamespaceChip(
                    label = namespace,
                    isSelected = namespace in selected,
                    onClick = { onToggleNamespace(namespace) },
                )
            }
        }
    }
}

/** Namespace names are DNS labels, so no real namespace can collide with this key. */
private const val ALL_CHIP_KEY = "_all"

@Composable
private fun NamespaceChip(label: String, isSelected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = isSelected,
        onClick = onClick,
        label = { Text(label) },
        shapes = FilterChipDefaults.shapes(),
        leadingIcon = if (isSelected) {
            {
                Icon(
                    imageVector = AppIcons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
            }
        } else {
            null
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            labelColor = MaterialTheme.colorScheme.onSurface,
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    )
}

@Preview(showBackground = true)
@Composable
private fun NamespaceFilterControlsPreview() {
    KubeNexusTheme {
        NamespaceFilterButton(selected = setOf("argocd", "monitoring"), onOpenPicker = {})
        NamespaceChipRow(
            selected = setOf("argocd"),
            pinned = setOf("argocd", "default"),
            onToggleNamespace = {},
            onClearSelection = {},
        )
    }
}
