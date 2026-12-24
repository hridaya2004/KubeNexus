package dev.hridaya.kubenexus.core.common.util

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

object TimeFormatter {
    fun formatIsoToLocal(isoTimestamp: String?): String {
        if (isoTimestamp.isNullOrBlank()) return "N/A"
        return try {
            val instant = Instant.parse(isoTimestamp)
            val formatter = DateTimeFormatter
                .ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                .withZone(ZoneId.systemDefault())
            formatter.format(instant)
        } catch (_: Exception) {
            try {
                val zonedDateTime = ZonedDateTime.parse(isoTimestamp)
                val formatter = DateTimeFormatter
                    .ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                    .withZone(ZoneId.systemDefault())
                formatter.format(zonedDateTime)
            } catch (_: Exception) {
                isoTimestamp
            }
        }
    }
}
