package com.antigem.idmclone.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log
import kotlin.math.pow

fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (log(bytes.toDouble(), 1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(digitGroups.toDouble())
    return String.format(Locale.getDefault(), "%.1f %s", value, units[digitGroups])
}

fun formatSpeed(bytesPerSec: Float): String =
    if (bytesPerSec <= 0f) "0 B/s" else "${formatBytes(bytesPerSec.toLong())}/s"

fun formatEta(seconds: Long): String = when {
    seconds < 0 -> "—"
    seconds < 60 -> "${seconds}s left"
    seconds < 3600 -> "${seconds / 60}m ${seconds % 60}s left"
    else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m left"
}

fun formatTime(timeMillis: Long): String =
    SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(timeMillis))
