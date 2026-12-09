package com.pip.app.ui

import androidx.compose.runtime.compositionLocalOf

/**
 * One number that adapts illustrations, particles and big spacing to the screen:
 * 1.0 on a typical ~411×890dp phone, down to 0.72 on compact phones, up to 1.3 on large screens.
 * Text keeps its sp sizes (it already follows the user's font setting); content width is capped
 * at 480dp so tablets and foldables don't stretch buttons edge to edge.
 */
fun uiScale(widthDp: Float, heightDp: Float): Float = minOf(widthDp / 411f, heightDp / 890f).coerceIn(0.72f, 1.3f)

val LocalUiScale = compositionLocalOf { 1f }
