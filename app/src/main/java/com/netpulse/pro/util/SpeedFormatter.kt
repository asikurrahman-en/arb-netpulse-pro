package com.netpulse.pro.util

import java.util.Locale

data class FormattedSpeed(
    val value: String,
    val unit: String
) {
    val fullText: String get() = "$value $unit"
}

object SpeedFormatter {

    fun formatSpeed(bytesPerSec: Long, useBits: Boolean): FormattedSpeed {
        val safeBytes = bytesPerSec.coerceAtLeast(0L)
        if (useBits) {
            val bits = safeBytes * 8.0
            return when {
                bits < 1000 -> FormattedSpeed(bits.toInt().toString(), "b/s")
                bits < 1_000_000 -> {
                    val kb = bits / 1000.0
                    val str = if (kb >= 100) String.format(Locale.US, "%.0f", kb)
                    else if (kb >= 10) String.format(Locale.US, "%.1f", kb)
                    else String.format(Locale.US, "%.1f", kb)
                    FormattedSpeed(str, "Kb/s")
                }
                else -> {
                    val mb = bits / 1_000_000.0
                    val str = if (mb >= 100) String.format(Locale.US, "%.0f", mb)
                    else String.format(Locale.US, "%.1f", mb)
                    FormattedSpeed(str, "Mb/s")
                }
            }
        } else {
            val bytes = safeBytes.toDouble()
            return when {
                bytes < 1024 -> FormattedSpeed(bytes.toInt().toString(), "B/s")
                bytes < 1024 * 1024 -> {
                    val kb = bytes / 1024.0
                    val str = if (kb >= 100) String.format(Locale.US, "%.0f", kb)
                    else if (kb >= 10) String.format(Locale.US, "%.1f", kb)
                    else String.format(Locale.US, "%.1f", kb)
                    FormattedSpeed(str, "KB/s")
                }
                else -> {
                    val mb = bytes / (1024.0 * 1024.0)
                    val str = if (mb >= 100) String.format(Locale.US, "%.0f", mb)
                    else String.format(Locale.US, "%.1f", mb)
                    FormattedSpeed(str, "MB/s")
                }
            }
        }
    }

    fun formatDataSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L).toDouble()
        return when {
            safe < 1024 -> "${safe.toInt()} B"
            safe < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            safe < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
        }
    }
}
