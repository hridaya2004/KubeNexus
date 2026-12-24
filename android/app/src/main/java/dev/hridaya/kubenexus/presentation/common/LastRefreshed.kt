package dev.hridaya.kubenexus.presentation.common

import dev.hridaya.kubenexus.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

fun lastRefreshed(
    timestamp: Long?,
    now: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): UiText {
    if (timestamp == null || timestamp == 0L) return uiText(R.string.common_never_refreshed)
    val diffMs = now - timestamp
    val time = Instant.ofEpochMilli(timestamp).atZone(zone)
    return when {
        diffMs < 5_000 -> uiText(R.string.common_refreshed_just_now)
        diffMs < 60_000 -> uiText(R.string.common_refreshed_s_ago, diffMs / 1000)
        diffMs < 3600_000 -> uiText(R.string.common_refreshed_m_ago, diffMs / 60000)
        time.toLocalDate() == Instant.ofEpochMilli(now).atZone(zone).toLocalDate() ->
            uiText(
                R.string.common_refreshed_at,
                DateTimeFormatter.ofPattern("HH:mm:ss", Locale.getDefault()).format(time),
            )
        // Cached data can be days old; a bare time of day would read as today.
        else -> uiText(
            R.string.common_refreshed_on,
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).format(time),
        )
    }
}
