package dev.hridaya.kubenexus.presentation.clusters

import androidx.annotation.StringRes
import dev.hridaya.kubenexus.R
import java.net.URI

private const val KUBERNETES_PORT = 6443
private const val HTTPS_PORT = 443
private val IPV4 = Regex("""\d+(\.\d+){3}""")

/** A cluster's server as its card shows it. [port] is null when it is the usual 6443. */
internal data class ServerAddress(val host: String, val port: Int?) {
    @get:StringRes
    val label: Int get() = if (IPV4.matches(host) || ':' in host) R.string.clusters_ip else R.string.clusters_host
}

internal fun serverAddress(serverUrl: String): ServerAddress {
    val uri = runCatching {
        URI(if ("://" in serverUrl) serverUrl else "https://$serverUrl")
    }.getOrNull()
    val host = uri?.host ?: return ServerAddress(serverUrl, port = null)
    val port = if (uri.port == -1) HTTPS_PORT else uri.port
    return ServerAddress(host.removeSurrounding("[", "]"), port.takeIf { it != KUBERNETES_PORT })
}
