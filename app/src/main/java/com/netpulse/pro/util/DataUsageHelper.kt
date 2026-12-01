package com.netpulse.pro.util

import android.app.AppOpsManager
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.os.Process
import java.util.Calendar

data class DailyUsage(
    val wifiBytes: Long = 0L,
    val mobileBytes: Long = 0L,
    val hasUsagePermission: Boolean = false
)

object DataUsageHelper {

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    @Suppress("DEPRECATION")
    fun getTodayUsage(context: Context): DailyUsage {
        if (!hasUsageStatsPermission(context)) {
            return DailyUsage(0L, 0L, hasUsagePermission = false)
        }

        val statsManager =
            context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
                ?: return DailyUsage(0L, 0L, hasUsagePermission = true)

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startTime = cal.timeInMillis
        val endTime = System.currentTimeMillis()

        val wifiBytes = queryType(statsManager, ConnectivityManager.TYPE_WIFI, startTime, endTime)
        val mobileBytes = queryType(statsManager, ConnectivityManager.TYPE_MOBILE, startTime, endTime)

        return DailyUsage(
            wifiBytes = wifiBytes,
            mobileBytes = mobileBytes,
            hasUsagePermission = true
        )
    }

    private fun queryType(
        statsManager: NetworkStatsManager,
        networkType: Int,
        startTime: Long,
        endTime: Long
    ): Long {
        return try {
            val bucket = statsManager.querySummaryForDevice(networkType, null, startTime, endTime)
            (bucket.rxBytes + bucket.txBytes).coerceAtLeast(0L)
        } catch (_: Exception) {
            0L
        }
    }
}
