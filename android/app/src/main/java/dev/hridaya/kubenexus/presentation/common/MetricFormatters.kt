package dev.hridaya.kubenexus.presentation.common

import java.text.DecimalFormat
import kotlin.math.roundToInt

internal fun formatCores(cores: Double): String =
    if (cores >= 1.0) {
        "${DecimalFormat("0.##").format(cores)} core"
    } else {
        "${(cores * 1000).roundToInt()}m"
    }

internal fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024 * 1024 -> "${DecimalFormat("0.#").format(bytes / (1024.0 * 1024 * 1024))} GiB"
    bytes >= 1024L * 1024 -> "${(bytes / (1024.0 * 1024)).roundToInt()} MiB"
    else -> "${(bytes / 1024.0).roundToInt()} KiB"
}
