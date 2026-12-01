package com.dhionathan.deck.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.scaleOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dhionathan.deck.DeckViewModel
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

@Composable
fun DeckApp(vm: DeckViewModel) {
    val ctx = LocalContext.current
    remember { LineIcons.load(ctx) }
    val light = ThemeState.light
    val scheme = if (light) lightColorScheme(background = C.bg, surface = C.surface, primary = C.accent)
    else darkColorScheme(background = C.bg, surface = C.surface, primary = C.accent)

    MaterialTheme(colorScheme = scheme, typography = DeckTypography) {
        ProvideTextStyle(TextStyle(fontFamily = Inter, color = C.text)) {
            val paired by vm.paired.collectAsState()
            val haze = remember { HazeState() }
            CompositionLocalProvider(LocalHaze provides haze) {
                Box(Modifier.fillMaxSize().background(C.bg)) {
                    // a tela inteira é o que aparece desfocado atrás dos painéis de vidro
                    Box(Modifier.fillMaxSize().hazeSource(haze)) {
                        if (ThemeState.sky) SkyBackground()
                        Crossfade(paired, animationSpec = tween(250), label = "tela") { p -> if (p) DeckScreen(vm) else PairScreen(vm) }
                    }
                    MoveBanner(vm, Modifier.align(Alignment.TopCenter))
                    ControlOverlay(vm)
                    Toast(vm, Modifier.align(Alignment.BottomCenter))
                    RestOverlay(vm)
                    Splash()
                }
            }
        }
    }
}

/** Abertura: a logo dh (PNG original) aparece e some. Só se o arquivo já estiver no projeto. */
@Composable
private fun Splash() {
    val ctx = LocalContext.current
    val res = remember { logoRes(ctx) }
    var show by rememberSaveable { mutableStateOf(res != 0) }
    if (res == 0) return
    LaunchedEffect(Unit) { delay(900); show = false }
    AnimatedVisibility(show, enter = fadeIn(), exit = fadeOut(tween(450))) {
        Box(Modifier.fillMaxSize().background(Color(0xFF0B0B0C)), contentAlignment = Alignment.Center) {
            androidx.compose.animation.AnimatedVisibility(true, enter = fadeIn(tween(400)) + scaleIn(tween(500), 0.94f)) {
                Image(painterResource(res), "dh", Modifier.sizeIn(maxWidth = 140.dp, maxHeight = 140.dp))
            }
        }
    }
}

@Composable
private fun Toast(vm: DeckViewModel, modifier: Modifier) {
    val msg by vm.toast.collectAsState()
    LaunchedEffect(msg) { if (msg != null) { delay(2200); vm.toast.value = null } }
    AnimatedVisibility(
        msg != null, modifier.padding(bottom = 28.dp),
        enter = fadeIn(tween(200)) + slideInVertically(spring(dampingRatio = .7f, stiffness = 500f)) { it } + scaleIn(spring(dampingRatio = .6f, stiffness = 500f), .85f),
        exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { it / 2 } + scaleOut(tween(220), .9f),
    ) {
        Text(
            msg ?: "",
            fontSize = 13.sp,
            color = if (ThemeState.sky) Color.White else C.text,
            modifier = (if (ThemeState.sky) Modifier.background(C.text, RoundedCornerShape(50)) else Modifier.glassPanel(RoundedCornerShape(50)))
                .padding(horizontal = 18.dp, vertical = 10.dp),
        )
    }
}

/** Faixa do modo "mover" (segurar › Mover): vidro por cima da grade. */
@Composable
private fun MoveBanner(vm: DeckViewModel, modifier: Modifier) {
    val moving by vm.moving.collectAsState()
    AnimatedVisibility(
        moving != null, modifier.padding(top = 10.dp),
        enter = fadeIn(tween(200)) + slideInVertically(spring(dampingRatio = .7f, stiffness = 500f)) { -it },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { -it },
    ) {
        Row(
            Modifier.glassPanel(RoundedCornerShape(50)).padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Toque onde colocar", color = C.text, fontSize = 13.sp)
            Spacer(Modifier.width(8.dp))
            TextButton({ vm.moving.value = null }) { Text("Cancelar", color = C.muted, fontSize = 13.sp) }
        }
    }
}
