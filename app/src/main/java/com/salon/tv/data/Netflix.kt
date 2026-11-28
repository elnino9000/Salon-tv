package com.salon.tv.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Immutable
import org.json.JSONObject

// ================================================================= Netflix

@Immutable
data class NfTitle(
    val id: String,
    val list: String,   // tr_tv, tr_film, world_tv, world_film, picks
    val rank: Int,
    val tv: Boolean,
    val name: String,
    val desc: String,
    val genre: String,
    val age: String,
    val year: String,
    val seasons: Int,
    val imdb: Double?,
    val art: String,
    val logo: String,
)

/**
 * Netflix: Türkiye ve Dünya Top 10, rastgele öneriler; Türkçe ad, açıklama, tür, sezon, IMDb puanıyla.
 * GitHub Actions her gün tools/netflix_top10.py ile hazırlar (veri/netflix-tr.json).
 */
object Netflix {
    const val PKG = "com.netflix.ninja"
    const val URL_JSON = "https://raw.githubusercontent.com/${Updater.REPO}/main/veri/netflix-tr.json"

    fun parse(o: JSONObject): List<NfTitle> = listOf("tr_tv", "tr_film", "world_tv", "world_film", "picks").flatMap { key ->
        val a = o.optJSONArray(key) ?: return@flatMap emptyList<NfTitle>()
        (0 until a.length()).mapNotNull { i ->
            val x = a.getJSONObject(i)
            val name = x.optString("name").ifEmpty { return@mapNotNull null }
            NfTitle(
                id = x.getString("id"), list = key, rank = x.optInt("rank"), tv = x.optString("kind") == "tv",
                name = name, desc = x.optString("desc"), genre = x.optString("genre"), age = x.optString("age"),
                year = x.optString("year"), seasons = x.optInt("seasons"),
                imdb = x.optDouble("imdb").takeIf { !it.isNaN() && it > 0 },
                art = x.optString("art"), logo = x.optString("logo"),
            )
        }
    }

    fun open(ctx: Context, t: NfTitle?) {
        val launch = ctx.packageManager.getLeanbackLaunchIntentForPackage(PKG) ?: ctx.packageManager.getLaunchIntentForPackage(PKG)
        if (t == null) {
            launch?.let { runCatching { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
            return
        }
        // Netflix TV uygulaması title bağlantısıyla doğrudan yapımın sayfasını açar
        val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.netflix.com/title/${t.id}"))
            .setPackage(PKG).putExtra("source", "30").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(i) }.recoverCatching { launch?.let { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }
}
