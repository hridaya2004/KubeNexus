package dev.hridaya.kubenexus.presentation.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import dev.hridaya.kubenexus.R

/** Opens [url] in a browser, or says so if the device has nothing that can open it. */
fun Context.openUrl(url: String, messenger: AppMessenger) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        messenger.show(getString(R.string.common_no_app_on_this_device, url), long = true)
    }
}
