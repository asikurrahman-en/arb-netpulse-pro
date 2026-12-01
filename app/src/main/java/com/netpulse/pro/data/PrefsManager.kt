package com.netpulse.pro.data

import android.content.Context
import android.content.SharedPreferences

class PrefsManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("netpulse_prefs", Context.MODE_PRIVATE)

    var isServiceEnabled: Boolean
        get() = prefs.getBoolean("service_enabled", true)
        set(value) = prefs.edit().putBoolean("service_enabled", value).apply()

    var startOnBoot: Boolean
        get() = prefs.getBoolean("start_on_boot", true)
        set(value) = prefs.edit().putBoolean("start_on_boot", value).apply()

    var showBitsPerSecond: Boolean
        get() = prefs.getBoolean("show_bits", false)
        set(value) = prefs.edit().putBoolean("show_bits", value).apply()

    var hideWhenZero: Boolean
        get() = prefs.getBoolean("hide_when_zero", false)
        set(value) = prefs.edit().putBoolean("hide_when_zero", value).apply()

    var dataCapAlertEnabled: Boolean
        get() = prefs.getBoolean("data_cap_enabled", false)
        set(value) = prefs.edit().putBoolean("data_cap_enabled", value).apply()

    var mobileCapMb: Int
        get() = prefs.getInt("mobile_cap_mb", 1024)
        set(value) = prefs.edit().putInt("mobile_cap_mb", value.coerceAtLeast(50)).apply()

    var wifiCapMb: Int
        get() = prefs.getInt("wifi_cap_mb", 5120)
        set(value) = prefs.edit().putInt("wifi_cap_mb", value.coerceAtLeast(100)).apply()

    var lastMobileAlertDay: String
        get() = prefs.getString("last_mobile_alert_day", "") ?: ""
        set(value) = prefs.edit().putString("last_mobile_alert_day", value).apply()

    var lastWifiAlertDay: String
        get() = prefs.getString("last_wifi_alert_day", "") ?: ""
        set(value) = prefs.edit().putString("last_wifi_alert_day", value).apply()
}
