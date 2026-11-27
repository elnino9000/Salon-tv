package com.salon.tv.data

import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

data class AppEntry(
    val key: String,       // "paket/aktivite"
    val pkg: String,
    val activity: String,
    val label: String,     // kutuda görünen kısa ad
    val fullLabel: String,
    val color: Int,        // kutu rengi (marka rengi ya da simgeden)
    val textColor: Int,
    val system: Boolean,   // sistem uygulaması: TV'den kaldırılamaz, yalnızca devre dışı bırakılabilir
    val banner: ImageBitmap? = null, // uygulamanın TV için yüklediği orijinal 16:9 afiş (logo)
    val icon: ImageBitmap? = null,
)

object AppRepo {
    private val cache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, AppEntry>>()

    /** Kumanda ile açılabilen tüm uygulamalar (TV uygulamaları önce, sonra telefon uygulamaları). */
    suspend fun load(context: Context): List<AppEntry> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        fun query(category: String): List<ResolveInfo> =
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(category), 0)

        val seen = HashSet<String>()
        val out = ArrayList<AppEntry>()
        for (ri in query(Intent.CATEGORY_LEANBACK_LAUNCHER) + query(Intent.CATEGORY_LAUNCHER)) {
            val ai = ri.activityInfo ?: continue
            if (ai.packageName == context.packageName) continue
            if (!seen.add(ai.packageName)) continue // paket başına tek giriş
            val key = "${ai.packageName}/${ai.name}"
            val updated = runCatching { pm.getPackageInfo(ai.packageName, 0).lastUpdateTime }.getOrDefault(0L)
            val cached = cache[key]
            if (cached != null && cached.first == updated) {
                out += cached.second
                continue
            }
            val full = ri.loadLabel(pm).toString()
            // TV görseli (banner) ve simge, uygulamanın sunduğu en yüksek çözünürlükte: bulanık/pikselli görünmesin
            val banner = runCatching {
                (hiRes(pm, ai, ai.banner) ?: hiRes(pm, ai, ai.applicationInfo.banner) ?: ai.loadBanner(pm) ?: ai.applicationInfo.loadBanner(pm))
                    ?.toBitmap(320, 180)?.asImageBitmap()
            }.getOrNull()
            val iconBmp = runCatching {
                (hiRes(pm, ai, ai.icon) ?: hiRes(pm, ai, ai.applicationInfo.icon) ?: ri.loadIcon(pm)).toBitmap(192, 192)
            }.getOrNull()
            val bg = brandColor(ai.packageName)
                ?: iconBmp?.let { runCatching { iconColor(Bitmap.createScaledBitmap(it, 32, 32, true)) }.getOrNull() }
                ?: 0xFF4A5560.toInt()
            val entry = AppEntry(
                key = key,
                pkg = ai.packageName,
                activity = ai.name,
                label = shortLabel(ai.packageName, full),
                fullLabel = full,
                color = bg,
                textColor = brandText(ai.packageName) ?: readableOn(bg),
                system = (ai.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0,
                banner = banner,
                icon = iconBmp?.asImageBitmap(),
            )
            cache[key] = updated to entry
            out += entry
        }
        out
    }

    private fun hiRes(pm: android.content.pm.PackageManager, ai: android.content.pm.ActivityInfo, res: Int): android.graphics.drawable.Drawable? =
        if (res == 0) null else runCatching {
            pm.getResourcesForApplication(ai.applicationInfo).getDrawableForDensity(res, android.util.DisplayMetrics.DENSITY_XXXHIGH, null)
        }.getOrNull()

    fun sort(apps: List<AppEntry>, store: Store): List<AppEntry> {
        val hidden = store.hidden
        val visible = apps.filter { it.key !in hidden }
        val collator = Collator.getInstance(Locale.forLanguageTag("tr-TR"))
        val az = visible.sortedWith { a, b -> collator.compare(a.label, b.label) }
        return when (store.sortMode) {
            SortMode.AZ -> az
            SortMode.USAGE -> az.sortedByDescending { store.launchCount(it.key) }
            SortMode.MANUAL -> {
                val order = store.order.withIndex().associate { it.value to it.index }
                // Sıralamada olmayan (yeni kurulan) uygulamalar sona, alfabetik
                az.sortedBy { order[it.key] ?: Int.MAX_VALUE }
            }
        }
    }

    fun installed(context: Context, pkg: String): Boolean =
        runCatching { context.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false)

    fun launch(context: Context, app: AppEntry): Boolean = runCatching {
        val i = Intent(Intent.ACTION_MAIN)
            .setClassName(app.pkg, app.activity)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        context.startActivity(i)
        true
    }.getOrElse {
        // Aktivite değişmiş olabilir; paketin varsayılan girişini dene
        val pm = context.packageManager
        val i = pm.getLeanbackLaunchIntentForPackage(app.pkg) ?: pm.getLaunchIntentForPackage(app.pkg)
        if (i != null) {
            context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
        } else false
    }

    // --- Görünüm ---

    /** Paket adı parçası → (arka plan, yazı rengi). İlk eşleşen kazanır. */
    private val brands: List<Pair<String, Pair<Long, Long>>> = listOf(
        "youtube.tvkids" to (0xFFFFD25C to 0xFFE0281E),
        "youtube.tvmusic" to (0xFF1F1F1F to 0xFFFF2D2D),
        "youtube" to (0xFFFFFFFF to 0xFFE0281E),
        "netflix" to (0xFFB20710 to 0xFFFFFFFF),
        "amazonvideo" to (0xFF1A8CE8 to 0xFFFFFFFF),
        "primevideo" to (0xFF1A8CE8 to 0xFFFFFFFF),
        "disney" to (0xFF0C2A7A to 0xFFFFFFFF),
        "spotify" to (0xFF1DB954 to 0xFF0B0B0B),
        "hbo" to (0xFF6A3FE0 to 0xFFFFFFFF),
        "wbd" to (0xFF6A3FE0 to 0xFFFFFFFF),
        "plex" to (0xFFE5A00D to 0xFF1B1B1B),
        "xbmc" to (0xFF17B2E7 to 0xFFFFFFFF),
        "twitch" to (0xFF9146FF to 0xFFFFFFFF),
        "exxen" to (0xFFF5C400 to 0xFF1B1B1B),
        "blutv" to (0xFF0F3BD9 to 0xFFFFFFFF),
        "puhu" to (0xFFFFD100 to 0xFF1B1B1B),
        "tabii" to (0xFF12B5A6 to 0xFFFFFFFF),
        "trt" to (0xFF0A5DB4 to 0xFFFFFFFF),
        "digiturk" to (0xFFF0A030 to 0xFF2B1600),
        "beinconnect" to (0xFFF0A030 to 0xFF2B1600),
        "mubi" to (0xFF101010 to 0xFFFFFFFF),
        "gain" to (0xFFFF4B1F to 0xFFFFFFFF),
        "android.vending" to (0xFF01875F to 0xFFFFFFFF),
        "tv.settings" to (0xFF5F6B76 to 0xFFFFFFFF),
    )

    private fun brand(pkg: String) = brands.firstOrNull { pkg.contains(it.first, ignoreCase = true) }?.second
    private fun brandColor(pkg: String) = brand(pkg)?.first?.toInt()
    private fun brandText(pkg: String) = brand(pkg)?.second?.toInt()

    private fun shortLabel(pkg: String, label: String): String = when {
        pkg.contains("youtube.tvkids") -> "Kids"
        pkg.contains("amazonvideo") || pkg.contains("primevideo") -> "Prime"
        pkg.contains("android.vending") -> "Play Store"
        label.length > 14 -> label.substringBefore(' ').take(14)
        else -> label
    }

    /** Simgenin baskın rengi: şeffaf, çok açık, çok koyu ve gri pikseller atlanır, sonra okunur tona çekilir. */
    private fun iconColor(b: Bitmap): Int? {
        val counts = HashMap<Int, Int>()
        val hsl = FloatArray(3)
        for (y in 0 until b.height) for (x in 0 until b.width) {
            val c = b.getPixel(x, y)
            if (Color.alpha(c) < 200) continue
            ColorUtils.colorToHSL(c, hsl)
            if (hsl[2] > 0.92f || hsl[2] < 0.08f || hsl[1] < 0.15f) continue
            val q = (Color.red(c) / 32 shl 6) or (Color.green(c) / 32 shl 3) or (Color.blue(c) / 32)
            counts[q] = (counts[q] ?: 0) + 1
        }
        val best = counts.maxByOrNull { it.value }?.key ?: return null
        val c = Color.rgb((best shr 6 and 7) * 32 + 16, (best shr 3 and 7) * 32 + 16, (best and 7) * 32 + 16)
        ColorUtils.colorToHSL(c, hsl)
        hsl[2] = hsl[2].coerceIn(0.28f, 0.55f)
        return ColorUtils.HSLToColor(hsl)
    }

    private fun readableOn(bg: Int): Int =
        if (ColorUtils.calculateLuminance(bg) > 0.5) 0xFF1B1B1B.toInt() else 0xFFFFFFFF.toInt()
}
