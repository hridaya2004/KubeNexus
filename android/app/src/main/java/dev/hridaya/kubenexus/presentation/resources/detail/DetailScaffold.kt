package dev.hridaya.kubenexus.presentation.resources.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.AnimatedPresence
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.RefreshIssue
import dev.hridaya.kubenexus.presentation.common.components.RefreshableBox
import dev.hridaya.kubenexus.presentation.common.components.collapsedAppBarScrollBehavior
import dev.hridaya.kubenexus.presentation.common.components.excludingBottom
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.appBarColors

/**
 * A screen about one object: its name in an app bar that folds away, above its [DetailContent].
 * [content] leaves its bottom inset free at its end, so it scrolls under the navigation bar.
 */
@Composable
fun <D : Any> DetailScaffold(
    name: String,
    namespace: String,
    state: DetailState<D>,
    onRefresh: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (details: D, bottomInset: Dp) -> Unit,
) {
    val scrollBehavior = collapsedAppBarScrollBehavior(
        TopAppBarDefaults.MediumFlexibleAppBarWithSubtitleExpandedHeight,
    )
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(text = name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis) },
                subtitle = { if (namespace.isNotBlank()) Text(text = namespace) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            imageVector = AppIcons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                        )
                    }
                },
                actions = actions,
                colors = appBarColors(),
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = floatingActionButton,
    ) { innerPadding ->
        DetailContent(
            state = state,
            onRefresh = onRefresh,
            modifier = Modifier
                .padding(innerPadding.excludingBottom())
                .consumeWindowInsets(innerPadding),
            appBarScrollConnection = scrollBehavior.nestedScrollConnection,
        ) { details ->
            content(details, innerPadding.calculateBottomPadding())
        }
    }
}

/**
 * [content] with pull to refresh, once the object has been read, below a notice while the last
 * refresh failed. Before that a spinner, or the reason it could not be read.
 */
@Composable
fun <D : Any> DetailContent(
    state: DetailState<D>,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    appBarScrollConnection: NestedScrollConnection? = null,
    content: @Composable (D) -> Unit,
) {
    RefreshableBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
        appBarScrollConnection = appBarScrollConnection,
    ) {
        val details = state.details
        when {
            details != null -> Column {
                AnimatedPresence(state.error) { reason ->
                    RefreshIssue(
                        message = stringResource(R.string.resources_couldnt_refresh_showing_the_last, reason),
                        onRetry = onRefresh,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                content(details)
            }

            state.isLoading -> Centered { AppLoadingIndicator() }

            else -> Centered {
                Text(
                    text = state.error.orEmpty(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                OutlinedButton(onClick = onRefresh, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.common_retry))
                }
            }
        }
    }
}

@Composable
private fun Centered(content: @Composable ColumnScope.() -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        modifier = Modifier
            .fillMaxSize()
            // Pull to refresh only reacts to scrollable content.
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        content = content,
    )
}
