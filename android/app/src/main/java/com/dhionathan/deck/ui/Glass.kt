package com.dhionathan.deck.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/** O que fica atrás dos painéis de vidro (a grade). Fornecido em DeckApp. */
val LocalHaze = staticCompositionLocalOf<HazeState?> { null }

private val l get() = ThemeState.light
private val sheenTop get() = if (l) Color.White.copy(alpha = .45f) else Color.White.copy(alpha = .075f)
private val edgeTop get() = if (l) Color.White.copy(alpha = .95f) else Color.White.copy(alpha = .14f)
private val edgeBottom get() = if (l) Color.Black.copy(alpha = .07f) else Color.White.copy(alpha = .04f)

/** Borda de vidro: mais clara em cima (luz), quase invisível embaixo. */
fun Modifier.glassEdge(shape: Shape): Modifier =
    border(1.dp, Brush.verticalGradient(listOf(edgeTop, edgeBottom)), shape)

/** Brilho de vidro por cima da cor do botão, sem mudar a cor. */
fun Modifier.glassSheen(shape: Shape): Modifier =
    background(Brush.linearGradient(0f to sheenTop, 0.5f to Color.Transparent), shape)

/** Painel flutuante (avisos, faixa de mover): desfoca o que está atrás no Android 12+. */
@Composable
fun Modifier.glassPanel(shape: Shape): Modifier {
    val haze = LocalHaze.current
    val tint = if (l) Color.White.copy(alpha = .6f) else C.surface.copy(alpha = .55f)
    val base = clip(shape)
    val blurred = if (haze != null) base.hazeEffect(
        haze,
        HazeStyle(backgroundColor = C.bg, tints = listOf(HazeTint(tint)), blurRadius = 22.dp, noiseFactor = 0f, fallbackTint = HazeTint(C.chip)),
    ) else base.background(C.chip)
    return blurred.glassEdge(shape)
}
