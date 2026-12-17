package com.ehan.phoneguardian.ui

import android.content.Context
import android.text.format.Formatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val indonesianLocale = Locale.forLanguageTag("id-ID")

fun formatBytes(context: Context, bytes: Long): String =
    Formatter.formatShortFileSize(context, bytes.coerceAtLeast(0L))

fun formatTemperature(celsius: Float?): String =
    if (celsius == null) "—" else String.format(indonesianLocale, "%.1f°C", celsius)

fun formatPercent(value: Int?): String = if (value == null) "—" else "$value%"

fun formatUptime(millis: Long): String {
    val totalMinutes = millis / 60_000L
    val days = totalMinutes / (24L * 60L)
    val hours = (totalMinutes % (24L * 60L)) / 60L
    val minutes = totalMinutes % 60L
    return when {
        days > 0L -> "$days h $hours j"
        hours > 0L -> "$hours j $minutes m"
        else -> "$minutes m"
    }
}

fun formatTimestamp(timestamp: Long): String =
    SimpleDateFormat("dd MMM yyyy, HH:mm", indonesianLocale).format(Date(timestamp))
