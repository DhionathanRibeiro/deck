package com.dhionathan.deck.net

import android.os.Build
import com.dhionathan.deck.data.Deck
import com.dhionathan.deck.data.Server
import com.dhionathan.deck.data.parseDeck
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface Status {
    data object Idle : Status
    data class Connecting(val host: String) : Status
    data class Online(val name: String, val host: String) : Status
    data class Offline(val reason: String) : Status
}

sealed interface Event {
    data class Ack(val button: String, val ok: Boolean, val msg: String?, val value: String?) : Event
    data class Paired(val server: Server) : Event
    data class PairFailed(val reason: String) : Event
    data object TokenRejected : Event
    data class Profile(val name: String) : Event
    data class DeckJson(val json: String) : Event
}

/** Desempenho do PC (em %), chega a cada 2 s. gpu/disk podem faltar. */
data class PcStats(
    val cpu: Int, val ram: Int, val gpu: Int?, val disk: Int?,
    val ramUsed: Double, val ramTotal: Double, val diskFree: Int?, val diskTotal: Int?,
)

data class MixApp(val id: String, val name: String, val vol: Float, val mute: Boolean, val active: Boolean)
data class Mixer(val master: Float, val mute: Boolean, val playing: Boolean, val apps: List<MixApp>)

/**
 * Uma conexão por vez. Modo token: reconecta sozinho (1 s → 5 s), passando por todos os IPs conhecidos.
 * Modo PIN: tenta cada IP uma vez e avisa o resultado.
 */
class DeckClient(private val scope: CoroutineScope) {
    val status = MutableStateFlow<Status>(Status.Idle)
    val deck = MutableStateFlow<Deck?>(null)
    val events = MutableSharedFlow<Event>(extraBufferCapacity = 32)
    /** CPU e RAM do PC em %, para os widgets. */
    val stats = MutableStateFlow<PcStats?>(null)
    /** Volume geral e de cada app com som no PC. */
    val mixer = MutableStateFlow<Mixer?>(null)
    /** Ícone (PNG base64) de cada app do mixer; o PC manda só uma vez por conexão. */
    val mixIcons = HashMap<String, String>()
    /** Enquanto a barra é arrastada, a atualização periódica não pode puxar o volume de volta. */
    @Volatile var quietUntil = 0L

    private val http = OkHttpClient.Builder()
        .connectTimeout(2500, TimeUnit.MILLISECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(4, TimeUnit.SECONDS) // pong perdido derruba e reconecta
        .build()

    private var ws: WebSocket? = null
    private var gen = 0
    private var retry: Job? = null
    private var server: Server? = null
    private var hostIdx = 0
    private var backoff = 1000L

    private val deviceName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"

    /** Conecta com token salvo e mantém a conexão viva. */
    fun start(s: Server) {
        server = s; hostIdx = 0; backoff = 1000
        open(s.hosts.getOrElse(0) { "127.0.0.1" }, s.port) { put("t", "hello"); put("token", s.token) }
    }

    /** App em segundo plano: larga a conexão (sem ping a cada 4 s nem tentativas) mas guarda o PC. */
    @Volatile var paused = false
        private set
    fun pause() {
        if (paused) return
        paused = true; retry?.cancel(); gen++
        ws?.close(1000, null); ws = null
        if (server != null) status.value = Status.Idle
    }
    fun resume() { if (!paused) return; paused = false; kick() }

    /** Reconecta já (rede voltou, app voltou para frente). */
    fun kick() {
        if (paused) return
        val s = server ?: return
        if (status.value is Status.Online) return
        backoff = 1000
        retry?.cancel()
        open(s.hosts.getOrElse(hostIdx % s.hosts.size.coerceAtLeast(1)) { "127.0.0.1" }, s.port) { put("t", "hello"); put("token", s.token) }
    }

    fun updateHosts(hosts: List<String>) { server = server?.copy(hosts = hosts) }

    fun stop() {
        server = null; retry?.cancel(); gen++
        ws?.close(1000, null); ws = null
        status.value = Status.Idle
    }

    /** Pareamento: tenta cada endereço com o PIN. */
    fun pair(hosts: List<String>, port: Int, pin: String) {
        stop()
        pairNext(hosts, 0, port, pin)
    }

    private fun pairNext(hosts: List<String>, i: Int, port: Int, pin: String) {
        if (i >= hosts.size) { events.tryEmit(Event.PairFailed("Não achei o PC nesse endereço")); status.value = Status.Offline("sem conexão"); return }
        open(hosts[i], port, onFail = { pairNext(hosts, i + 1, port, pin) }) {
            put("t", "pair"); put("pin", pin)
        }
        pairing = Triple(hosts, port, i)
    }
    private var pairing: Triple<List<String>, Int, Int>? = null

    fun press(id: String): Boolean = send(JSONObject().put("t", "press").put("b", id))

    fun send(msg: JSONObject): Boolean {
        val s = ws ?: return false
        if (status.value !is Status.Online) return false
        return s.send(msg.toString())
    }

    private fun open(host: String, port: Int, onFail: (() -> Unit)? = null, first: JSONObject.() -> Unit) {
        val my = ++gen
        retry?.cancel()
        ws?.cancel()
        status.value = Status.Connecting(host)
        val req = Request.Builder().url("ws://$host:$port/").build()
        var authed = false
        ws = http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (my != gen) return
                val hello = JSONObject().put("device", deviceName).put("v", 1).apply(first)
                webSocket.send(hello.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (my != gen) return
                val m = try { JSONObject(text) } catch (_: Exception) { return }
                when (m.optString("t")) {
                    "paired" -> {
                        val p = pairing
                        val hosts = if (p != null) listOf(host) + p.first.filter { it != host } else listOf(host)
                        val s = Server(hosts, port, m.getString("token"), m.optString("name", "PC"))
                        server = s; pairing = null
                        events.tryEmit(Event.Paired(s))
                    }
                    "deck" -> {
                        authed = true; backoff = 1000
                        val d = m.getJSONObject("deck")
                        if (status.value !is Status.Online) mixIcons.clear() // conexão nova: o PC reenvia os ícones
                        deck.value = parseDeck(d)
                        events.tryEmit(Event.DeckJson(d.toString()))
                        status.value = Status.Online(server?.name ?: "PC", host)
                    }
                    "profile" -> deck.value = deck.value?.let { d ->
                        val id = m.optString("profile")
                        d.profiles.firstOrNull { it.id == id }?.let { events.tryEmit(Event.Profile(it.name)) }
                        d.copy(profile = id)
                    }
                    "state" -> deck.value = deck.value?.withState(m.optString("b"), m.optBoolean("on"))
                    "stats" -> stats.value = PcStats(
                        m.optInt("cpu"), m.optInt("ram"),
                        if (m.isNull("gpu") || !m.has("gpu")) null else m.optInt("gpu"),
                        if (m.has("disk")) m.optInt("disk") else null,
                        m.optDouble("ramUsed", 0.0), m.optDouble("ramTotal", 0.0),
                        if (m.has("diskFree")) m.optInt("diskFree") else null,
                        if (m.has("diskTotal")) m.optInt("diskTotal") else null,
                    )
                    "mixer" -> if (!m.has("error")) {
                        val arr = m.optJSONArray("apps")
                        val apps = (0 until (arr?.length() ?: 0)).map { i ->
                            val a = arr!!.getJSONObject(i)
                            val id = a.optString("id")
                            a.optString("icon").takeIf { it.isNotEmpty() }?.let { mixIcons[id] = it }
                            MixApp(id, a.optString("name", id), a.optDouble("vol", 1.0).toFloat(), a.optBoolean("mute"), a.optBoolean("active"))
                        }
                        val fresh = Mixer(m.optDouble("master", 1.0).toFloat(), m.optBoolean("mute"), m.optBoolean("playing"), apps)
                        val old = mixer.value
                        mixer.value = if (old != null && System.currentTimeMillis() < quietUntil) fresh.copy(
                            master = old.master,
                            apps = fresh.apps.map { a -> old.apps.firstOrNull { it.id == a.id }?.let { a.copy(vol = it.vol) } ?: a },
                        ) else fresh
                    }
                    "vol" -> if (System.currentTimeMillis() >= quietUntil) mixer.value = mixer.value?.let { x ->
                        val v = m.optDouble("vol", 0.0).toFloat(); val mu = m.optBoolean("mute")
                        val app = if (m.isNull("app")) "" else m.optString("app")
                        if (app.isEmpty()) x.copy(master = v, mute = mu)
                        else x.copy(apps = x.apps.map { if (it.id == app) it.copy(vol = v, mute = mu) else it })
                    }
                    "ack" -> events.tryEmit(Event.Ack(m.optString("b"), m.optBoolean("ok"), m.optString("msg").ifBlank { null }, m.optString("value").ifBlank { null }))
                    "error" -> when (m.optString("code")) {
                        "bad_pin" -> { gen++; events.tryEmit(Event.PairFailed("PIN incorreto")); status.value = Status.Offline("PIN incorreto") }
                        "bad_token" -> { gen++; server = null; events.tryEmit(Event.TokenRejected); status.value = Status.Offline("pareamento removido no PC") }
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = lost(my, authed, onFail)
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = lost(my, authed, onFail)
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(1000, null) }
        })
    }

    private fun lost(my: Int, authed: Boolean, onFail: (() -> Unit)?) {
        if (my != gen) return
        if (!authed && onFail != null) { onFail(); return }
        val s = server ?: return
        status.value = Status.Offline("reconectando…")
        if (!authed) hostIdx++ // esse IP não respondeu: tenta o próximo
        retry = scope.launch {
            delay(backoff)
            backoff = (backoff * 2).coerceAtMost(5000)
            if (server != null && !paused) {
                val host = s.hosts.getOrElse(hostIdx % s.hosts.size.coerceAtLeast(1)) { "127.0.0.1" }
                open(host, s.port) { put("t", "hello"); put("token", s.token) }
            }
        }
    }
}
