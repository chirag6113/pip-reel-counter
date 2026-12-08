package com.pip.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.pip.app.R

object Pc {
    val Bg = Color(0xFF0B0A09)
    val Raised = Color(0xFF15120F)
    val Card = Color(0xFF1D1915)
    val CardHover = Color(0xFF26211B)
    val Stroke = Color(0xFF2C2620)
    val StrokeStrong = Color(0xFF40382F)
    val Text = Color(0xFFF7F1E8)
    val Text2 = Color(0xFFB1A797)
    val Muted = Color(0xFF6F665B)
    val OnAccent = Color(0xFF3A2208)
    val AmberLight = Color(0xFFFFE1A3)
    val Amber = Color(0xFFFFB45E)
    val AmberDeep = Color(0xFFE5892D)
    val AmberTint = Color(0xFF3A2A16)
    val Coral = Color(0xFFFF5A5F)
    val CoralTint = Color(0xFF3A1718)
    val Mint = Color(0xFF6FE3A5)
    val Lilac = Color(0xFFA795FF)
    val Cream = Color(0xFFF2EEE6)
}

@OptIn(ExperimentalTextApi::class)
private fun vf(res: Int, w: Int) = Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

val Display = FontFamily(vf(R.font.bricolage, 600), vf(R.font.bricolage, 700), vf(R.font.bricolage, 800))
val Body = FontFamily(vf(R.font.instrument, 400), vf(R.font.instrument, 500), vf(R.font.instrument, 600), vf(R.font.instrument, 700))

object Type {
    val hero = TextStyle(fontFamily = Display, fontWeight = FontWeight(800), fontSize = 64.sp, letterSpacing = (-0.04).em, lineHeight = 64.sp)
    val display = TextStyle(fontFamily = Display, fontWeight = FontWeight(800), fontSize = 40.sp, letterSpacing = (-0.03).em, lineHeight = 44.sp)
    val h1 = TextStyle(fontFamily = Display, fontWeight = FontWeight(700), fontSize = 28.sp, letterSpacing = (-0.02).em, lineHeight = 33.sp)
    val h2 = TextStyle(fontFamily = Display, fontWeight = FontWeight(700), fontSize = 22.sp, letterSpacing = (-0.01).em, lineHeight = 27.sp)
    val bodyL = TextStyle(fontFamily = Body, fontWeight = FontWeight(500), fontSize = 18.sp, lineHeight = 25.sp)
    val body = TextStyle(fontFamily = Body, fontWeight = FontWeight(400), fontSize = 15.sp, lineHeight = 21.sp)
    val label = TextStyle(fontFamily = Body, fontWeight = FontWeight(600), fontSize = 16.sp)
    val caption = TextStyle(fontFamily = Body, fontWeight = FontWeight(500), fontSize = 12.sp, letterSpacing = 0.02.em)
}
