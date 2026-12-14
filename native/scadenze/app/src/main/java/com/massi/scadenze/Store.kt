package com.massi.scadenze

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.gson.Gson
import java.io.File
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

val ITL: Locale = Locale.ITALIAN

/* Stessi nomi dei campi della versione web: le copie di sicurezza si scambiano. */
data class Voce(
    var id: String = "",
    var nome: String = "",
    var data: String = "",
    var imp: Double = 0.0,
    var rip: String = "no",
    var cat: String = "altro",
    var pre: String = "3",
    var note: String? = "",
)

data class Pag(var nome: String = "", var imp: Double = 0.0, var ts: Long = 0, var id: String? = null, var data: String? = null)

data class Dati(
    var v: MutableList<Voce> = mutableListOf(),
    var pag: MutableList<Pag> = mutableListOf(),
    var filtro: String? = "tutte",
    var ora: Int? = 9,
    var migrato: Boolean? = false,
)

val CAT = linkedMapOf(
    "casa" to ("🏠" to "Casa"), "bollette" to ("💡" to "Bollette"), "auto" to ("🚗" to "Auto"),
    "abbon" to ("📱" to "Abbonamenti"), "tasse" to ("🧾" to "Tasse"), "salute" to ("🩺" to "Salute"),
    "gatti" to ("🐱" to "Gatti"), "altro" to ("📌" to "Altro"),
)
val RIP = linkedMapOf(
    "no" to "Una volta", "m" to "Ogni mese", "2m" to "Ogni 2 mesi", "3m" to "Ogni 3 mesi",
    "6m" to "Ogni 6 mesi", "a" to "Ogni anno", "2a" to "Ogni 2 anni",
)
val MESI_RIP = mapOf("m" to 1L, "2m" to 2L, "3m" to 3L, "6m" to 6L, "a" to 12L, "2a" to 24L)
val ANNO = mapOf("no" to 0.0, "m" to 12.0, "2m" to 6.0, "3m" to 4.0, "6m" to 2.0, "a" to 1.0, "2a" to 0.5)
val PRE = linkedMapOf("0" to "Il giorno stesso", "1" to "1 giorno prima", "3" to "3 giorni prima", "7" to "1 settimana prima", "15" to "15 giorni prima", "30" to "1 mese prima")
val PRESET = listOf(
    Triple("Affitto", "casa", "m"), Triple("Luce", "bollette", "2m"), Triple("Gas", "bollette", "2m"),
    Triple("Acqua", "bollette", "3m"), Triple("Internet", "bollette", "m"), Triple("Telefono", "bollette", "m"),
    Triple("Bollo auto", "auto", "a"), Triple("Assicurazione auto", "auto", "a"), Triple("Revisione", "auto", "2a"),
    Triple("Tagliando", "auto", "a"), Triple("TARI", "tasse", "6m"), Triple("Canone RAI", "tasse", "no"),
    Triple("Abbonamento Claude", "abbon", "m"), Triple("Gemini", "abbon", "m"), Triple("Netflix", "abbon", "m"),
    Triple("Veterinario", "gatti", "a"), Triple("Crocchette", "gatti", "m"),
)

fun oggi(): LocalDate = LocalDate.now()
fun dd(s: String): LocalDate = try { LocalDate.parse(s) } catch (_: Exception) { oggi() }
fun giorni(s: String): Long = ChronoUnit.DAYS.between(oggi(), dd(s))

/* stesso giorno del mese, o l'ultimo se il mese è più corto (31 gen -> 28 feb) */
fun avanza(s: String, r: String, verso: Long = 1): String? {
    val m = MESI_RIP[r] ?: return null
    val d = dd(s)
    return d.withDayOfMonth(1).plusMonths(m * verso).let { n -> n.withDayOfMonth(minOf(d.dayOfMonth, n.lengthOfMonth())) }.toString()
}

/* tutte le date di una voce dalla sua prossima scadenza fino a "fino" */
fun occ(v: Voce, fino: LocalDate): List<String> {
    val out = ArrayList<String>()
    var d: String? = v.data
    var n = 0
    while (d != null && !dd(d).isAfter(fino) && n < 400) { out.add(d); d = avanza(d, v.rip); n++ }
    return out
}

fun euro(n: Double): String {
    val f = NumberFormat.getCurrencyInstance(Locale.ITALY)
    f.maximumFractionDigits = if (n % 1.0 != 0.0) 2 else 0
    f.minimumFractionDigits = f.maximumFractionDigits
    return f.format(n)
}

private val FD = DateTimeFormatter.ofPattern("d MMMM", ITL)
private val FDY = DateTimeFormatter.ofPattern("d MMMM yyyy", ITL)
fun dataBella(s: String): String { val d = dd(s); return d.format(if (d.year != oggi().year) FDY else FD) }

/* colore: r rosso (scaduta/oggi), g giallo (entro 7 giorni), v normale */
fun stato(v: Voce): Pair<Char, String> {
    val g = giorni(v.data)
    return when {
        g < -1 -> 'r' to "Scaduta da ${-g} giorni"
        g == -1L -> 'r' to "Scaduta ieri"
        g == 0L -> 'r' to "Scade oggi"
        g == 1L -> 'g' to "Domani"
        g <= 7 -> 'g' to "Tra $g giorni"
        else -> 'v' to dataBella(v.data)
    }
}

fun annuo(v: Voce): Double = if (v.rip == "no") (if (giorni(v.data) <= 365) v.imp else 0.0) else v.imp * (ANNO[v.rip] ?: 0.0)

object Store {
    lateinit var app: Context
    var d = Dati()
    private val gson = Gson()
    val ver = mutableIntStateOf(0)
    var scheda by mutableStateOf<Voce?>(null)   // voce aperta nella scheda (id vuoto = nuova)

    private val file get() = File(app.filesDir, "scadenze.json")

    fun init(c: Context) {
        if (::app.isInitialized) return
        app = c.applicationContext
        try { if (file.exists()) d = gson.fromJson(file.readText(), Dati::class.java) ?: Dati() } catch (_: Exception) {
            try { file.copyTo(File(app.filesDir, "scadenze-rotto.json"), true) } catch (_: Exception) {}
        }
        sistema()
    }

    private fun sistema() {
        if (d.v == null) d.v = mutableListOf()
        if (d.pag == null) d.pag = mutableListOf()
        d.v.forEach { if (it.id.isBlank()) it.id = nuovoId(); if (it.rip.isBlank()) it.rip = "no"; if (CAT[it.cat] == null) it.cat = "altro" }
    }

    fun salva() {
        try {
            val t = File(app.filesDir, "scadenze.tmp"); t.writeText(gson.toJson(d)); t.renameTo(file)
        } catch (_: Exception) {}
        ver.intValue++
        Widget.aggiorna(app)
    }

    fun nuovoId() = System.currentTimeMillis().toString(36) + (Math.random() * 1e8).toLong().toString(36)

    fun ordinate(): List<Voce> = d.v.sortedBy { it.data }

    fun metti(v: Voce) {
        if (v.id.isBlank()) { v.id = nuovoId(); d.v.add(v) }
        else { val i = d.v.indexOfFirst { it.id == v.id }; if (i >= 0) d.v[i] = v else d.v.add(v) }
        salva(); Avvisi.programma()
    }

    fun elimina(id: String): Voce? {
        val v = d.v.find { it.id == id } ?: return null
        d.v.remove(v); salva(); return v
    }

    /* segna pagato: va alla prossima data, o sparisce se era una volta sola */
    fun paga(id: String): String? {
        val v = d.v.find { it.id == id } ?: return null
        d.pag.add(Pag(v.nome, v.imp, System.currentTimeMillis(), v.id, v.data))
        if (d.pag.size > 500) d.pag = d.pag.takeLast(500).toMutableList()
        val n = avanza(v.data, v.rip)
        val msg = if (n != null) { v.data = n; "Pagato. Prossima: ${dataBella(n)}" } else { d.v.remove(v); "Pagato e tolto dalla lista" }
        salva(); Avvisi.togli(v.id)
        return msg
    }

    fun annullaUltimo(): Boolean {
        val p = d.pag.removeLastOrNull() ?: return false
        val v = d.v.find { it.id == p.id } ?: d.v.find { it.nome == p.nome }
        if (v != null) { if (p.data != null) v.data = p.data!! else avanza(v.data, v.rip, -1)?.let { v.data = it } }
        else if (p.data != null) d.v.add(Voce(p.id ?: nuovoId(), p.nome, p.data!!, p.imp, "no"))
        salva(); return true
    }

    /* totali in alto */
    fun totali(): Pair<Double, Double> {
        val o = oggi(); val fm = o.withDayOfMonth(o.lengthOfMonth()); val f30 = o.plusDays(30)
        var tm = 0.0; var t30 = 0.0
        for (v in d.v) for (x in occ(v, maxOf(fm, f30))) {
            val dx = dd(x)
            if (!dx.isAfter(fm)) tm += v.imp
            if (!dx.isAfter(f30)) t30 += v.imp
        }
        return tm to t30
    }

    fun daAvvisare(): List<Voce> = d.v.filter { giorni(it.data) <= (it.pre.toLongOrNull() ?: 3) }.sortedBy { it.data }

    /* copie di sicurezza, compatibili con la versione web */
    fun copia(): String = gson.toJson(mapOf("app" to "scadenze", "v" to d.v, "pag" to d.pag))

    fun carica(testo: String): Int? = try {
        val x = gson.fromJson(testo, Dati::class.java)
        if (x?.v == null) null else { d.v = x.v; d.pag = x.pag ?: mutableListOf(); sistema(); salva(); Avvisi.programma(); d.v.size }
    } catch (_: Exception) { null }
}
