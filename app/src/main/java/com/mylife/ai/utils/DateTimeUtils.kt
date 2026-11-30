package com.mylife.ai.utils

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateTimeUtils {

    private val dateKeyFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val displayDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.getDefault())
    private val shortDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
    private val timeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("hh:mm a", Locale.US)

    fun todayDateKey(): String = LocalDate.now().format(dateKeyFormatter)

    fun dateKeyDaysAgo(days: Long): String =
        LocalDate.now().minusDays(days).format(dateKeyFormatter)

    fun formattedTodayDisplay(): String = LocalDate.now().format(displayDateFormatter)

    fun formatShortDate(epochMillis: Long): String = Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .format(shortDateFormatter)

    fun startOfTodayMillis(): Long = LocalDate.now()
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()

    fun endOfTodayMillis(): Long = LocalDate.now()
        .atTime(LocalTime.MAX)
        .atZone(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()

    fun endOfWeekMillis(): Long = LocalDate.now()
        .plusDays(7)
        .atTime(LocalTime.MAX)
        .atZone(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()

    fun todayTimeMillis(hour24: Int, minute: Int): Long = LocalDate.now()
        .atTime(hour24.coerceIn(0, 23), minute.coerceIn(0, 59))
        .atZone(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()

    fun convert12HourTo24Hour(hour12: Int, isPm: Boolean): Int {
        val h = hour12.coerceIn(1, 12)
        return when {
            !isPm && h == 12 -> 0
            !isPm -> h
            isPm && h == 12 -> 12
            else -> h + 12
        }
    }

    fun to12HourParts(hour24: Int): Pair<Int, Boolean> {
        val h = hour24.coerceIn(0, 23)
        return when {
            h == 0 -> 12 to false
            h in 1..11 -> h to false
            h == 12 -> 12 to true
            else -> (h - 12) to true
        }
    }

    fun greetingForHour(hourOfDay: Int = LocalTime.now().hour): String = when (hourOfDay) {
        in 4..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..20 -> "Good evening"
        else -> "Late night focus"
    }

    fun formatMinutes(totalMinutes: Int): String {
        val safeMinutes = totalMinutes.coerceAtLeast(0)
        val hours = safeMinutes / 60
        val minutes = safeMinutes % 60
        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "${minutes}m"
        }
    }

    fun formatDurationSeconds(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun formatMillisAsTime(epochMillis: Long): String {
        return Instant.ofEpochMilli(epochMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalTime()
            .format(timeFormatter)
    }
}
