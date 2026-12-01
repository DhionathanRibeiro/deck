package com.dhionathan.deck.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dhionathan.deck.DeckViewModel
import com.dhionathan.deck.net.Found
import com.dhionathan.deck.net.Status
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import androidx.activity.compose.rememberLauncherForActivityResult

private enum class Mode { List, Manual, Usb }

@Composable
fun PairScreen(vm: DeckViewModel) {
    val found by vm.discovery.found.collectAsState()
    val error by vm.pairError.collectAsState()
    val status by vm.client.status.collectAsState()
    var mode by remember { mutableStateOf(Mode.List) }
    var target by remember { mutableStateOf<Found?>(null) }
    var ip by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    val busy = status is Status.Connecting

    val scan = rememberLauncherForActivityResult(ScanContract()) { r -> r.contents?.let(vm::pairFromUri) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val logo = remember { logoRes(ctx) }
            if (logo != 0) {
                // logo original (branca); no tema claro fica sobre um fundo escuro
                Box(Modifier.background(Color(0xFF0B0B0C), RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp)) {
                    androidx.compose.foundation.Image(
                        androidx.compose.ui.res.painterResource(logo), "dh",
                        Modifier.sizeIn(maxWidth = 72.dp, maxHeight = 40.dp),
                    )
                }
            } else Text("DECK", color = C.text, fontSize = 13.sp, letterSpacing = 4.sp, fontWeight = FontWeight.SemiBold)
            Text("Conectar ao PC", color = C.text, fontSize = 24.sp, fontWeight = FontWeight.Medium)
            Text("Abra o DECK no computador. Ele aparece aqui sozinho, ou leia o QR Code da tela.", color = C.muted, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))

            when (mode) {
                Mode.List -> {
                    if (target == null) {
                        Label(if (found.isEmpty()) "Procurando na rede…" else "Na rede")
                        found.forEach { f -> Row1(f.name, f.host) { target = f; pin = "" } }
                        Spacer(Modifier.height(4.dp))
                        Action("Ler QR Code", primary = true) {
                            scan.launch(ScanOptions().setPrompt("").setBeepEnabled(false).setOrientationLocked(false).setDesiredBarcodeFormats(ScanOptions.QR_CODE))
                        }
                        Action("Digitar endereço") { mode = Mode.Manual }
                        Action("Cabo USB") { mode = Mode.Usb; pin = "" }
                    } else {
                        Label(target!!.name)
                        Field(pin, "PIN de 6 dígitos", KeyboardType.NumberPassword) { pin = it.filter(Char::isDigit).take(6) }
                        Action(if (busy) "Conectando…" else "Conectar", primary = true) {
                            if (!busy) vm.pairWith(listOf(target!!.host), target!!.port, pin)
                        }
                        Action("Voltar") { target = null }
                    }
                }
                Mode.Manual -> {
                    Field(ip, "IP do PC (ex.: 192.168.0.10)", KeyboardType.Uri) { ip = it.trim() }
                    Field(pin, "PIN de 6 dígitos", KeyboardType.NumberPassword) { pin = it.filter(Char::isDigit).take(6) }
                    Action(if (busy) "Conectando…" else "Conectar", primary = true) {
                        if (busy) return@Action
                        val (h, p) = ip.split(':').let { it[0] to (it.getOrNull(1)?.toIntOrNull() ?: 7531) }
                        vm.pairWith(listOf(h), p, pin)
                    }
                    Action("Voltar") { mode = Mode.List }
                }
                Mode.Usb -> {
                    Text("Ligue o cabo e rode no PC:\nadb reverse tcp:7531 tcp:7531", color = C.muted, fontSize = 13.sp)
                    Field(pin, "PIN de 6 dígitos", KeyboardType.NumberPassword) { pin = it.filter(Char::isDigit).take(6) }
                    Action(if (busy) "Conectando…" else "Conectar", primary = true) {
                        if (!busy) vm.pairWith(listOf("127.0.0.1"), 7531, pin)
                    }
                    Action("Voltar") { mode = Mode.List }
                }
            }
            error?.let { Text(it, color = C.err, fontSize = 13.sp) }
        }
    }
}

@Composable
private fun Label(t: String) = Text(t.uppercase(), color = C.muted, fontSize = 11.sp, letterSpacing = 1.5.sp)

@Composable
private fun Row1(title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(C.surface, RoundedCornerShape(16.dp))
            .glassSheen(RoundedCornerShape(16.dp)).glassEdge(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(7.dp).background(C.ok, CircleShape))
        Column(Modifier.weight(1f)) {
            Text(title, color = C.text, fontSize = 15.sp)
            Text(sub, color = C.muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun Action(t: String, primary: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth()
            .background(if (primary) C.text else C.surface, RoundedCornerShape(16.dp))
            .then(if (primary) Modifier else Modifier.glassSheen(RoundedCornerShape(16.dp)))
            .glassEdge(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(15.dp),
        contentAlignment = Alignment.Center,
    ) { Text(t, color = if (primary) C.bg else C.text, fontSize = 15.sp, fontWeight = FontWeight.Medium) }
}

@Composable
private fun Field(v: String, hint: String, type: KeyboardType, onChange: (String) -> Unit) {
    BasicTextField(
        v, onChange, singleLine = true,
        textStyle = TextStyle(color = C.text, fontSize = 16.sp),
        cursorBrush = SolidColor(C.accent),
        keyboardOptions = KeyboardOptions(keyboardType = type),
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().background(C.surface, RoundedCornerShape(16.dp)).padding(16.dp)) {
                if (v.isEmpty()) Text(hint, color = C.muted, fontSize = 16.sp)
                inner()
            }
        },
    )
}
