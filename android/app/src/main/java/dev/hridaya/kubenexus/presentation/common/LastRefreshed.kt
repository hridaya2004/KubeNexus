package dev.hridaya.kubenexus.presentation.common

import android.text.format.DateUtils
import dev.hridaya.kubenexus.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val JUST_NOW_MILLIS = 5 * DateUtils.SECOND_IN_MILLIS

fun lastRefreshed(
    timestamp: Long?,
    now: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): UiText {
    if (timestamp == null || timestamp == 0L) return uiText(R.string.common_never_refreshed)
    val diffMs = now - timestamp
    val time = Instant.ofEpochMilli(timestamp).atZone(zone)
    return when {
        diffMs < JUST_NOW_MILLIS -> uiText(R.string.common_refreshed_just_now)
        diffMs < DateUtils.MINUTE_IN_MILLIS ->
            uiText(R.string.common_refreshed_s_ago, diffMs / DateUtils.SECOND_IN_MILLIS)

        diffMs < DateUtils.HOUR_IN_MILLIS ->
            uiText(R.string.common_refreshed_m_ago, diffMs / DateUtils.MINUTE_IN_MILLIS)

        time.toLocalDate() == Instant.ofEpochMilli(now).atZone(zone).toLocalDate() ->
            uiText(
                R.string.common_refreshed_at,
                DateTimeFormatter.ofPattern("HH:mm:ss", Locale.getDefault()).format(time),
            )

        // Cached data can be days old; a bare time of day would read as today.
        else -> uiText(
            R.string.common_refreshed_on,
            formatDateTime(timestamp, zone),
        )
    }
}
