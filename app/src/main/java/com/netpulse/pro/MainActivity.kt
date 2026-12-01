package com.netpulse.pro

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.netpulse.pro.data.PrefsManager
import com.netpulse.pro.service.NetPulseService
import com.netpulse.pro.util.DataUsageHelper
import com.netpulse.pro.util.SpeedFormatter

private val NetPulseDarkScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    secondary = Color(0xFF22C55E),
    background = Color(0xFF0F172A),
    surface = Color(0xFF1E293B),
    onPrimary = Color(0xFF0F172A),
    onBackground = Color(0xFFF8FAFC),
    onSurface = Color(0xFFF8FAFC)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = NetPulseDarkScheme) {
                NetPulseDashboard()
            }
        }
    }
}

@Composable
fun NetPulseDashboard() {
    val context = LocalContext.current
    val prefs = remember { PrefsManager(context) }
    val snapshot by NetPulseService.snapshot.collectAsState()

    var useBits by remember { mutableStateOf(prefs.showBitsPerSecond) }
    var hideWhenZero by remember { mutableStateOf(prefs.hideWhenZero) }
    var startOnBoot by remember { mutableStateOf(prefs.startOnBoot) }
    var capEnabled by remember { mutableStateOf(prefs.dataCapAlertEnabled) }
    var mobileCapMb by remember { mutableFloatStateOf(prefs.mobileCapMb.toFloat()) }
    var wifiCapMb by remember { mutableFloatStateOf(prefs.wifiCapMb.toFloat()) }

    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            NetPulseService.start(context)
        }
    }

    LaunchedEffect(Unit) {
        if (hasNotifPermission && prefs.isServiceEnabled && !snapshot.isRunning) {
            NetPulseService.start(context)
        }
    }

    val totalSpeed = SpeedFormatter.formatSpeed(snapshot.totalBps, useBits)
    val downSpeed = SpeedFormatter.formatSpeed(snapshot.downloadBps, useBits)
    val upSpeed = SpeedFormatter.formatSpeed(snapshot.uploadBps, useBits)

    val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val isBatteryUnrestricted = powerManager.isIgnoringBatteryOptimizations(context.packageName)
    val hasUsagePermission = DataUsageHelper.hasUsageStatsPermission(context)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "NetPulse Pro",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        // Live Speed Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (snapshot.isRunning) "LIVE NETWORK SPEED" else "MONITOR PAUSED",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (snapshot.isRunning) Color(0xFF38BDF8) else Color(0xFF94A3B8)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = totalSpeed.fullText,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Download", fontSize = 12.sp, color = Color(0xFF94A3B8))
                        Text(
                            "↓ ${downSpeed.fullText}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF22C55E)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Upload", fontSize = 12.sp, color = Color(0xFF94A3B8))
                        Text(
                            "↑ ${upSpeed.fullText}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFF59E0B)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (snapshot.isRunning) {
                            NetPulseService.stop(context)
                        } else {
                            if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                NetPulseService.start(context)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (snapshot.isRunning) Color(0xFFEF4444) else Color(0xFF38BDF8)
                    )
                ) {
                    Text(
                        text = if (snapshot.isRunning) "Stop Status Bar Indicator" else "Start Status Bar Indicator",
                        fontWeight = FontWeight.Bold,
                        color = if (snapshot.isRunning) Color.White else Color(0xFF0F172A)
                    )
                }
            }
        }

        // Today's Usage Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Today's Data Usage",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (hasUsagePermission) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Wi-Fi", fontSize = 13.sp, color = Color(0xFF94A3B8))
                            Text(
                                SpeedFormatter.formatDataSize(snapshot.dailyUsage.wifiBytes),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF38BDF8)
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Mobile Data", fontSize = 13.sp, color = Color(0xFF94A3B8))
                            Text(
                                SpeedFormatter.formatDataSize(snapshot.dailyUsage.mobileBytes),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFA855F7)
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Grant Usage Access so NetPulse Pro can track daily Wi-Fi and Mobile totals.",
                        fontSize = 13.sp,
                        color = Color(0xFF94A3B8)
                    )
                    OutlinedButton(
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Grant Usage Access")
                    }
                }
            }
        }

        // Stability & Permissions Card
        if (!isBatteryUnrestricted || !hasNotifPermission) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Background Stability",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        OutlinedButton(
                            onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Allow Status Bar Notifications")
                        }
                    }
                    if (!isBatteryUnrestricted) {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Set Battery to Unrestricted")
                        }
                    }
                }
            }
        }

        // Settings Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Indicator & Alert Settings",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                SettingToggleRow(
                    title = "Show speed in Bits (Kb/s, Mb/s)",
                    subtitle = "Off = Bytes (KB/s, MB/s)",
                    checked = useBits,
                    onCheckedChange = {
                        useBits = it
                        prefs.showBitsPerSecond = it
                    }
                )

                SettingToggleRow(
                    title = "Hide live digits when idle (0 B/s)",
                    subtitle = "Shows a minimal icon when traffic is 0",
                    checked = hideWhenZero,
                    onCheckedChange = {
                        hideWhenZero = it
                        prefs.hideWhenZero = it
                    }
                )

                SettingToggleRow(
                    title = "Auto-start on phone boot",
                    subtitle = "Restores indicator automatically after restart",
                    checked = startOnBoot,
                    onCheckedChange = {
                        startOnBoot = it
                        prefs.startOnBoot = it
                    }
                )

                SettingToggleRow(
                    title = "Daily Data Cap Alerts",
                    subtitle = "Notify once daily when quota is reached",
                    checked = capEnabled,
                    onCheckedChange = {
                        capEnabled = it
                        prefs.dataCapAlertEnabled = it
                    }
                )

                if (capEnabled) {
                    Text(
                        text = "Mobile Cap: ${mobileCapMb.toInt()} MB",
                        fontSize = 13.sp,
                        color = Color(0xFFCBD5E1)
                    )
                    Slider(
                        value = mobileCapMb,
                        onValueChange = { mobileCapMb = it },
                        onValueChangeFinished = { prefs.mobileCapMb = mobileCapMb.toInt() },
                        valueRange = 100f..5120f
                    )

                    Text(
                        text = "Wi-Fi Cap: ${wifiCapMb.toInt()} MB",
                        fontSize = 13.sp,
                        color = Color(0xFFCBD5E1)
                    )
                    Slider(
                        value = wifiCapMb,
                        onValueChange = { wifiCapMb = it },
                        onValueChangeFinished = { prefs.wifiCapMb = wifiCapMb.toInt() },
                        valueRange = 500f..20480f
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, fontSize = 12.sp, color = Color(0xFF94A3B8))
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
