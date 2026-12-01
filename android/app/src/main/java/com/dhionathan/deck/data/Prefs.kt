package com.dhionathan.deck.data

import android.content.Context

/** O PC pareado: endereços conhecidos, porta, token e nome. */
data class Server(val hosts: List<String>, val port: Int, val token: String, val name: String)

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("deck", Context.MODE_PRIVATE)

    var server: Server?
        get() {
            val token = sp.getString("token", null) ?: return null
            val hosts = sp.getString("hosts", "")!!.split(',').filter { it.isNotBlank() }
            return Server(hosts, sp.getInt("port", 7531), token, sp.getString("name", "PC")!!)
        }
        set(v) {
            sp.edit().apply {
                if (v == null) { remove("token"); remove("hosts"); remove("name"); remove("deck") }
                else {
                    putString("token", v.token); putString("hosts", v.hosts.distinct().joinToString(","))
                    putInt("port", v.port); putString("name", v.name)
                }
            }.apply()
        }

    var lastDeck: String?
        get() = sp.getString("deck", null)
        set(v) = sp.edit().putString("deck", v).apply()

    /** 0 escuro, 1 claro, 2 céu. Quem só tinha o "claro" antigo continua nele; o resto começa no céu. */
    var theme: Int
        get() = sp.getInt("theme", 2)
        set(v) = sp.edit().putInt("theme", v).apply()

    /** Modo descanso (relógio depois de 3 min sem toque). */
    var rest: Boolean
        get() = sp.getBoolean("rest", true)
        set(v) = sp.edit().putBoolean("rest", v).apply()

    /** Nomes embaixo dos ícones dos botões. */
    var labels: Boolean
        get() = sp.getBoolean("labels", true)
        set(v) = sp.edit().putBoolean("labels", v).apply()

    /** Economia de bateria: tela a 60 Hz em vez de 120 Hz. */
    var eco: Boolean
        get() = sp.getBoolean("eco", true)
        set(v) = sp.edit().putBoolean("eco", v).apply()

    /** Painel de desempenho do PC (CPU, RAM, GPU, disco). */
    var perf: Boolean
        get() = sp.getBoolean("perf", true)
        set(v) = sp.edit().putBoolean("perf", v).apply()

    /** Estilo do relógio do modo descanso (0 fino, 1 grosso, 2 analógico, 3 painel). */
    var clock: Int
        get() = sp.getInt("clock", 0)
        set(v) = sp.edit().putInt("clock", v).apply()

    var dim: Boolean
        get() = sp.getBoolean("dim", false)
        set(v) = sp.edit().putBoolean("dim", v).apply()
}
