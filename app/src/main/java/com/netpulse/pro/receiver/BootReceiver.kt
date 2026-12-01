package com.netpulse.pro.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.netpulse.pro.data.PrefsManager
import com.netpulse.pro.service.NetPulseService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val prefs = PrefsManager(context)
            if (prefs.startOnBoot && prefs.isServiceEnabled) {
                NetPulseService.start(context)
            }
        }
    }
}
