package dev.hridaya.kubenexus.presentation.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.setWidgetPreviews
import androidx.glance.appwidget.updateAll
import dev.hridaya.kubenexus.domain.portforward.ObservePortForwardSessionsUseCase

/** Brings the widgets on the home screen up to date. */
class WidgetUpdater(
    private val context: Context,
    private val clusterPods: ClusterPodsSource,
    private val clusterUsage: ClusterUsageSource,
    private val argoCd: ArgoCdSource,
    private val observePortForwards: ObservePortForwardSessionsUseCase,
) {
    /** Has every widget read its server again. */
    suspend fun update() {
        // A widget that is still running only hears of the request, one that is not is started.
        listOf(clusterPods, clusterUsage, argoCd).forEach { it.request() }
        listOf(ClusterWidget(), UsageWidget(), ArgoCdWidget(), PortForwardWidget())
            .forEach { it.updateAll(context) }
    }

    /** Shows tunnels as they open and close, also while the app is in the background. Never returns. */
    suspend fun followPortForwards(): Nothing =
        observePortForwards().collect { PortForwardWidget().updateAll(context) }

    /**
     * Has the widget picker show the widgets in the current theme. Android refuses this when asked too
     * often, which leaves the previous previews.
     */
    suspend fun updatePreviews() {
        val manager = GlanceAppWidgetManager(context)
        val _ = manager.setWidgetPreviews<ClusterWidgetReceiver>()
        val _ = manager.setWidgetPreviews<UsageWidgetReceiver>()
        val _ = manager.setWidgetPreviews<ArgoCdWidgetReceiver>()
        val _ = manager.setWidgetPreviews<PortForwardWidgetReceiver>()
    }
}
