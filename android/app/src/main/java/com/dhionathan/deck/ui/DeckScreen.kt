package com.dhionathan.deck.ui

import android.graphics.BitmapFactory
import android.util.Base64
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.dhionathan.deck.DeckViewModel
import com.dhionathan.deck.data.Btn
import com.dhionathan.deck.data.Page
import com.dhionathan.deck.net.Status
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Ícones enviados pelo PC (PNG em base64), decodificados uma vez só. */
internal object IconCache {
    private val map = HashMap<String, ImageBitmap?>()
    fun get(id: String, b64: String?): ImageBitmap? = map.getOrPut(id) {
        if (b64 == null) null else runCatching {
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
}

private val SWATCHES = listOf("#1a1a1d", "#2b2b30", "#f4f4f5", "#7c9cff", "#5fd39a", "#e6b450", "#ff8a80", "#b48cff")
private fun hex(c: Int) = String.format("#%06x", c and 0xFFFFFF)
private fun isLight(c: Int): Boolean {
    val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
    return (0.299 * r + 0.587 * g + 0.114 * b) / 255 > 0.62
}

@Composable
fun DeckScreen(vm: DeckViewModel) {
    val status by vm.client.status.collectAsState()
    var settings by remember { mutableStateOf(false) }
    HomeLayout(vm, status, onSettings = { settings = true }) { DeckPages(vm, status) }
    if (settings) SettingsSheet(vm, status) { settings = false }
}

@Composable
private fun DeckPages(vm: DeckViewModel, status: Status) {
    val deck by vm.client.deck.collectAsState()
    val moving by vm.moving.collectAsState()
    val pages = deck?.current?.pages.orEmpty()
    val images = deck?.images.orEmpty()
    val online = status is Status.Online

    Box(Modifier.fillMaxSize()) {
        if (pages.isEmpty()) {
            Text(if (online) "Deck vazio" else "Conectando ao PC…", color = C.muted, fontSize = 14.sp, modifier = Modifier.align(Alignment.Center))
        } else {
            // trocou de perfil (automático ou por botão): volta para a primeira página dele
            val profileId = deck?.current?.id
            val pager = key(profileId) { rememberPagerState { pages.size } }
            val scope = rememberCoroutineScope()
            val history = remember(profileId) { mutableStateListOf<Int>() }
            var asking by remember { mutableStateOf<Btn?>(null) }
            var editing by remember { mutableStateOf<Btn?>(null) }

            val onTap: (Btn) -> Unit = { b ->
                when (b.type) {
                    "page" -> {
                        val to = pages.indexOfFirst { it.id == b.target }
                        if (to >= 0 && to != pager.currentPage) {
                            history.add(pager.currentPage)
                            scope.launch { pager.animateScrollToPage(to) }
                        }
                    }
                    "back" -> {
                        val to = if (history.isEmpty()) 0 else history.removeAt(history.lastIndex)
                        scope.launch { pager.animateScrollToPage(to) }
                    }
                    else -> if (b.confirm) asking = b else vm.press(b.id)
                }
            }
            val onCell: (Page, Int) -> Unit = { pg, pos -> moving?.let { vm.move(it, pg.id, pos); vm.moving.value = null } }

            Column(Modifier.fillMaxSize()) {
                HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1) { i ->
                    Grid(pages[i], images, vm, moving, Modifier.alpha(if (online) 1f else 0.45f), onTap, { editing = it }, onCell)
                }
                if (pages.size > 1) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.Center) {
                        repeat(pages.size) { i ->
                            val sel = pager.currentPage == i
                            val w by animateDpAsState(if (sel) 18.dp else 5.dp, spring(dampingRatio = .6f, stiffness = 500f), label = "d")
                            val c by animateColorAsState(if (sel) C.text else C.line, tween(250), label = "dc")
                            Box(Modifier.padding(horizontal = 3.dp).width(w).height(5.dp).background(c, CircleShape))
                        }
                    }
                } else Spacer(Modifier.height(8.dp))
            }

            asking?.let { b ->
                AlertDialog(
                    onDismissRequest = { asking = null },
                    containerColor = C.surface,
                    title = { Text("${b.label}?", color = C.text, fontSize = 18.sp) },
                    text = { Text("Confirme para executar no PC.", color = C.muted, fontSize = 14.sp) },
                    confirmButton = { TextButton({ asking = null; vm.press(b.id) }) { Text(b.label, color = C.err) } },
                    dismissButton = { TextButton({ asking = null }) { Text("Cancelar", color = C.text) } },
                )
            }
            editing?.let { b -> EditSheet(b, images, vm) { editing = null } }
        }

        // a faixa do modo "mover" fica em DeckApp, de vidro por cima da grade
    }
}

@Composable
private fun Grid(
    page: Page, images: Map<String, String>, vm: DeckViewModel, moving: String?, modifier: Modifier,
    onTap: (Btn) -> Unit, onEdit: (Btn) -> Unit, onCell: (Page, Int) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize().padding(top = 16.dp, bottom = 10.dp), contentAlignment = Alignment.Center) {
        // Retrato: deita a grade (mais linhas que colunas), mantendo a ordem dos botões.
        val portrait = maxHeight > maxWidth
        val cols = if (portrait) minOf(page.cols, page.rows) else maxOf(page.cols, page.rows)
        val rows = if (portrait) maxOf(page.cols, page.rows) else minOf(page.cols, page.rows)
        val gap = 12.dp
        val cell = min((maxWidth - gap * (cols - 1)) / cols, (maxHeight - gap * (rows - 1)) / rows)
        val byPos = page.buttons.associateBy { it.pos }
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            for (r in 0 until rows) Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (c in 0 until cols) {
                    val pos = r * cols + c
                    val b = byPos[pos]
                    when {
                        b == null && moving != null -> Box(
                            Modifier.size(cell).border(1.dp, C.line, RoundedCornerShape(cell * 0.24f)).clickable { onCell(page, pos) },
                        )
                        b == null -> Spacer(Modifier.size(cell))
                        moving != null -> Box(Modifier.alpha(if (b.id == moving) 0.35f else 1f)) {
                            Key(b, cell, images, vm, onTap = { onCell(page, pos) }, onLong = {})
                        }
                        else -> Key(b, cell, images, vm, onTap, onEdit)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Key(b: Btn, size: Dp, images: Map<String, String>, vm: DeckViewModel, onTap: (Btn) -> Unit, onLong: (Btn) -> Unit) {
    val view = LocalView.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    // afunda rápido e volta com uma mola leve; um brilho acende por cima enquanto está apertado
    val scale by animateFloatAsState(
        if (pressed) 0.9f else 1f,
        if (pressed) spring(stiffness = Spring.StiffnessHigh) else spring(dampingRatio = .42f, stiffness = 420f), label = "s",
    )
    val glow by animateFloatAsState(if (pressed) 1f else 0f, tween(if (pressed) 70 else 380), label = "g")
    val flash by vm.flash.collectAsState()
    var state by remember { mutableStateOf(0) } // 0 normal, 1 ok, 2 erro
    val shake = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(flash) {
        val f = flash ?: return@LaunchedEffect
        if (f.first == b.id) {
            state = if (f.second) 1 else 2
            // deu erro: o botão balança de leve
            if (!f.second) launch {
                for (x in listOf(9f, -7f, 5f, -3f, 0f)) shake.animateTo(x, spring(dampingRatio = .5f, stiffness = 2200f))
            }
            delay(380); state = 0; vm.flash.value = null
        }
    }
    val ring by animateColorAsState(
        when (state) { 1 -> C.text.copy(alpha = .55f); 2 -> C.err; else -> Color.Transparent }, tween(120), label = "r",
    )
    val shape = RoundedCornerShape(size * 0.28f)
    val showLabels by vm.labels.collectAsState()
    val f = b.face
    val (bg, fg) = C.tile(f.color, f.iconColor)
    Box(
        Modifier.size(size).scale(scale).graphicsLayer { translationX = shake.value * density }
            .then(if (ThemeState.sky) Modifier.shadow(6.dp, shape, ambientColor = SkyShadow, spotColor = SkyShadow) else Modifier)
            .background(bg, shape)
            .glassSheen(shape)
            .glassEdge(shape)
            .border(1.dp, ring, shape)
            .background(fg.copy(alpha = .09f * glow), shape)
            .combinedClickable(
                interactionSource = src, indication = null,
                onClick = { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onTap(b) },
                onLongClick = { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); onLong(b) },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(8.dp)) {
            val glyph by animateFloatAsState(if (showLabels && f.label.isNotBlank()) .34f else .44f, spring(dampingRatio = .7f, stiffness = 400f), label = "gl")
            if (b.widget.isNotEmpty()) Widget(b.widget, size, fg, vm) else Glyph(f, images, size * glyph, fg)
            if (showLabels && f.label.isNotBlank()) {
                Spacer(Modifier.height(size * 0.07f))
                Text(
                    f.label, color = fg.copy(alpha = .82f), fontWeight = FontWeight.Medium,
                    fontSize = (size.value * 0.11f).coerceIn(10f, 14f).sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun Glyph(b: Btn, images: Map<String, String>, size: Dp, fg: Color) {
    if (b.icon.startsWith("img:")) {
        val id = b.icon.removePrefix("img:")
        val bmp = IconCache.get(id, images[id])
        if (bmp != null) { Image(bmp, null, Modifier.size(size)); return }
    }
    val vec = if (b.icon.isNotEmpty() && !b.icon.contains(':')) LineIcons.get(b.icon) else null
    if (vec != null) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Image(rememberVectorPainter(vec), null, Modifier.size(size * 0.88f), colorFilter = ColorFilter.tint(fg))
        }
        return
    }
    val t = if (b.icon.startsWith("emoji:")) b.icon.removePrefix("emoji:") else b.label.take(1).uppercase()
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Text(t, color = fg, fontSize = (size.value * 0.72f).sp)
    }
}

/** Relógio e data contam no próprio celular; CPU e RAM chegam do PC a cada 2 s. */
@Composable
private fun Widget(kind: String, size: Dp, fg: Color, vm: DeckViewModel) {
    val stats by vm.client.stats.collectAsState()
    var now by remember { mutableStateOf(java.util.Date()) }
    if (kind == "clock" || kind == "date") LaunchedEffect(kind) {
        while (true) { now = java.util.Date(); delay(1000L - System.currentTimeMillis() % 1000L) }
    }
    val pt = java.util.Locale("pt", "BR")
    val text = when (kind) {
        "clock" -> java.text.SimpleDateFormat("HH:mm", pt).format(now)
        "date" -> java.text.SimpleDateFormat("EEE d", pt).format(now).replace(".", "")
        "cpu" -> stats?.let { "${it.cpu}%" } ?: "—"
        "ram" -> stats?.let { "${it.ram}%" } ?: "—"
        else -> ""
    }
    Box(Modifier.height(size * 0.36f), contentAlignment = Alignment.Center) {
        Text(text, color = fg, fontSize = (size.value * 0.2f).sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Editor simplificado: segurar o botão abre isto. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditSheet(b: Btn, images: Map<String, String>, vm: DeckViewModel, close: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var label by remember(b.id) { mutableStateOf(b.label) }
    var color by remember(b.id) { mutableStateOf(b.color) }
    var emoji by remember(b.id) { mutableStateOf(if (b.icon.startsWith("emoji:")) b.icon.removePrefix("emoji:") else "") }
    var confirmDelete by remember { mutableStateOf(false) }
    val preview = b.copy(
        label = label, color = color, iconColor = if (isLight(color)) 0xFF0B0B0C.toInt() else 0xFFF2F2F2.toInt(),
        icon = if (emoji.isNotBlank()) "emoji:$emoji" else if (b.icon.startsWith("emoji:")) "" else b.icon,
    )
    fun save() {
        val iconChanged = preview.icon != b.icon
        vm.update(b.id, label.trim(), hex(color), hex(preview.iconColor), if (iconChanged) preview.icon else null)
        close()
    }

    ModalBottomSheet(onDismissRequest = close, sheetState = sheet, containerColor = C.surface, dragHandle = null) {
        Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Key(preview, 64.dp, images, vm, {}, {})
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SheetField(label, "Nome") { label = it.take(40) }
                    SheetField(emoji, "Emoji (opcional)") { emoji = it.take(8) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SWATCHES.forEach { s ->
                    val c = android.graphics.Color.parseColor(s)
                    Box(
                        Modifier.size(30.dp).background(Color(c), RoundedCornerShape(9.dp))
                            .border(if (c == color) 2.dp else 1.dp, if (c == color) C.text else Color(0x14FFFFFF), RoundedCornerShape(9.dp))
                            .clickable { color = c },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetButton("Salvar", primary = true, Modifier.weight(1f)) { save() }
                SheetButton("Mover", false, Modifier.weight(1f)) { vm.moving.value = b.id; close() }
                SheetButton("Apagar", false, Modifier.weight(1f), danger = true) { confirmDelete = true }
            }
            Text("Ações e ícones de programa se editam no PC.", color = C.muted, fontSize = 12.sp)
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = C.surface,
            title = { Text("Apagar \"${b.label}\"?", color = C.text, fontSize = 18.sp) },
            text = { Text("Dá para desfazer no PC com Ctrl+Z.", color = C.muted, fontSize = 14.sp) },
            confirmButton = { TextButton({ confirmDelete = false; vm.delete(b.id); close() }) { Text("Apagar", color = C.err) } },
            dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancelar", color = C.text) } },
        )
    }
}

@Composable
private fun SheetField(v: String, hint: String, onChange: (String) -> Unit) {
    BasicTextField(
        v, onChange, singleLine = true,
        textStyle = TextStyle(color = C.text, fontSize = 15.sp),
        cursorBrush = SolidColor(C.accent),
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().background(C.field, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 12.dp)) {
                if (v.isEmpty()) Text(hint, color = C.muted, fontSize = 15.sp)
                inner()
            }
        },
    )
}

@Composable
private fun SheetButton(t: String, primary: Boolean, modifier: Modifier, danger: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier.background(if (primary) C.text else C.field, RoundedCornerShape(14.dp))
            .then(if (primary) Modifier else Modifier.glassSheen(RoundedCornerShape(14.dp)))
            .glassEdge(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) { Text(t, color = if (primary) C.bg else if (danger) C.err else C.text, fontSize = 14.sp) }
}

@Composable
internal fun About(close: () -> Unit) {
    val ctx = LocalContext.current
    val logo = remember { logoRes(ctx) }
    AlertDialog(
        onDismissRequest = close,
        containerColor = Color(0xFF0B0B0C),
        confirmButton = { TextButton(close) { Text("Fechar", color = Color(0xFFF4F4F5)) } },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (logo != 0) Image(painterResource(logo), "dh", Modifier.sizeIn(maxWidth = 96.dp, maxHeight = 96.dp))
                Text("DECK", color = Color(0xFFF4F4F5), fontSize = 13.sp, letterSpacing = 4.sp, fontWeight = FontWeight.SemiBold)
                Text("Versão ${ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName}", color = Color(0xFF8A8A93), fontSize = 12.sp)
            }
        },
    )
}
