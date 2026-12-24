package dev.hridaya.kubenexus.presentation.portforward

import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.common.uiText

/** Lowest port Android apps may usefully bind without root privileges. */
private const val MIN_LOCAL_PORT = 1024

private const val MAX_PORT = 65535

private const val LOCAL_PORT_OFFSET = 2000

/**
 * Suggested local port: remote plus [LOCAL_PORT_OFFSET], skipping any already taken local
 * ports. Null when no free port remains from there up to the maximum.
 */
fun defaultLocalPort(remotePort: Int, takenPorts: Set<Int> = emptySet()): Int? =
    (remotePort + LOCAL_PORT_OFFSET).coerceIn(MIN_LOCAL_PORT, MAX_PORT)
        .let { start -> (start..MAX_PORT).firstOrNull { it !in takenPorts } }

/**
 * Validates a local port text field. Returns null when acceptable, otherwise a
 * user-facing message. [takenLocalPorts] holds ports already forwarded anywhere on
 * this device; binding the same local port twice can never succeed.
 */
fun validateLocalPort(rawInput: String, takenLocalPorts: Set<Int>): UiText? {
    val text = rawInput.trim()
    if (text.isEmpty()) return uiText(R.string.portforward_enter_a_local_port)
    val port = text.toIntOrNull() ?: return uiText(R.string.portforward_port_must_be_a_whole)
    return when {
        port < MIN_LOCAL_PORT || port > MAX_PORT ->
            uiText(R.string.portforward_port_must_be_between_and, MIN_LOCAL_PORT, MAX_PORT)

        port in takenLocalPorts -> uiText(R.string.portforward_port_is_already_forwarded, port)

        else -> null
    }
}
