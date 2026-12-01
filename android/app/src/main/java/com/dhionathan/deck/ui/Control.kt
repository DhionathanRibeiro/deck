package com.dhionathan.deck.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dhionathan.deck.DeckViewModel
import kotlin.math.abs
import kotlin.math.max

/**
 * Tela Controle: o celular vira touchpad e teclado do PC.
 * Mouse: 1 dedo move, toque = clique, toque com 2 dedos = botão direito, 2 dedos arrastando = rolar.
 * Teclado: o teclado do próprio celular digita direto no PC (com acento, correção e voz),
 * mais Ctrl/Alt/Shift/Win, setas, F1–F12 e atalhos prontos.
 */
@Composable
fun ControlOverlay(vm: DeckViewModel) {
    val open by vm.control.collectAsState()
    AnimatedVisibility(
        open,
        enter = slideInVertically(spring(dampingRatio = .85f, stiffness = 380f)) { it / 3 } + fadeIn(tween(220)),
        exit = slideOutVertically(tween(240)) { it / 3 } + fadeOut(tween(200)),
    ) { Control(vm) }
}

private const val BASE = "​​" // dois caracteres invisíveis: deixam o "apagar" funcionar com o campo "vazio"

@Composable
private fun Control(vm: DeckViewModel) {
    var tab by remember { mutableStateOf(0) }
    var holding by remember { mutableStateOf(false) }
    val mods = remember { mutableStateListOf<String>() }
    var echo by remember { mutableStateOf("") }
    val kb = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    var tf by remember { mutableStateOf(TextFieldValue(BASE, TextRange(BASE.length))) }

    fun close() { if (holding) vm.click("left", "up"); kb?.hide(); vm.openControl(false) }
    BackHandler { close() }
    DisposableEffect(Unit) { onDispose { if (holding) vm.click("left", "up") } }

    fun sendKey(k: String) {
        vm.key((mods + k).joinToString("+"))
        mods.clear()
    }
    fun showKeyboard() { runCatching { focus.requestFocus() }; kb?.show() }

    Box(Modifier.fillMaxSize().background(C.bg)) {
        if (ThemeState.sky) SkyBackground()
        Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp, vertical = 14.dp)) {
            // topo: fechar · abas · teclado do celular
            Row(verticalAlignment = Alignment.CenterVertically) {
                Press(Modifier.size(44.dp).deckCard(CircleShape), { close() }) { Icon("x", 19.dp, C.text) }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Tabs(listOf("Mouse", "Teclado"), tab) { tab = it; if (it == 1) showKeyboard() }
                }
                Press(Modifier.size(44.dp).deckCard(CircleShape), { showKeyboard() }) { Icon("keyboard", 19.dp, C.text) }
            }
            Spacer(Modifier.height(14.dp))

            // campo invisível que recebe o teclado do celular e manda a diferença para o PC
            BasicTextField(
                tf,
                onValueChange = { nv ->
                    val old = tf.text; val new = nv.text
                    var p = 0
                    while (p < old.length && p < new.length && old[p] == new[p]) p++
                    val back = old.length - p
                    val ins = new.substring(p)
                    if (mods.isNotEmpty() && back == 0 && ins.length == 1 && ins != "\n") {
                        sendKey(ins.lowercase()) // Ctrl + letra vira atalho
                    } else {
                        vm.type(ins, back)
                        echo = (echo.dropLast(back.coerceAtMost(echo.length)) + ins.replace("\n", " ⏎ ")).takeLast(80)
                    }
                    tf = if (new.length < 2 || new.length > 40 || !new.startsWith(BASE) || ins.contains('\n'))
                        TextFieldValue(BASE, TextRange(BASE.length)) else nv
                },
                modifier = Modifier.focusRequester(focus).size(1.dp).alpha(0f),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences, autoCorrectEnabled = true,
                    keyboardType = KeyboardType.Text, imeAction = ImeAction.None,
                ),
                textStyle = TextStyle(color = Color.Transparent),
            )

            AnimatedContent(
                tab, Modifier.weight(1f), label = "tab",
                transitionSpec = {
                    val d = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(tween(320)) { it / 5 * d } + fadeIn(tween(320))) togetherWith
                        (slideOutHorizontally(tween(260)) { -it / 5 * d } + fadeOut(tween(200)))
                },
            ) { t ->
                if (t == 0) MouseTab(vm, holding) { holding = it; vm.click("left", if (it) "down" else "up") }
                else KeysTab(vm, mods, echo, ::sendKey, ::showKeyboard)
            }
        }
    }
}

// ---------- Mouse ----------

@Composable
private fun MouseTab(vm: DeckViewModel, holding: Boolean, setHold: (Boolean) -> Unit) {
    val view = LocalView.current
    var speed by remember { mutableStateOf(1) } // 0 lenta, 1 normal, 2 rápida
    var used by remember { mutableStateOf(false) }
    var touching by remember { mutableStateOf(false) }
    val glow by animateColorAsState(if (touching) C.text.copy(alpha = .06f) else Color.Transparent, tween(200), label = "pad")
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth().deckCard(RoundedCornerShape(28.dp))) {
            // área do touchpad
            Box(
                Modifier.fillMaxSize().background(glow, RoundedCornerShape(28.dp))
                    .pointerInput(speed) {
                        val sens = listOf(.7f, 1.05f, 1.6f)[speed]
                        awaitEachGesture {
                            val first = awaitFirstDown(requireUnconsumed = false)
                            touching = true; used = true
                            val t0 = first.uptimeMillis
                            var maxP = 1; var travel = 0f
                            while (true) {
                                val ev = awaitPointerEvent()
                                val down = ev.changes.filter { it.pressed }
                                if (down.isEmpty()) {
                                    val dur = ev.changes.maxOf { it.uptimeMillis } - t0
                                    if (travel < 20f && dur < 300) {
                                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        vm.click(if (maxP >= 2) "right" else "left")
                                    }
                                    break
                                }
                                maxP = max(maxP, down.size)
                                if (down.size == 1 && maxP == 1) {
                                    val d = down[0].positionChange()
                                    val dist = d.getDistance()
                                    travel += dist
                                    val acc = sens * (1f + (dist / 16f).coerceAtMost(2.2f)) // mais rápido = vai mais longe
                                    vm.mouseMove(d.x * acc, d.y * acc)
                                } else if (down.size >= 2) {
                                    val dy = down.map { it.positionChange().y }.average().toFloat()
                                    travel += abs(dy)
                                    vm.wheel(dy * 3.2f) // dedos sobem = página desce (como no celular)
                                }
                                ev.changes.forEach { it.consume() }
                            }
                            touching = false
                        }
                    },
            ) {
                if (!used) Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon("mouse-pointer-2", 28.dp, C.muted)
                    Text("Deslize para mover", color = C.muted, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp))
                    Text("toque = clique · 2 dedos tocando = direito\n2 dedos arrastando = rolar", color = C.muted.copy(alpha = .8f), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            // faixa de rolagem na borda direita (para usar com um dedo só)
            ScrollStrip(vm, Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(46.dp).padding(vertical = 18.dp, horizontal = 8.dp))
            // velocidade
            Box(Modifier.align(Alignment.TopStart).padding(12.dp)) {
                Press(Modifier.background(C.field, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp), { speed = (speed + 1) % 3 }) {
                    Text("Velocidade: " + listOf("lenta", "normal", "rápida")[speed], color = C.muted, fontSize = 11.5.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().height(60.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PadButton("Esquerdo", Modifier.weight(1.3f)) { vm.click("left") }
            PadButton(if (holding) "Soltar" else "Segurar", Modifier.weight(1f), active = holding) { setHold(!holding) }
            PadButton("Direito", Modifier.weight(1.3f)) { vm.click("right") }
        }
    }
}

@Composable
private fun ScrollStrip(vm: DeckViewModel, modifier: Modifier) {
    var active by remember { mutableStateOf(false) }
    val bg by animateColorAsState(if (active) C.text.copy(alpha = .1f) else C.field, tween(150), label = "ss")
    Box(
        modifier.background(bg, CircleShape).pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false).consume()
                active = true
                while (true) {
                    val ev = awaitPointerEvent()
                    val c = ev.changes.firstOrNull { it.pressed } ?: break
                    vm.wheel(-c.positionChange().y * 4f) // arrastar para baixo = descer
                    ev.changes.forEach { it.consume() }
                }
                active = false
            }
        },
        contentAlignment = Alignment.Center,
    ) { Icon("chevrons-up-down", 16.dp, C.muted) }
}

@Composable
private fun PadButton(t: String, modifier: Modifier, active: Boolean = false, onClick: () -> Unit) {
    val bg by animateColorAsState(if (active) C.text else Color.Transparent, tween(200), label = "pb")
    Press(modifier.fillMaxHeight().deckCard(RoundedCornerShape(20.dp)).background(bg, RoundedCornerShape(20.dp)), onClick) {
        Text(t, color = if (active) C.bg else C.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

// ---------- Teclado ----------

@Composable
private fun KeysTab(vm: DeckViewModel, mods: MutableList<String>, echo: String, sendKey: (String) -> Unit, showKeyboard: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // o que foi digitado (só para conferir)
        Press(Modifier.fillMaxWidth().height(72.dp).deckCard(RoundedCornerShape(22.dp)), showKeyboard) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon("keyboard", 18.dp, C.muted)
                Text(
                    if (echo.isBlank()) "Toque aqui e digite: vai direto para o PC" else echo,
                    color = if (echo.isBlank()) C.muted else C.text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 12.dp).weight(1f),
                )
            }
        }
        // modificadores: ficam ligados até a próxima tecla
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ctrl" to "Ctrl", "alt" to "Alt", "shift" to "Shift", "win" to "Win").forEach { (k, n) ->
                val on = k in mods
                Key(n, Modifier.weight(1f), active = on) { if (on) mods.remove(k) else mods.add(k) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Key("Esc", Modifier.weight(1f)) { sendKey("esc") }
            Key("Tab", Modifier.weight(1f)) { sendKey("tab") }
            Key("⌫", Modifier.weight(1f)) { sendKey("backspace") }
            Key("Del", Modifier.weight(1f)) { sendKey("delete") }
            Key("Enter", Modifier.weight(1.3f)) { sendKey("enter") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Key("Home", Modifier.weight(1f)) { sendKey("home") }
                    Key("PgUp", Modifier.weight(1f)) { sendKey("pageup") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Key("End", Modifier.weight(1f)) { sendKey("end") }
                    Key("PgDn", Modifier.weight(1f)) { sendKey("pagedown") }
                }
            }
            // setas
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Spacer(Modifier.weight(1f)); IconKey("arrow-up", Modifier.weight(1f)) { sendKey("up") }; Spacer(Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconKey("arrow-left", Modifier.weight(1f)) { sendKey("left") }
                    IconKey("arrow-down", Modifier.weight(1f)) { sendKey("down") }
                    IconKey("arrow-right", Modifier.weight(1f)) { sendKey("right") }
                }
            }
        }
        // F1–F12
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in 1..12) Key("F$i", Modifier.width(54.dp)) { sendKey("f$i") }
        }
        // atalhos prontos
        Text("ATALHOS", color = C.muted, fontSize = 11.sp, letterSpacing = 1.4.sp, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
        val quick = listOf(
            "Copiar" to "ctrl+c", "Colar" to "ctrl+v", "Recortar" to "ctrl+x", "Desfazer" to "ctrl+z",
            "Refazer" to "ctrl+y", "Tudo" to "ctrl+a", "Salvar" to "ctrl+s", "Buscar" to "ctrl+f",
            "Trocar janela" to "alt+tab", "Área de trabalho" to "win+d", "Fechar janela" to "alt+f4", "Gerenciador" to "ctrl+shift+esc",
        )
        quick.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (n, k) -> Key(n, Modifier.weight(1f), small = true) { vm.key(k) } }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Key(t: String, modifier: Modifier, active: Boolean = false, small: Boolean = false, onClick: () -> Unit) {
    val bg by animateColorAsState(if (active) C.text else Color.Transparent, tween(180), label = "k")
    Press(modifier.height(if (small) 46.dp else 52.dp).deckCard(RoundedCornerShape(16.dp)).background(bg, RoundedCornerShape(16.dp)), onClick) {
        Text(t, color = if (active) C.bg else C.text, fontSize = if (small) 12.sp else 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun IconKey(icon: String, modifier: Modifier, onClick: () -> Unit) {
    Press(modifier.height(52.dp).deckCard(RoundedCornerShape(16.dp)), onClick) { Icon(icon, 18.dp, C.text) }
}

/** Abas em pílula com o fundo deslizando. */
@Composable
private fun Tabs(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val view = LocalView.current
    val w = 96.dp
    val x by animateDpAsState(w * selected, spring(dampingRatio = .7f, stiffness = 500f), label = "tab")
    Box(Modifier.deckCard(CircleShape).padding(4.dp)) {
        Box(Modifier.offset(x = x).size(w, 36.dp).background(C.text, CircleShape))
        Row {
            options.forEachIndexed { i, o ->
                val c by animateColorAsState(if (i == selected) C.bg else C.text, tween(200), label = "tc$i")
                Box(
                    Modifier.size(w, 36.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onSelect(i)
                    },
                    contentAlignment = Alignment.Center,
                ) { Text(o, color = c, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
            }
        }
    }
}
