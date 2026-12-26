package dev.hridaya.kubenexus.presentation.logs.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.components.LogUploadConfirmDialog
import dev.hridaya.kubenexus.presentation.common.share.LogExporter
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.logs.LogReader
import dev.hridaya.kubenexus.presentation.logs.LogsUiAction
import dev.hridaya.kubenexus.presentation.logs.LogsUiState
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Shows [logs] with a toolbar to fetch, stream, search and export them as [title]. */
@Composable
internal fun LogViewer(logs: LogReader, title: String, modifier: Modifier = Modifier) {
    val state by logs.state.collectAsStateWithLifecycle()
    LogViewerContent(state = state, title = title, onAction = logs::onAction, modifier = modifier)
}

@Composable
private fun LogViewerContent(
    state: LogsUiState,
    title: String,
    onAction: (LogsUiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val display = rememberSaveable(saver = LogDisplay.Saver) { LogDisplay() }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    // What is being confirmed, frozen so that later lines are not sent unseen.
    var pendingUpload by remember { mutableStateOf<LogsUiAction.Upload?>(null) }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val messenger = LocalAppMessenger.current

    var appliedQuery by remember { mutableStateOf(searchQuery) }
    LaunchedEffect(searchQuery) {
        if (searchQuery.isNotBlank()) delay(SEARCH_DEBOUNCE_MS)
        appliedQuery = searchQuery
    }
    val lines = state.lines
    val matches by produceState<List<Int>?>(null, lines, appliedQuery) {
        value = if (appliedQuery.isBlank()) {
            null
        } else {
            withContext(Dispatchers.Default) {
                lines.indices.filter { lines[it].contains(appliedQuery, ignoreCase = true) }
            }
        }
    }
    val rows = LogRows(state, matches)
    val tail = rememberTailFollower(state, rows)

    pendingUpload?.let { upload ->
        LogUploadConfirmDialog(
            provider = upload.provider,
            onDismiss = { pendingUpload = null },
            onConfirm = {
                pendingUpload = null
                onAction(upload)
            },
        )
    }

    Surface(
        color = TerminalBg,
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxSize()
            // Someone watching a live stream is not touching the screen.
            .then(if (state.isStreaming) Modifier.keepScreenOn() else Modifier)
            .border(1.dp, TerminalBorder, MaterialTheme.shapes.large)
            .clip(MaterialTheme.shapes.large),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LogViewerHeaderBar(
                isStreaming = state.isStreaming,
                visibleCount = rows.lineCount,
                isConnected = state.isConnected,
            )

            if (display.showsSearch) {
                LogSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                if (rows.size == 0) {
                    Text(
                        text = when {
                            state.isStreaming -> stringResource(R.string.logs_waiting_for_container_logs)
                            state.isLoading -> stringResource(R.string.logs_loading_logs)
                            else -> stringResource(R.string.logs_no_log_output_available)
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                        ),
                        color = TerminalGutter,
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    LogLinesList(
                        rows = rows,
                        wrapLines = display.shouldWrapLines,
                        highlightQuery = appliedQuery,
                        listState = tail.listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = TOOLBAR_CLEARANCE),
                    )
                }

                LogToolbar(
                    state = state,
                    display = display,
                    onAction = onAction,
                    onExport = { target ->
                        if (lines.isEmpty()) {
                            messenger.show(resources.getString(R.string.common_no_logs_to_export))
                            return@LogToolbar
                        }
                        scope.launch {
                            val text = withContext(Dispatchers.Default) { lines.joinToString("\n") }
                            when (target) {
                                LogExport.COPY ->
                                    LogExporter.copyToClipboard(
                                        context,
                                        messenger,
                                        text,
                                        resources.getString(R.string.logs_pod_logs),
                                    )

                                LogExport.FILE ->
                                    LogExporter.shareAsFile(context, messenger, text, "$title.log")

                                LogExport.LINK ->
                                    pendingUpload = LogsUiAction.Upload(state.pasteProvider, text)
                            }
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp),
                )

                // Down arrow button to jump straight to latest log line
                ScrollToBottomFab(
                    visible = (!tail.isAtBottom || !tail.isFollowing) && rows.size > 0,
                    onClick = {
                        tail.isFollowing = true
                        scope.launch { tail.listState.animateScrollToItem(rows.size - 1) }
                    },
                )
            }
        }
    }
}

/** A list that can stay at its newest row while rows are added. */
@Stable
private class TailFollower(val listState: LazyListState, isFollowing: Boolean = true) {
    var isFollowing by mutableStateOf(isFollowing)

    // Content-aware bottom detection
    val isAtBottom by derivedStateOf {
        val layoutInfo = listState.layoutInfo
        val lastVisibleItem = layoutInfo.visibleItemsInfo.lastOrNull()
        lastVisibleItem == null || lastVisibleItem.index >= layoutInfo.totalItemsCount - 1
    }
}

@Composable
private fun rememberTailFollower(state: LogsUiState, rows: LogRows): TailFollower {
    val listState = rememberLazyListState()
    val tail = rememberSaveable(
        saver = Saver(save = { it.isFollowing }, restore = { TailFollower(listState, it) }),
    ) { TailFollower(listState) }

    // Decided when a scroll ends: scrolled away from the bottom pauses following, scrolled
    // back to it resumes. Checking when a scroll starts pulled the user back on the next line.
    LaunchedEffect(tail) {
        snapshotFlow { listState.isScrollInProgress }
            .drop(1)
            .filter { inProgress -> !inProgress }
            .collect { tail.isFollowing = tail.isAtBottom }
    }

    // Re-enable auto-scroll and jump to latest when streaming starts or logs are freshly fetched
    var previousLines by remember { mutableStateOf(state.lines) }
    var wasStreaming by remember { mutableStateOf(state.isStreaming) }
    LaunchedEffect(state.lines, state.isStreaming) {
        val shouldResume = resumesFollowing(
            wasStreaming = wasStreaming,
            isStreaming = state.isStreaming,
            logsChanged = previousLines !== state.lines,
        )
        previousLines = state.lines
        wasStreaming = state.isStreaming
        if (shouldResume) {
            tail.isFollowing = true
            if (rows.size > 0) listState.scrollToItem(rows.size - 1)
        }
    }

    // Follow the tail when new rows arrive while auto-scroll is enabled. The newest line's
    // number is part of the key because the count stops changing at the line cap.
    LaunchedEffect(rows.size, rows.numberAt(rows.lineCount - 1), tail.isFollowing) {
        if (tail.isFollowing && rows.size > 0) listState.scrollToItem(rows.size - 1)
    }
    return tail
}

/** Following resumes when a stream starts or the logs are replaced, never on a streamed line. */
internal fun resumesFollowing(
    wasStreaming: Boolean,
    isStreaming: Boolean,
    logsChanged: Boolean,
): Boolean =
    if (isStreaming) !wasStreaming else logsChanged && !wasStreaming

@Composable
private fun BoxScope.ScrollToBottomFab(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
            scaleIn(MaterialTheme.motionScheme.fastSpatialSpec()),
        exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
            scaleOut(MaterialTheme.motionScheme.fastSpatialSpec()),
        modifier = modifier
            .align(Alignment.BottomEnd)
            .padding(end = 12.dp, bottom = TOOLBAR_CLEARANCE),
    ) {
        SmallFloatingActionButton(
            onClick = onClick,
            containerColor = TerminalFabBg,
            contentColor = TerminalText,
            shape = MaterialTheme.shapes.full,
        ) {
            Icon(
                imageVector = AppIcons.Outlined.ArrowDownward,
                contentDescription = stringResource(R.string.logs_go_to_latest_log),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LogViewerPreview() {
    KubeNexusTheme {
        LogViewerContent(
            state = LogsUiState(
                lines = listOf(
                    "2026-08-19T10:00:00.123456Z [info] Starting server on port 8080",
                    "2026-08-19T10:00:01.234567Z [debug] Loaded configuration module",
                    "2026-08-19T10:00:02.345678Z [info] Ready to accept incoming connections",
                ),
                notices = listOf(uiText("Log stream ended")),
            ),
            title = "nginx-app",
            onAction = {},
        )
    }
}

private const val SEARCH_DEBOUNCE_MS = 150L
private val TOOLBAR_CLEARANCE = 80.dp
