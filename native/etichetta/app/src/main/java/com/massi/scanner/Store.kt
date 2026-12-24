package com.massi.scanner

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import com.google.gson.Gson
import com.google.gson.JsonParser
import java.io.File
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class Pref(
    var insetti: Boolean = true, var sintetica: Boolean = true, var conservanti: Boolean = true,
    var rischio: Boolean = true, var palma: Boolean = true, var ultra: Boolean = false,
    var zucchero: Boolean = false, var sale: Boolean = false, var vibra: Boolean = true,
    var allergeni: MutableList<String> = mutableListOf(),
)

data class Storico(
    var code: String = "", var name: String = "", var brand: String = "", var img: String = "",
    var score: Int = 0, var alarm: Boolean = false, var ts: Long = 0, var p: String = "{}", var preferito: Boolean = false,
)

data class Voce(var id: String = "", var name: String = "", var code: String = "", var score: Int? = null, var done: Boolean = false)

data class Dispensa(var id: String = "", var name: String = "", var exp: String = "", var code: String = "", var score: Int? = null, var qta: Int = 1)

data class Prezzo(var price: Double = 0.0, var shop: String = "", var date: String = "")

data class Msg(var role: String = "user", var text: String = "")

data class Dati(
    var pref: Pref = Pref(),
    var storico: MutableList<Storico> = mutableListOf(),
    var lista: MutableList<Voce> = mutableListOf(),
    var dispensa: MutableList<Dispensa> = mutableListOf(),
    var prezzi: MutableMap<String, MutableList<Prezzo>> = mutableMapOf(),
    var nomi: MutableMap<String, String> = mutableMapOf(),
    var chat: MutableList<Msg> = mutableListOf(),
    var avvisi: Boolean = true,
    var giorniAvviso: Int = 3,
    var migrato: Boolean? = null,
    var scansioni: Int = 0,
)

object Store {
    lateinit var app: Context
    private val gson = Gson()
    var d = Dati()
    val ver = mutableIntStateOf(0)
    private val file get() = File(app.filesDir, "dati.json")

    fun init(c: Context) {
        Riserve.init(c)
        if (::app.isInitialized) return
        app = c.applicationContext
        try { if (file.exists()) d = gson.fromJson(file.readText(), Dati::class.java) ?: Dati() } catch (_: Exception) { d = Dati() }
        // campi nulli se il file è vecchio
        if (d.pref == null) d.pref = Pref()
        Additivi.carica(app)
    }

    fun salva() {
        try { val t = File(app.filesDir, "dati.tmp"); t.writeText(gson.toJson(d)); t.renameTo(file) } catch (_: Exception) {}
        ver.intValue++
    }

    fun nuovoId() = System.currentTimeMillis().toString() + (1000..9999).random()

    /* ---- cronologia ---- */
    fun salvaStorico(p: Prodotto, a: Analisi) {
        val prev = d.storico.find { it.code == p.code }
        d.storico.removeAll { it.code == p.code }
        d.storico.add(0, Storico(p.code, d.nomi[p.code] ?: p.nome, p.marca, p.immagine, a.score, a.alerts.any { it.lv == Lv.BAD },
            System.currentTimeMillis(), p.j.toString(), prev?.preferito ?: false))
        while (d.storico.size > 150) d.storico.removeAt(d.storico.size - 1)
        d.scansioni++
        salva()
    }

    /* ---- lista della spesa ---- */
    fun inLista(name: String, code: String = "", score: Int? = null) {
        val n = name.trim(); if (n.isEmpty()) return
        val ex = d.lista.find { (code.isNotEmpty() && it.code == code) || it.name.equals(n, true) }
        if (ex != null) { ex.done = false; if (code.isNotEmpty()) { ex.code = code; ex.score = score } }
        else d.lista.add(0, Voce(nuovoId(), n, code, score))
        salva()
    }

    /* ---- dispensa ---- */
    fun inDispensa(name: String, exp: String, code: String = "", score: Int? = null, qta: Int = 1) {
        val n = name.trim(); if (n.isEmpty()) return
        d.dispensa.add(Dispensa(nuovoId(), n, exp, code, score, qta)); salva()
        Avvisi.programma()
    }

    fun giorni(exp: String): Long? = try { ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(exp)) } catch (_: Exception) { null }
    fun dispensaOrdinata() = d.dispensa.sortedBy { it.exp.ifBlank { "9999" } }
    fun inScadenza(gg: Int = d.giorniAvviso) = d.dispensa.filter { val g = giorni(it.exp); g != null && g <= gg }

    /* ---- recupero dati dalla vecchia app (pagina web): chiavi ec_* del localStorage ---- */
    fun caricaVecchia(m: Map<String, String?>): Int {
        var n = 0
        fun arr(k: String) = m[k]?.takeIf { it.isNotBlank() && it != "null" }?.let { try { JsonParser.parseString(it) } catch (_: Exception) { null } }
        try {
            arr("ec_prefs")?.asJsonObject?.let { o ->
                val p = d.pref
                fun b(k: String, def: Boolean) = if (o.has(k)) o.get(k).asBoolean else def
                p.insetti = b("insetti", p.insetti); p.sintetica = b("sintetica", p.sintetica); p.conservanti = b("conservanti", p.conservanti)
                p.rischio = b("rischio", p.rischio); p.palma = b("palma", p.palma); p.ultra = b("ultra", p.ultra)
                p.zucchero = b("zucchero", p.zucchero); p.sale = b("sale", p.sale); p.vibra = b("buzz", p.vibra)
                if (o.has("allergeni")) p.allergeni = o.getAsJsonArray("allergeni").map { it.asString }.toMutableList()
            }
            arr("ec_hist")?.asJsonArray?.forEach { e ->
                val o = e.asJsonObject; val code = o.get("code")?.asString ?: return@forEach
                if (d.storico.any { it.code == code }) return@forEach
                d.storico.add(Storico(code, o.get("name")?.asString ?: "", o.get("brand")?.asString ?: "", o.get("img")?.asString ?: "",
                    o.get("score")?.takeIf { !it.isJsonNull }?.asInt ?: 0, o.get("alarm")?.asBoolean ?: false,
                    o.get("ts")?.asLong ?: 0, o.get("p")?.toString() ?: "{}")); n++
            }
            arr("ec_list")?.asJsonArray?.forEach { e ->
                val o = e.asJsonObject
                d.lista.add(Voce(o.get("id")?.asString ?: nuovoId(), o.get("name")?.asString ?: "", o.get("code")?.asString ?: "",
                    o.get("score")?.takeIf { !it.isJsonNull }?.asInt, o.get("done")?.asBoolean ?: false)); n++
            }
            arr("ec_pant")?.asJsonArray?.forEach { e ->
                val o = e.asJsonObject
                d.dispensa.add(Dispensa(o.get("id")?.asString ?: nuovoId(), o.get("name")?.asString ?: "", o.get("exp")?.asString ?: "",
                    o.get("code")?.asString ?: "", o.get("score")?.takeIf { !it.isJsonNull }?.asInt)); n++
            }
            arr("ec_prices")?.asJsonObject?.entrySet()?.forEach { (k, v) ->
                d.prezzi[k] = v.asJsonArray.map { val o = it.asJsonObject; Prezzo(o.get("price").asDouble, o.get("shop")?.asString ?: "", o.get("date")?.asString ?: "") }.toMutableList()
            }
            arr("ec_custom")?.asJsonObject?.entrySet()?.forEach { (k, v) -> d.nomi[k] = v.asString }
        } catch (_: Exception) {}
        d.storico.sortByDescending { it.ts }
        return n
    }
}
