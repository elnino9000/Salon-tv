package com.salon.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.salon.tv.data.AppEntry

/** Tüm uygulamalar: yumuşak kare simgeler, adları her zaman görünür. Geri ile ana ekrana döner. */
@Composable
fun AllAppsScreen(apps: List<AppEntry>, onLaunch: (AppEntry) -> Unit, onMenu: (AppEntry) -> Unit) {
    val first = remember { FocusRequester() }
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1A1424), Color(0xFF08060E))))
            .padding(start = 42.dp, end = 42.dp, top = 30.dp)
    ) {
        Text("Uygulamalar", fontFamily = Outfit, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, color = Color.White)
        Text(
            "OK ile aç · basılı tut: taşı, gizle, kaldır · Geri ile ana ekran",
            fontFamily = Outfit, fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(7),
            contentPadding = PaddingValues(top = 12.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(apps, key = { _, a -> a.key }) { i, app ->
                AppTile(
                    app.fullLabel, 64.dp, false,
                    if (i == 0) Modifier.focusRequester(first) else Modifier,
                    onClick = { onLaunch(app) }, onLongClick = { onMenu(app) },
                    shape = RoundedCornerShape(18.dp), alwaysLabel = true,
                ) { AppIcon(app) }
            }
        }
    }
    LaunchedEffect(apps.isNotEmpty()) { runCatching { first.requestFocus() } }
}
