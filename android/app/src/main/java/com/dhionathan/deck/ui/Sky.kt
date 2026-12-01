package com.dhionathan.deck.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

/**
 * Fundo do tema céu: azul-acinzentado bem claro, com nuvens brancas suaves no alto.
 * Só tons neutros (nada de manchas coloridas); é desenhado uma vez, sem animação, para não pesar.
 */
@Composable
fun SkyBackground() {
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(0f to Color(0xFFD5E1E7), .45f to Color(0xFFE6ECEF), 1f to Color(0xFFF3F5F6)),
        ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            val big = maxOf(w, h)
            // nuvens: manchas brancas desfocadas, mais densas em cima
            cloud(Offset(w * .18f, h * .04f), big * .32f, .85f)
            cloud(Offset(w * .55f, -h * .02f), big * .28f, .7f)
            cloud(Offset(w * .92f, h * .10f), big * .30f, .8f)
            cloud(Offset(w * .38f, h * .20f), big * .22f, .45f)
            cloud(Offset(w * .80f, h * .34f), big * .18f, .3f)
            cloud(Offset(w * .05f, h * .42f), big * .20f, .3f)
        }
    }
}

private fun DrawScope.cloud(c: Offset, r: Float, a: Float) {
    drawCircle(
        Brush.radialGradient(
            0f to Color.White.copy(alpha = a), .45f to Color.White.copy(alpha = a * .55f), 1f to Color.White.copy(alpha = 0f),
            center = c, radius = r,
        ),
        radius = r, center = c,
    )
}

/** Sombra azul-acinzentada dos botões e cartões no tema céu. */
val SkyShadow = Color(0xFF55707F)
