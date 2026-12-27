package dev.hridaya.kubenexus.presentation.widget

import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.CircularProgressIndicator
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.components.CircleIconButton
import androidx.glance.appwidget.components.Scaffold
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dev.hridaya.kubenexus.MainActivity
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.clusters.Cluster
import dev.hridaya.kubenexus.domain.settings.ThemeSettings
import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.presentation.common.components.TileColors
import dev.hridaya.kubenexus.presentation.common.components.polygon
import dev.hridaya.kubenexus.presentation.common.components.solidColors
import dev.hridaya.kubenexus.presentation.main.ACTION_OPEN_CLUSTER
import dev.hridaya.kubenexus.presentation.main.EXTRA_CLUSTER_ID
import dev.hridaya.kubenexus.ui.theme.appColorScheme
import dev.hridaya.kubenexus.ui.theme.appStatusColors

/** A widget is sent to the launcher whole, so a long list has to end somewhere. */
private const val MAX_ROWS = 20

/** The app's colours for a widget, where the launcher picks between light and dark. */
internal class WidgetColors(context: Context, private val theme: ThemeSettings) {
    private val light = appColorScheme(context, isDark = false, theme.isAmoledDark, theme.isDynamicColor)
    private val dark = appColorScheme(context, isDark = true, theme.isAmoledDark, theme.isDynamicColor)

    fun of(pick: ColorScheme.() -> Color): ColorProvider = ColorProvider(day = light.pick(), night = dark.pick())

    fun of(tone: StatusTone, pick: TileColors.() -> Color): ColorProvider = ColorProvider(
        day = tone.solidColors(light, appStatusColors(light, isDark = false, theme.isDynamicColor)).pick(),
        night = tone.solidColors(dark, appStatusColors(dark, isDark = true, theme.isDynamicColor)).pick(),
    )
}

@Composable
internal fun rememberWidgetColors(theme: ThemeSettings): WidgetColors {
    val context = LocalContext.current
    return remember(theme) { WidgetColors(context, theme) }
}

/** When what a widget shows was read, for the button that reads it again. */
internal class WidgetRefresh(val refreshedAt: Long, val isRefreshing: Boolean)

internal val WidgetUiState<*>.refresh get() = WidgetRefresh(refreshedAt, isRefreshing)

internal class WidgetRow(
    val title: String,
    val detail: String,
    val tone: StatusTone,
    /** Shows a stop button on the row. */
    val onStop: Action? = null,
)

internal fun openApp(context: Context, action: String, clusterId: String? = null): Action = actionStartActivity(
    Intent(action)
        .setClass(context, MainActivity::class.java)
        .putExtra(EXTRA_CLUSTER_ID, clusterId)
        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
)

internal fun openCluster(context: Context, cluster: Cluster?): Action =
    openApp(context, ACTION_OPEN_CLUSTER, cluster?.id)

@Composable
internal fun WidgetScaffold(colors: WidgetColors, onClick: Action, content: @Composable () -> Unit) {
    Scaffold(
        backgroundColor = colors.of { surfaceContainer },
        modifier = GlanceModifier.clickable(onClick),
        content = content,
    )
}

/**
 * A number on the shape and colour of the worst of the [rows], what it counts, and the rows
 * themselves where there is room. A null [count] is one that is not known.
 */
@Composable
internal fun ListWidgetContent(
    theme: ThemeSettings,
    title: String,
    summary: String?,
    count: Int?,
    rows: List<WidgetRow>,
    onClick: Action,
    refresh: WidgetRefresh? = null,
    emptyTone: StatusTone = StatusTone.Healthy,
) {
    val colors = rememberWidgetColors(theme)
    val tone = if (count == null) StatusTone.Unknown else rows.minOfOrNull { it.tone } ?: emptyTone
    WidgetScaffold(colors, onClick) {
        val size = LocalSize.current
        when {
            size == SQUARE -> Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CountShape(count, tone, colors, label = listOfNotNull(title, summary).joinToString())
            }

            // A list takes the taps on it, also where it is empty.
            size == WIDE || rows.isEmpty() -> Box(
                GlanceModifier.fillMaxSize(),
                contentAlignment = Alignment.CenterStart,
            ) {
                WidgetHeader(title, summary, colors, refresh) { CountShape(count, tone, colors) }
            }

            else -> Column(GlanceModifier.fillMaxSize().padding(top = 12.dp)) {
                WidgetHeader(title, summary, colors, refresh) { CountShape(count, tone, colors) }
                LazyColumn(GlanceModifier.fillMaxSize().padding(top = 12.dp)) {
                    items(rows.take(MAX_ROWS)) { WidgetRowCard(it, colors, onClick) }
                }
            }
        }
    }
}

@Composable
internal fun WidgetHeader(
    title: String,
    summary: String?,
    colors: WidgetColors,
    refresh: WidgetRefresh?,
    leading: @Composable () -> Unit,
) {
    val context = LocalContext.current
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        leading()
        Column(GlanceModifier.defaultWeight().padding(horizontal = 12.dp)) {
            WidgetText(title, colors.of { onSurface }, 18.sp, FontWeight.Bold)
            if (summary != null) WidgetText(summary, colors.of { onSurface }, 14.sp)
            if (refresh != null) {
                val time = DateFormat.getTimeFormat(context).format(refresh.refreshedAt)
                WidgetText(
                    text = context.getString(R.string.common_refreshed_at, time),
                    color = colors.of { onSurfaceVariant },
                    size = 12.sp,
                )
            }
        }
        when {
            refresh == null -> Unit
            refresh.isRefreshing -> Box(GlanceModifier.size(48.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(GlanceModifier.size(24.dp), color = colors.of { primary })
            }

            else -> CircleIconButton(
                imageProvider = ImageProvider(R.drawable.ic_widget_refresh),
                contentDescription = context.getString(R.string.common_refresh),
                onClick = actionRunCallback<RefreshWidgetsAction>(),
                backgroundColor = colors.of { primaryContainer },
                contentColor = colors.of { onPrimaryContainer },
            )
        }
    }
}

/** [label] is for screen readers; null when the text beside it already says it. */
@Composable
internal fun CountShape(count: Int?, tone: StatusTone, colors: WidgetColors, label: String? = null) {
    Box(contentAlignment = Alignment.Center) {
        ToneShape(tone, colors, size = 60.dp, label = label)
        WidgetText(
            text = count?.toString() ?: "?",
            color = colors.of(tone) { content },
            size = if (count != null && count > 99) 16.sp else 24.sp,
            weight = FontWeight.Bold,
        )
    }
}

@Composable
private fun WidgetRowCard(row: WidgetRow, colors: WidgetColors, onClick: Action) {
    Box(GlanceModifier.padding(bottom = 4.dp)) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(colors.of { surfaceContainerHighest })
                .cornerRadius(16.dp)
                .clickable(onClick)
                .padding(horizontal = 12.dp, vertical = if (row.onStop == null) 12.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToneShape(row.tone, colors, size = 20.dp)
            Column(GlanceModifier.defaultWeight().padding(start = 12.dp)) {
                WidgetText(row.title, colors.of { onSurface }, 14.sp, FontWeight.Medium)
                WidgetText(row.detail, colors.of { onSurfaceVariant }, 12.sp)
            }
            if (row.onStop != null) {
                CircleIconButton(
                    imageProvider = ImageProvider(R.drawable.ic_widget_close),
                    contentDescription = LocalContext.current.getString(R.string.widget_stop_named, row.title),
                    onClick = row.onStop,
                    backgroundColor = null,
                    contentColor = colors.of { onSurfaceVariant },
                )
            }
        }
    }
}

@Composable
internal fun WidgetText(
    text: String,
    color: ColorProvider,
    size: TextUnit,
    weight: FontWeight = FontWeight.Normal,
) {
    Text(text, style = TextStyle(color = color, fontSize = size, fontWeight = weight), maxLines = 1)
}

@Composable
private fun ToneShape(tone: StatusTone, colors: WidgetColors, size: Dp, label: String? = null) {
    Image(
        provider = ImageProvider(remember(tone) { tone.polygon.toBitmap() }),
        contentDescription = label,
        colorFilter = ColorFilter.tint(colors.of(tone) { container }),
        modifier = GlanceModifier.size(size),
    )
}
