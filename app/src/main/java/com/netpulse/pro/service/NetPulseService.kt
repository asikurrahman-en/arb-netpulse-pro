package com.netpulse.pro.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.TrafficStats
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.graphics.drawable.IconCompat
import com.netpulse.pro.MainActivity
import com.netpulse.pro.R
import com.netpulse.pro.data.PrefsManager
import com.netpulse.pro.util.DailyUsage
import com.netpulse.pro.util.DataUsageHelper
import com.netpulse.pro.util.SpeedFormatter
import com.netpulse.pro.util.StatusBarIconRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SpeedSnapshot(
    val isRunning: Boolean = false,
    val downloadBps: Long = 0L,
    val uploadBps: Long = 0L,
    val totalBps: Long = 0L,
    val dailyUsage: DailyUsage = DailyUsage()
)

class NetPulseService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null
    private lateinit var prefs: PrefsManager
    private lateinit var notificationManager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        prefs = PrefsManager(this)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            prefs.isServiceEnabled = false
            stopSelf()
            return START_NOT_STICKY
        }

        prefs.isServiceEnabled = true
        val initialNotification = buildSpeedNotification(0L, 0L, DailyUsage())
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, SPEED_NOTIFICATION_ID, initialNotification, fgsType)
        startMonitoringLoop()
        return START_STICKY
    }

    private fun startMonitoringLoop() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            var lastRx = TrafficStats.getTotalRxBytes()
            var lastTx = TrafficStats.getTotalTxBytes()
            var lastTime = System.currentTimeMillis()
            var lastUsageQueryTime = 0L
            var cachedUsage = DataUsageHelper.getTodayUsage(this@NetPulseService)

            _snapshot.value = _snapshot.value.copy(isRunning = true, dailyUsage = cachedUsage)

            while (isActive) {
                delay(1000L)
                val now = System.currentTimeMillis()
                val currentRx = TrafficStats.getTotalRxBytes()
                val currentTx = TrafficStats.getTotalTxBytes()

                val elapsedMs = (now - lastTime).coerceAtLeast(100L)
                val rxDelta = if (currentRx >= lastRx && lastRx >= 0) currentRx - lastRx else 0L
                val txDelta = if (currentTx >= lastTx && lastTx >= 0) currentTx - lastTx else 0L

                val downBps = (rxDelta * 1000L) / elapsedMs
                val upBps = (txDelta * 1000L) / elapsedMs
                val totalBps = downBps + upBps

                lastRx = currentRx
                lastTx = currentTx
                lastTime = now

                if (now - lastUsageQueryTime >= 30_000L) {
                    cachedUsage = DataUsageHelper.getTodayUsage(this@NetPulseService)
                    lastUsageQueryTime = now
                    checkDataCaps(cachedUsage)
                }

                _snapshot.value = SpeedSnapshot(
                    isRunning = true,
                    downloadBps = downBps,
                    uploadBps = upBps,
                    totalBps = totalBps,
                    dailyUsage = cachedUsage
                )

                val notification = buildSpeedNotification(downBps, upBps, cachedUsage)
                notificationManager.notify(SPEED_NOTIFICATION_ID, notification)
            }
        }
    }

    private fun checkDataCaps(usage: DailyUsage) {
        if (!prefs.dataCapAlertEnabled || !usage.hasUsagePermission) return
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        val mobileLimitBytes = prefs.mobileCapMb.toLong() * 1024L * 1024L
        if (usage.mobileBytes >= mobileLimitBytes && prefs.lastMobileAlertDay != today) {
            prefs.lastMobileAlertDay = today
            postCapAlert(
                ALERT_MOBILE_ID,
                "Mobile Data Cap Reached",
                "Today's mobile data usage (${SpeedFormatter.formatDataSize(usage.mobileBytes)}) reached your ${prefs.mobileCapMb} MB limit."
            )
        }

        val wifiLimitBytes = prefs.wifiCapMb.toLong() * 1024L * 1024L
        if (usage.wifiBytes >= wifiLimitBytes && prefs.lastWifiAlertDay != today) {
            prefs.lastWifiAlertDay = today
            postCapAlert(
                ALERT_WIFI_ID,
                "Wi-Fi Data Cap Reached",
                "Today's Wi-Fi usage (${SpeedFormatter.formatDataSize(usage.wifiBytes)}) reached your ${prefs.wifiCapMb} MB limit."
            )
        }
    }

    private fun postCapAlert(notificationId: Int, title: String, message: String) {
        val openIntent = PendingIntent.getActivity(
            this,
            notificationId,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val alert = NotificationCompat.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_speed)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()
        notificationManager.notify(notificationId, alert)
    }

    private fun buildSpeedNotification(
        downBps: Long,
        upBps: Long,
        usage: DailyUsage
    ): Notification {
        val useBits = prefs.showBitsPerSecond
        val totalBps = downBps + upBps
        val totalFormatted = SpeedFormatter.formatSpeed(totalBps, useBits)
        val downFormatted = SpeedFormatter.formatSpeed(downBps, useBits)
        val upFormatted = SpeedFormatter.formatSpeed(upBps, useBits)

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val title = "Speed: ${totalFormatted.fullText}   (↓ ${downFormatted.fullText}  ↑ ${upFormatted.fullText})"
        val contentText = if (usage.hasUsagePermission) {
            "Today  •  Wi-Fi: ${SpeedFormatter.formatDataSize(usage.wifiBytes)}  •  Mobile: ${SpeedFormatter.formatDataSize(usage.mobileBytes)}"
        } else {
            "Open NetPulse Pro to enable Daily Wi-Fi & Mobile usage stats"
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_SPEED)
            .setContentTitle(title)
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppIntent)

        if (prefs.hideWhenZero && totalBps == 0L) {
            builder.setSmallIcon(R.drawable.ic_stat_speed)
        } else {
            val bitmap = StatusBarIconRenderer.createSpeedBitmap(
                totalFormatted.value,
                totalFormatted.unit
            )
            builder.setSmallIcon(IconCompat.createWithBitmap(bitmap))
        }

        return builder.build()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val speedChannel = NotificationChannel(
                CHANNEL_SPEED,
                "Live Network Speed",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows live download and upload speed in the status bar"
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
            }

            val alertChannel = NotificationChannel(
                CHANNEL_ALERTS,
                "Data Cap Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when daily Wi-Fi or Mobile data cap is reached"
            }

            notificationManager.createNotificationChannel(speedChannel)
            notificationManager.createNotificationChannel(alertChannel)
        }
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        _snapshot.value = _snapshot.value.copy(isRunning = false, downloadBps = 0L, uploadBps = 0L, totalBps = 0L)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_SPEED = "netpulse_live_speed"
        const val CHANNEL_ALERTS = "netpulse_data_alerts"
        const val SPEED_NOTIFICATION_ID = 1001
        const val ALERT_MOBILE_ID = 2001
        const val ALERT_WIFI_ID = 2002
        const val ACTION_STOP = "com.netpulse.pro.ACTION_STOP"

        private val _snapshot = MutableStateFlow(SpeedSnapshot())
        val snapshot: StateFlow<SpeedSnapshot> = _snapshot.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, NetPulseService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, NetPulseService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
