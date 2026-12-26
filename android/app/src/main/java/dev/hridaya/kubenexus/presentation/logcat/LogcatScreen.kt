package dev.hridaya.kubenexus.presentation.logcat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.domain.logcat.LogLevel
import dev.hridaya.kubenexus.domain.logcat.LogcatEntry
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.LogUploadConfirmDialog
import dev.hridaya.kubenexus.presentation.common.share.LogExporter
import dev.hridaya.kubenexus.presentation.logcat.components.LogcatEmptyState
import dev.hridaya.kubenexus.presentation.logcat.components.LogcatLogList
import dev.hridaya.kubenexus.presentation.logcat.components.LogcatScrollToLatestButton
import dev.hridaya.kubenexus.presentation.logcat.components.LogcatTopBar
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

@Composable
fun LogcatRoute(
    viewModel: LogcatViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val messenger = LocalAppMessenger.current

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is LogcatUiEffect.ShowMessage -> messenger.show(effect.message)

                is LogcatUiEffect.ShareText -> {
                    // As a file: thousands of lines in EXTRA_TEXT can exceed the binder
                    // transaction limit and crash the share.
                    LogExporter.shareAsFile(
                        context,
                        messenger,
                        effect.text,
                        "kubenexus-logcat.log",
                    )
                }

                is LogcatUiEffect.CopyToClipboard -> {
                    LogExporter.copyToClipboard(
                        context,
                        messenger,
                        effect.text,
                        effect.label.resolve(resources),
                    )
                }
            }
        }
    }

    LogcatScreen(
        uiState = uiState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )
}

@Composable
fun LogcatScreen(
    uiState: LogcatUiState,
    onAction: (LogcatUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var shouldWrapLines by rememberSaveable { mutableStateOf(false) }

    // Scroll-aware bottom detection
    val isAtBottom by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visibleItems = layoutInfo.visibleItemsInfo
            if (visibleItems.isEmpty()) {
                true
            } else {
                val lastVisibleItem = visibleItems.last()
                lastVisibleItem.index >= layoutInfo.totalItemsCount - 1
            }
        }
    }

    var isAutoScrollEnabled by rememberSaveable { mutableStateOf(true) }

    // Decided when a scroll ends: scrolled away from the bottom pauses following, scrolled
    // back to it resumes. Checking when a scroll starts pulled the user back on the next line.
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .drop(1)
            .filter { inProgress -> !inProgress }
            .collect { isAutoScrollEnabled = isAtBottom }
    }

    // Keyed on the newest entry rather than the count: once the rolling buffer is full the
    // count stops changing while new lines keep arriving.
    LaunchedEffect(uiState.filteredLogs.lastOrNull()?.id) {
        if (isAutoScrollEnabled && uiState.filteredLogs.isNotEmpty()) {
            listState.scrollToItem(uiState.filteredLogs.size - 1)
        }
    }

    uiState.pendingUpload?.let { text ->
        LogUploadConfirmDialog(
            provider = uiState.pasteProvider,
            onDismiss = { onAction(LogcatUiAction.DismissUpload) },
            onConfirm = { onAction(LogcatUiAction.ConfirmUpload) },
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            LogcatTopBar(
                uiState = uiState,
                wrapLines = shouldWrapLines,
                onToggleWrapLines = { shouldWrapLines = !shouldWrapLines },
                onAction = onAction,
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                ),
            ) {
                if (uiState.isLoading && uiState.logs.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppLoadingIndicator()
                    }
                } else if (uiState.filteredLogs.isEmpty()) {
                    LogcatEmptyState(
                        isFilterActive = uiState.searchQuery.isNotEmpty() || uiState.selectedLogLevel != null,
                    )
                } else {
                    LogcatLogList(
                        listState = listState,
                        logs = uiState.filteredLogs,
                        searchQuery = uiState.searchQuery,
                        wrapLines = shouldWrapLines,
                        onCopyEntry = { entry ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAction(LogcatUiAction.CopyLogEntry(entry))
                        },
                    )
                }
            }

            // Floating Down Arrow Button to scroll to latest logs
            LogcatScrollToLatestButton(
                isVisible = !isAtBottom && uiState.filteredLogs.isNotEmpty(),
                onClick = {
                    isAutoScrollEnabled = true
                    scope.launch {
                        if (uiState.filteredLogs.isNotEmpty()) {
                            listState.animateScrollToItem(uiState.filteredLogs.size - 1)
                        }
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 18.dp),
            )
        }
    }
}

@PreviewScreenSizes
@Composable
private fun LogcatScreenPreview() {
    KubeNexusTheme {
        LogcatScreen(
            uiState = LogcatUiState(
                logs = listOf(
                    LogcatEntry(
                        id = 1L,
                        timestamp = "16:42:05.123",
                        pid = "1234",
                        tid = "5678",
                        level = LogLevel.INFO,
                        tag = "KubeNexusNative",
                        message = "Connected to Kubernetes API at https://10.0.0.1:6443",
                        raw = "08-19 16:42:05.123  1234  5678 I KubeNexusNative: Connected to Kubernetes API",
                    ),
                    LogcatEntry(
                        id = 2L,
                        timestamp = "16:42:05.150",
                        pid = "1234",
                        tid = "5678",
                        level = LogLevel.DEBUG,
                        tag = "GhosttyBridge",
                        message = "VT stream parser initialized with DEC mode 2027",
                        raw = "08-19 16:42:05.150  1234  5678 D GhosttyBridge: " +
                            "VT stream parser initialized with DEC mode 2027",
                    ),
                ),
                filteredLogs = listOf(
                    LogcatEntry(
                        id = 1L,
                        timestamp = "16:42:05.123",
                        pid = "1234",
                        tid = "5678",
                        level = LogLevel.INFO,
                        tag = "KubeNexusNative",
                        message = "Connected to Kubernetes API at https://10.0.0.1:6443",
                        raw = "08-19 16:42:05.123  1234  5678 I KubeNexusNative: Connected to Kubernetes API",
                    ),
                ),
                isLoading = false,
            ),
            onAction = {},
            onNavigateBack = {},
        )
    }
}
