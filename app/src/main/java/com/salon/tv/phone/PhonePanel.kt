package com.salon.tv.phone

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.salon.tv.data.AppRepo
import com.salon.tv.data.Store
import com.salon.tv.data.Updater
import com.salon.tv.data.YouTube
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URLDecoder
import kotlin.random.Random

/**
 * Telefondan yönetim paneli: ev ağında küçük bir HTTP sunucusu.
 * Telefonun tarayıcısı TV'deki QR kodla açılır; her istek TV'de görünen 4 haneli PIN ister.
 * Ayarlar, uygulama gizleme/kaldırma ve telefondan APK gönderip TV'ye kurma.
 */
object PhonePanel {
    const val PORT = 8765
    private const val MAX_APK = 300L * 1024 * 1024

    /** Panelden bir şey değişince ana ekran yeniden okusun diye. */
    val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 4)

    private var scope: CoroutineScope? = null
    private var server: ServerSocket? = null
    private var wrongPins = 0
    private var lockedUntil = 0L

    fun pin(store: Store): String = store.panelPin.ifEmpty {
        "%04d".format(Random.nextInt(0, 10_000)).also { store.panelPin = it }
    }

    fun address(): String? = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { it.isSiteLocalAddress }?.hostAddress
    }.getOrNull()

    fun url(): String? = address()?.let { "http://$it:$PORT" }

    fun start(context: Context) {
        if (scope != null) return
        val app = context.applicationContext
        val s = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = s
        s.launch {
            runCatching {
                ServerSocket(PORT).use { ss ->
                    server = ss
                    while (isActive) {
                        val sock = ss.accept()
                        launch { runCatching { handle(app, sock) }; runCatching { sock.close() } }
                    }
                }
            }
        }
    }

    fun stop() {
        runCatching { server?.close() }
        scope?.cancel()
        scope = null
        server = null
    }

    // ---------------------------------------------------------------- HTTP

    private class Req(val method: String, val path: String, val query: Map<String, String>, val headers: Map<String, String>, val input: InputStream)

    private fun readLine(i: InputStream): String {
        val sb = StringBuilder()
        while (true) {
            val c = i.read()
            if (c == -1 || c == '\n'.code) break
            if (c != '\r'.code) sb.append(c.toChar())
            if (sb.length > 8192) throw SocketException("satır çok uzun")
        }
        return sb.toString()
    }

    private fun parse(sock: Socket): Req? {
        val input = BufferedInputStream(sock.getInputStream())
        val first = readLine(input).split(' ')
        if (first.size < 2) return null
        val headers = HashMap<String, String>()
        while (true) {
            val l = readLine(input)
            if (l.isEmpty()) break
            val i = l.indexOf(':')
            if (i > 0) headers[l.substring(0, i).trim().lowercase()] = l.substring(i + 1).trim()
        }
        val full = first[1]
        val path = full.substringBefore('?')
        val query = full.substringAfter('?', "").split('&').filter { '=' in it }.associate {
            URLDecoder.decode(it.substringBefore('='), "UTF-8") to URLDecoder.decode(it.substringAfter('='), "UTF-8")
        }
        return Req(first[0], path, query, headers, input)
    }

    private fun send(out: OutputStream, code: Int, type: String, body: ByteArray) {
        val status = when (code) { 200 -> "OK"; 401 -> "Unauthorized"; 404 -> "Not Found"; 413 -> "Too Large"; 429 -> "Too Many"; else -> "Error" }
        out.write(
            ("HTTP/1.1 $code $status\r\nContent-Type: $type\r\nContent-Length: ${body.size}\r\n" +
                "Cache-Control: no-store\r\nConnection: close\r\n\r\n").toByteArray()
        )
        out.write(body)
        out.flush()
    }

    private fun json(out: OutputStream, code: Int, o: Any) = send(out, code, "application/json; charset=utf-8", o.toString().toByteArray())

    private fun body(r: Req): ByteArray {
        val len = r.headers["content-length"]?.toLongOrNull() ?: 0L
        require(len in 0..65_536) { "gövde çok büyük" }
        val b = ByteArray(len.toInt())
        var read = 0
        while (read < b.size) {
            val n = r.input.read(b, read, b.size - read)
            if (n < 0) break
            read += n
        }
        return b
    }

    private fun handle(ctx: Context, sock: Socket) {
        sock.soTimeout = 30_000
        val r = parse(sock) ?: return
        val out = sock.getOutputStream()
        val store = Store(ctx)

        if (r.method == "GET" && (r.path == "/" || r.path == "/index.html")) {
            send(out, 200, "text/html; charset=utf-8", ctx.assets.open("panel.html").use { it.readBytes() })
            return
        }
        if (!r.path.startsWith("/api/")) return send(out, 404, "text/plain", "Yok".toByteArray())

        // PIN denetimi; art arda 5 yanlışta 1 dakika kilit
        val now = System.currentTimeMillis()
        if (now < lockedUntil) return json(out, 429, JSONObject().put("error", "Çok fazla yanlış PIN. 1 dakika bekle."))
        if (r.headers["x-pin"] != pin(store)) {
            if (++wrongPins >= 5) { lockedUntil = now + 60_000; wrongPins = 0 }
            return json(out, 401, JSONObject().put("error", "PIN yanlış. TV'de Salon › Ayarlar › Telefondan yönet'e bak."))
        }
        wrongPins = 0

        when ("${r.method} ${r.path}") {
            "GET /api/state" -> json(out, 200, state(ctx, store))
            "POST /api/settings" -> {
                val o = JSONObject(String(body(r)))
                if (o.has("name")) store.name = o.getString("name").take(30)
                if (o.has("city") && o.getString("city").isNotBlank()) store.city = o.getString("city").take(60)
                if (o.has("tickers")) store.tickers = o.getString("tickers").split(',').map { it.trim() }
                    .filter { it.isNotEmpty() }.take(Store.MAX_TICKERS)
                changes.tryEmit(Unit)
                json(out, 200, state(ctx, store))
            }
            "POST /api/app" -> {
                val o = JSONObject(String(body(r)))
                val key = o.getString("key")
                val pkg = key.substringBefore('/')
                when (o.getString("action")) {
                    "hide" -> store.hidden = store.hidden + key
                    "show" -> store.hidden = store.hidden - key
                    "uninstall" -> open(ctx, Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")))
                    "disable" -> open(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
                }
                changes.tryEmit(Unit)
                json(out, 200, state(ctx, store))
            }
            "POST /api/apk" -> receiveApk(ctx, r, out)
            "POST /api/interest" -> {
                val o = JSONObject(String(body(r)))
                val q = o.optString("q").trim().take(40)
                when (o.getString("action")) {
                    "add" -> if (q.isNotEmpty()) store.interests = store.interests + q
                    "remove" -> store.interests = store.interests - q
                }
                changes.tryEmit(Unit)
                json(out, 200, state(ctx, store))
            }
            "POST /api/youtube" -> {
                val o = JSONObject(String(body(r)))
                when (o.getString("action")) {
                    "add" -> {
                        val ch = runCatching { runBlocking { YouTube.resolve(o.getString("q")) } }.getOrElse {
                            return json(out, 400, JSONObject().put("error", "Kanal bulunamadı. @kanaladı ya da kanal bağlantısını dene."))
                        }
                        if (store.ytChannels.none { it.id == ch.id }) store.ytChannels = store.ytChannels + ch
                    }
                    "remove" -> store.ytChannels = store.ytChannels.filter { it.id != o.getString("id") }
                }
                changes.tryEmit(Unit)
                json(out, 200, state(ctx, store))
            }
            else -> send(out, 404, "text/plain", "Yok".toByteArray())
        }
    }

    private fun state(ctx: Context, store: Store): JSONObject {
        val apps = runBlocking { AppRepo.load(ctx) }.sortedBy { it.fullLabel.lowercase() }
        val hidden = store.hidden
        return JSONObject()
            .put("name", store.name)
            .put("city", store.city)
            .put("tickers", store.tickers.joinToString(", "))
            .put("interests", JSONArray(store.interests))
            .put("autoInterests", JSONArray(YouTube.autoInterests(store.ytHistory().map { it.first })))
            .put("canInstall", ctx.packageManager.canRequestPackageInstalls())
            .put("channels", JSONArray(store.ytChannels.map { JSONObject().put("id", it.id).put("name", it.name) }))
            .put("apps", JSONArray(apps.map {
                JSONObject().put("key", it.key).put("label", it.fullLabel)
                    .put("hidden", it.key in hidden).put("system", it.system)
            }))
    }

    private fun receiveApk(ctx: Context, r: Req, out: OutputStream) {
        val len = r.headers["content-length"]?.toLongOrNull() ?: -1L
        if (len <= 0 || len > MAX_APK) return json(out, 413, JSONObject().put("error", "Dosya boş ya da 300 MB'tan büyük."))
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
        val f = File(dir, "gelen.apk")
        f.outputStream().use { o ->
            val buf = ByteArray(64 * 1024)
            var left = len
            while (left > 0) {
                val n = r.input.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                if (n < 0) break
                o.write(buf, 0, n)
                left -= n
            }
        }
        // APK aslında bir ZIP: "PK" ile başlamalı
        val magic = f.inputStream().use { val b = ByteArray(2); it.read(b); String(b) }
        if (magic != "PK") return json(out, 400, JSONObject().put("error", "Bu bir APK dosyası değil."))
        val ok = runBlocking { withContext(Dispatchers.Main) { Updater.install(ctx, f) } }
        json(
            out, 200,
            JSONObject().put("ok", ok).put(
                "message",
                if (ok) "TV'de kurulum ekranı açıldı. Kumandayla \"Yükle\"ye bas."
                else "TV'de Salon'a uygulama yükleme izni ver (ekranda açıldı), sonra dosyayı tekrar gönder.",
            ),
        )
    }

    private fun open(ctx: Context, i: Intent) {
        runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

}
