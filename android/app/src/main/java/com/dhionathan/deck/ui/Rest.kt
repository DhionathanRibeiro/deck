package com.dhionathan.deck.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.dhionathan.deck.DeckViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val White = Color.White
private val Dim = Color.White.copy(alpha = .5f)
private val Accent = Color(0xFFFF9F5A) // laranja suave: só o ponteiro dos segundos

/**
 * Modo descanso: depois de 3 min sem toque, a tela vira um relógio sobre fundo preto
 * (no OLED o preto fica apagado). Um toque volta ao deck; deslizar para o lado troca o relógio.
 * Tudo muda um pouco de lugar a cada minuto para não marcar a tela.
 */
@Composable
fun RestOverlay(vm: DeckViewModel) {
    val resting by vm.resting.collectAsState()
    AnimatedVisibility(
        resting,
        enter = fadeIn(tween(900)) + scaleIn(tween(1100, easing = FastOutSlowInEasing), initialScale = .96f),
        exit = fadeOut(tween(260)),
    ) { Rest(vm) }
}

@Composable
private fun Rest(vm: DeckViewModel) {
    val style by vm.clockStyle.collectAsState()
    var dir by remember { mutableStateOf(1) }
    var hint by remember { mutableStateOf(true) }
    LaunchedEffect(style) { hint = true; delay(2600); hint = false }

    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(1000L - System.currentTimeMillis() % 1000L) } }
    val minute = now.time / 60_000
    val dx by animateDpAsState((((minute * 37) % 25) - 12).toInt().dp, tween(4000), label = "dx")
    val dy by animateDpAsState((((minute * 53) % 21) - 10).toInt().dp, tween(4000), label = "dy")

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            // um toque acorda (os botões de mídia do estilo Painel consomem o próprio toque)
            .pointerInput(Unit) { detectTapGestures(onTap = { vm.wake() }) }
            // deslizar troca o estilo sem acordar
            .pointerInput(Unit) {
                var acc = 0f
                detectHorizontalDragGestures(
                    onDragStart = { acc = 0f },
                    onDragEnd = {
                        val step = 56.dp.toPx()
                        if (acc <= -step) { dir = 1; vm.setClock(vm.clockStyle.value + 1) }
                        else if (acc >= step) { dir = -1; vm.setClock(vm.clockStyle.value - 1) }
                    },
                ) { ch, d -> ch.consume(); acc += d }
            },
    ) {
        AnimatedContent(
            style, Modifier.fillMaxSize().offset(dx, dy), label = "st",
            transitionSpec = {
                (slideInHorizontally(tween(450)) { it / 4 * dir } + fadeIn(tween(450))) togetherWith
                    (slideOutHorizontally(tween(350)) { -it / 4 * dir } + fadeOut(tween(300)))
            },
        ) { s ->
            when (s) {
                1 -> BoldClock(now)
                2 -> AnalogClock(now)
                3 -> PanelClock(vm, now)
                else -> ThinClock(vm, now)
            }
        }
        // nome do estilo + bolinhas, somem sozinhos
        AnimatedVisibility(hint, Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp), enter = fadeIn(), exit = fadeOut(tween(600))) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(CLOCK_NAMES[style], color = Dim, fontSize = 12.sp)
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(CLOCK_NAMES.size) { i ->
                        val w by animateDpAsState(if (i == style) 16.dp else 5.dp, spring(dampingRatio = .6f, stiffness = 500f), label = "d$i")
                        Box(Modifier.width(w).height(5.dp).background(if (i == style) White.copy(alpha = .8f) else White.copy(alpha = .25f), CircleShape))
                    }
                }
            }
        }
    }
}

private val pt = Locale("pt", "BR")
private fun dateText(d: Date) = SimpleDateFormat("EEEE, d 'de' MMMM", pt).format(d).replaceFirstChar { it.uppercase() }

@Composable
private fun Digits(t: String, size: androidx.compose.ui.unit.TextUnit, weight: FontWeight, spacing: androidx.compose.ui.unit.TextUnit) {
    AnimatedContent(
        t, label = "dg",
        transitionSpec = {
            (slideInVertically(tween(600)) { it / 3 } + fadeIn(tween(600))) togetherWith
                (slideOutVertically(tween(500)) { -it / 3 } + fadeOut(tween(400)))
        },
    ) { s -> Text(s, color = White.copy(alpha = .92f), fontSize = size, fontFamily = Thin, fontWeight = weight, letterSpacing = spacing, maxLines = 1) }
}

/** Fino: hora enorme e leve, data em cima. */
@Composable
private fun ThinClock(vm: DeckViewModel, now: Date) {
    val mixer by vm.client.mixer.collectAsState()
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val big = min(maxWidth * 0.29f, maxHeight * 0.42f).value.sp
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(dateText(now), color = Dim, fontSize = 17.sp)
            Digits(SimpleDateFormat("HH:mm", pt).format(now), big, FontWeight.Light, (-2).sp)
            if (mixer?.playing == true) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Equalizer(White); Text("Tocando no PC", color = Dim, fontSize = 14.sp)
            }
        }
    }
}

/** Grosso: hora e minuto empilhados, bem pesados, ocupando a tela. */
@Composable
private fun BoldClock(now: Date) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val portrait = maxHeight > maxWidth
        if (portrait) {
            val big = min(maxWidth * 0.52f, maxHeight * 0.26f).value.sp
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Digits(SimpleDateFormat("HH", pt).format(now), big, FontWeight.Black, (-4).sp)
                Digits(SimpleDateFormat("mm", pt).format(now), big, FontWeight.Black, (-4).sp)
                Text(dateText(now), color = Dim, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp))
            }
        } else {
            val big = min(maxWidth * 0.3f, maxHeight * 0.55f).value.sp
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Digits(SimpleDateFormat("HH:mm", pt).format(now), big, FontWeight.Black, (-4).sp)
                Text(dateText(now), color = Dim, fontSize = 16.sp)
            }
        }
    }
}

/** Ponteiros: mostrador limpo, ponteiro dos segundos laranja (salta a cada segundo, como relógio de quartzo). */
@Composable
private fun AnalogClock(now: Date) {
    val ms = now.time // atualiza 1x por segundo: redesenhar a cada quadro gastava bateria
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val d = min(maxWidth, maxHeight) * .78f
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(d)) {
                val c = center; val r = size.minDimension / 2
                for (i in 0 until 60) {
                    val major = i % 5 == 0
                    rotate(i * 6f, c) {
                        drawLine(
                            White.copy(alpha = if (major) .85f else .25f),
                            Offset(c.x, c.y - r), Offset(c.x, c.y - r + (if (major) r * .09f else r * .04f)),
                            strokeWidth = if (major) 3.dp.toPx() else 1.5.dp.toPx(), cap = StrokeCap.Round,
                        )
                    }
                }
                val cal = Calendar.getInstance().apply { timeInMillis = ms }
                val sec = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f
                val min = cal.get(Calendar.MINUTE) + sec / 60f
                val hour = (cal.get(Calendar.HOUR) + min / 60f)
                fun hand(deg: Float, len: Float, w: Float, col: Color, tail: Float = 0f) = rotate(deg, c) {
                    drawLine(col, Offset(c.x, c.y + tail), Offset(c.x, c.y - len), strokeWidth = w, cap = StrokeCap.Round)
                }
                hand(hour * 30f, r * .5f, 6.dp.toPx(), White)
                hand(min * 6f, r * .78f, 4.dp.toPx(), White)
                hand(sec * 6f, r * .86f, 1.6.dp.toPx(), Accent, tail = r * .14f)
                drawCircle(Accent, 4.5.dp.toPx(), c)
                drawCircle(Color.Black, 2.dp.toPx(), c)
            }
            Text(dateText(now), color = Dim, fontSize = 15.sp, modifier = Modifier.padding(top = 18.dp))
        }
    }
}

/** Painel: hora de um lado; música (com controles) e desempenho do PC do outro. */
@Composable
private fun PanelClock(vm: DeckViewModel, now: Date) {
    val mixer by vm.client.mixer.collectAsState()
    val stats by vm.client.stats.collectAsState()
    val playing = mixer?.playing == true
    BoxWithConstraints(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
        val portrait = maxHeight > maxWidth
        val clockSize = (if (portrait) maxWidth * .26f else maxHeight * .32f).value.sp
        val clock: @Composable () -> Unit = {
            Column {
                Text(dateText(now), color = Dim, fontSize = 15.sp)
                Digits(SimpleDateFormat("HH:mm", pt).format(now), clockSize, FontWeight.Medium, (-2).sp)
            }
        }
        val side: @Composable (Modifier) -> Unit = { m ->
            Column(m, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.fillMaxWidth().background(Color(0xFF141416), RoundedCornerShape(24.dp)).padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (playing) Equalizer(White) else Icon("music-2", 16.dp, Dim)
                        Text(if (playing) "Tocando no PC" else "Nada tocando", color = White, fontSize = 14.sp, modifier = Modifier.padding(start = 10.dp))
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        Press(Modifier.size(44.dp), { vm.media("prev") }) { Icon("skip-back", 20.dp, White) }
                        Press(Modifier.size(52.dp).background(White, CircleShape), { vm.media("playpause") }) { Icon(if (playing) "pause" else "play", 22.dp, Color.Black) }
                        Press(Modifier.size(44.dp), { vm.media("next") }) { Icon("skip-forward", 20.dp, White) }
                    }
                }
                Column(Modifier.fillMaxWidth().background(Color(0xFF141416), RoundedCornerShape(24.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Bar("CPU", stats?.cpu); Bar("RAM", stats?.ram); Bar("GPU", stats?.gpu); Bar("Disco", stats?.disk)
                }
            }
        }
        if (portrait) Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) { clock(); Spacer(Modifier.height(28.dp)); side(Modifier.fillMaxWidth()) }
        else Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1.1f)) { clock() }
            side(Modifier.weight(1f).fillMaxHeight().padding(vertical = 8.dp))
        }
    }
}

@Composable
private fun Bar(label: String, v: Int?) {
    val f by animateFloatAsState((v ?: 0) / 100f, spring(dampingRatio = 1f, stiffness = 90f), label = "b")
    val col by animateColorAsState(if ((v ?: 0) >= 85) C.err else White, tween(400), label = "bc")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Dim, fontSize = 12.sp, modifier = Modifier.width(44.dp))
        Box(Modifier.weight(1f).height(5.dp).background(White.copy(alpha = .12f), CircleShape)) {
            Box(Modifier.fillMaxWidth(f).height(5.dp).background(col, CircleShape))
        }
        Text(v?.let { "$it%" } ?: "—", color = White, fontSize = 12.sp, modifier = Modifier.width(44.dp).padding(start = 10.dp))
    }
}
