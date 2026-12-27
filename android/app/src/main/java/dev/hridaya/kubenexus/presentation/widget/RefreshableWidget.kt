package dev.hridaya.kubenexus.presentation.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.provideContent
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.hridaya.kubenexus.domain.portforward.ObservePortForwardSessionsUseCase
import dev.hridaya.kubenexus.domain.portforward.StopPortForwardUseCase
import dev.hridaya.kubenexus.domain.settings.ObserveThemeSettingsUseCase
import dev.hridaya.kubenexus.domain.settings.ThemeSettings
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal val SQUARE = DpSize(100.dp, 60.dp)
internal val WIDE = DpSize(220.dp, 60.dp)
internal val LIST = DpSize(220.dp, 170.dp)

data class WidgetUiState<out T>(
    val theme: ThemeSettings,
    val content: T,
    val refreshedAt: Long = System.currentTimeMillis(),
    val isRefreshing: Boolean = false,
)

/** Reads what one kind of widget shows, however many of it are on the home screen. */
abstract class WidgetSource<T>(private val observeThemeSettings: ObserveThemeSettingsUseCase) {

    private val requests = MutableStateFlow(0)
    private val _state = MutableStateFlow<WidgetUiState<T>?>(null)

    /** Null until it was first read in this process. */
    val state: StateFlow<WidgetUiState<T>?> = _state.asStateFlow()

    protected abstract suspend fun read(): T

    /** Has the widgets that are running read again. */
    fun request() = requests.update { it + 1 }

    /** Reads now and on every [request]. Never returns. */
    suspend fun answerRequests(): Nothing = requests.collectLatest { refresh() }

    suspend fun refresh() {
        _state.update { it?.copy(isRefreshing = true) }
        val theme = observeThemeSettings().first()
        _state.value = WidgetUiState(theme, read())
    }
}

/** A widget that reads a server, with [sample] shown in the widget picker. */
abstract class RefreshableWidget<T>(private val sample: T) : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(SQUARE, WIDE, LIST))
    override val previewSizeMode = SizeMode.Responsive(setOf(LIST))

    protected abstract fun source(dependencies: WidgetEntryPoint): WidgetSource<T>

    @Composable
    protected abstract fun Content(state: WidgetUiState<T>)

    override suspend fun provideGlance(context: Context, id: GlanceId) = coroutineScope {
        val source = source(widgetDependencies(context))
        launch { source.answerRequests() }
        // Until there is something to show, the launcher keeps what the widget showed last.
        source.state.first { it != null }
        provideContent {
            val state by source.state.collectAsState()
            state?.let { Content(it) }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val theme = widgetDependencies(context).observeThemeSettings()().first()
        provideContent { Content(WidgetUiState(theme, sample)) }
    }
}

class RefreshWidgetsAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        widgetDependencies(context).updater().update()
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun updater(): WidgetUpdater
    fun clusterPods(): ClusterPodsSource
    fun clusterUsage(): ClusterUsageSource
    fun argoCd(): ArgoCdSource
    fun observeThemeSettings(): ObserveThemeSettingsUseCase
    fun observePortForwards(): ObservePortForwardSessionsUseCase
    fun stopPortForward(): StopPortForwardUseCase
}

internal fun widgetDependencies(context: Context): WidgetEntryPoint =
    EntryPointAccessors.fromApplication<WidgetEntryPoint>(context)
