package com.massi.miao

import android.content.Context
import com.google.gson.Gson
import java.io.File
import java.util.Locale

val ITL: Locale = Locale.ITALIAN

/* stessi campi della versione web, così la vecchia memoria si recupera */
data class Nota(var g: String = "", var k: String = "a", var e: String = "🐱", var t: String = "", var f: String = "", var ts: Long = 0)

data class Scheda(
    var cibo: String? = null, var noCibo: String? = null, var pasti: String? = null, var dose: String? = null,
    var lettiera: String? = null, var ogniLet: String? = null, var peso: String? = null, var nascita: String? = null,
    var vet: String? = null, var vacc: String? = null, var pulci: String? = null, var gioco: String? = null, var note: String? = null,
    var ultLet: Long? = null, var ultPap: Long? = null,
)

data class Dati(
    var gatti: MutableList<String> = mutableListOf("Pandoro", "Ultimo"),
    var sel: String = "Pandoro",
    var diario: MutableList<Nota> = mutableListOf(),
    var col: MutableMap<String, String> = mutableMapOf("Pandoro" to "#f0a63a", "Ultimo" to "#8a8fa8"),
    var schede: MutableMap<String, Scheda> = mutableMapOf(),
    var migrato: Boolean? = false,
    var avvisi: Boolean? = true,
)

val PAL = listOf("#e8835a", "#4a4a5e", "#d9c3a5", "#f2ece0", "#a0714f", "#c9a0dc", "#f0a63a", "#8a8fa8")
val OGNI_LET = linkedMapOf("Ogni giorno" to 1, "Ogni 2 giorni" to 2, "Ogni 3 giorni" to 3, "Una volta a settimana" to 7)
val LETTIERE = listOf("Agglomerante (argilla)", "Silicio", "Vegetale / mais", "Tofu", "Pellet di legno", "Carta")

object Store {
    lateinit var app: Context
    var d = Dati()
    private val gson = Gson()
    private val file get() = File(app.filesDir, "miao.json")

    fun init(c: Context) {
        if (::app.isInitialized) return
        app = c.applicationContext
        try { if (file.exists()) d = gson.fromJson(file.readText(), Dati::class.java) ?: Dati() } catch (_: Exception) {}
        sistema()
    }

    private fun sistema() {
        if (d.gatti.isNullOrEmpty()) d.gatti = mutableListOf("Pandoro", "Ultimo")
        if (d.diario == null) d.diario = mutableListOf()
        if (d.col == null) d.col = mutableMapOf()
        if (d.schede == null) d.schede = mutableMapOf()
        if (d.sel !in d.gatti) d.sel = d.gatti.first()
        d.gatti.forEach { colore(it) }
    }

    fun salva() {
        try { val t = File(app.filesDir, "miao.tmp"); t.writeText(gson.toJson(d)); t.renameTo(file) } catch (_: Exception) {}
    }

    fun colore(g: String): String = d.col.getOrPut(g) { PAL[(d.gatti.indexOf(g).coerceAtLeast(0)) % PAL.size] }
    fun scheda(g: String = d.sel): Scheda = d.schede.getOrPut(g) { Scheda() }

    fun aggiungi(nome: String) {
        val n = nome.trim().replaceFirstChar { it.uppercase() }.take(20)
        if (n.isEmpty() || n in d.gatti) return
        d.gatti.add(n); d.sel = n; colore(n); salva()
    }

    fun togli(g: String) {
        if (d.gatti.size <= 1) return
        d.gatti.remove(g); d.schede.remove(g); d.diario.removeAll { it.g == g }
        if (d.sel == g) d.sel = d.gatti.first()
        salva()
    }

    fun annota(k: String, e: String, t: String, f: String) {
        d.diario.add(Nota(d.sel, k, e, t, f, System.currentTimeMillis()))
        if (d.diario.size > 500) d.diario = d.diario.takeLast(500).toMutableList()
        salva()
    }

    /* i dati salvati, per la pagina */
    fun testo(): String = gson.toJson(d)

    fun carica(testo: String): Boolean = try {
        val x = gson.fromJson(testo, Dati::class.java)
        if (x?.gatti.isNullOrEmpty()) false else { val a = d.avvisi; d = x; if (x.avvisi == null) d.avvisi = a; sistema(); salva(); true }
    } catch (_: Exception) { false }

    /* quanto manca / quanto è passato, detto bene */
    fun fa(ts: Long?): String? {
        if (ts == null || ts == 0L) return null
        val m = ((System.currentTimeMillis() - ts) / 60000).toInt()
        if (m < 60) return if (m < 2) "adesso" else "$m minuti fa"
        val h = Math.round(m / 60.0).toInt()
        if (h < 24) return if (h == 1) "1 ora fa" else "$h ore fa"
        val g = Math.round(h / 24.0).toInt()
        return if (g == 1) "ieri" else "$g giorni fa"
    }

    fun giorniLettiera(g: String): Pair<Double?, Int> {
        val s = scheda(g)
        val lim = OGNI_LET[s.ogniLet] ?: 2
        return (s.ultLet?.let { (System.currentTimeMillis() - it) / 86_400_000.0 }) to lim
    }
}
