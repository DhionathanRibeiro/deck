package com.dhionathan.deck.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.dhionathan.deck.DeckViewModel
import com.dhionathan.deck.net.PcStats
import com.dhionathan.deck.net.Status
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** Cartão base da tela: vidro branco com sombra no céu; superfície com brilho nos temas escuro/claro. */
fun Modifier.deckCard(shape: Shape = RoundedCornerShape(24.dp)): Modifier =
    if (ThemeState.sky) shadow(10.dp, shape, ambientColor = SkyShadow, spotColor = SkyShadow)
        .background(Color(0xEBFFFFFF), shape).glassEdge(shape)
    else background(C.surface, shape).glassSheen(shape).glassEdge(shape)

/**
 * Tela principal organizada para celular de tela alta (20:9):
 *  retrato  → cabeçalho (hora + ajustes), cartão de mídia/volume, desempenho do PC e a grade embaixo.
 *  deitado  → desempenho fixo na lateral esquerda; hora, mídia e volume numa linha em cima da grade.
 */
@Composable
fun HomeLayout(vm: DeckViewModel, status: Status, onSettings: () -> Unit, deck: @Composable () -> Unit) {
    val online = status is Status.Online
    val perf by vm.perf.collectAsState()
    val live by vm.client.stats.collectAsState()
    val resting by vm.resting.collectAsState()
    val clockStyle by vm.clockStyle.collectAsState()
    var mixer by remember { mutableStateOf(false) }
    // no descanso o deck fica escondido: congela os números para não redesenhar o que ninguém vê
    var stats by remember { mutableStateOf(live) }
    LaunchedEffect(live, resting) { if (!resting) stats = live }

    // volume e "tocando" ficam em dia enquanto o app está na frente
    // (no descanso só o relógio Painel precisa saber se está tocando, e com menos pressa)
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(online, owner, resting, clockStyle) {
        if (!online || (resting && clockStyle != 3)) return@LaunchedEffect
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) { vm.refreshMixer(); delay(if (resting) 6000 else if (mixer) 1500 else 3000) }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        if (!landscape) {
            Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
                Header(status, onSettings, { vm.openControl(true) }, Modifier.padding(top = 14.dp, bottom = 14.dp))
                MediaCard(vm, online, compact = false) { mixer = true }
                AnimatedVisibility(perf, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                    PerfPanel(stats, vertical = false, Modifier.padding(top = 12.dp))
                }
                Box(Modifier.weight(1f).fillMaxWidth()) { deck() }
            }
        } else {
            // Deitado (ex.: 915 × 410 dp): tudo numa coluna lateral e a grade ocupa a altura inteira,
            // então os botões ficam bem maiores.
            Row(Modifier.fillMaxSize().padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 12.dp)) {
                Column(Modifier.width(248.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Clock(Modifier.weight(1f).padding(start = 4.dp), small = true)
                        ControlButton { vm.openControl(true) }
                        SettingsButton(status, onSettings)
                    }
                    MediaCard(vm, online, compact = true) { mixer = true }
                    AnimatedVisibility(
                        perf, Modifier.weight(1f),
                        enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically(),
                    ) { PerfPanel(stats, vertical = true, Modifier.fillMaxSize()) }
                }
                Box(Modifier.weight(1f).fillMaxHeight().padding(start = 8.dp)) { deck() }
            }
        }
    }
    if (mixer) MixerSheet(vm) { mixer = false }
}

// ---------- Cabeçalho ----------

@Composable
private fun Header(status: Status, onSettings: () -> Unit, onControl: () -> Unit, modifier: Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Clock(Modifier.weight(1f), small = false)
        ControlButton(onControl)
        SettingsButton(status, onSettings)
    }
}

/** Abre a tela Controle (mouse e teclado do PC). */
@Composable
private fun ControlButton(onClick: () -> Unit) {
    Press(Modifier.size(46.dp).deckCard(CircleShape), onClick) { Icon("mouse-pointer-2", 19.dp, C.text) }
}

@Composable
private fun Clock(modifier: Modifier, small: Boolean) {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(60_000L - System.currentTimeMillis() % 60_000L) } }
    val pt = Locale("pt", "BR")
    Column(modifier) {
        Text(
            SimpleDateFormat("EEEE, d 'de' MMM", pt).format(now).replace(".", "").replaceFirstChar { it.uppercase() },
            color = C.muted, fontSize = if (small) 11.sp else 13.sp, maxLines = 1,
        )
        AnimatedContent(
            SimpleDateFormat("HH:mm", pt).format(now), label = "hh",
            transitionSpec = {
                (slideInVertically(tween(350)) { it / 2 } + fadeIn(tween(350))) togetherWith
                    (slideOutVertically(tween(300)) { -it / 2 } + fadeOut(tween(250)))
            },
        ) { t ->
            Text(t, color = C.text, fontSize = if (small) 26.sp else 38.sp, fontFamily = Thin, fontWeight = FontWeight.Light, letterSpacing = (-1).sp)
        }
    }
}

/** Botão de ajustes com a bolinha de conexão (verde = conectado). */
@Composable
private fun SettingsButton(status: Status, onClick: () -> Unit) {
    val dot by animateColorAsState(when (status) { is Status.Online -> C.ok; is Status.Connecting -> C.warn; else -> C.err }, tween(400), label = "st")
    Box {
        Press(Modifier.size(46.dp).deckCard(CircleShape), onClick) {
            Icon("settings-2", 20.dp, C.text)
        }
        Box(Modifier.align(Alignment.TopEnd).offset(1.dp, (-1).dp).size(12.dp).background(C.bg, CircleShape).padding(2.dp).background(dot, CircleShape))
    }
}

// ---------- Mídia e volume ----------

@Composable
private fun MediaCard(vm: DeckViewModel, online: Boolean, compact: Boolean, openMixer: () -> Unit) {
    val m by vm.client.mixer.collectAsState()
    val playing = m?.playing == true
    val vol = if (m?.mute == true) 0f else (m?.master ?: 0f)
    val volIcon = when { m == null || m!!.mute || vol <= .001f -> "volume-x"; vol < .5f -> "volume-1"; else -> "volume-2" }
    val shape = RoundedCornerShape(if (compact) 22.dp else 26.dp)
    val dim by animateFloatAsState(if (online) 1f else .4f, tween(300), label = "on")

    if (compact) {
        // coluna lateral (celular deitado): mídia em cima, volume embaixo
        Column(Modifier.fillMaxWidth().deckCard(shape).padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NowPlaying(playing, Modifier)
                Spacer(Modifier.weight(1f))
                Row(Modifier.alpha(dim), verticalAlignment = Alignment.CenterVertically) {
                    BarIcon("skip-back", online) { vm.media("prev") }
                    BarIcon(if (playing) "pause" else "play", online, big = true, style = 2) { vm.media("playpause") }
                    BarIcon("skip-forward", online) { vm.media("next") }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                BarIcon(volIcon, online, onClick = openMixer)
                ThinSlider(vol, { vm.setVolume(null, it) }, Modifier.weight(1f), enabled = online && m != null)
                Text("${(vol * 100).roundToInt()}%", color = C.text, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(40.dp).padding(start = 6.dp))
            }
        }
        return
    }

    Column(Modifier.fillMaxWidth().deckCard(shape).padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NowPlaying(playing, Modifier)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                AnimatedContent(if (!online) "PC desconectado" else if (playing) "Tocando no PC" else "Nada tocando", label = "np") { t ->
                    Text(t, color = C.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }
                Text("Toque no alto-falante para ver cada app", color = C.muted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(Modifier.alpha(dim), verticalAlignment = Alignment.CenterVertically) {
                BarIcon("skip-back", online) { vm.media("prev") }
                BarIcon(if (playing) "pause" else "play", online, big = true, style = 2) { vm.media("playpause") }
                BarIcon("skip-forward", online) { vm.media("next") }
            }
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            BarIcon(volIcon, online, onClick = openMixer)
            ThinSlider(vol, { vm.setVolume(null, it) }, Modifier.weight(1f).padding(horizontal = 4.dp), enabled = online && m != null)
            Text("${(vol * 100).roundToInt()}%", color = C.text, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(44.dp).padding(start = 6.dp))
        }
    }
}

/** Disco com barrinhas dançando quando o PC toca algo; nota musical parada quando não. */
@Composable
private fun NowPlaying(playing: Boolean, modifier: Modifier) {
    Box(modifier.size(42.dp).background(C.field, CircleShape).glassEdge(CircleShape), contentAlignment = Alignment.Center) {
        AnimatedContent(playing, label = "eq") { p -> if (p) Equalizer(C.text) else Icon("music-2", 18.dp, C.muted) }
    }
}

// ---------- Desempenho do PC ----------

@Composable
private fun PerfPanel(s: PcStats?, vertical: Boolean, modifier: Modifier) {
    val items = listOf(
        Triple("CPU", s?.cpu, null as String?),
        Triple("RAM", s?.ram, s?.takeIf { it.ramTotal > 0 }?.let { "%.1f GB".format(Locale("pt", "BR"), it.ramUsed) }),
        Triple("GPU", s?.gpu, null),
        Triple("Disco", s?.disk, s?.diskFree?.let { "$it GB livres" }),
    )
    val shape = RoundedCornerShape(24.dp)
    if (vertical) {
        // lateral do celular deitado: 2 x 2
        Column(modifier.deckCard(shape).padding(vertical = 10.dp), verticalArrangement = Arrangement.SpaceEvenly) {
            items.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { (l, v, sub) -> Gauge(v, l, sub, 54.dp) }
                }
            }
        }
    } else {
        Row(
            modifier.fillMaxWidth().deckCard(shape).padding(vertical = 14.dp, horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) { items.forEach { (l, v, sub) -> Gauge(v, l, sub, 56.dp) } }
    }
}

/** Medidor em arco (270°): anima até o valor novo; fica vermelho acima de 85%. */
@Composable
private fun Gauge(value: Int?, label: String, sub: String?, size: Dp) {
    val v by animateFloatAsState((value ?: 0).coerceIn(0, 100) / 100f, tween(450), label = "g")
    val hot = (value ?: 0) >= 85
    val arc by animateColorAsState(if (hot) C.err else C.text, tween(400), label = "gc")
    val track = C.line
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val w = 4.5.dp.toPx()
                val tl = Offset(w / 2, w / 2)
                val sz = Size(this.size.width - w, this.size.height - w)
                drawArc(track, 135f, 270f, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
                if (v > 0.005f) drawArc(arc, 135f, 270f * v, false, tl, sz, style = Stroke(w, cap = StrokeCap.Round))
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value?.toString() ?: "—", color = C.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                if (value != null) Text("%", color = C.muted, fontSize = 10.sp, modifier = Modifier.padding(bottom = 2.dp))
            }
        }
        Text(label, color = C.text, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.offset(y = (-4).dp))
        Text(sub ?: " ", color = C.muted, fontSize = 9.5.sp, maxLines = 1, modifier = Modifier.offset(y = (-4).dp))
    }
}

// ---------- Pequenos ----------

@Composable
internal fun Icon(name: String, size: Dp, tint: Color) {
    val vec = LineIcons.get(name) ?: return
    Image(rememberVectorPainter(vec), name, Modifier.size(size), colorFilter = ColorFilter.tint(tint))
}

/** Área tocável que afunda e volta com mola. */
@Composable
internal fun Press(modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .88f else 1f, spring(dampingRatio = .45f, stiffness = 500f), label = "p")
    Box(
        modifier.scale(scale).clickable(interactionSource = src, indication = null) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onClick()
        },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Três barrinhas que sobem e descem. */
@Composable
internal fun Equalizer(color: Color) {
    // em passos (~6 por segundo): animação contínua deixava a tela redesenhando o tempo todo enquanto tocava música
    var k by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(170); k++ } }
    val steps = floatArrayOf(.35f, .8f, 1f, .55f, .25f, .7f, .9f, .45f)
    Row(Modifier.height(14.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (i in 0 until 3) {
            val h = steps[(k + i * 3) % steps.size]
            Box(Modifier.width(3.dp).height(14.dp * h).background(color.copy(alpha = .8f), RoundedCornerShape(2.dp)))
        }
    }
}
