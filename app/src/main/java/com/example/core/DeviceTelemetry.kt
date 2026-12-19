package com.example.core

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.core.content.ContextCompat

data class DeviceTelemetrySnapshot(
    val deviceModel: String,
    val androidVersion: String,
    val sdkInt: Int,
    val cpuCores: Int,
    val ramUsedGb: Float,
    val ramTotalGb: Float,
    val storageUsedGb: Float,
    val storageTotalGb: Float,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val batteryTempC: Float,
    val batteryVoltageMv: Int,
    val batteryHealthLabel: String,
    val batteryTech: String,
    val networkStatus: String,
    val isNetworkMetered: Boolean,
    val linkDownMbps: Int,
    val displayResolution: String,
    val displayDensityDpi: Int,
    val displayRefreshHz: Float,
    val appHeapUsedMb: Float,
    val appHeapMaxMb: Float,
    val isLowMemory: Boolean,
    val capturedAtMs: Long = System.currentTimeMillis(),
)

data class PermissionAuditEntry(
    val permission: String,
    val label: String,
    val moduleScope: String,
    val rationale: String,
    val granted: Boolean,
    val runtimeRequestable: Boolean,
)

object DeviceTelemetryProvider {
    fun capture(context: Context): DeviceTelemetrySnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val ramTotalGb = memInfo.totalMem / (1024f * 1024f * 1024f)
        val ramAvailGb = memInfo.availMem / (1024f * 1024f * 1024f)
        val ramUsedGb = (ramTotalGb - ramAvailGb).coerceAtLeast(0f)

        val statFs = StatFs(Environment.getDataDirectory().path)
        val storageTotalGb = (statFs.blockCountLong * statFs.blockSizeLong) / (1024f * 1024f * 1024f)
        val storageAvailGb = (statFs.availableBlocksLong * statFs.blockSizeLong) / (1024f * 1024f * 1024f)
        val storageUsedGb = (storageTotalGb - storageAvailGb).coerceAtLeast(0f)

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPercent = if (level >= 0 && scale > 0) (level * 100 / scale) else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val batteryTempC = tempTenths / 10f
        val batteryVoltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val batteryTech = batteryIntent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY).orEmpty().ifBlank { "Unknown" }
        val healthCode = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
            ?: BatteryManager.BATTERY_HEALTH_UNKNOWN
        val batteryHealthLabel = when (healthCode) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over-voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Unknown"
        }

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork
        val caps = if (network != null) cm.getNetworkCapabilities(network) else null
        val networkStatus = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi Connected"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular Connected"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet Connected"
            else -> "Connected"
        }
        val isMetered = cm.isActiveNetworkMetered
        val linkDownMbps = ((caps?.linkDownstreamBandwidthKbps ?: 0) / 1000).coerceAtLeast(0)

        val dm = context.resources.displayMetrics
        val displayResolution = "${dm.widthPixels} x ${dm.heightPixels}"
        val displayDensityDpi = dm.densityDpi
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? android.hardware.display.DisplayManager
        val refreshHz = displayManager?.getDisplay(android.view.Display.DEFAULT_DISPLAY)?.refreshRate ?: 60f

        val rt = Runtime.getRuntime()
        val heapUsedMb = (rt.totalMemory() - rt.freeMemory()) / (1024f * 1024f)
        val heapMaxMb = rt.maxMemory() / (1024f * 1024f)

        return DeviceTelemetrySnapshot(
            deviceModel = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
            androidVersion = "Android ${Build.VERSION.RELEASE}",
            sdkInt = Build.VERSION.SDK_INT,
            cpuCores = rt.availableProcessors(),
            ramUsedGb = ramUsedGb,
            ramTotalGb = ramTotalGb,
            storageUsedGb = storageUsedGb,
            storageTotalGb = storageTotalGb,
            batteryPercent = batteryPercent,
            isCharging = isCharging,
            batteryTempC = batteryTempC,
            batteryVoltageMv = batteryVoltageMv,
            batteryHealthLabel = batteryHealthLabel,
            batteryTech = batteryTech,
            networkStatus = networkStatus,
            isNetworkMetered = isMetered,
            linkDownMbps = linkDownMbps,
            displayResolution = displayResolution,
            displayDensityDpi = displayDensityDpi,
            displayRefreshHz = refreshHz,
            appHeapUsedMb = heapUsedMb,
            appHeapMaxMb = heapMaxMb,
            isLowMemory = memInfo.lowMemory,
        )
    }

    fun auditPermissions(context: Context): List<PermissionAuditEntry> {
        fun isGranted(perm: String): Boolean =
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED

        val notificationsRequestable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val notificationsGranted = if (notificationsRequestable) {
            isGranted(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }

        return listOf(
            PermissionAuditEntry(
                permission = Manifest.permission.INTERNET,
                label = "Internet Access",
                moduleScope = "Core Brain, Cloud Sync",
                rationale = "Required for Gemini AI inference via Firebase AI Logic and encrypted Firestore sync.",
                granted = isGranted(Manifest.permission.INTERNET),
                runtimeRequestable = false,
            ),
            PermissionAuditEntry(
                permission = Manifest.permission.ACCESS_NETWORK_STATE,
                label = "Network State",
                moduleScope = "Diagnostics, Offline Fallback",
                rationale = "Allows real-time connectivity diagnostics and adaptive offline capability routing.",
                granted = isGranted(Manifest.permission.ACCESS_NETWORK_STATE),
                runtimeRequestable = false,
            ),
            PermissionAuditEntry(
                permission = Manifest.permission.RECORD_AUDIO,
                label = "Microphone (Voice)",
                moduleScope = "Voice Intelligence Lab",
                rationale = "Enables live on-device SpeechRecognizer dictation for hands-free commands and AI prompts.",
                granted = isGranted(Manifest.permission.RECORD_AUDIO),
                runtimeRequestable = true,
            ),
            PermissionAuditEntry(
                permission = Manifest.permission.POST_NOTIFICATIONS,
                label = "Notifications",
                moduleScope = "Briefings, Security Alerts",
                rationale = "Permits optional reminders, workflow checkpoint alerts, and maintenance notifications.",
                granted = notificationsGranted,
                runtimeRequestable = notificationsRequestable,
            ),
            PermissionAuditEntry(
                permission = "SYSTEM_PHOTO_PICKER",
                label = "Media Selection",
                moduleScope = "Computer Vision Lab",
                rationale = "Uses the zero-permission Android Photo Picker so broad storage access is never requested.",
                granted = true,
                runtimeRequestable = false,
            ),
        )
    }
}
