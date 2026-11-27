package com.salon.tv.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Button
import androidx.tv.material3.OutlinedButton
import androidx.tv.material3.Text
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.salon.tv.data.HomeKeyAddon

fun qrBitmap(text: String, size: Int = 360): ImageBitmap {
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to 1))
    val px = IntArray(size * size) { i -> if (m[i % size, i / size]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
    return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/**
 * Telefonla okutulacak QR kod, adres ve PIN.
 * İlk açılışta "hoş geldin" olarak, sonra Ayarlar › Telefondan yönet'ten açılır.
 */
@Composable
fun PhoneDialog(
    url: String?,
    pin: String,
    welcome: Boolean,
    addon: HomeKeyAddon.State,
    onHomeKey: () -> Unit,
    onDismiss: () -> Unit,
) {
    val first = remember { FocusRequester() }
    val qr = remember(url) { url?.let { qrBitmap(it) } }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Row(
            Modifier
                .width(760.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Palette.card)
                .padding(28.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (qr != null) {
                Image(
                    qr, "QR kod", filterQuality = FilterQuality.None,
                    modifier = Modifier.size(230.dp).clip(RoundedCornerShape(12.dp)),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (welcome) "Salon'a hoş geldin" else "Telefondan yönet",
                    fontSize = 26.sp, color = Palette.accent, fontWeight = FontWeight.Medium,
                )
                Text(
                    "Telefonun kamerasıyla QR kodu okut. Açılan sayfadan adını, şehrini, piyasaları ayarla, " +
                        "uygulamaları gizle ya da kaldır, telefondan TV'ye APK gönderip kur.",
                    fontSize = 15.sp, color = Palette.text,
                )
                if (url == null) {
                    Text("TV Wi‑Fi'a bağlı görünmüyor.", fontSize = 15.sp, color = Palette.down)
                } else {
                    Text("Adres: $url", fontSize = 15.sp, color = Palette.dim)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("PIN", fontSize = 15.sp, color = Palette.dim)
                    Spacer(Modifier.width(12.dp))
                    Text(pin, fontSize = 34.sp, color = Palette.text, fontWeight = FontWeight.Bold, letterSpacing = 6.sp)
                }
                Text("Telefon ve TV aynı Wi‑Fi'da olmalı. Sayfa yalnızca ev ağından açılır.", fontSize = 12.sp, color = Palette.dim)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (addon == HomeKeyAddon.State.OFF) {
                        Button(onClick = onHomeKey, modifier = Modifier.focusRequester(first)) {
                            Text("HOME tuşunu Salon'a bağla")
                        }
                        OutlinedButton(onClick = onDismiss) { Text("Sonra") }
                    } else {
                        Button(onClick = onDismiss, modifier = Modifier.focusRequester(first)) { Text("Tamam") }
                    }
                }
                when (addon) {
                    HomeKeyAddon.State.OFF -> Text(
                        "Açılan listede \"Salon: HOME tuşu\"nu bul ve aç. Böylece HOME'a basınca reklamlı Google TV ekranı yerine Salon gelir.",
                        fontSize = 12.sp, color = Palette.dim,
                    )
                    HomeKeyAddon.State.NOT_INSTALLED -> Text(
                        "HOME tuşunun Salon'u açması için telefon sayfasındaki \"HOME tuşu ve derin temizlik\" bölümünü izle. " +
                            "O zamana kadar Salon'u Google TV'nin uygulamalar satırından açabilirsin.",
                        fontSize = 12.sp, color = Palette.dim,
                    )
                    HomeKeyAddon.State.ON -> {}
                }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
}

