package dev.hridaya.kubenexus.presentation.resources.list.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.resources.kinds.ServicesPresentation
import dev.hridaya.kubenexus.ui.icons.AppIcons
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

/** The cluster answered with nothing for this namespace. */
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
        headline = stringResource(R.string.resources_no_named, title),
        message = when (selectedNamespaces.size) {
            0 -> null
            1 -> stringResource(R.string.resources_in_named, selectedNamespaces.first())
            else -> stringResource(R.string.resources_in_namespaces, selectedNamespaces.size)
        },
        modifier = modifier,
    ) {
        if (selectedNamespaces.isNotEmpty()) {
            OutlinedButton(onClick = onShowAllNamespaces, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.common_show_all_namespaces))
            }
        }
    }
}

/** The search matched nothing among the rows on screen. */
@Composable
fun ResourceListNoMatch(
    title: String,
    onClearSearch: () -> Unit,
    modifier: Modifier = Modifier,
    onSearchAllNamespaces: (() -> Unit)? = null,
) {
    ListMessage(
        icon = AppIcons.Outlined.SearchOff,
        headline = stringResource(R.string.resources_no_matching_named, title),
        modifier = modifier,
    ) {
        OutlinedButton(onClick = onClearSearch, shapes = ButtonDefaults.shapes()) {
            Icon(
                imageVector = AppIcons.Outlined.Clear,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.resources_clear_search))
        }
        if (onSearchAllNamespaces != null) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = onSearchAllNamespaces, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.resources_search_all_namespaces))
            }
        }
    }
}

/** The sync failed and there is nothing already listed to show instead. */
@Composable
fun ResourceListSyncError(
    title: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ListMessage(
        icon = AppIcons.Outlined.CloudOff,
        headline = stringResource(R.string.resources_couldnt_load_named, title),
        message = stringResource(R.string.resources_check_that_the_cluster_is),
        modifier = modifier,
    ) {
        OutlinedButton(onClick = onRetry, shapes = ButtonDefaults.shapes()) {
            Text(text = stringResource(R.string.common_retry), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ListMessage(
    icon: ImageVector,
    headline: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            // Pull to refresh only reacts to scrollable content.
            .verticalScroll(rememberScrollState())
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
            if (message != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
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
