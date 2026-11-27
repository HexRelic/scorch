package io.github.hexrelic.scorch.util

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

private val UNITS = arrayOf("B", "KiB", "MiB", "GiB", "TiB")

fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    var value = bytes.toDouble()
    var unit = 0
    while (value >= 1024.0 && unit < UNITS.lastIndex) {
        value /= 1024.0
        unit++
    }
    val decimals = if (value >= 100 || unit == 0) 0 else 1
    return String.format(Locale.US, "%.${decimals}f %s", value, UNITS[unit])
}

fun formatRate(bytesPerSecond: Double): String =
    if (bytesPerSecond <= 0.0) "--" else formatBytes(bytesPerSecond.roundToLong()) + "/s"

fun formatDuration(millis: Long): String {
    if (millis < 0) return "--"
    val total = millis / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return when {
        h > 0 -> String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else -> String.format(Locale.US, "%d:%02d", m, s)
    }
}

fun formatEta(secondsRemaining: Double): String {
    if (!secondsRemaining.isFinite() || secondsRemaining < 0) return "estimating"
    if (secondsRemaining < 1) return "under a second"
    return formatDuration((secondsRemaining * 1000).roundToLong())
}

fun percent(done: Long, total: Long): Float =
    if (total <= 0L) 0f else (done.toDouble() / total.toDouble()).coerceIn(0.0, 1.0).toFloat()

fun elapsedSince(startMillis: Long): Long = abs(System.currentTimeMillis() - startMillis)
