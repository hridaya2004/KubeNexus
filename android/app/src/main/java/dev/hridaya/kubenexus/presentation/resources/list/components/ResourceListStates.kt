package dev.hridaya.kubenexus.presentation.resources.list.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.resources.kinds.ServicesPresentation
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun ResourceListLoading(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        AppLoadingIndicator()
    }
}

/** Nothing cached for this namespace and the cluster answered with nothing either. */
@Composable
fun ResourceListEmpty(
    title: String,
    icon: ImageVector,
    selectedNamespaces: Set<String>,
    onShowAllNamespaces: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ListMessage(
        icon = icon,
        headline = "No $title",
        message = when (selectedNamespaces.size) {
            0 -> "No ${title.lowercase()} in this cluster."
            1 -> "No ${title.lowercase()} in namespace '${selectedNamespaces.first()}'."
            else -> "No ${title.lowercase()} in ${selectedNamespaces.size} namespaces."
        },
        modifier = modifier,
    ) {
        if (selectedNamespaces.isNotEmpty()) {
            OutlinedButton(onClick = onShowAllNamespaces, shapes = ButtonDefaults.shapes()) {
                Text("Show all namespaces")
            }
        }
    }
}

/** The search matched nothing among the rows on screen. */
@Composable
fun ResourceListNoMatch(
    title: String,
    searchQuery: String,
    onClearSearch: () -> Unit,
    modifier: Modifier = Modifier,
    onSearchAllNamespaces: (() -> Unit)? = null,
) {
    ListMessage(
        icon = Icons.Outlined.SearchOff,
        headline = "No Matching $title",
        message = "No ${title.lowercase()} match '$searchQuery'.",
        modifier = modifier,
    ) {
        OutlinedButton(onClick = onClearSearch, shapes = ButtonDefaults.shapes()) {
            Icon(
                imageVector = Icons.Outlined.Clear,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Clear Search")
        }
        if (onSearchAllNamespaces != null) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = onSearchAllNamespaces, shapes = ButtonDefaults.shapes()) {
                Text("Search all namespaces")
            }
        }
    }
}

/** The sync failed and nothing is cached to show instead. */
@Composable
fun ResourceListSyncError(
    title: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ListMessage(
        icon = Icons.Outlined.CloudOff,
        headline = "Couldn't Load $title",
        message = "Check that the cluster is reachable and try again.",
        modifier = modifier,
    ) {
        OutlinedButton(onClick = onRetry, shapes = ButtonDefaults.shapes()) {
            Text(text = "Retry", style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Some namespaces failed to refresh while the rest of the list is still shown. */
@Composable
fun ResourceListSyncIssue(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, end = 8.dp),
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 12.dp),
            )
            TextButton(
                onClick = onRetry,
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer),
            ) { Text("Retry") }
        }
    }
}

@Composable
private fun ListMessage(
    icon: ImageVector,
    headline: String,
    message: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = headline,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (action != null) {
                Spacer(modifier = Modifier.height(16.dp))
                action()
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ResourceListEmptyPreview() {
    KubeNexusTheme {
        ResourceListEmpty(
            title = ServicesPresentation.title,
            icon = ServicesPresentation.icon,
            selectedNamespaces = setOf("default"),
            onShowAllNamespaces = {},
        )
    }
}
