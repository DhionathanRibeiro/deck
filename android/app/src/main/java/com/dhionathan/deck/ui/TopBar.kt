package com.dhionathan.deck.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.dhionathan.deck.DeckViewModel
import com.dhionathan.deck.net.MixApp
import com.dhionathan.deck.net.Status
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Ícone da barra: afunda ao tocar e volta com uma mola; troca de ícone com fade + escala. */
@Composable
internal fun BarIcon(name: String, enabled: Boolean, big: Boolean = false, style: Int = 0, onClick: () -> Unit) {
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) .8f else 1f,
        if (pressed) spring(stiffness = Spring.StiffnessHigh) else spring(dampingRatio = .45f, stiffness = 500f), label = "s",
    )
    val glow by animateFloatAsState(if (pressed) 1f else 0f, tween(if (pressed) 80 else 320), label = "g")
    val disc = if (style == 2) 46.dp else 40.dp
    Box(
        Modifier.size(if (style == 0) 40.dp else disc).scale(if (style == 0) 1f else scale)
            .then(
                when (style) {
                    1 -> Modifier.shadow(4.dp, CircleShape, ambientColor = SkyShadow, spotColor = SkyShadow)
                        .background(Color(0xD9FFFFFF), CircleShape).glassEdge(CircleShape)
                    2 -> Modifier.shadow(8.dp, CircleShape, ambientColor = SkyShadow, spotColor = SkyShadow).background(C.text, CircleShape)
                    else -> Modifier
                },
            )
            .clickable(enabled = enabled, interactionSource = src, indication = null) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(36.dp).scale(.6f + .4f * glow).alpha(glow).background((if (style == 2) C.bg else C.text).copy(alpha = .1f), CircleShape))
        AnimatedContent(
            name, Modifier.scale(if (style == 0) scale else 1f), label = "i",
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(spring(dampingRatio = .55f, stiffness = 600f), .6f)) togetherWith
                    (fadeOut(tween(120)) + scaleOut(tween(120), .6f))
            },
        ) { n ->
            val vec = LineIcons.get(n)
            if (vec != null) Image(
                rememberVectorPainter(vec), n, Modifier.size(if (big) 22.dp else if (style == 1) 17.dp else 19.dp),
                colorFilter = ColorFilter.tint(if (style == 2) C.bg else C.text),
            )
        }
    }
}

@Composable
private fun Clock(modifier: Modifier, showDate: Boolean) {
    var now by remember { mutableStateOf(java.util.Date()) }
    LaunchedEffect(Unit) { while (true) { now = java.util.Date(); delay(1000L - System.currentTimeMillis() % 1000L) } }
    val pt = java.util.Locale("pt", "BR")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        // o minuto novo sobe e o antigo sai por cima
        AnimatedContent(
            java.text.SimpleDateFormat("HH:mm", pt).format(now), label = "h",
            transitionSpec = {
                (slideInVertically(tween(350)) { it / 2 } + fadeIn(tween(350))) togetherWith
                    (slideOutVertically(tween(300)) { -it / 2 } + fadeOut(tween(250)))
            },
        ) { t ->
            if (ThemeState.sky) Text(t, color = C.text, fontSize = 28.sp, fontFamily = Thin, fontWeight = FontWeight.Light, letterSpacing = (-0.5).sp)
            else Text(t, color = C.text, fontSize = 18.sp, fontWeight = FontWeight.Medium)
        }
        if (showDate) Text(
            java.text.SimpleDateFormat("EEE, d MMM", pt).format(now).replace(".", ""),
            color = C.muted, fontSize = 10.5.sp, maxLines = 1,
        )
    }
}

/**
 * Barra de volume fina: toca ou arrasta em qualquer ponto. Ao segurar, engrossa e a bolinha cresce;
 * um toque desliza até o ponto; vibra de leve ao chegar em 0% e 100%.
 */
@Composable
internal fun ThinSlider(value: Float, onChange: (Float) -> Unit, modifier: Modifier, enabled: Boolean = true, dim: Boolean = false) {
    val view = LocalView.current
    val change by rememberUpdatedState(onChange)
    var w by remember { mutableStateOf(0) }
    var held by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    var last by remember { mutableStateOf(-1f) }
    fun emit(x: Float) {
        if ((x == 0f || x == 1f) && x != last) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        last = x; change(x)
    }
    val v by animateFloatAsState(
        value.coerceIn(0f, 1f), if (moving) snap() else spring(dampingRatio = 1f, stiffness = 380f), label = "v",
    )
    val track by animateDpAsState(if (held) 7.dp else 4.dp, spring(dampingRatio = .6f, stiffness = 700f), label = "t")
    val thumb by animateDpAsState(if (held) 20.dp else 13.dp, spring(dampingRatio = .5f, stiffness = 600f), label = "b")
    val fill by animateColorAsState(
        (if (dim) C.muted else C.text).copy(alpha = if (enabled) 1f else .4f), tween(250), label = "c",
    )
    Box(
        modifier.height(36.dp).onSizeChanged { w = it.width }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    held = true
                    emit((down.position.x / size.width).coerceIn(0f, 1f))
                    drag(down.id) { c -> c.consume(); moving = true; emit((c.position.x / size.width).coerceIn(0f, 1f)) }
                    held = false; moving = false
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(track).background(C.line, CircleShape))
        Box(Modifier.fillMaxWidth(v).height(track).background(fill, CircleShape))
        Box(
            Modifier.offset {
                val t = thumb.roundToPx()
                IntOffset((v * w - t / 2f).roundToInt().coerceIn(0, (w - t).coerceAtLeast(0)), 0)
            }.size(thumb).background(if (enabled) fill else C.line, CircleShape),
        )
    }
}

/** Volume de cada app com som no PC. Tocar no ícone silencia. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MixerSheet(vm: DeckViewModel, close: () -> Unit) {
    val mixer by vm.client.mixer.collectAsState()
    ModalBottomSheet(
        onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = C.surface, dragHandle = null, shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).animateContentSize(spring(stiffness = 400f))
                .padding(horizontal = 24.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(36.dp, 4.dp).background(C.line, CircleShape))
            Spacer(Modifier.height(10.dp))
            Text("Volume", color = C.text, fontSize = 22.sp, fontFamily = Thin, fontWeight = FontWeight.Light)
            Spacer(Modifier.height(8.dp))
            val m = mixer
            if (m == null) { Text("Carregando…", color = C.muted, fontSize = 14.sp); return@Column }
            VolumeCard(m.master, m.mute, { vm.toggleMute(null) }, { vm.setVolume(null, it) })
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Apps", color = C.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                Text("${m.apps.size} com som", color = C.muted, fontSize = 12.sp)
            }
            if (m.apps.isEmpty()) Text("Nenhum app com som aberto no PC agora.", color = C.muted, fontSize = 14.sp)
            m.apps.forEach { a ->
                MixRow(a.name, a.vol, a.mute, a.active, { vm.toggleMute(a.id) }, { vm.setVolume(a.id, it) }) { AppIcon(a, vm) }
            }
            Spacer(Modifier.height(8.dp))
            Text("Toque no ícone para silenciar.", color = C.muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun MixRow(
    name: String, vol: Float, mute: Boolean, active: Boolean,
    onMute: () -> Unit, onChange: (Float) -> Unit, icon: @Composable () -> Unit,
) {
    val view = LocalView.current
    val muteAlpha by animateFloatAsState(if (mute) .35f else 1f, tween(220), label = "m")
    val muteScale by animateFloatAsState(if (mute) .88f else 1f, spring(dampingRatio = .45f, stiffness = 500f), label = "ms")
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            Modifier.size(42.dp).background(C.field, CircleShape).glassEdge(CircleShape)
                .clickable { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onMute() }
                .alpha(muteAlpha).scale(muteScale),
            contentAlignment = Alignment.Center,
        ) { icon() }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(name, color = C.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (mute) "Mudo" else if (active) "Tocando agora" else "Em silêncio", color = C.muted, fontSize = 11.5.sp)
                }
                Text(if (mute) "—" else "${(vol * 100).roundToInt()}%", color = C.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
            ThinSlider(if (mute) 0f else vol, onChange, Modifier.fillMaxWidth(), dim = mute)
        }
    }
}

@Composable
private fun AppIcon(a: MixApp, vm: DeckViewModel, size: Dp = 26.dp) {
    val b64 = vm.client.mixIcons[a.id]
    val bmp = if (b64 != null) IconCache.get("mix:" + a.id, b64) else null
    if (bmp != null) Image(bmp, a.name, Modifier.size(size))
    else Text(a.name.take(1).uppercase(), color = C.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
}



/** Cartão do volume geral: número grande e fino; no tema céu é vidro branco com brilho iridescente. */
@Composable
private fun VolumeCard(vol: Float, mute: Boolean, onMute: () -> Unit, onChange: (Float) -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    val sky = ThemeState.sky
    val view = LocalView.current
    val shown by animateFloatAsState(if (mute) 0f else vol, spring(dampingRatio = 1f, stiffness = 300f), label = "vc")
    Box(
        Modifier.fillMaxWidth()
            .then(if (sky) Modifier.shadow(14.dp, shape, ambientColor = SkyShadow, spotColor = SkyShadow) else Modifier)
            .background(if (sky) Color.White else C.field, shape)
            .then(if (sky) Modifier.background(Brush.linearGradient(C.iris, start = Offset(0f, 0f), end = Offset.Infinite), shape) else Modifier)
            .glassSheen(shape).glassEdge(shape),
    ) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Volume do PC", color = C.muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Box(
                    Modifier.background(if (mute) C.text else Color.Transparent, RoundedCornerShape(50))
                        .border(1.dp, if (mute) C.text else C.line, RoundedCornerShape(50))
                        .clickable { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onMute() }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) { Text(if (mute) "Mudo" else "Silenciar", color = if (mute) C.bg else C.text, fontSize = 12.sp, fontWeight = FontWeight.Medium) }
            }
            Text(
                "${(shown * 100).roundToInt()}%", color = C.text, fontSize = 44.sp, fontFamily = Thin,
                fontWeight = FontWeight.Light, letterSpacing = (-1).sp, modifier = Modifier.padding(top = 4.dp),
            )
            ThinSlider(if (mute) 0f else vol, onChange, Modifier.fillMaxWidth(), dim = mute)
        }
    }
}
