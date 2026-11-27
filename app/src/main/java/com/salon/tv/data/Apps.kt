package com.salon.tv.data

import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

data class AppEntry(
    val key: String,          // "paket/aktivite"
    val pkg: String,
    val activity: String,
    val label: String,
    val banner: ImageBitmap?, // TV uygulamalarının 16:9 afişi
    val icon: ImageBitmap?,
)

object AppRepo {
    private val cache = HashMap<String, Pair<Long, AppEntry>>()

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
            val entry = AppEntry(
                key = key,
                pkg = ai.packageName,
                activity = ai.name,
                label = ri.loadLabel(pm).toString(),
                banner = runCatching {
                    (ai.loadBanner(pm) ?: ai.applicationInfo.loadBanner(pm))
                        ?.toBitmap(320, 180)?.asImageBitmap()
                }.getOrNull(),
                icon = runCatching { ri.loadIcon(pm).toBitmap(144, 144).asImageBitmap() }.getOrNull(),
            )
            cache[key] = updated to entry
            out += entry
        }
        out
    }

    fun sort(apps: List<AppEntry>, store: Store): List<AppEntry> {
        val hidden = store.hidden
        val visible = apps.filter { it.key !in hidden }
        val collator = Collator.getInstance(Locale("tr", "TR"))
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
}
