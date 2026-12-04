package com.salon.tv.photo

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import coil.imageLoader
import coil.request.ImageRequest
import com.salon.tv.R
import com.salon.tv.data.Store
import com.salon.tv.data.WeatherRepo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import kotlin.random.Random

/**
 * Tam ekran fotoğraf gösterisi (hem Salon'un kendi boşta ekranı hem sistem ekran koruyucusu kullanır).
 * İki katman arasında yumuşak geçiş, yavaş yakınlaşma; altta başlık ve kaynak, köşede saat ve hava.
 */
class PhotoShowView(context: Context) : FrameLayout(context) {
    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val handler = Handler(Looper.getMainLooper())
    // Her katman: arkada aynı görselin bulanık, karartılmış hâli (dik afişlerde boşluk kalmasın), önde görselin kendisi
    private val fgs = arrayOf(ImageView(context), ImageView(context))
    private val bgs = arrayOf(ImageView(context), ImageView(context))
    private val layers = arrayOf(FrameLayout(context), FrameLayout(context))
    private var front = 0
    private val title = TextView(context)
    private val credit = TextView(context)
    private val note = TextView(context)
    private val time = TextView(context)
    private val weather = TextView(context)
    private val store = Store(context)
    private var photos: List<Photo> = emptyList()
    private val prefs = context.getSharedPreferences("deste", Context.MODE_PRIVATE)
    private var deck: List<Photo>? = null
    private var deckId = ""
    private var running = false
    private var failures = 0

    init {
        setBackgroundColor(Color.BLACK)
        for (i in 0..1) {
            bgs[i].scaleType = ImageView.ScaleType.CENTER_CROP
            bgs[i].setColorFilter(0x8C000000.toInt(), android.graphics.PorterDuff.Mode.SRC_ATOP)
            if (android.os.Build.VERSION.SDK_INT >= 31)
                bgs[i].setRenderEffect(android.graphics.RenderEffect.createBlurEffect(70f, 70f, android.graphics.Shader.TileMode.CLAMP))
            fgs[i].scaleType = ImageView.ScaleType.CENTER_CROP
            layers[i].addView(bgs[i], LayoutParams(MATCH_PARENT, MATCH_PARENT))
            layers[i].addView(fgs[i], LayoutParams(MATCH_PARENT, MATCH_PARENT))
            layers[i].alpha = 0f
            addView(layers[i], LayoutParams(MATCH_PARENT, MATCH_PARENT))
        }
        // Yazılar okunur olsun diye altta hafif karartma
        addView(View(context).apply {
            background = GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, intArrayOf(0x99000000.toInt(), 0x00000000))
        }, LayoutParams(MATCH_PARENT, dp(300), Gravity.BOTTOM))

        val font = runCatching { ResourcesCompat.getFont(context, R.font.manrope) }.getOrNull() ?: Typeface.DEFAULT
        fun style(t: TextView, size: Float, alpha: Float) {
            t.typeface = font; t.textSize = size; t.setTextColor(Color.WHITE); t.alpha = alpha
            t.setShadowLayer(12f, 0f, 2f, 0x99000000.toInt()); t.maxLines = 1
            t.ellipsize = android.text.TextUtils.TruncateAt.END
        }
        style(title, 24f, 1f); style(credit, 14f, 0.85f); style(note, 15f, 0.85f); title.maxLines = 2; note.maxLines = 2
        title.setTypeface(font, Typeface.BOLD); note.setTypeface(font, Typeface.ITALIC); style(time, 40f, 0.95f); style(weather, 15f, 0.85f)
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(title); addView(note); addView(credit)
        }, LayoutParams(dp(820), WRAP_CONTENT, Gravity.BOTTOM or Gravity.START).apply { setMargins(dp(40), 0, 0, dp(30)) })
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
            addView(weather, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { setMargins(0, 0, dp(14), dp(8)) })
            addView(time)
        }, LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, dp(40), dp(24)) })
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    fun start() {
        if (running) return
        running = true
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        tickClock()
        // Ekran koruyucu Piyasa açılmadan da çalışır: hava özeti eskiyse burada tazelenir
        if (System.currentTimeMillis() - store.fetchedAt("weather") > 60 * 60_000L) scope.launch {
            runCatching {
                val w = WeatherRepo.load(store)
                store.weatherCache = WeatherRepo.toJson(w)
                val (icon, desc) = WeatherRepo.describe(w.code, w.isDay)
                store.lastWeatherLine = "$icon ${w.temp}° $desc"
                weather.text = store.lastWeatherLine
            }
        }
        scope.launch {
            photos = Photos.list(context)
            if (photos.isEmpty()) {
                title.text = "Fotoğraflar yüklenemedi"; title.visibility = VISIBLE; note.visibility = GONE
                credit.text = "İnternet bağlantısını kontrol et"
                credit.visibility = VISIBLE
            } else next()
        }
    }

    fun stop() {
        running = false
        handler.removeCallbacksAndMessages(null)
        scope.cancel()
    }

    private fun tickClock() {
        if (!running) return
        time.text = LocalDateTime.now().format(CLOCK)
        weather.text = store.lastWeatherLine.substringBefore(" ·")
        handler.postDelayed(::tickClock, 15_000)
    }

    /**
     * Deste: liste bir kez karıştırılır (her konu desteye eşit aralıklarla yayılır) ve
     * kalınan yer cihazda saklanır. Bütün fotoğraflar gösterilmeden hiçbiri tekrar etmez; ekran koruyucu
     * kapanıp açılsa da kaldığı yerden sürer. Liste değişince (haftalık yeni seçki) yeni deste karılır.
     */
    private fun pick(): Photo {
        val listId = "${photos.size}:${photos.first().url.hashCode()}"
        if (deck == null || deckId != listId) {
            var seed = prefs.getLong("deckSeed", 0L)
            if (prefs.getString("deckList", "") != listId || seed == 0L) {
                seed = System.currentTimeMillis()
                prefs.edit().putString("deckList", listId).putLong("deckSeed", seed).putInt("deckPos", 0).apply()
            }
            deck = buildDeck(photos, Random(seed)); deckId = listId
        }
        val d = deck!!
        var pos = prefs.getInt("deckPos", 0)
        if (pos >= d.size) {  // deste bitti: yeniden karıştır
            val seed = System.currentTimeMillis()
            deck = buildDeck(photos, Random(seed))
            prefs.edit().putLong("deckSeed", seed).apply()
            pos = 0
        }
        prefs.edit().putInt("deckPos", pos + 1).apply()
        return deck!![pos]
    }

    /** Her konu destenin başından sonuna eşit aralıklarla dağılır; konu içinde sıra rastgele. */
    private fun buildDeck(all: List<Photo>, rnd: Random): List<Photo> =
        all.groupBy { it.category }.values.flatMap { g ->
            g.shuffled(rnd).mapIndexed { i, p -> (i + rnd.nextDouble()) / g.size to p }
        }.sortedBy { it.first }.map { it.second }

    private fun next() {
        if (!running) return
        val p = pick()
        val back = 1 - front
        val url = Photos.sized(p, maxOf(resources.displayMetrics.widthPixels, display?.mode?.physicalWidth ?: 0))
        val req = ImageRequest.Builder(context)
            .data(url)
            .target(
                onSuccess = { d ->
                    failures = 0
                    fgs[back].setImageDrawable(d)
                    bgs[back].setImageDrawable(null)
                    if (fits(p)) {
                        if (android.os.Build.VERSION.SDK_INT >= 31) {
                            bgs[back].setImageDrawable(d.constantState?.newDrawable(resources)?.mutate() ?: d)
                        } else {
                            // Eski Android'de bulanıklık yok: aynı görselin çok küçük hâli büyütülünce bulanık görünür
                            context.imageLoader.enqueue(ImageRequest.Builder(context).data(url).size(48).allowHardware(false).target(bgs[back]).build())
                        }
                    }
                    show(back, p)
                },
                onError = {
                    // Ekran siyah kalmasın: art arda yüklenemezse nedenini yaz, denemeye devam et
                    if (++failures >= 4) {
                        title.text = "Fotoğraflar yüklenemedi"; title.visibility = VISIBLE; note.visibility = GONE
                        credit.text = "İnternet bağlantısını kontrol et · yeniden deneniyor"
                        credit.visibility = VISIBLE
                    }
                    handler.postDelayed(::next, if (failures >= 4) 15_000 else 2_000)
                },
            )
            .build()
        context.imageLoader.enqueue(req)
    }

    /** Ekrandan çok daha dik ya da kare görseller (afişler) kırpılmaz, bütün olarak gösterilir. */
    private fun fits(p: Photo) = p.height > 0 && p.width.toFloat() / p.height < 1.45f

    private fun show(i: Int, p: Photo) {
        val old = layers[front]
        val frame = layers[i]
        val img = fgs[i]
        front = i
        img.scaleX = 1f; img.scaleY = 1f; img.translationX = 0f
        val fit = fits(p)
        img.scaleType = if (fit) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
        val dir = if (Random.nextBoolean()) 1 else -1
        AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(frame, View.ALPHA, 0f, 1f).setDuration(2_000),
                ObjectAnimator.ofFloat(old, View.ALPHA, old.alpha, 0f).setDuration(2_000),
            )
            start()
        }
        // Ken Burns: yavaş yakınlaşma ve hafif kayma (afişlerde çok hafif, kenarı kesilmesin)
        val zoom = if (fit) 1.03f else 1.08f
        AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(img, View.SCALE_X, 1f, zoom),
                ObjectAnimator.ofFloat(img, View.SCALE_Y, 1f, zoom),
                ObjectAnimator.ofFloat(img, View.TRANSLATION_X, 0f, if (fit) 0f else dir * dp(24).toFloat()),
            )
            duration = SHOW_MS + 4_000
            interpolator = LinearInterpolator()
            start()
        }
        // Bilgi notu: filmin Türkçe adı (farklıysa özgün adı), sloganı; altında yıl, yönetmen, oyuncular ve kaynak
        title.text = if (p.title.isNotBlank() && !p.title.equals(p.tr, ignoreCase = true) && p.tr.isNotBlank()) "${p.tr}  ·  ${p.title}" else p.tr.ifBlank { p.title }
        title.visibility = if (title.text.isBlank()) GONE else VISIBLE
        note.text = if (p.tagline.isBlank()) "" else "“${p.tagline}”"
        note.visibility = if (p.tagline.isBlank()) GONE else VISIBLE
        credit.text = listOf(p.year, p.director, p.stars, shortAuthor(p.author)).filter { it.isNotBlank() }.joinToString("  ·  ")
        credit.visibility = if (credit.text.isBlank()) GONE else VISIBLE
        handler.postDelayed(::next, SHOW_MS)
    }

    /** "Hine, Lewis Wickes; National Child Labor…" → "Lewis Wickes Hine"; bilinmeyenler boş. */
    private fun shortAuthor(a: String): String {
        var s = a.substringBefore(';').substringBefore(" (").substringBefore('/').trim()
        if (Regex("unknown|anonymous|bilinmiyor|unbekannt|inconnu", RegexOption.IGNORE_CASE).containsMatchIn(s)) return ""
        val parts = s.split(',').map { it.trim() }
        if (parts.size == 2 && parts.all { it.isNotEmpty() && it.split(' ').size <= 3 }) s = "${parts[1]} ${parts[0]}"
        return if (s.length > 40) "" else s
    }

    companion object {
        private val CLOCK = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
        const val SHOW_MS = 40_000L
    }
}
