package dev.hridaya.kubenexus.presentation.common

import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.hridaya.kubenexus.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The date and time in the reader's own format and, unless told otherwise, time zone. */
fun formatDateTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .format(Instant.ofEpochMilli(millis).atZone(zone))

/** "3 minutes ago"; also "Just now" for the future, as a device's clock may be behind the cluster's. */
@Composable
fun timeAgo(millis: Long): String =
    if (System.currentTimeMillis() - millis < DateUtils.MINUTE_IN_MILLIS) {
        stringResource(R.string.common_just_now)
    } else {
        DateUtils.getRelativeTimeSpanString(millis).toString()
    }
