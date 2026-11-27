package com.salon.tv.data

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray
import org.json.JSONObject

data class Quote(
    val symbol: String,
    val label: String,
    val price: Double,
    val changePct: Double,
    val points: List<Double>,
    val unit: String,
)

/**
 * Yahoo Finance'in herkese açık grafik uç noktası (resmi değil, ~15 dk gecikmeli olabilir).
 * BIST hisseleri ".IS" ekiyle yazılır: THYAO.IS, ASELS.IS ...
 * "GRAM" özel bir semboldür: ons altın × USD/TRY ÷ 31,1035.
 */
object MarketRepo {
    private const val OUNCE_GRAMS = 31.1035

    suspend fun loadAll(symbols: List<String>): List<Quote> = coroutineScope {
        symbols.take(Store.MAX_TICKERS).map { s -> async { runCatching { load(s) }.getOrNull() } }.mapNotNull { it.await() }
    }

    private suspend fun load(symbol: String): Quote {
        if (symbol.equals("GRAM", ignoreCase = true)) return gramGold()
        val c = chart(symbol)
        return Quote(symbol, label(symbol), c.price, pct(c.price, c.prev), c.points, unit(symbol, c.currency))
    }

    private suspend fun gramGold(): Quote = coroutineScope {
        val gold = async { chart("GC=F") }
        val usd = async { chart("USDTRY=X") }
        val g = gold.await()
        val u = usd.await()
        val price = g.price * u.price / OUNCE_GRAMS
        val prev = g.prev * u.prev / OUNCE_GRAMS
        Quote("GRAM", "Gram altın", price, pct(price, prev), g.points.map { it * u.price / OUNCE_GRAMS }, "₺")
    }

    private class Chart(val price: Double, val prev: Double, val points: List<Double>, val currency: String)

    private suspend fun chart(symbol: String): Chart {
        val o = Net.json("https://query1.finance.yahoo.com/v8/finance/chart/${Net.enc(symbol)}?range=1d&interval=5m")
        val r = o.getJSONObject("chart").getJSONArray("result").getJSONObject(0)
        val meta = r.getJSONObject("meta")
        val closes = r.optJSONObject("indicators")?.optJSONArray("quote")?.optJSONObject(0)?.optJSONArray("close")
        val pts = buildList {
            if (closes != null) for (i in 0 until closes.length()) {
                if (!closes.isNull(i)) add(closes.getDouble(i))
            }
        }
        val price = meta.optDouble("regularMarketPrice", pts.lastOrNull() ?: Double.NaN)
        val prev = meta.prevClose() ?: pts.firstOrNull() ?: price
        return Chart(price, prev, pts, meta.optString("currency", ""))
    }

    private fun JSONObject.prevClose(): Double? =
        listOf("chartPreviousClose", "previousClose", "regularMarketPreviousClose")
            .map { optDouble(it, Double.NaN) }.firstOrNull { !it.isNaN() }

    private fun pct(now: Double, prev: Double) = if (prev == 0.0) 0.0 else (now - prev) / prev * 100

    fun toJson(quotes: List<Quote>): String = JSONArray(quotes.map {
        JSONObject().put("s", it.symbol).put("l", it.label).put("p", it.price).put("c", it.changePct)
            .put("u", it.unit).put("pts", JSONArray(it.points))
    }).toString()

    fun fromJson(s: String): List<Quote> = runCatching {
        val a = JSONArray(s)
        List(a.length()) { i ->
            val o = a.getJSONObject(i)
            val pts = o.getJSONArray("pts")
            Quote(o.getString("s"), o.getString("l"), o.getDouble("p"), o.getDouble("c"),
                List(pts.length()) { pts.getDouble(it) }, o.getString("u"))
        }
    }.getOrDefault(emptyList())

    /** BIST pay piyasası sürekli işlem: hafta içi 10:00–18:00 (İstanbul). Resmî tatiller hesaba katılmaz. */
    fun bistOpen(now: java.time.ZonedDateTime = java.time.ZonedDateTime.now(java.time.ZoneId.of("Europe/Istanbul"))): Boolean {
        val wd = now.dayOfWeek.value <= 5
        val m = now.hour * 60 + now.minute
        return wd && m in (10 * 60)..(18 * 60 + 10)
    }

    fun label(symbol: String): String = when (symbol.uppercase()) {
        "XU100.IS" -> "BIST 100"
        "XU030.IS" -> "BIST 30"
        "USDTRY=X" -> "Dolar"
        "EURTRY=X" -> "Euro"
        "GBPTRY=X" -> "Sterlin"
        "EURUSD=X" -> "EUR/USD"
        "GC=F" -> "Ons altın"
        "SI=F" -> "Gümüş"
        "BZ=F" -> "Brent"
        "BTC-USD" -> "Bitcoin"
        "ETH-USD" -> "Ethereum"
        "^GSPC" -> "S&P 500"
        "^IXIC" -> "Nasdaq"
        else -> symbol.uppercase().removeSuffix(".IS").removeSuffix("=X")
    }

    private fun unit(symbol: String, currency: String): String = when {
        symbol.uppercase().startsWith("XU") -> ""
        currency == "TRY" -> "₺"
        currency == "USD" -> "$"
        currency == "EUR" -> "€"
        else -> ""
    }
}
