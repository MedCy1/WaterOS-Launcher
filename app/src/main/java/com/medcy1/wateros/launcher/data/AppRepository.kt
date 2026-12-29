package com.medcy1.wateros.launcher.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.medcy1.wateros.launcher.model.AppItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppRepository(private val context: Context) {

    private val pm = context.packageManager

    // ponytail: one entry per package, keyed by its update time. Returning home reuses the same AppItems,
    // so the list compares equal and nothing recomposes while the house lights come up.
    private val cache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, AppItem>>()

    /** Leanback activities first, standard launcher activities as fallback, one entry per package. */
    suspend fun getInstalledApps(): List<AppItem> = withContext(Dispatchers.IO) {
        val resolves = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0) +
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        resolves
            .distinctBy { it.activityInfo.packageName }
            .filter { it.activityInfo.packageName != context.packageName }
            .map { r ->
                val pkg = r.activityInfo.packageName
                val stamp = runCatching { pm.getPackageInfo(pkg, 0).lastUpdateTime }.getOrDefault(0L)
                cache[pkg]?.takeIf { it.first == stamp }?.second ?: run {
                    val icon = r.loadIcon(pm)
                    val banner = r.activityInfo.loadBanner(pm)?.let { raster(it) }
                    AppItem(
                        packageName = pkg,
                        label = r.loadLabel(pm).toString(),
                        icon = icon.toBitmap(176, 176).asImageBitmap(),
                        banner = banner?.asImageBitmap(),
                        launchIntent = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg),
                        tint = averageColor(icon),
                    ).also { cache[pkg] = stamp to it }
                }
            }
            .sortedBy { it.label.lowercase() }
    }

    // Measured on the Fire TV Stick 4K Max: 14 of 20 banners are 320x180 px, 4 are 640x360, one 512x288.
    // ponytail: cap at 640 wide so a stray 4K banner does not cost 30 MB.
    private fun raster(d: Drawable): Bitmap {
        val w = d.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(640) ?: 320
        val h = d.intrinsicHeight.takeIf { it > 0 }?.let { it * w / d.intrinsicWidth.coerceAtLeast(1) } ?: 180
        return d.toBitmap(w, h)
    }

    private fun averageColor(d: Drawable): Color {
        val bmp = runCatching { d.toBitmap(12, 12) }.getOrNull() ?: return Color(0xFF3A3B40)
        var r = 0L; var g = 0L; var b = 0L; var n = 0L
        for (x in 0 until 12) for (y in 0 until 12) {
            val p = bmp.getPixel(x, y)
            if ((p ushr 24) < 200) continue
            val pr = (p shr 16) and 0xFF; val pg = (p shr 8) and 0xFF; val pb = p and 0xFF
            // ponytail: skip near-white/near-black pixels so the brand hue wins over icon plates.
            val max = maxOf(pr, pg, pb); val min = minOf(pr, pg, pb)
            if (max > 235 && min > 220 || max < 24) continue
            r += pr; g += pg; b += pb; n++
        }
        return if (n == 0L) Color(0xFF3A3B40) else Color((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
    }
}
