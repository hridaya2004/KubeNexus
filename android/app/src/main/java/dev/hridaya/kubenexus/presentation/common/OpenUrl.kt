package dev.hridaya.kubenexus.presentation.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/** Opens [url] in a browser, or says so if the device has nothing that can open it. */
fun Context.openUrl(url: String, messenger: AppMessenger) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        messenger.show("No app on this device can open $url", long = true)
    }
}
