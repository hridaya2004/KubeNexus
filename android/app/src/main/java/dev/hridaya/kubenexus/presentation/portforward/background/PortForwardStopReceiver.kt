package dev.hridaya.kubenexus.presentation.portforward.background

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.hridaya.kubenexus.domain.portforward.StopAllPortForwardsUseCase
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/** Closes every port forward when "Stop" is tapped on the notification. */
class PortForwardStopReceiver :
    BroadcastReceiver(),
    KoinComponent {

    private val stopAllPortForwards: StopAllPortForwardsUseCase by inject()

    override fun onReceive(context: Context, intent: Intent) = stopAllPortForwards()
}
