package dev.hridaya.kubenexus.presentation.common

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Returns a function that asks for ACCESS_LOCAL_NETWORK if any URL in the text it is given is on a
 * local network. [onAnswer] runs once the user has answered, or at once if there is nothing to ask,
 * and gets true only if they just allowed it.
 *
 * Connect whatever the answer: Android blocks only the subnets the phone itself is on, so a
 * private address behind a router or a VPN can often be reached without the permission.
 */
@Composable
fun rememberLocalNetworkPermissionRequest(
    onAnswer: (allowed: Boolean) -> Unit,
): suspend (String) -> Unit {
    val context = LocalContext.current
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), onAnswer)
    return { text ->
        if (context.needsLocalNetworkPermission(text)) {
            launcher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        } else {
            onAnswer(false)
        }
    }
}

/**
 * Whether a URL in [text] is on a local network and the app has not been allowed to reach those.
 * Android 17 then drops the connection silently, so it fails only by timing out.
 */
suspend fun Context.needsLocalNetworkPermission(
    text: String,
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN &&
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_LOCAL_NETWORK) !=
        PackageManager.PERMISSION_GRANTED &&
        withContext(ioDispatcher) { hasLocalUrl(text) }

private val URL_PATTERN = Regex("""\w+://[^\s"',}]+""")

/** Looks host names up in DNS, so it must not run on the main thread. */
internal fun hasLocalUrl(text: String): Boolean = URL_PATTERN.findAll(text)
    .mapNotNull { runCatching { URI(it.value).host }.getOrNull() }
    .any { host ->
        // Looking up a .local name already needs the permission.
        host.endsWith(".local", ignoreCase = true) ||
            runCatching { InetAddress.getAllByName(host) }.getOrNull().orEmpty()
                .any { it.isPrivate() }
    }

private fun InetAddress.isPrivate(): Boolean =
    isSiteLocalAddress || isLinkLocalAddress || isUniqueLocal()

private const val UNIQUE_LOCAL_MASK = 0xfe
private const val UNIQUE_LOCAL_PREFIX = 0xfc

/** In fc00::/7, the IPv6 private range, which [InetAddress.isSiteLocalAddress] leaves out. */
private fun InetAddress.isUniqueLocal(): Boolean =
    this is Inet6Address && (address[0].toInt() and UNIQUE_LOCAL_MASK) == UNIQUE_LOCAL_PREFIX
