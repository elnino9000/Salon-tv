package com.salon.tv.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** GitHub Releases'tan yeni sürümü bulur, indirir ve Android'in kurulum ekranını açar. */
object Updater {
    const val REPO = "elnino9000/Salon-tv"
    private const val DAY_MS = 24 * 60 * 60_000L

    class Release(val version: String, val apkUrl: String)

    suspend fun latest(): Release? = runCatching {
        val o = Net.json("https://api.github.com/repos/$REPO/releases/latest")
        val version = o.getString("tag_name").removePrefix("v")
        val assets = o.getJSONArray("assets")
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
            .firstOrNull { it.getString("name") == "Piyasa.apk" } ?: return null
        Release(version, apk.getString("browser_download_url"))
    }.getOrNull()

    /** "0.1.12" > "0.1.9" gibi sayısal karşılaştırma. */
    fun isNewer(remote: String, local: String): Boolean {
        val r = remote.split('.').map { it.toIntOrNull() ?: 0 }
        val l = local.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(i) { 0 }
            val b = l.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    /** Günde en fazla bir kez sessizce denetler; yeni sürüm varsa Store'a yazar. */
    suspend fun dailyCheck(store: Store, localVersion: String) {
        if (System.currentTimeMillis() - store.lastUpdateCheck < DAY_MS) return
        val r = latest() ?: return
        store.lastUpdateCheck = System.currentTimeMillis()
        store.availableUpdate = if (isNewer(r.version, localVersion)) r.version else ""
    }

    suspend fun download(context: Context, url: String): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val out = File(dir, "Piyasa.apk")
        var link = url
        // GitHub, indirme bağlantısını başka bir alan adına yönlendirir
        repeat(5) {
            val c = URL(link).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.setRequestProperty("User-Agent", "Salon/1.0")
            c.connectTimeout = 15_000
            c.readTimeout = 60_000
            when (c.responseCode) {
                in 300..399 -> { link = c.getHeaderField("Location"); c.disconnect() }
                in 200..299 -> {
                    c.inputStream.use { input -> out.outputStream().use { input.copyTo(it) } }
                    c.disconnect()
                    return@withContext out
                }
                else -> error("İndirme başarısız: HTTP ${c.responseCode}")
            }
        }
        error("Çok fazla yönlendirme")
    }

    /** Kurulum ekranını açar. İzin yoksa önce "bilinmeyen kaynaklar" ayarına götürür ve false döner. */
    fun install(context: Context, apk: File): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return true
    }
}
