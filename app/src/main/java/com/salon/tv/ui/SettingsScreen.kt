package com.salon.tv.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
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
import com.salon.tv.HomeKeyService
import com.salon.tv.data.AppEntry
import com.salon.tv.data.MarketRepo
import com.salon.tv.data.Store

private enum class Edit { NAME, CITY, TICKERS }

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
        val hiddenApps = allApps.filter { it.key in store.hidden }
        val serviceOn = isServiceEnabled(ctx)
        val isDefault = isDefaultHome(ctx)

        LazyColumn(
            Modifier.widthIn(max = 820.dp),
            contentPadding = PaddingValues(bottom = 48.dp),
        ) {
            section("Kişisel")
            item {
                Row_(
                    "Adın", store.name.ifBlank { "Belirtilmedi" },
                    Modifier.focusRequester(first),
                ) { editing = Edit.NAME }
            }
            item { Row_("Şehir (hava durumu)", store.geo?.name ?: store.city) { editing = Edit.CITY } }

            section("Ana ekran")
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

            section("Gizli uygulamalar")
            if (hiddenApps.isEmpty()) {
                item { Row_("Gizli uygulama yok", "Bir uygulamayı gizlemek için ana ekranda OK tuşuna basılı tut.") {} }
            } else {
                hiddenApps.forEach { app ->
                    item(key = "h_" + app.key) {
                        Row_(app.label, "Göstermek için OK") {
                            store.hidden = store.hidden - app.key; changed()
                        }
                    }
                }
            }

            section("HOME tuşu")
            item {
                Row_(
                    "Erişilebilirlik hizmeti",
                    if (serviceOn) "Açık · HOME tuşu Salon'u açıyor" else "Kapalı · Açmak için OK, sonra \"Salon: HOME tuşu\"",
                ) { open(ctx, Settings.ACTION_ACCESSIBILITY_SETTINGS) }
            }
            item {
                Row_("HOME tuşunu yakala", onOff(store.homeKey)) {
                    store.homeKey = !store.homeKey; changed()
                }
            }
            item {
                Row_(
                    "Varsayılan ana ekran",
                    if (isDefault) "Salon varsayılan ana ekran" else "Google TV ana ekranı varsayılan (HOME tuşu hizmetle yakalanır)",
                ) { open(ctx, Settings.ACTION_HOME_SETTINGS) }
            }

            section("Diğer")
            item {
                Row_("Ekran koruyucu", "\"Salon saat\" ekran koruyucusunu seç") {
                    open(ctx, Settings.ACTION_DREAM_SETTINGS)
                }
            }
            item { Row_("Android TV ayarları", "Sistem ayarlarını aç") { open(ctx, Settings.ACTION_SETTINGS) } }
            item { Row_("Sürüm", BuildConfig.VERSION_NAME) {} }
        }
        }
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

fun isServiceEnabled(ctx: Context): Boolean {
    val me = ComponentName(ctx, HomeKeyService::class.java)
    val enabled = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
    return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
}

fun isDefaultHome(ctx: Context): Boolean {
    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    return ctx.packageManager.resolveActivity(i, 0)?.activityInfo?.packageName == ctx.packageName
}
