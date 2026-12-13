package com.example.domain.scheduler

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max

enum class DateGroupKey {
    TODAY,
    YESTERDAY,
    OLDER
}

data class DateGroupHeader(
    val key: DateGroupKey,
    val dayStartMs: Long,
    val formattedDate: String
)

object DurationFormatter {

    fun formatDurationMinutes(minutes: Long): String {
        val safe = max(1L, minutes)
        return when {
            safe % 1440L == 0L -> {
                val days = safe / 1440L
                if (days == 1L) "1 day" else "$days days"
            }
            safe % 60L == 0L -> {
                val hours = safe / 60L
                if (hours == 1L) "1 hr" else "$hours hr"
            }
            else -> "$safe min"
        }
    }

    fun formatCountdown(deleteAtMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val remainingMs = deleteAtMs - nowMs
        if (remainingMs <= 0L) return "Due"
        val totalSeconds = remainingMs / 1000L
        val days = totalSeconds / 86400L
        val hours = (totalSeconds % 86400L) / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return when {
            days > 0L -> "${days}d ${hours}h"
            hours > 0L -> "${hours}h ${minutes}m"
            minutes > 0L -> "${minutes}m ${seconds}s"
            else -> "${seconds}s"
        }
    }

    fun formatMegabytes(bytes: Long): String {
        val mb = bytes.coerceAtLeast(0L) / (1024.0 * 1024.0)
        return String.format(Locale.US, "%.1f", mb)
    }

    fun groupHeaderForTimestamp(
        timestampMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        locale: Locale = Locale.getDefault()
    ): DateGroupHeader {
        val itemDayStart = startOfDayMs(timestampMs)
        val todayStart = startOfDayMs(nowMs)
        val yesterdayStart = Calendar.getInstance().apply {
            timeInMillis = todayStart
            add(Calendar.DAY_OF_YEAR, -1)
        }.timeInMillis

        val key = when (itemDayStart) {
            todayStart -> DateGroupKey.TODAY
            yesterdayStart -> DateGroupKey.YESTERDAY
            else -> DateGroupKey.OLDER
        }
        val formatted = SimpleDateFormat("EEE, MMM d, yyyy", locale).format(Date(itemDayStart))
        return DateGroupHeader(key = key, dayStartMs = itemDayStart, formattedDate = formatted)
    }

    fun startOfDayMs(timestampMs: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = timestampMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
