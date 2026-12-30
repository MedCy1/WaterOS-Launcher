package com.medcy1.wateros.launcher.data

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.provider.Settings
import java.io.File
import java.util.Locale

/** Only what the device actually reports. A null field is not shown. */
data class DeviceStatus(
    val network: String,
    val online: Boolean,
    val dns: String?,
    val memory: String,
    val storage: String,
    val temperature: String?,
)

private fun gb(bytes: Long) = String.format(Locale.FRANCE, "%.1f", bytes / 1_073_741_824.0)

/** Memory and storage read the same way: what is free. French keeps the singular below 2. */
fun free(bytes: Long): String = "${gb(bytes)} Go " + if (bytes >= 2L * 1_073_741_824) "libres" else "libre"

@Suppress("DEPRECATION")
fun readDeviceStatus(ctx: Context): DeviceStatus {
    val cm = ctx.getSystemService(ConnectivityManager::class.java)
    val net = cm.activeNetwork
    val caps = net?.let { cm.getNetworkCapabilities(it) }
    val network = when {
        caps == null -> "Hors ligne"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
            val mhz = runCatching { ctx.applicationContext.getSystemService(WifiManager::class.java).connectionInfo.frequency }.getOrDefault(0)
            when {
                mhz > 4900 -> "Wi‑Fi 5 GHz"
                mhz > 0 -> "Wi‑Fi 2,4 GHz"
                else -> "Wi‑Fi"
            }
        }
        else -> "Connecté"
    }
    val lp = net?.let { cm.getLinkProperties(it) }
    val dns = when {
        lp == null -> null
        !lp.isPrivateDnsActive -> "désactivé"
        else -> lp.privateDnsServerName?.let(::dnsName) ?: "automatique"
    }

    val mem = ActivityManager.MemoryInfo().also { ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
    val storage = StatFs(Environment.getDataDirectory().path)

    // ponytail: thermal_zone0 is the SoC on MediaTek sticks; unreadable under SELinux on some builds, then hidden.
    val temp = runCatching { File("/sys/class/thermal/thermal_zone0/temp").readText().trim().toInt() }
        .getOrNull()?.let { if (it > 1000) it / 1000 else it }?.takeIf { it in 10..120 }

    return DeviceStatus(
        network = network,
        online = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true,
        dns = dns,
        memory = free(mem.availMem),
        storage = free(storage.availableBytes),
        temperature = temp?.let { "$it °C" },
    )
}

/** Names the resolvers WaterStick offers; anything else shows its host. */
fun dnsName(host: String): String = when {
    "adguard" in host -> "AdGuard"
    "quad9" in host -> "Quad9"
    "cloudflare" in host || host.startsWith("one.one.one.one") || host.startsWith("1dot1dot1dot1") -> "Cloudflare"
    else -> host
}

fun hasUsageAccess(ctx: Context): Boolean {
    val ops = ctx.getSystemService(AppOpsManager::class.java)
    @Suppress("DEPRECATION") // its replacement needs API 29, minSdk is 28
    return ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName) == AppOpsManager.MODE_ALLOWED
}

/**
 * Last-used time per package: the system's usage stats when WaterStick granted access,
 * merged with launches made from WaterOS itself.
 */
fun lastUsed(ctx: Context, own: Map<String, Long>): Map<String, Long> {
    if (!hasUsageAccess(ctx)) return own
    val now = System.currentTimeMillis()
    val usm = ctx.getSystemService(UsageStatsManager::class.java)
    val system = usm.queryUsageStats(UsageStatsManager.INTERVAL_BEST, now - 14L * 86_400_000, now)
        .filter { it.lastTimeUsed > 0 && it.totalTimeInForeground > 0 }
        .groupBy { it.packageName }
        .mapValues { (_, v) -> v.maxOf { it.lastTimeUsed } }
    return (system.keys + own.keys).associateWith { maxOf(system[it] ?: 0L, own[it] ?: 0L) }
}

data class ScreensaverState(val ours: Boolean, val minutes: Long)

/** Whether the system dream is WaterOS's clock, and after how long it starts (screen_off_timeout on Fire OS). */
fun screensaverState(ctx: Context): ScreensaverState {
    val component = runCatching { Settings.Secure.getString(ctx.contentResolver, "screensaver_components") }.getOrNull().orEmpty()
    val timeout = runCatching { Settings.System.getLong(ctx.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT) }.getOrDefault(300_000L)
    return ScreensaverState(ours = component.startsWith(ctx.packageName + "/"), minutes = timeout / 60_000)
}

fun relativeTime(then: Long, now: Long = System.currentTimeMillis()): String {
    val min = (now - then) / 60_000
    return when {
        min < 1 -> "Ouverte à l'instant"
        min < 60 -> "Ouverte il y a $min min"
        min < 24 * 60 -> "Ouverte il y a ${min / 60} h"
        else -> "Ouverte il y a ${min / (24 * 60)} j"
    }
}
