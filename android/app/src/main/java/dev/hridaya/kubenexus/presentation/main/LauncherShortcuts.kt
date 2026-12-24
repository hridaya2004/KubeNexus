package dev.hridaya.kubenexus.presentation.main

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import dev.hridaya.kubenexus.MainActivity
import dev.hridaya.kubenexus.R

private const val MAX_CLUSTER_SHORTCUTS = 3
internal const val APP_LOGS_SHORTCUT = "app-logs"

internal fun clusterShortcut(clusterId: String) = "cluster-$clusterId"

/**
 * The shortcuts behind a long press on the app icon. Set from code so the debug build's
 * shortcuts open the debug build. Cluster names show in the launcher.
 */
fun publishLauncherShortcuts(context: Context, clusters: List<Pair<String, String>>) {
    fun shortcut(id: String, label: String, intent: Intent) =
        ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(label)
            .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
            .setIntent(intent.setClass(context, MainActivity::class.java))
            .build()

    val shortcuts = clusters.take(MAX_CLUSTER_SHORTCUTS).map { (id, name) ->
        shortcut(clusterShortcut(id), name, Intent(ACTION_OPEN_CLUSTER).putExtra(EXTRA_CLUSTER_ID, id))
    } + shortcut(APP_LOGS_SHORTCUT, context.getString(R.string.main_app_logs), Intent(ACTION_OPEN_APP_LOGS))
    ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
}
