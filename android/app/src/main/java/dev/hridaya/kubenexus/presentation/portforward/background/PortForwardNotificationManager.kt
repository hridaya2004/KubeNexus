package dev.hridaya.kubenexus.presentation.portforward.background

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.portforward.ActivePortForwardSession
import dev.hridaya.kubenexus.domain.portforward.PortForwardSessionStatus
import javax.inject.Inject
import javax.inject.Singleton

internal const val ACTION_SHOW_PORT_FORWARDS = "dev.hridaya.kubenexus.action.SHOW_PORT_FORWARDS"

/**
 * Manages the ongoing system notification that reflects all active Kubernetes
 * port-forwarding sessions, ensuring visibility and user control even when
 * the application transitions into the background.
 */
@Singleton
class PortForwardNotificationManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val notificationManager = NotificationManagerCompat.from(context)

    init {
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.portforward_port_forwarding),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.portforward_shows_active_kubernetes_port_forwarding)
            setShowBadge(true)
        }
        val sysManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        sysManager?.createNotificationChannel(channel)
    }

    /**
     * Builds the [Notification] representing current active port forwards.
     */
    fun buildNotification(activeSessions: List<ActivePortForwardSession>): Notification {
        val launchIntent =
            context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                action = ACTION_SHOW_PORT_FORWARDS
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            } ?: Intent()

        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = PendingIntent.getBroadcast(
            context,
            1,
            Intent(context, PortForwardStopReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            // Status bar icons are drawn as alpha masks; the full-color launcher icon
            // rendered as a solid blob.
            .setSmallIcon(R.drawable.ic_stat_port_forward)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(contentIntent)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)

        val single = activeSessions.singleOrNull()
        if (single != null) {
            builder.showSession(single, stopIntent)
        } else {
            builder.showSummary(activeSessions, stopIntent)
        }
        return builder.build()
    }

    private fun NotificationCompat.Builder.showSession(
        session: ActivePortForwardSession,
        stopIntent: PendingIntent,
    ) {
        setContentTitle(context.getString(R.string.portforward_forwarding_127_0_0, session.localPort.toString()))
        setContentText(session.routeLabel())
        setSubText(session.namespace)
        if (session.status == PortForwardSessionStatus.READY) {
            val openIntent = PendingIntent.getActivity(
                context,
                OPEN_IN_BROWSER_REQUEST_CODE,
                Intent(Intent.ACTION_VIEW, "http://127.0.0.1:${session.localPort}".toUri()),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            addAction(
                android.R.drawable.ic_menu_view,
                context.getString(R.string.portforward_open_in_browser),
                openIntent,
            )
        }
        addAction(
            android.R.drawable.ic_menu_close_clear_cancel,
            context.getString(R.string.portforward_stop),
            stopIntent,
        )
    }

    /** For several sessions, or for none while the first one starts. */
    private fun NotificationCompat.Builder.showSummary(
        sessions: List<ActivePortForwardSession>,
        stopIntent: PendingIntent,
    ) {
        if (sessions.isEmpty()) {
            setContentTitle(context.getString(R.string.portforward_port_forwarding))
            setContentText(context.getString(R.string.portforward_starting))
        } else {
            setContentTitle(
                context.resources.getQuantityString(
                    R.plurals.portforward_forwarding_ports,
                    sessions.size,
                    sessions.size,
                ),
            )
            setContentText(sessions.joinToString { "127.0.0.1:${it.localPort}" })
        }
        val inbox = NotificationCompat.InboxStyle()
        sessions.forEach { inbox.addLine("${it.localPort}  ${it.routeLabel()}") }
        setStyle(inbox)
        addAction(
            android.R.drawable.ic_menu_close_clear_cancel,
            context.getString(R.string.portforward_stop_all),
            stopIntent,
        )
    }

    /** "→ web:3000", with the tunnel's state when it is not simply up. */
    private fun ActivePortForwardSession.routeLabel(): String {
        val route = "\u2192 $serviceName:$remotePort"
        return when (status) {
            PortForwardSessionStatus.STARTING -> context.getString(R.string.portforward_connecting, route)
            PortForwardSessionStatus.ERROR -> context.getString(R.string.portforward_reconnecting, route)
            else -> route
        }
    }

    /**
     * Updates the notification with current active sessions, or dismisses it
     * if no active forwards remain.
     */
    fun updateNotification(activeSessions: List<ActivePortForwardSession>) {
        if (!notificationManager.areNotificationsEnabled()) return

        if (activeSessions.isEmpty()) {
            notificationManager.cancel(NOTIFICATION_ID)
            return
        }

        val notification = buildNotification(activeSessions)
        try {
            notificationManager.notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Notification permission denied by user
        }
    }

    fun dismissNotification() {
        notificationManager.cancel(NOTIFICATION_ID)
    }

    /**
     * Explains why tunnels closed on their own: Android 15+ gives dataSync foreground
     * services 6 hours in every 24, and the budget resets once the app is opened again.
     */
    fun showTimeLimitReached() {
        if (!notificationManager.areNotificationsEnabled()) return
        val launchIntent =
            context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent()
        val contentIntent = PendingIntent.getActivity(
            context,
            2,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = context.getString(R.string.portforward_android_limits_background_port_forwarding)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_port_forward)
            .setContentTitle(context.getString(R.string.portforward_port_forwarding_stopped))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            notificationManager.notify(TIME_LIMIT_NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Notification permission denied by user
        }
    }

    companion object {
        const val CHANNEL_ID = "kubenexus_port_forward"
        const val NOTIFICATION_ID = 42001
        const val TIME_LIMIT_NOTIFICATION_ID = 42002
        private const val OPEN_IN_BROWSER_REQUEST_CODE = 3
    }
}
