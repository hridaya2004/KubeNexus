package dev.hridaya.kubenexus.presentation.portforward.background

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.hridaya.kubenexus.core.common.log.APP_LOG_TAG_PREFIX
import dev.hridaya.kubenexus.core.security.LogSanitizer
import dev.hridaya.kubenexus.domain.portforward.PortForwardKeepAlive
import javax.inject.Inject

/** Keeps the app alive with [PortForwardService], whose notification informs the user. */
class AndroidPortForwardKeepAlive @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val notificationManager: PortForwardNotificationManager,
) : PortForwardKeepAlive {

    override fun start() {
        runCatching {
            ContextCompat.startForegroundService(
                context,
                Intent(context, PortForwardService::class.java),
            )
        }.onFailure { cause ->
            // IllegalStateException / ForegroundServiceStartNotAllowedException: the tunnel
            // still works while the app is visible, it just will not survive backgrounding.
            Log.w(TAG, LogSanitizer.withStackTrace("Could not start the port-forward service", cause))
        }
    }

    override fun dismiss() = notificationManager.dismissNotification()

    private companion object {
        const val TAG = "$APP_LOG_TAG_PREFIX/PortForwardKeepAlive"
    }
}
