package dev.hridaya.kubenexus.presentation.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.glance.GlanceId
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.portforward.ActivePortForwardSession
import dev.hridaya.kubenexus.domain.portforward.ObservePortForwardSessionsUseCase
import dev.hridaya.kubenexus.domain.portforward.PortForwardSessionStatus
import dev.hridaya.kubenexus.domain.portforward.StopPortForwardUseCase
import dev.hridaya.kubenexus.domain.settings.ObserveThemeSettingsUseCase
import dev.hridaya.kubenexus.domain.settings.ThemeSettings
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.presentation.portforward.background.ACTION_SHOW_PORT_FORWARDS
import kotlinx.coroutines.flow.first
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

private val HANDLE_ID = ActionParameters.Key<String>("handle_id")

/** The open tunnels. They live in this process, so it shows them as they are instead of refreshing. */
class PortForwardWidget :
    GlanceAppWidget(),
    KoinComponent {

    override val sizeMode = SizeMode.Responsive(setOf(SQUARE, WIDE, LIST))
    override val previewSizeMode = SizeMode.Responsive(setOf(LIST))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val themeSettings = get<ObserveThemeSettingsUseCase>()()
        val portForwards = get<ObservePortForwardSessionsUseCase>()()
        val firstTheme = themeSettings.first()
        provideContent {
            val theme by remember { themeSettings }.collectAsState(firstTheme)
            val sessions by portForwards.collectAsState()
            PortForwardWidgetContent(theme, sessions.filter { it.isActive })
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val theme = get<ObserveThemeSettingsUseCase>()().first()
        val sessions = listOf("web" to 8080, "grafana" to 3000).map { (service, port) ->
            ActivePortForwardSession(
                handleId = service,
                namespace = "shop",
                serviceName = service,
                podName = service,
                localPort = port,
                remotePort = 80,
                status = PortForwardSessionStatus.READY,
            )
        }
        provideContent { PortForwardWidgetContent(theme, sessions) }
    }
}

@Composable
private fun PortForwardWidgetContent(theme: ThemeSettings, sessions: List<ActivePortForwardSession>) {
    val context = LocalContext.current
    ListWidgetContent(
        theme = theme,
        title = context.getString(R.string.portforward_port_forwards),
        summary = if (sessions.isEmpty()) {
            context.getString(R.string.portforward_nothing_forwarded)
        } else {
            context.resources.getQuantityString(
                R.plurals.portforward_tunnels_open_count,
                sessions.size,
                sessions.size.toString(),
            )
        },
        count = sessions.size,
        rows = sessions.map { session ->
            WidgetRow(
                title = "127.0.0.1:${session.localPort}",
                detail = "\u2192 ${session.serviceName}:${session.remotePort} · ${session.namespace}",
                tone = when (session.status) {
                    PortForwardSessionStatus.READY -> StatusTone.Healthy
                    PortForwardSessionStatus.STARTING -> StatusTone.Pending
                    else -> StatusTone.Warning
                },
                onStop = actionRunCallback<StopPortForwardAction>(actionParametersOf(HANDLE_ID to session.handleId)),
            )
        },
        onClick = openApp(context, ACTION_SHOW_PORT_FORWARDS),
        emptyTone = StatusTone.Unknown,
    )
}

class PortForwardWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = PortForwardWidget()
}

class StopPortForwardAction :
    ActionCallback,
    KoinComponent {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val handleId = parameters[HANDLE_ID] ?: return
        val _ = get<StopPortForwardUseCase>()(handleId)
        // The tunnel may be long gone with the process that held it.
        PortForwardWidget().update(context, glanceId)
    }
}
