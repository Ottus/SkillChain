package com.example.skillchain.util

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.*

object DateUtils {
    fun formatTimeAgo(timestamp: Long): String {
        val now = Instant.now()
        val past = Instant.ofEpochMilli(timestamp)
        
        val seconds = ChronoUnit.SECONDS.between(past, now)
        val minutes = ChronoUnit.MINUTES.between(past, now)
        val hours = ChronoUnit.HOURS.between(past, now)
        val days = ChronoUnit.DAYS.between(past, now)

        return when {
            seconds < 60 -> "Just now"
            minutes < 60 -> "$minutes ${if (minutes == 1L) "minute" else "minutes"} ago"
            hours < 24 -> "$hours ${if (hours == 1L) "hour" else "hours"} ago"
            days < 7 -> "$days ${if (days == 1L) "day" else "days"} ago"
            else -> {
                val dateTime = LocalDateTime.ofInstant(past, ZoneId.systemDefault())
                val formatter = DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.US)
                dateTime.format(formatter)
            }
        }
    }

    fun formatChatDate(timestamp: Long): String {
        val date = LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneId.systemDefault()).toLocalDate()
        val today = LocalDateTime.now().toLocalDate()
        val yesterday = today.minusDays(1)

        return when (date) {
            today -> "Today"
            yesterday -> "Yesterday"
            else -> date.format(DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.US))
        }
    }
}
