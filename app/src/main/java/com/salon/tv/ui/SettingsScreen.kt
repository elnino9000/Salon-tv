package com.salon.tv.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.tv.material3.ListItem
import androidx.tv.material3.Text
import com.salon.tv.BuildConfig
import com.salon.tv.data.HomeKeyAddon
import com.salon.tv.data.AppEntry
import com.salon.tv.data.MarketRepo
import com.salon.tv.data.Store
import com.salon.tv.data.Updater
import com.salon.tv.phone.PhonePanel
import kotlinx.coroutines.launch

private enum class Edit { NAME, CITY, TICKERS }

private sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    class Available(val release: Updater.Release) : UpdateState
    data object Downloading : UpdateState
    class Failed(val message: String) : UpdateState
}

@Composable
fun SettingsScreen(
    store: Store,
    allApps: List<AppEntry>,
    onChanged: () -> Unit,
) {
    val ctx = LocalContext.current
    // Ayar değişince listeyi yeniden çizmek için sayaç
    var rev by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Edit?>(null) }
    var resumes by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumes++ // erişilebilirlik ayarından dönünce durum güncellensin
        onPauseOrDispose { }
    }
    fun changed() {
        rev++; onChanged()
    }

    val scope = rememberCoroutineScope()
    var update by remember {
        mutableStateOf<UpdateState>(UpdateState.Idle)
    }
    var pending by remember { mutableStateOf<UpdateState.Available?>(null) }
    var managing by remember { mutableStateOf<AppEntry?>(null) }
    var showPhone by remember { mutableStateOf(false) }

    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }

    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.bg)
            .padding(start = 64.dp, end = 64.dp, top = 36.dp)
    ) {
        Text("Salon ayarları", fontSize = 30.sp, color = Palette.text, fontWeight = FontWeight.Medium)
        Text("Geri tuşu ile ana ekrana dönersin.", fontSize = 14.sp, color = Palette.dim)
        Spacer(Modifier.height(16.dp))

        // rev/resumes değişince bu blok yeniden okunur (ayarlar SharedPreferences'ta, state değil)
        key(rev, resumes) {
        val addon = HomeKeyAddon.state(ctx)
        val isDefault = isDefaultHome(ctx)

        LazyColumn(
            Modifier.widthIn(max = 820.dp),
            contentPadding = PaddingValues(bottom = 48.dp),
        ) {
            section("Telefondan yönet")
            item {
                Row_(
                    "Telefonla bağlan",
                    (PhonePanel.url()?.let { "$it · PIN ${PhonePanel.pin(store)}" } ?: "TV Wi‑Fi'a bağlı değil") + " · QR kod için OK",
                    Modifier.focusRequester(first),
                ) { showPhone = true }
            }
            item {
                Row_("PIN'i değiştir", "Biri PIN'i öğrendiyse yenisini üret") {
                    store.panelPin = ""; PhonePanel.pin(store); changed()
                }
            }

            section("Kişisel")
            item {
                Row_("Adın", store.name.ifBlank { "Belirtilmedi" }) { editing = Edit.NAME }
            }
            item { Row_("Şehir (hava durumu)", store.geo?.name ?: store.city) { editing = Edit.CITY } }

            section("Ana ekran")
            item {
                Row_("Görünüm", store.layout.label + (if (store.layout.name == "SINEMA") " (büyük görsel + satırlar)" else " (görsel + sağda liste)") + "  ·  Değiştirmek için OK") {
                    store.layout = store.layout.next(); changed()
                }
            }
            item {
                Row_("Tema", store.theme.label + "  ·  Değiştirmek için OK") {
                    store.theme = store.theme.next(); changed()
                }
            }
            item {
                Row_("Piyasa kartları", onOff(store.showMarkets)) {
                    store.showMarkets = !store.showMarkets; changed()
                }
            }
            item {
                Row_("Piyasa sembolleri", store.tickers.joinToString(" · ") { MarketRepo.label(it) }) {
                    editing = Edit.TICKERS
                }
            }
            item {
                Row_("Hava durumu", onOff(store.showWeather)) {
                    store.showWeather = !store.showWeather; changed()
                }
            }
            item {
                Row_("Saat biçimi", if (store.use24h) "24 saat" else "12 saat") {
                    store.use24h = !store.use24h; changed()
                }
            }
            item {
                Row_("Uygulama sıralaması", store.sortMode.label + "  ·  Değiştirmek için OK") {
                    store.sortMode = store.sortMode.next(); changed()
                }
            }

            section("Güncelleme")
            item {
                val txt = when (val u = update) {
                    UpdateState.Idle -> "Sürüm ${BuildConfig.VERSION_NAME} · Denetlemek için OK"
                    UpdateState.Checking -> "Denetleniyor…"
                    UpdateState.UpToDate -> "Sürüm ${BuildConfig.VERSION_NAME} · En güncel sürüm bu"
                    is UpdateState.Available -> "Yeni sürüm ${u.release.version} · İndirip kurmak için OK"
                    UpdateState.Downloading -> "İndiriliyor…"
                    is UpdateState.Failed -> u.message
                }
                Row_("Salon'u güncelle", txt) {
                    when (val u = update) {
                        UpdateState.Checking, UpdateState.Downloading -> {}
                        is UpdateState.Available -> scope.launch {
                            update = UpdateState.Downloading
                            runCatching { Updater.download(ctx, u.release.apkUrl) }
                                .onSuccess { f ->
                                    update = if (Updater.install(ctx, f)) u
                                    else UpdateState.Failed("Önce Salon'a uygulama yükleme izni ver, sonra tekrar OK")
                                    if (update is UpdateState.Failed) pending = u
                                }
                                .onFailure { update = UpdateState.Failed("İndirilemedi: bağlantıyı kontrol et") }
                        }
                        is UpdateState.Failed -> pending?.let { update = it } ?: run { update = UpdateState.Idle }
                        else -> scope.launch {
                            update = UpdateState.Checking
                            val r = Updater.latest()
                            store.lastUpdateCheck = System.currentTimeMillis()
                            update = when {
                                r == null -> UpdateState.Failed("Sürüm bilgisi alınamadı")
                                Updater.isNewer(r.version, BuildConfig.VERSION_NAME) -> {
                                    store.availableUpdate = r.version; UpdateState.Available(r)
                                }
                                else -> {
                                    store.availableUpdate = ""; UpdateState.UpToDate
                                }
                            }
                            onChanged()
                        }
                    }
                }
            }

            section("Uygulamaları yönet")
            item {
                Text(
                    "Gizlenen uygulama ana ekrandan kalkar ama TV'de durur. Kaldırılan uygulama TV'den silinir. " +
                        "Sistem uygulamaları TV'den silinemez; bilgi ekranından \"Devre dışı bırak\" ya da telefon sayfasındaki " +
                        "\"HOME tuşu ve derin temizlik\" adımlarıyla kaldırılabilir.",
                    fontSize = 13.sp,
                    color = Palette.dim,
                    modifier = Modifier.padding(start = 12.dp, bottom = 6.dp),
                )
            }
            allApps.sortedBy { it.fullLabel.lowercase(TR) }.forEach { app ->
                item(key = "a_" + app.key) {
                    val hidden = app.key in store.hidden
                    val kind = if (app.system) "Sistem uygulaması" else "Yüklenen uygulama"
                    Row_(app.fullLabel, (if (hidden) "Gizli" else "Ana ekranda") + " · $kind") { managing = app }
                }
            }

            section("HOME tuşu")
            item {
                Row_(
                    "HOME tuşu eklentisi",
                    when (addon) {
                        HomeKeyAddon.State.ON -> "Açık · HOME tuşu Salon'u açıyor"
                        HomeKeyAddon.State.OFF -> "Kurulu ama kapalı · Açmak için OK, sonra \"Salon: HOME tuşu\""
                        HomeKeyAddon.State.NOT_INSTALLED ->
                            "Kurulu değil · Telefon sayfasındaki \"HOME tuşu ve derin temizlik\" adımlarıyla kurulur"
                    },
                ) {
                    if (addon == HomeKeyAddon.State.NOT_INSTALLED) showPhone = true
                    else open(ctx, Settings.ACTION_ACCESSIBILITY_SETTINGS)
                }
            }
            item {
                Row_(
                    "Varsayılan ana ekran",
                    if (isDefault) "Salon varsayılan ana ekran" else "Google TV ana ekranı varsayılan (HOME tuşu hizmetle yakalanır)",
                ) { open(ctx, Settings.ACTION_HOME_SETTINGS) }
            }

            section("Fotoğraf gösterisi")
            item {
                val m = store.photoIdleMin
                Row_(
                    "Boşta kalınca başlat",
                    (if (m == 0) "Kapalı" else "$m dakika işlem yapılmazsa") + "  ·  Değiştirmek için OK",
                ) {
                    val steps = listOf(10, 20, 30, 60, 0)
                    store.photoIdleMin = steps[(steps.indexOf(m) + 1) % steps.size]; changed()
                }
            }
            item {
                Row_("Şimdi başlat", "Manzaralar, sanat, tarih, uzay, hayvanlar, mimari, Türkiye") {
                    runCatching { ctx.startActivity(Intent(ctx, com.salon.tv.photo.PhotoShowActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
            item {
                Row_("Sistem ekran koruyucusu", "Diğer uygulamalarda da açılsın: listeden \"Salon fotoğrafları\"nı seç") {
                    open(ctx, Settings.ACTION_DREAM_SETTINGS)
                }
            }
            section("Diğer")
            item { Row_("Android TV ayarları", "Sistem ayarlarını aç") { open(ctx, Settings.ACTION_SETTINGS) } }
        }
        }
    }

    if (showPhone) {
        PhoneDialog(
            url = PhonePanel.url(),
            pin = PhonePanel.pin(store),
            welcome = false,
            addon = HomeKeyAddon.state(ctx),
            onHomeKey = { showPhone = false; open(ctx, Settings.ACTION_ACCESSIBILITY_SETTINGS) },
            onDismiss = { showPhone = false },
        )
    }

    managing?.let { app ->
        val hidden = app.key in store.hidden
        ActionDialog(
            title = app.fullLabel,
            actions = buildList {
                add((if (hidden) "Ana ekranda göster" else "Ana ekrandan gizle") to {
                    store.hidden = if (hidden) store.hidden - app.key else store.hidden + app.key
                    managing = null; changed()
                })
                if (!app.system) add("TV'den kaldır" to {
                    managing = null
                    runCatching {
                        ctx.startActivity(
                            Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.pkg}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                })
                add((if (app.system) "Devre dışı bırak (bilgi ekranı)" else "Uygulama bilgileri") to {
                    managing = null
                    runCatching {
                        ctx.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.pkg}"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                })
            },
            onDismiss = { managing = null },
        )
    }

    when (editing) {
        Edit.NAME -> TextDialog("Adın", store.name, "Selamlamada kullanılır. Boş bırakabilirsin.",
            onSave = { store.name = it; editing = null; changed() }, onDismiss = { editing = null })
        Edit.CITY -> TextDialog("Şehir", store.city, "Örnek: İstanbul, Ankara, İzmir, Kadıköy",
            onSave = { if (it.isNotBlank()) store.city = it; editing = null; changed() }, onDismiss = { editing = null })
        Edit.TICKERS -> TextDialog(
            "Piyasa sembolleri",
            store.tickers.joinToString(", "),
            "Virgülle ayır, en fazla 6 (ilk 4'ü üstte). Yahoo Finance sembolleri: XU100.IS, THYAO.IS, USDTRY=X, EURTRY=X, " +
                "GC=F (ons altın), GRAM (gram altın), BTC-USD, ^GSPC",
            onSave = {
                store.tickers = it.split(',').map(String::trim).filter(String::isNotEmpty).take(Store.MAX_TICKERS)
                editing = null; changed()
            },
            onDismiss = { editing = null },
        )
        null -> {}
    }
}

private fun LazyListScope.section(title: String) {
    item(key = "s_$title") {
        Text(
            title,
            fontSize = 14.sp,
            color = Palette.accent,
            modifier = Modifier.padding(top = 18.dp, bottom = 6.dp, start = 12.dp),
        )
    }
}

@Suppress("FunctionName")
@Composable
private fun Row_(title: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    ListItem(
        selected = false,
        onClick = onClick,
        modifier = modifier,
        headlineContent = { Text(title, fontSize = 18.sp) },
        supportingContent = { Text(value, fontSize = 14.sp, color = Palette.dim) },
    )
}

private fun onOff(b: Boolean) = if (b) "Açık" else "Kapalı"

private fun open(ctx: Context, action: String) {
    runCatching { ctx.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .recoverCatching { ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

fun isDefaultHome(ctx: Context): Boolean {
    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    return ctx.packageManager.resolveActivity(i, 0)?.activityInfo?.packageName == ctx.packageName
}
