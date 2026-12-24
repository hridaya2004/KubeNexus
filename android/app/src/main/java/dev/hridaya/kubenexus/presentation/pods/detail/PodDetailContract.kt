package dev.hridaya.kubenexus.presentation.pods.detail

import androidx.annotation.StringRes
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.pods.PodMetricSample
import dev.hridaya.kubenexus.domain.resources.PodDetails
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState

enum class PodDetailTab(@param:StringRes val title: Int) {
    DESCRIBE(R.string.pods_describe),
    LOGS(R.string.common_logs),
    TERMINAL(R.string.pods_terminal),
}

/**
 * How much usage history the chart shows. metrics-server refreshes a pod's usage about every
 * 15 seconds, so no range is shorter than two of its samples.
 */
enum class MetricsRange(@param:StringRes val label: Int, val durationMs: Long) {
    SECONDS_30(R.string.pods_30s, 30_000L),
    MINUTES_1(R.string.pods_1_min, 60_000L),
    MINUTES_5(R.string.pods_5_min, 300_000L),
    ;

    /**
     * The samples within this range of the newest one, and never fewer than the newest two, so
     * a cluster whose metrics refresh more slowly than the range still charts its latest change.
     * Like the buffer, the window is measured in the cluster's time, not the device's, so a
     * device clock that disagrees with the cluster's cannot empty the chart.
     */
    fun window(samples: List<PodMetricSample>): List<PodMetricSample> {
        val sorted = samples.sortedBy { it.timestampMillis }
        val newest = sorted.lastOrNull()?.timestampMillis ?: return emptyList()
        val inRange = sorted.filter { it.timestampMillis >= newest - durationMs }
        return if (inRange.size >= 2) inRange else sorted.takeLast(2)
    }
}

data class PodDetailUiState(
    val podName: String = "",
    val namespace: String = "",
    val detail: DetailState<PodDetails> = DetailState(),
    val selectedTab: PodDetailTab = PodDetailTab.DESCRIBE,
    val selectedContainer: String? = null,
    val isTerminalActive: Boolean = false,
    /** Latest terminal status notice, e.g. "Session closed"; also shown in the terminal. */
    val terminalNotice: UiText? = null,
    val activeShellCommand: String = "/bin/sh",
    val showDeleteConfirmDialog: Boolean = false,
    val isDeletingPod: Boolean = false,
    val isOnline: Boolean = true,
    /** False once the cluster is known to be out of reach. */
    val isConnected: Boolean = true,
    val metricsSamples: List<PodMetricSample> = emptyList(),
    val metricsRange: MetricsRange = MetricsRange.MINUTES_5,
    val isLoadingMetrics: Boolean = true,
) {
    val podDetails: PodDetails? get() = detail.details

    val isContainerAttachable: Boolean
        get() {
            if (!isConnected) return false
            val currentContainer =
                (podDetails?.containers.orEmpty() + podDetails?.initContainers.orEmpty())
                    .find { it.name == selectedContainer }
            return currentContainer == null ||
                    currentContainer.state.equals(
                        "Running",
                        ignoreCase = true,
                    ) ||
                    currentContainer.ready
        }
}

sealed interface PodDetailUiAction {
    data object RefreshDescribe : PodDetailUiAction
    data class SelectTab(val tab: PodDetailTab) : PodDetailUiAction
    data class SelectContainer(val containerName: String) : PodDetailUiAction
    data class StartInteractiveTerminal(val shell: String? = null) : PodDetailUiAction
    data object StopInteractiveTerminal : PodDetailUiAction
    data class SelectMetricsRange(val range: MetricsRange) : PodDetailUiAction
    data object ClearTerminal : PodDetailUiAction

    data class ShowDeleteDialog(val show: Boolean) : PodDetailUiAction
    data object ConfirmDeletePod : PodDetailUiAction
}

sealed interface PodDetailUiEffect {
    data class ShowMessage(val message: UiText) : PodDetailUiEffect
    data object NavigateBack : PodDetailUiEffect
}
