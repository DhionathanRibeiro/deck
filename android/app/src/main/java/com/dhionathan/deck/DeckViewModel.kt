package com.dhionathan.deck

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dhionathan.deck.data.Prefs
import com.dhionathan.deck.data.Server
import com.dhionathan.deck.data.parseDeck
import com.dhionathan.deck.net.DeckClient
import com.dhionathan.deck.net.Discovery
import com.dhionathan.deck.net.Event
import com.dhionathan.deck.net.Found
import com.dhionathan.deck.net.Status
import com.dhionathan.deck.ui.ThemeState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

class DeckViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    private var foreground = true // app na frente (onStart/onStop)
    val client = DeckClient(viewModelScope)
    val discovery = Discovery(app)

    val paired = MutableStateFlow(prefs.server != null)
    val pairError = MutableStateFlow<String?>(null)
    val toast = MutableStateFlow<String?>(null)
    val flash = MutableStateFlow<Pair<String, Boolean>?>(null) // botão, ok
    val dim = MutableStateFlow(prefs.dim)

    // ---------- Aparência ----------
    val labels = MutableStateFlow(prefs.labels)
    val perf = MutableStateFlow(prefs.perf)
    val clockStyle = MutableStateFlow(prefs.clock)
    fun setLabels(on: Boolean) { labels.value = on; prefs.labels = on }
    val eco = MutableStateFlow(prefs.eco)
    fun setEco(on: Boolean) { eco.value = on; prefs.eco = on }
    fun setPerf(on: Boolean) { perf.value = on; prefs.perf = on }
    fun setClock(i: Int) { val v = (i + CLOCKS) % CLOCKS; clockStyle.value = v; prefs.clock = v }
    fun setTheme(mode: Int) { ThemeState.mode = mode; prefs.theme = mode }

    // ---------- Controle: mouse e teclado ----------
    val control = MutableStateFlow(false)
    fun openControl(on: Boolean) { control.value = on; wake() }

    // movimentos se acumulam e saem juntos a cada ~12 ms (um pacote por quadro, sem atraso perceptível)
    private var mx = 0f
    private var my = 0f
    private var mJob: Job? = null
    fun mouseMove(dx: Float, dy: Float) {
        mx += dx; my += dy
        if (mJob?.isActive == true) return
        mJob = viewModelScope.launch {
            while (true) {
                val x = mx.toInt(); val y = my.toInt()
                if (x == 0 && y == 0) break
                mx -= x; my -= y
                client.send(JSONObject().put("t", "m").put("x", x).put("y", y))
                delay(12)
            }
        }
    }
    private var wy = 0f
    fun wheel(dy: Float) {
        wy += dy
        val n = wy.toInt()
        if (n != 0) { wy -= n; client.send(JSONObject().put("t", "wheel").put("y", n)) }
    }
    fun click(button: String = "left", action: String = "click") {
        client.send(JSONObject().put("t", "click").put("b", button).put("a", action))
    }
    fun key(keys: String) { if (!client.send(JSONObject().put("t", "key").put("keys", keys))) toast.value = "Sem conexão com o PC" }
    fun type(text: String, back: Int) {
        if (text.isEmpty() && back == 0) return
        client.send(JSONObject().put("t", "type").put("text", text).put("back", back))
    }

    // ---------- Modo descanso ----------
    val resting = MutableStateFlow(false)
    val restOn = MutableStateFlow(prefs.rest)
    private var restJob: Job? = null
    private fun armRest() {
        restJob?.cancel()
        if (!restOn.value) return
        restJob = viewModelScope.launch { delay(REST_AFTER); if (paired.value && moving.value == null && !control.value) resting.value = true }
    }
    /** Qualquer toque: reinicia a contagem. Devolve true se estava descansando (esse toque só acorda). */
    fun wake(): Boolean {
        val was = resting.value
        resting.value = false
        armRest()
        return was
    }
    fun restNow() { restJob?.cancel(); resting.value = true }
    fun toggleRest() {
        restOn.value = !restOn.value; prefs.rest = restOn.value
        if (!restOn.value) resting.value = false
        armRest()
    }

    private val net = app.getSystemService(ConnectivityManager::class.java)
    private val netCb = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) { client.kick() }
    }

    init {
        ThemeState.mode = prefs.theme
        prefs.lastDeck?.let { runCatching { client.deck.value = parseDeck(JSONObject(it)) } }
        prefs.server?.let { client.start(it) }
        runCatching { net.registerDefaultNetworkCallback(netCb) }

        viewModelScope.launch {
            client.events.collect { e ->
                when (e) {
                    is Event.Paired -> { prefs.server = e.server; paired.value = true; pairError.value = null }
                    is Event.PairFailed -> pairError.value = e.reason
                    is Event.TokenRejected -> { prefs.server = null; paired.value = false; client.deck.value = null }
                    is Event.DeckJson -> prefs.lastDeck = e.json
                    is Event.Profile -> toast.value = e.name
                    is Event.Ack -> {
                        flash.value = e.button to e.ok
                        if (!e.ok) toast.value = e.msg ?: "Não executou"
                        else if (e.value != null) toast.value = e.value
                    }
                }
            }
        }
        // PC mudou de IP? Se o mDNS achar o mesmo PC, atualiza o endereço e reconecta.
        viewModelScope.launch {
            discovery.found.collect { list -> list.forEach(::maybeUpdateHost) }
        }
        viewModelScope.launch {
            // a busca na rede (mDNS) segura o Wi-Fi acordado: só com o app na frente e sem conexão
            client.status.collect { if (it is Status.Online || !foreground) discovery.stop() else discovery.start() }
        }
    }

    private fun maybeUpdateHost(f: Found) {
        val s = prefs.server ?: return
        if (f.name != s.name || s.hosts.firstOrNull() == f.host) return
        val upd = s.copy(hosts = listOf(f.host) + s.hosts.filter { it != f.host }, port = f.port)
        prefs.server = upd
        client.updateHosts(upd.hosts)
        client.kick()
    }

    fun press(id: String): Boolean {
        val ok = client.press(id)
        if (!ok) toast.value = "Sem conexão com o PC"
        return ok
    }

    // ---------- Edição pelo celular (o PC aplica e manda o deck novo) ----------
    private fun edit(op: String, id: String, fill: JSONObject.() -> Unit = {}) {
        if (!client.send(JSONObject().put("t", "edit").put("op", op).put("b", id).apply(fill))) toast.value = "Sem conexão com o PC"
    }
    fun update(id: String, label: String, color: String, iconColor: String, icon: String?) = edit("update", id) {
        put("patch", JSONObject().put("label", label).put("color", color).put("iconColor", iconColor).apply { if (icon != null) put("icon", icon) })
    }
    fun delete(id: String) = edit("delete", id)
    fun move(id: String, page: String, pos: Int) = edit("move", id) { put("page", page); put("pos", pos) }

    // ---------- Barra de cima: mídia e volume ----------
    fun refreshMixer() { client.send(JSONObject().put("t", "mixer")) }

    fun media(key: String) {
        if (!client.send(JSONObject().put("t", "media").put("key", key))) { toast.value = "Sem conexão com o PC"; return }
        if (key == "playpause") client.mixer.value = client.mixer.value?.let { it.copy(playing = !it.playing) }
        viewModelScope.launch { delay(900); refreshMixer() } // confere se começou/parou de tocar
    }

    // Arrastar a barra manda muitos valores: envia só o último a cada 50 ms. "" = volume geral.
    private val volPending = LinkedHashMap<String, Float>()
    private var volJob: Job? = null
    fun setVolume(app: String?, v: Float) {
        val key = app ?: ""
        client.quietUntil = System.currentTimeMillis() + 700
        client.mixer.value = client.mixer.value?.let { x ->
            if (key.isEmpty()) x.copy(master = v, mute = false) else x.copy(apps = x.apps.map { if (it.id == key) it.copy(vol = v) else it })
        }
        volPending[key] = v
        if (volJob?.isActive == true) return
        volJob = viewModelScope.launch {
            while (volPending.isNotEmpty()) {
                val batch = LinkedHashMap(volPending); volPending.clear()
                batch.forEach { (k, value) ->
                    client.send(JSONObject().put("t", "vol").apply { if (k.isNotEmpty()) put("app", k) }.put("set", value.toDouble()))
                }
                delay(50)
            }
        }
    }

    fun toggleMute(app: String?) {
        client.send(JSONObject().put("t", "vol").apply { if (app != null) put("app", app) }.put("mute", "toggle"))
    }

    /** Botão escolhido para mover: o próximo toque numa célula decide o lugar. */
    val moving = MutableStateFlow<String?>(null)

    fun pairWith(hosts: List<String>, port: Int, pin: String) {
        pairError.value = null
        client.pair(hosts, port, pin.trim())
    }

    /** deck://ip:porta?pin=123456&name=PC&alt=ip2 */
    fun pairFromUri(text: String) {
        val u = runCatching { Uri.parse(text) }.getOrNull()
        if (u == null || u.scheme != "deck" || u.host == null) { pairError.value = "QR Code não é do DECK"; return }
        val hosts = listOf(u.host!!) + u.getQueryParameters("alt")
        pairWith(hosts, if (u.port > 0) u.port else 7531, u.getQueryParameter("pin") ?: "")
    }

    fun forget() {
        client.stop()
        prefs.server = null
        client.deck.value = null
        paired.value = false
    }

    fun toggleDim() { dim.value = !dim.value; prefs.dim = dim.value }
    /** Céu → Escuro → Claro → Céu. */
    fun toggleTheme() { ThemeState.mode = (ThemeState.mode + 1) % 3; prefs.theme = ThemeState.mode }

    fun onResume() { client.kick(); wake() }

    // ---------- Segundo plano ----------
    // Saiu do app ou apagou a tela: depois de 15 s larga a conexão e a busca na rede.
    // Voltou: reconecta na hora (o pareamento continua salvo).
    private var pauseJob: Job? = null
    fun onStart() {
        foreground = true
        pauseJob?.cancel()
        client.resume()
        if (client.status.value !is Status.Online && paired.value) discovery.start()
    }
    fun onStop() {
        foreground = false
        discovery.stop()
        pauseJob?.cancel()
        pauseJob = viewModelScope.launch { delay(15_000); client.pause() }
    }

    override fun onCleared() {
        runCatching { net.unregisterNetworkCallback(netCb) }
        discovery.stop(); client.stop()
    }

    companion object { const val REST_AFTER = 3 * 60_000L; const val CLOCKS = 4 }
}
