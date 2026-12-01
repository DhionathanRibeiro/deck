package com.dhionathan.deck.ui

import android.content.Context
import androidx.compose.material3.Typography
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dhionathan.deck.R
import org.json.JSONObject

/**
 * Tema: 0 escuro, 1 claro, 2 céu (claro, com fundo de céu e botões de vidro branco).
 * As cores leem este estado, então trocar redesenha tudo.
 */
object ThemeState {
    var mode by mutableStateOf(2)
    val light get() = mode != 0
    val sky get() = mode == 2
    val name get() = when (mode) { 0 -> "Escuro"; 1 -> "Claro"; else -> "Céu" }
}

object C {
    private val l get() = ThemeState.light
    private val s get() = ThemeState.sky
    val bg get() = if (s) Color(0xFFEAEFF1) else if (l) Color(0xFFF4F4F3) else Color(0xFF0B0B0C)
    val surface get() = if (l) Color(0xFFFFFFFF) else Color(0xFF141416)
    val field get() = if (s) Color(0xFFF1F4F5) else if (l) Color(0xFFF0F0F2) else Color(0xFF1B1B1E)
    val chip get() = if (s) Color(0xFFE4EAED) else if (l) Color(0xFFE9E9EC) else Color(0xFF1E1E22)
    val line get() = if (s) Color(0xFFD6DEE2) else if (l) Color(0xFFE2E2E6) else Color(0xFF222226)
    val text get() = if (s) Color(0xFF0E0F11) else if (l) Color(0xFF121214) else Color(0xFFF4F4F5)
    val muted get() = if (s) Color(0xFF6C757D) else if (l) Color(0xFF6B6B74) else Color(0xFF8A8A93)
    val accent get() = if (l) Color(0xFF4C6FFF) else Color(0xFF7C9CFF)
    val ok = Color(0xFF5FD39A)
    val warn = Color(0xFFE6B450)
    val err = Color(0xFFFF8A80)

    /** O cinza-escuro padrão dos botões vira branco no tema claro (as outras cores ficam como estão). */
    fun tile(color: Int, iconColor: Int): Pair<Color, Color> = when {
        s && (color and 0xFFFFFF) == 0x1A1A1D -> Color(0xE6FFFFFF) to Color(0xFF111214) // vidro branco fosco
        l && (color and 0xFFFFFF) == 0x1A1A1D -> Color.White to Color(0xFF18181B)
        else -> Color(color) to Color(iconColor)
    }

    /** Brilho iridescente (rosa, pêssego, lilás), usado só no cartão de volume do tema céu. */
    val iris = listOf(Color(0x00FFFFFF), Color(0xFFFFDCE6), Color(0xFFFFE5CC), Color(0xFFE6DCFF), Color(0xFFD8F1EC))
}

/** Números grandes em traço fino (como o saldo da referência). */
val Thin = FontFamily.SansSerif

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

val DeckTypography: Typography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = Inter), displayMedium = displayMedium.copy(fontFamily = Inter),
        displaySmall = displaySmall.copy(fontFamily = Inter), headlineLarge = headlineLarge.copy(fontFamily = Inter),
        headlineMedium = headlineMedium.copy(fontFamily = Inter), headlineSmall = headlineSmall.copy(fontFamily = Inter),
        titleLarge = titleLarge.copy(fontFamily = Inter), titleMedium = titleMedium.copy(fontFamily = Inter),
        titleSmall = titleSmall.copy(fontFamily = Inter), bodyLarge = bodyLarge.copy(fontFamily = Inter),
        bodyMedium = bodyMedium.copy(fontFamily = Inter), bodySmall = bodySmall.copy(fontFamily = Inter),
        labelLarge = labelLarge.copy(fontFamily = Inter), labelMedium = labelMedium.copy(fontFamily = Inter),
        labelSmall = labelSmall.copy(fontFamily = Inter),
    )
}

/** Biblioteca de ícones de traço fino (Lucide, gerada por shared/build-icons.js). */
object LineIcons {
    private var paths: Map<String, List<String>>? = null
    private val cache = HashMap<String, ImageVector?>()

    fun load(ctx: Context) {
        if (paths != null) return
        paths = runCatching {
            val o = JSONObject(ctx.assets.open("icons.json").bufferedReader().use { it.readText() })
            o.keys().asSequence().associateWith { k -> o.getJSONArray(k).let { a -> List(a.length()) { a.getString(it) } } }
        }.getOrElse { emptyMap() }
    }

    fun has(name: String) = paths?.containsKey(name) == true

    fun get(name: String): ImageVector? = cache.getOrPut(name) {
        val list = paths?.get(name) ?: return@getOrPut null
        runCatching {
            ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
                for (d in list) addPath(
                    pathData = addPathNodes(d), fill = null, stroke = SolidColor(Color.White),
                    strokeLineWidth = 1.6f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                )
            }.build()
        }.getOrNull()
    }
}

/** A logo dh (drawable "logo"), se o PNG já foi copiado para o projeto. */
fun logoRes(ctx: Context): Int = ctx.resources.getIdentifier("logo", "drawable", ctx.packageName)
