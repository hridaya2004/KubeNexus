package dev.hridaya.kubenexus.presentation.main

import android.content.Intent
import dev.hridaya.kubenexus.presentation.portforward.background.ACTION_SHOW_PORT_FORWARDS

internal const val ACTION_OPEN_CLUSTER = "dev.hridaya.kubenexus.action.OPEN_CLUSTER"
internal const val ACTION_OPEN_APP_LOGS = "dev.hridaya.kubenexus.action.OPEN_APP_LOGS"
internal const val ACTION_OPEN_ARGO_CD = "dev.hridaya.kubenexus.action.OPEN_ARGO_CD"
internal const val EXTRA_CLUSTER_ID = "cluster_id"

/** What the app was opened to do, by a notification, a shortcut or a widget. */
sealed interface LaunchRequest {
    data object PortForwards : LaunchRequest
    data object AppLogs : LaunchRequest
    data object ArgoCd : LaunchRequest
    data class Cluster(val id: String) : LaunchRequest
}

fun parseLaunchRequest(action: String?, clusterId: String?): LaunchRequest? =
    when (action) {
        ACTION_SHOW_PORT_FORWARDS -> LaunchRequest.PortForwards
        ACTION_OPEN_APP_LOGS -> LaunchRequest.AppLogs
        ACTION_OPEN_ARGO_CD -> LaunchRequest.ArgoCd
        ACTION_OPEN_CLUSTER -> clusterId?.let(LaunchRequest::Cluster)
        else -> null
    }

fun Intent.toLaunchRequest(): LaunchRequest? {
    // Reopening from Recents replays the intent the task began with.
    if (flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
    return parseLaunchRequest(action, getStringExtra(EXTRA_CLUSTER_ID))
}
