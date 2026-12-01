package com.dhionathan.deck.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dhionathan.deck.DeckViewModel
import com.dhionathan.deck.net.Status
import kotlinx.coroutines.launch

/** Ajustes do celular, organizados em seções (substitui o menu do pontinho). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(vm: DeckViewModel, status: Status, close: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val labels by vm.labels.collectAsState()
    val perf by vm.perf.collectAsState()
    val dim by vm.dim.collectAsState()
    val eco by vm.eco.collectAsState()
    val restOn by vm.restOn.collectAsState()
    val clock by vm.clockStyle.collectAsState()
    var about by remember { mutableStateOf(false) }
    var forget by remember { mutableStateOf(false) }
    fun hide(then: () -> Unit = {}) = scope.launch { sheet.hide() }.invokeOnCompletion { close(); then() }

    ModalBottomSheet(
        onDismissRequest = close, sheetState = sheet, containerColor = C.surface, dragHandle = null,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 14.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(36.dp, 4.dp).background(C.line, CircleShape))
            Spacer(Modifier.height(14.dp))
            Text("Ajustes", color = C.text, fontSize = 26.sp, fontFamily = Thin, fontWeight = FontWeight.Light)
            val (dot, info) = when (status) {
                is Status.Online -> C.ok to "Conectado a ${status.name}"
                is Status.Connecting -> C.warn to "Conectando a ${status.host}…"
                is Status.Offline -> C.err to "Sem conexão · ${status.reason}"
                Status.Idle -> C.muted to "Parado"
            }
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).background(dot, CircleShape))
                Text(info, color = C.muted, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp))
            }

            Section("Aparência")
            Group {
                Line("Tema") {
                    Segmented(listOf("Céu", "Escuro", "Claro"), listOf(2, 0, 1).indexOf(ThemeState.mode)) { vm.setTheme(listOf(2, 0, 1)[it]) }
                }
                Divider()
                ToggleLine("Nomes nos botões", "Sem nome, o ícone fica maior", labels) { vm.setLabels(it) }
                Divider()
                ToggleLine("Desempenho do PC", "CPU, RAM, GPU e disco", perf) { vm.setPerf(it) }
                Divider()
                ToggleLine("Tela escura", "Brilho mínimo, para usar à noite", dim) { vm.toggleDim() }
                Divider()
                ToggleLine("Economia de bateria", "Tela a 60 Hz em vez de 120 Hz", eco) { vm.setEco(it) }
            }

            Section("Modo descanso")
            Group {
                ToggleLine("Relógio depois de 3 min", "Toque volta ao deck; deslize troca o relógio", restOn) { vm.toggleRest() }
                Divider()
                Column(Modifier.padding(vertical = 12.dp)) {
                    Text("Estilo do relógio", color = C.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CLOCK_NAMES.forEachIndexed { i, n -> ClockChip(n, i, i == clock, Modifier.weight(1f)) { vm.setClock(i) } }
                    }
                }
                Divider()
                ActionLine("Ver agora") { hide { vm.restNow() } }
            }

            Section("PC")
            Group {
                ActionLine("Sobre o DECK") { about = true }
                Divider()
                ActionLine("Esquecer este PC", danger = true) { forget = true }
            }
            Text(
                "Segure um botão da grade para editar nome, cor e emoji. Ações e ícones de programa se editam no PC.",
                color = C.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 16.dp, bottom = 10.dp),
            )
        }
    }
    if (about) About { about = false }
    if (forget) AlertDialog(
        onDismissRequest = { forget = false }, containerColor = C.surface,
        title = { Text("Esquecer este PC?", color = C.text, fontSize = 18.sp) },
        text = { Text("Para usar de novo, será preciso parear com o PIN.", color = C.muted, fontSize = 14.sp) },
        confirmButton = { TextButton({ forget = false; hide { vm.forget() } }) { Text("Esquecer", color = C.err) } },
        dismissButton = { TextButton({ forget = false }) { Text("Cancelar", color = C.text) } },
    )
}

val CLOCK_NAMES = listOf("Fino", "Grosso", "Ponteiros", "Painel")

@Composable
private fun Section(t: String) =
    Text(t.uppercase(), color = C.muted, fontSize = 11.sp, letterSpacing = 1.4.sp, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp, start = 4.dp))

@Composable
private fun Group(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(C.field, RoundedCornerShape(20.dp)).glassEdge(RoundedCornerShape(20.dp)).padding(horizontal = 16.dp)) { content() }
}

@Composable
private fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(C.line.copy(alpha = .7f)))

@Composable
private fun Line(title: String, right: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = C.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        right()
    }
}

@Composable
private fun ToggleLine(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val view = LocalView.current
    Row(
        Modifier.fillMaxWidth().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onChange(!on)
        }.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = C.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(sub, color = C.muted, fontSize = 12.sp)
        }
        Switch(on)
    }
}

/** Chave liga/desliga desenhada aqui (a do Material é pesada demais para este visual). */
@Composable
private fun Switch(on: Boolean) {
    val x by animateDpAsState(if (on) 20.dp else 0.dp, spring(dampingRatio = .6f, stiffness = 600f), label = "sw")
    val track by animateColorAsState(if (on) C.text else C.line, tween(200), label = "swc")
    Box(Modifier.size(46.dp, 26.dp).background(track, CircleShape).padding(3.dp)) {
        Box(Modifier.offset(x = x).size(20.dp).background(if (on) C.bg else Color.White, CircleShape))
    }
}

/** Seletor em pílula com o fundo deslizando até a opção escolhida. */
@Composable
private fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val view = LocalView.current
    val w = 62.dp
    val x by animateDpAsState(w * selected.coerceAtLeast(0), spring(dampingRatio = .7f, stiffness = 500f), label = "seg")
    Box(Modifier.background(C.chip, CircleShape).padding(3.dp)) {
        Box(Modifier.offset(x = x).size(w, 30.dp).background(C.text, CircleShape))
        Row {
            options.forEachIndexed { i, o ->
                val c by animateColorAsState(if (i == selected) C.bg else C.text, tween(200), label = "sc$i")
                Box(
                    Modifier.size(w, 30.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onSelect(i)
                    },
                    contentAlignment = Alignment.Center,
                ) { Text(o, color = c, fontSize = 12.5.sp, fontWeight = FontWeight.Medium) }
            }
        }
    }
}

@Composable
private fun ClockChip(name: String, i: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val border by animateColorAsState(if (selected) C.text else C.line, tween(200), label = "cc")
    Press(modifier.height(76.dp).background(Color.Black, RoundedCornerShape(16.dp)).border(if (selected) 2.dp else 1.dp, border, RoundedCornerShape(16.dp)), onClick) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when (i) {
                0 -> Text("9:41", color = Color.White, fontSize = 20.sp, fontFamily = Thin, fontWeight = FontWeight.Light)
                1 -> Text("9:41", color = Color.White, fontSize = 20.sp, fontFamily = Thin, fontWeight = FontWeight.Black)
                2 -> Icon("clock", 22.dp, Color.White)
                else -> Icon("layout-grid", 20.dp, Color.White)
            }
            Text(name, color = Color.White.copy(alpha = .6f), fontSize = 10.5.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun ActionLine(t: String, danger: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp)) {
        Text(t, color = if (danger) C.err else C.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}
