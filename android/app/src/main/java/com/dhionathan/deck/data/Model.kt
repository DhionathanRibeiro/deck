package com.dhionathan.deck.data

import android.graphics.Color
import org.json.JSONObject

data class Btn(
    val id: String,
    val pos: Int,
    val label: String,
    val icon: String,
    val color: Int,
    val iconColor: Int,
    val type: String,        // tipo da ação (page/back são resolvidos no celular)
    val target: String,      // página de destino quando type == "page"
    val confirm: Boolean,    // pedir confirmação antes (desligar, reiniciar…)
    val toggle: Boolean = false,
    val on: Boolean = false,
    val alt: Face? = null,   // "cara" do estado 2
    val widget: String = "", // clock | date | cpu | ram
) {
    /** O que aparece agora: no estado 2 de um botão alternável, a cara do estado 2. */
    val face: Btn get() = if (toggle && on && alt != null) copy(label = alt.label, icon = alt.icon, color = alt.color, iconColor = alt.iconColor) else this
}

data class Face(val label: String, val icon: String, val color: Int, val iconColor: Int)

data class Page(val id: String, val name: String, val cols: Int, val rows: Int, val buttons: List<Btn>)
data class Profile(val id: String, val name: String, val pages: List<Page>)
data class Deck(val profile: String, val profiles: List<Profile>, val images: Map<String, String> = emptyMap()) {
    val current: Profile? get() = profiles.firstOrNull { it.id == profile } ?: profiles.firstOrNull()

    fun withState(id: String, on: Boolean) = copy(profiles = profiles.map { p ->
        p.copy(pages = p.pages.map { pg -> pg.copy(buttons = pg.buttons.map { if (it.id == id) it.copy(on = on) else it }) })
    })
}

private fun color(s: String?, fallback: Int): Int =
    try { if (s.isNullOrBlank()) fallback else Color.parseColor(s) } catch (_: Exception) { fallback }

fun parseDeck(o: JSONObject): Deck {
    val profiles = o.optJSONArray("profiles") ?: return Deck("", emptyList())
    val imgs = o.optJSONObject("images")
    return Deck(
        images = imgs?.keys()?.asSequence()?.associateWith { imgs.optString(it) } ?: emptyMap(),
        profile = o.optString("profile"),
        profiles = (0 until profiles.length()).map { i ->
            val p = profiles.getJSONObject(i)
            val pages = p.optJSONArray("pages")
            Profile(
                id = p.optString("id"),
                name = p.optString("name"),
                pages = (0 until (pages?.length() ?: 0)).map { j ->
                    val pg = pages!!.getJSONObject(j)
                    val bs = pg.optJSONArray("buttons")
                    Page(
                        id = pg.optString("id"),
                        name = pg.optString("name"),
                        cols = pg.optInt("cols", 4).coerceIn(1, 8),
                        rows = pg.optInt("rows", 3).coerceIn(1, 8),
                        buttons = (0 until (bs?.length() ?: 0)).map { k ->
                            val b = bs!!.getJSONObject(k)
                            val act = b.optJSONObject("action")
                            val alt = b.optJSONObject("alt")
                            Btn(
                                toggle = b.optBoolean("toggle"),
                                on = b.optBoolean("on"),
                                widget = b.optString("widget"),
                                alt = alt?.let {
                                    Face(
                                        it.optString("label"), it.optString("icon"),
                                        color(it.optString("color"), 0xFF7C9CFF.toInt()), color(it.optString("iconColor"), 0xFF0B0B0C.toInt()),
                                    )
                                },
                                type = act?.optString("type").orEmpty(),
                                target = act?.optString("page").orEmpty(),
                                confirm = b.optBoolean("confirm"),
                                id = b.optString("id"),
                                pos = b.optInt("pos"),
                                label = b.optString("label"),
                                icon = b.optString("icon"),
                                color = color(b.optString("color"), 0xFF1A1A1D.toInt()),
                                iconColor = color(b.optString("iconColor"), 0xFFF2F2F2.toInt()),
                            )
                        },
                    )
                },
            )
        },
    )
}
