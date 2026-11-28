package com.salon.tv.ui

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.salon.tv.R

// ---------------------------------------------------------------- Yazı tipleri (uygulamaya gömülü, OFL)

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, vararg weights: Int) = FontFamily(
    weights.map { w -> Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w))) }
)

val Manrope = variable(R.font.manrope, 400, 500, 600, 700, 800)
val DmSerif = FontFamily(Font(R.font.dm_serif))
