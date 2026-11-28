package com.salon.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.salon.tv.BuildConfig
import com.salon.tv.Model
import com.salon.tv.data.Updater
import kotlinx.coroutines.launch

private val CITIES = listOf(
    "İstanbul", "Ankara", "İzmir", "Bursa", "Antalya", "Adana", "Konya", "Gaziantep", "Kocaeli", "Mersin",
    "Kayseri", "Eskişehir", "Samsun", "Trabzon", "Diyarbakır", "Muğla", "Tekirdağ", "Sakarya", "Denizli", "Edirne",
)
private val IDLE = listOf(10, 20, 30, 60, 0)

@Composable
fun SettingsDialog(model: Model, onDismiss: () -> Unit) {
    val store = model.store
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val first = remember { FocusRequester() }
    var city by remember { mutableStateOf(store.city) }
    var use24h by remember { mutableStateOf(store.use24h) }
    var idle by remember { mutableStateOf(store.photoIdleMin) }
    var update by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.width(460.dp).background(Palette.panel, RoundedCornerShape(18.dp)).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Ayarlar", color = Palette.text, fontFamily = DmSerif, fontSize = 28.sp)
            Spacer(Modifier.height(4.dp))
            SettingRow("Şehir", city, Modifier.focusRequester(first)) {
                city = CITIES[(CITIES.indexOf(city) + 1) % CITIES.size]
                store.city = city
                model.cityChanged()
            }
            SettingRow("Saat", if (use24h) "24 saat" else "12 saat") {
                use24h = !use24h; store.use24h = use24h
            }
            SettingRow("Fotoğraf gösterisi", if (idle == 0) "Kapalı" else "$idle dk boşta kalınca") {
                idle = IDLE[(IDLE.indexOf(idle) + 1) % IDLE.size]; store.photoIdleMin = idle
            }
            SettingRow("Güncelleme", update ?: if (model.updateAvailable.isNotEmpty()) "${model.updateAvailable} var · kur" else "Denetle (sürüm ${BuildConfig.VERSION_NAME})") {
                if (update != null && update != "Güncel" && !update!!.startsWith("Olmadı")) return@SettingRow
                update = "Denetleniyor…"
                scope.launch {
                    update = runCatching {
                        val r = Updater.latest() ?: return@runCatching "Olmadı · internet?"
                        if (!Updater.isNewer(r.version, BuildConfig.VERSION_NAME)) return@runCatching "Güncel"
                        update = "İndiriliyor…"
                        val f = Updater.download(ctx, r.apkUrl)
                        if (Updater.install(ctx, f)) "Kurulum ekranı açıldı" else "Olmadı · kurulum izni gerekli"
                    }.getOrElse { "Olmadı · tekrar dene" }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "TV'nin kendi ekran koruyucusunu \"Tarihten kareler\" yapmak için telefonda Termux'ta bir kez çalıştır:\n" +
                    "curl -fsSLO https://raw.githubusercontent.com/${Updater.REPO}/main/kur.sh && bash kur.sh",
                color = Palette.dim, fontFamily = Manrope, fontSize = 11.sp, lineHeight = 15.sp,
            )
        }
    }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
}

@Composable
private fun SettingRow(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
        scale = ClickableSurfaceDefaults.scale(scale = 1f, focusedScale = 1f, pressedScale = 1f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Palette.card,
            focusedContainerColor = Palette.red,
            contentColor = Palette.text,
            focusedContentColor = Color.White,
        ),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontFamily = Manrope, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(value, fontFamily = Manrope, fontSize = 13.sp)
        }
    }
}
