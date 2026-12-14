package com.massi.ristorante

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import com.google.gson.Gson
import java.io.File
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

/* Stessi nomi dei campi della versione web: i backup si scambiano tra web e app. */
data class Loc(var nome: String? = "Tavola", var coperto: Double = 2.0, var iva: Double = 10.0, var indirizzo: String? = "",
               var rtIp: String? = "", var rtAuto: Boolean? = false)
data class Piatto(var id: String = "", var cat: String = "", var nome: String = "", var prezzo: Double = 0.0,
                  var dest: String? = "cucina", var desc: String? = "", var on: Boolean = true)
data class Tavolo(var id: String = "", var nome: String = "", var zona: String = "Sala", var posti: Int = 4)
data class Riga(var id: String = "", var piatto: String = "", var nome: String = "", var prezzo: Double = 0.0, var qta: Int = 1,
                var note: String? = "", var dest: String? = "cucina", var stato: String = "bozza", var t: Long? = null)
data class Parz(var imp: Double = 0.0, var metodo: String = "")
data class Ordine(var id: String = "", var tav: String = "", var coperti: Int = 0, var aperto: Long = 0,
                  var righe: MutableList<Riga> = mutableListOf(), var conto: Boolean = false, var sconto: Double = 0.0,
                  var scontoTipo: String? = "€", var asporto: Boolean? = false, var nome: String? = null, var ora: String? = null,
                  var tel: String? = null, var pagato: Double? = null, var parziali: MutableList<Parz>? = null,
                  var assegna: MutableMap<String, Int>? = null, var pagatiP: MutableList<Int>? = null)
data class RigaS(var nome: String = "", var qta: Int = 0, var prezzo: Double = 0.0, var cat: String? = "")
data class Conto(var id: String = "", var data: String = "", var ora: Long = 0, var aperto: Long = 0, var tav: String = "",
                 var coperti: Int = 0, var righe: List<RigaS> = listOf(), var tot: Double = 0.0, var sconto: Double = 0.0,
                 var pag: List<Parz> = listOf())
data class Pren(var id: String = "", var nome: String = "", var pers: Int = 2, var data: String = "", var ora: String = "20:00",
                var tel: String? = "", var tav: String? = "", var note: String? = "", var arrivati: Boolean? = false)
data class Dati(var loc: Loc = Loc(), var cat: MutableList<String> = mutableListOf(), var menu: MutableList<Piatto> = mutableListOf(),
                var tav: MutableList<Tavolo> = mutableListOf(), var ordini: MutableMap<String, Ordine> = linkedMapOf(),
                var storico: MutableList<Conto> = mutableListOf(), var pren: MutableList<Pren> = mutableListOf(),
                var ver: Int? = 1, var migrato: Boolean? = false)

data class Tot(val sub: Double, val cop: Double, val tot: Double, val sconto: Double)

val DEST = linkedMapOf("cucina" to "👨‍🍳 Cucina", "pizzeria" to "🍕 Pizzeria", "bar" to "🍷 Bar")
/* niente buoni pasto: solo contanti ed elettronici */
val METODI = listOf("Contanti" to "💶", "Carta / POS" to "💳", "Satispay" to "📱")
fun elettronico(m: String) = m != "Contanti"

fun emojiCat(c: String): String {
    val x = c.lowercase()
    return when {
        "antipast" in x -> "🍞"; "prim" in x -> "🍝"; "second" in x -> "🥩"; "pizz" in x -> "🍕"; "contorn" in x -> "🥗"
        "frutt" in x -> "🍎"; "dolc" in x || "dessert" in x -> "🍰"; "vin" in x -> "🍷"; "bevand" in x || "bibit" in x -> "🥤"
        "birr" in x -> "🍺"; "caff" in x || "bar" in x -> "☕"; "pesce" in x || "mare" in x -> "🐟"; "panin" in x -> "🥪"; else -> "🍽️"
    }
}

/* Conto separato: ogni piatto (una porzione alla volta) si assegna a una persona.
   I piatti non assegnati si dividono tra tutti; il coperto lo paga ognuno per sé. */
fun persone(o: Ordine): Int = if (o.asporto == true) maxOf(1, o.coperti) else maxOf(1, o.coperti)
fun quote(o: Ordine): List<Double> {
    val n = persone(o); val tt = totali(o)
    val own = DoubleArray(n + 1); var shared = 0.0
    o.righe.forEach { r -> for (k in 0 until r.qta) { val p = o.assegna?.get("${r.id}:$k") ?: 0; if (p in 1..n) own[p] += r.prezzo else shared += r.prezzo } }
    val f = if (tt.sub + tt.cop > 0) tt.tot / (tt.sub + tt.cop) else 1.0
    return (1..n).map { p -> Math.round((own[p] + tt.cop / n + shared / n) * f * 100) / 100.0 }
}
fun perPortata(righe: List<Pair<String, Double>>): List<Pair<String, Double>> {
    val m = linkedMapOf<String, Double>(); righe.forEach { (c, v) -> m[c] = (m[c] ?: 0.0) + v }
    return m.entries.sortedByDescending { it.value }.map { it.key to it.value }
}

private var cnt = 0
fun uid(): String = java.lang.Long.toString(System.currentTimeMillis(), 36) + (cnt++ % 1296).toString(36).padStart(2, '0') + (0..1295).random().toString(36)
fun oggi(): String = LocalDate.now().toString()
fun eur(n: Double): String {
    val f = NumberFormat.getCurrencyInstance(Locale.ITALY); f.minimumFractionDigits = 2; f.maximumFractionDigits = 2
    return f.format(Math.round(n * 100) / 100.0)
}
fun num(s: String): Double = s.replace(',', '.').trim().toDoubleOrNull() ?: 0.0
private val HM = DateTimeFormatter.ofPattern("HH:mm")
fun hm(t: Long): String = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(HM)
fun dataOra(t: Long): String = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM HH:mm", Locale.ITALIAN))
fun ago(t: Long): String { val m = ((System.currentTimeMillis() - t) / 60000).toInt(); return if (m < 1) "adesso" else if (m < 60) "$m min" else "${m / 60} h ${m % 60} min" }
fun dataBella(s: String): String = try { LocalDate.parse(s).format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ITALIAN)) } catch (_: Exception) { s }

fun totali(o: Ordine): Tot {
    val sub = o.righe.sumOf { it.prezzo * it.qta }
    val cop = if (o.asporto == true) 0.0 else o.coperti * Store.d.loc.coperto
    val sc = o.sconto
    val tot = max(0.0, sub + cop - (if (o.scontoTipo == "%") (sub + cop) * sc / 100 else sc))
    return Tot(sub, cop, tot, sub + cop - tot)
}

fun nomeOrdine(o: Ordine): String = if (o.asporto == true) "🥡 " + (o.nome ?: "Asporto") else "Tavolo " + (Store.d.tav.find { it.id == o.tav }?.nome ?: "?")

object Store {
    lateinit var app: Context
    var d = Dati()
    val ver = mutableIntStateOf(0)
    var nuovo = false
    private val gson = Gson()
    private val file get() = File(app.filesDir, "tavola.json")

    fun init(c: Context) {
        if (::app.isInitialized) return
        app = c.applicationContext
        val letto = try { if (file.exists()) gson.fromJson(file.readText(), Dati::class.java) else null } catch (_: Exception) {
            try { file.copyTo(File(app.filesDir, "tavola-rotto.json"), true) } catch (_: Exception) {}; null
        }
        if (letto != null && ok(letto)) d = letto else { d = demo(); nuovo = true; salva() }
    }

    private fun ok(j: Dati?): Boolean {
        if (j == null) return false
        if (j.menu == null || j.tav == null) return false
        if (j.loc == null) j.loc = Loc()
        j.tav.forEach { if (it.zona == null) it.zona = "Sala" }
        if (j.cat == null) j.cat = mutableListOf()
        if (j.ordini == null) j.ordini = linkedMapOf()
        if (j.storico == null) j.storico = mutableListOf()
        if (j.pren == null) j.pren = mutableListOf()
        j.menu.forEach { if (it.cat !in j.cat) j.cat.add(it.cat) }
        j.ordini.values.forEach { if (it.righe == null) it.righe = mutableListOf() }
        return j.menu.isNotEmpty() || j.tav.isNotEmpty()
    }

    fun salva() {
        try { file.writeText(gson.toJson(d)) } catch (_: Exception) { Ui.toast("Memoria piena: fai un backup") }
        ver.intValue++
    }

    fun copia(): String = gson.toJson(d)

    /* true se il file è un backup valido di Tavola (anche quello del sito) */
    fun carica(s: String): Boolean {
        val j = try { gson.fromJson(s, Dati::class.java) } catch (_: Exception) { null }
        if (!ok(j)) return false
        j!!.migrato = true; d = j; salva(); return true
    }

    fun csv(): String {
        val r = mutableListOf(listOf("Data", "Ora", "Tavolo", "Coperti", "Totale", "Sconto", "Pagamento"))
        d.storico.forEach { s ->
            r.add(listOf(s.data, hm(s.ora), s.tav, s.coperti.toString(), "%.2f".format(s.tot).replace('.', ','),
                "%.2f".format(s.sconto).replace('.', ','), s.pag.joinToString(" + ") { it.metodo + " " + "%.2f".format(it.imp) }))
        }
        return "﻿" + r.joinToString("\r\n") { x -> x.joinToString(";") { "\"" + it.replace("\"", "\"\"") + "\"" } }
    }

    private fun demo(): Dati {
        val cat = mutableListOf("Antipasti", "Primi", "Secondi", "Pizze", "Contorni", "Dolci", "Bevande", "Vini")
        fun p(c: String, n: String, pr: Double, dest: String = "cucina") = Piatto(uid(), c, n, pr, dest, "", true)
        val menu = mutableListOf(
            p("Antipasti", "Tagliere di salumi e formaggi", 14.0), p("Antipasti", "Bruschette miste", 7.0), p("Antipasti", "Frittura di calamari", 12.0), p("Antipasti", "Burrata con pomodorini", 9.0),
            p("Primi", "Spaghetti alle vongole", 14.0), p("Primi", "Carbonara", 11.0), p("Primi", "Tagliatelle al ragù", 11.0), p("Primi", "Risotto ai funghi porcini", 13.0), p("Primi", "Gnocchi al pesto", 10.0),
            p("Secondi", "Tagliata di manzo con rucola", 18.0), p("Secondi", "Grigliata di pesce", 20.0), p("Secondi", "Cotoletta alla milanese", 14.0), p("Secondi", "Filetto di branzino", 17.0),
            p("Pizze", "Margherita", 7.0, "pizzeria"), p("Pizze", "Diavola", 8.5, "pizzeria"), p("Pizze", "Capricciosa", 9.5, "pizzeria"), p("Pizze", "Quattro formaggi", 9.0, "pizzeria"), p("Pizze", "Bufala e crudo", 11.0, "pizzeria"),
            p("Contorni", "Patate al forno", 4.5), p("Contorni", "Verdure grigliate", 5.0), p("Contorni", "Insalata mista", 4.0),
            p("Dolci", "Tiramisù", 6.0), p("Dolci", "Panna cotta", 5.0), p("Dolci", "Sorbetto al limone", 4.0),
            p("Bevande", "Acqua naturale 0,75", 2.5, "bar"), p("Bevande", "Acqua frizzante 0,75", 2.5, "bar"), p("Bevande", "Coca-Cola", 3.0, "bar"),
            p("Bevande", "Birra alla spina media", 5.0, "bar"), p("Bevande", "Caffè", 1.5, "bar"), p("Bevande", "Amaro", 4.0, "bar"),
            p("Vini", "Vino della casa ½ l", 8.0, "bar"), p("Vini", "Prosecco DOC bottiglia", 22.0, "bar"), p("Vini", "Chianti Classico bottiglia", 26.0, "bar"),
        )
        val tav = mutableListOf<Tavolo>()
        for (i in 1..12) tav.add(Tavolo(uid(), "$i", "Sala", if (i % 3 != 0) 4 else 6))
        for (i in 1..6) tav.add(Tavolo(uid(), "${20 + i}", "Dehors", if (i % 3 != 0) 4 else 6))
        return Dati(Loc("Tavola", 2.0, 10.0, ""), cat, menu, tav)
    }

    /* ---------- azioni ---------- */
    fun apri(tid: String, coperti: Int) {
        d.ordini[tid] = Ordine(uid(), tid, max(1, coperti), System.currentTimeMillis())
        d.pren.find { it.data == oggi() && it.tav == tid && it.arrivati != true }?.arrivati = true
        salva()
    }

    fun aggiungi(o: Ordine, p: Piatto) {
        if (!p.on) { Ui.toast("Piatto esaurito"); return }
        val ex = o.righe.find { it.stato == "bozza" && it.piatto == p.id && it.note.isNullOrBlank() }
        if (ex != null) ex.qta++ else o.righe.add(Riga(uid(), p.id, p.nome, p.prezzo, 1, "", p.dest ?: "cucina", "bozza"))
        salva()
    }

    fun invia(o: Ordine) {
        val now = System.currentTimeMillis()
        o.righe.forEach { if (it.stato == "bozza") { it.stato = if (it.dest == "bar") "pronto" else "nuovo"; it.t = now } }
        o.conto = false; salva()
    }

    fun chiudi(tid: String, metodo: String?) {
        val o = d.ordini[tid] ?: return
        val tt = totali(o)
        val pag = (o.parziali ?: mutableListOf()).toMutableList()
        val resto = tt.tot - (o.pagato ?: 0.0)
        if (metodo != null && resto > 0.004) {
            pag.add(Parz(resto, metodo))
            if (d.loc.rtAuto == true && !d.loc.rtIp.isNullOrBlank()) Rt.scontrino(o, metodo, if ((o.pagato ?: 0.0) > 0) resto else null)
        }
        d.storico.add(Conto(uid(), oggi(), System.currentTimeMillis(), o.aperto,
            if (o.asporto == true) "Asporto " + (o.nome ?: "") else "Tavolo " + (d.tav.find { it.id == tid }?.nome ?: ""),
            o.coperti, o.righe.map { r -> RigaS(r.nome, r.qta, r.prezzo, d.menu.find { it.id == r.piatto }?.cat ?: "") },
            tt.tot, tt.sconto, pag))
        d.ordini.remove(tid); salva()
        Ui.conto = null; Ui.tavolo = null
        Ui.toast("Conto chiuso: ${eur(tt.tot)} ✅")
    }

    fun testoConto(o: Ordine, parti: Int?): String {
        val tt = totali(o)
        val sb = StringBuilder("${d.loc.nome ?: "Tavola"}\n${nomeOrdine(o).removePrefix("🥡 ")} · ${dataOra(System.currentTimeMillis())}\n\n")
        o.righe.forEach { sb.append("${it.qta} x ${it.nome}  ${eur(it.prezzo * it.qta)}\n") }
        if (tt.cop > 0) sb.append("Coperto ${o.coperti} x ${eur(d.loc.coperto)}  ${eur(tt.cop)}\n")
        if (tt.sconto > 0) sb.append("Sconto −${eur(tt.sconto)}\n")
        sb.append("\nTOTALE ${eur(tt.tot)}")
        if (parti != null && parti > 1) sb.append("\nA testa ($parti): ${eur(tt.tot / parti)}")
        sb.append("\n\nGrazie e a presto!")
        return sb.toString()
    }

    fun htmlPreconto(o: Ordine): String {
        val tt = totali(o)
        fun e(s: String) = s.replace("&", "&amp;").replace("<", "&lt;")
        fun r(a: String, b: String) = "<div style='display:flex;justify-content:space-between'><span>${e(a)}</span><span>${e(b)}</span></div>"
        val sb = StringBuilder("<html><body style='font-family:monospace;font-size:13px;width:280px'><div style='text-align:center'><b style='font-size:15px'>${e(d.loc.nome ?: "")}</b><br>${e(d.loc.indirizzo ?: "")}<br>PRECONTO — non fiscale<br>${e(nomeOrdine(o).removePrefix("🥡 "))} · ${dataOra(System.currentTimeMillis())}</div><hr>")
        o.righe.forEach { sb.append(r("${it.qta} ${it.nome}", eur(it.prezzo * it.qta))) }
        if (tt.cop > 0) sb.append(r("${o.coperti} Coperto", eur(tt.cop)))
        if (tt.sconto > 0) sb.append(r("Sconto", "-" + eur(tt.sconto)))
        sb.append("<hr><div style='display:flex;justify-content:space-between;font-size:15px'><b>TOTALE</b><b>${eur(tt.tot)}</b></div><br><div style='text-align:center'>Grazie!</div></body></html>")
        return sb.toString()
    }
}

/* aggiunge n tavoli numerati dopo l'ultimo numero */
fun Store.aggiungiTavoli(n: Int, zona: String, posti: Int) {
    var x = d.tav.mapNotNull { it.nome.toIntOrNull() }.maxOrNull() ?: 0
    repeat(n.coerceIn(1, 100)) { x++; d.tav.add(Tavolo(uid(), "$x", zona, posti)) }
    salva()
}
