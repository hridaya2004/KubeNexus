package dev.hridaya.kubenexus.presentation.common

import java.text.DecimalFormat
import kotlin.math.roundToInt

private const val MILLICORES_PER_CORE = 1000
private const val KIB = 1024.0
private const val MIB = 1024 * KIB
private const val GIB = 1024 * MIB

internal fun formatCores(cores: Double): String =
    if (cores >= 1.0) {
        "${DecimalFormat("0.##").format(cores)} core"
    } else {
        "${(cores * MILLICORES_PER_CORE).roundToInt()}m"
    }

internal fun formatBytes(bytes: Long): String = when {
    bytes >= GIB -> "${DecimalFormat("0.#").format(bytes / GIB)} GiB"
    bytes >= MIB -> "${(bytes / MIB).roundToInt()} MiB"
    else -> "${(bytes / KIB).roundToInt()} KiB"
}
