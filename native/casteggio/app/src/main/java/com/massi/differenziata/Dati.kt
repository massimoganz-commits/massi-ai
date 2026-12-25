package com.massi.differenziata

import android.content.Context
import android.location.Location
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.*

/* ---------- segnalazioni (archivio pubblico, server Apps Script) ---------- */
data class Commento(val nome: String? = null, val testo: String? = null, val foto: List<String>? = null, val data: String? = null)

data class Segn(
    val id: String = "",
    val data: String? = null,
    val categoria: String? = null,
    val titolo: String? = null,
    val testo: String? = null,
    val luogo: String? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val nome: String? = null,
    val foto: List<String>? = null,
    val stato: String? = null,
    val voti: Double? = null,
    val commenti: List<Commento>? = null,
    val risposta: String? = null,
) {
    fun f() = foto ?: emptyList()
    fun c() = commenti ?: emptyList()
    fun v() = (voti ?: 0.0).toInt()
    fun cat() = cat(categoria)
    fun risolta() = stato == "risolta"                 // la chiude solo chi gestisce, col PIN (26/12)
    fun daConfermare() = stato == "segnalata risolta"  // lo dice un cittadino
    fun bidone() = categoria == "cassonetto"           // un cassonetto sulla mappa, non un problema
    fun tit() = titolo?.ifBlank { null } ?: cat().t
}

data class Cat(val k: String, val t: String, val e: String)

val CATS = listOf(
    Cat("abbandono", "Rifiuti abbandonati", "🗑️"), Cat("pieno", "Cassonetto pieno", "📦"),
    Cat("saltata", "Raccolta saltata", "🚛"), Cat("rotto", "Cassonetto rotto", "🔧"),
    Cat("tessera", "Tessera / serratura", "💳"), Cat("ingombranti", "Ingombranti", "🛋️"),
    Cat("sporco", "Strada sporca", "🧹"), Cat("errori", "Differenziata sbagliata", "⚠️"),
    Cat("cassonetto", "Qui c'è un cassonetto", "🟩"), Cat("idea", "Idea / proposta", "💡"),
    Cat("bravo", "Cosa che funziona", "👍"), Cat("altro", "Altro", "📝"),
)
fun cat(k: String?) = CATS.find { it.k == k } ?: CATS.last()

val STATI = linkedMapOf("aperta" to "aperta", "lavorazione" to "in lavorazione", "segnalata risolta" to "da confermare", "risolta" to "risolta")
fun statoTxt(s: String?) = STATI[s ?: "aperta"] ?: (s ?: "aperta")
fun statoCol(s: String?): Long = when (s) {
    "segnalata risolta" -> 0xFF65A30D; "risolta" -> 0xFF16A34A; "lavorazione" -> 0xFFD97706; else -> 0xFFEA580C
}

fun img(id: String, w: Int = 800) = "https://lh3.googleusercontent.com/d/" + java.net.URLEncoder.encode(id, "UTF-8") + "=w$w"

private val ISO = listOf("yyyy-MM-dd'T'HH:mm:ss.SSSX", "yyyy-MM-dd'T'HH:mm:ssX", "EEE MMM dd yyyy HH:mm:ss")
fun quando(d: String?): String {
    if (d.isNullOrBlank()) return ""
    for (p in ISO) try {
        val x = SimpleDateFormat(p, Locale.US).parse(d) ?: continue
        return SimpleDateFormat("d MMM yyyy, HH:mm", Locale.ITALIAN).format(x)
    } catch (_: Exception) {}
    return d.take(16)
}

/* ---------- giri registrati (GPS) ---------- */
data class Giro(
    val id: Long = System.currentTimeMillis(),
    var nome: String = "",
    val inizio: Long = System.currentTimeMillis(),
    var fine: Long? = null,
    var pt: MutableList<DoubleArray> = mutableListOf(),
    var km: Double = 0.0,
) {
    fun durata() = (fine ?: System.currentTimeMillis()) - inizio
    fun kmCalc(): Double { var d = 0.0; for (i in 1 until pt.size) d += dist(pt[i - 1], pt[i]); return d }
}

fun dist(a: DoubleArray, b: DoubleArray): Double {
    val r = 6371.0
    val dl = Math.toRadians(b[0] - a[0]); val dn = Math.toRadians(b[1] - a[1])
    val h = sin(dl / 2).pow(2) + cos(Math.toRadians(a[0])) * cos(Math.toRadians(b[0])) * sin(dn / 2).pow(2)
    return 2 * r * asin(sqrt(h))
}
fun kmTxt(k: Double) = String.format(Locale.ITALIAN, "%.2f", k)
fun durTxt(ms: Long): String {
    val m = ms / 60000; val h = m / 60
    return if (h > 0) "$h:" + String.format("%02d", m % 60) + " h" else "$m:" + String.format("%02d", (ms / 1000) % 60)
}

/* ---------- segnalibri personali ---------- */
data class Preferito(val id: Long = System.currentTimeMillis(), val nome: String, val e: String, val lat: Double, val lon: Double)

data class Dati(
    var giri: MutableList<Giro> = mutableListOf(),
    var cur: Giro? = null,
    var nome: String = "",
    var voti: MutableList<String> = mutableListOf(),
    var promemoria: Boolean = false,
    var migrato: Boolean = false,
    var pin: String = "",
    var preferiti: MutableList<Preferito> = mutableListOf(),
    var cercate: MutableList<String> = mutableListOf(),
    var mie: MutableMap<String, String>? = null,          // le segnalazioni mandate da questo telefono, con l'ultimo stato visto
)

object Store {
    private val gson = Gson()
    private lateinit var dir: File
    var d = Dati()
    val ver = mutableIntStateOf(0)

    var items by mutableStateOf<List<Segn>>(emptyList())
    var caricando by mutableStateOf(false)
    var offline by mutableStateOf(false)
    var aperta by mutableStateOf<String?>(null)          // id segnalazione aperta
    var mostraGiro by mutableStateOf<Giro?>(null)        // giro da vedere sulla mappa
    var vaiA by mutableStateOf<DoubleArray?>(null)       // centra la mappa qui (lat, lon, zoom)
    var gpsTxt by mutableStateOf("")
    var ultimaPos by mutableStateOf<DoubleArray?>(null)

    fun init(ctx: Context) {
        if (::dir.isInitialized) return
        dir = ctx.filesDir
        try { File(dir, "dati.json").takeIf { it.exists() }?.let { d = gson.fromJson(it.readText(), Dati::class.java) ?: Dati() } } catch (_: Exception) {}
        try { File(dir, "archivio.json").takeIf { it.exists() }?.let { items = gson.fromJson(it.readText(), Array<Segn>::class.java).toList() } } catch (_: Exception) {}
        if (d.giri == null) d.giri = mutableListOf()
        if (d.voti == null) d.voti = mutableListOf()
        if (d.preferiti == null) d.preferiti = mutableListOf()
        if (d.cercate == null) d.cercate = mutableListOf()
    }

    @Synchronized fun salva() {
        try { val f = File(dir, "dati.tmp"); f.writeText(gson.toJson(d)); f.renameTo(File(dir, "dati.json")) } catch (_: Exception) {}
        ver.intValue++
    }

    fun salvaArchivio() { try { File(dir, "archivio.json").writeText(gson.toJson(items)) } catch (_: Exception) {} }

    fun file(n: String) = File(dir, n)

    /* le mie segnalazioni: se chi gestisce ne ha cambiato lo stato, l'app lo dice */
    fun mia(s: Segn) { (d.mie ?: mutableMapOf<String, String>().also { d.mie = it })[s.id] = s.stato ?: "aperta"; salva() }
    fun novita(): String? {
        val m = d.mie ?: return null
        val cambiate = items.filter { m[it.id] != null && m[it.id] != (it.stato ?: "aperta") }
        if (cambiate.isEmpty()) return null
        cambiate.forEach { m[it.id] = it.stato ?: "aperta" }; salva()
        val s = cambiate.first()
        return (if (s.risolta()) "✅ Risolta: " else "🔔 Ora è ${statoTxt(s.stato)}: ") + s.tit() + if (cambiate.size > 1) " (e altre ${cambiate.size - 1})" else ""
    }

    fun aggiorna(it: Segn) {
        val l = items.toMutableList()
        val k = l.indexOfFirst { x -> x.id == it.id }
        if (k >= 0) l[k] = it else l.add(0, it)
        items = l; salvaArchivio()
    }

    /* ---- giro ---- */
    fun inizia(nome: String) {
        val n = nome.trim().ifBlank { "Giro del " + SimpleDateFormat("d/M/yyyy HH:mm", Locale.ITALIAN).format(Date()) }
        d.cur = Giro(nome = n); gpsTxt = "Cerco il GPS…"; salva()
    }

    fun onPos(l: Location) {
        val g = d.cur ?: return
        ultimaPos = doubleArrayOf(l.latitude, l.longitude)
        if (l.hasAccuracy() && l.accuracy > 40) { gpsTxt = "GPS debole (±${l.accuracy.toInt()} m)"; return }
        gpsTxt = "GPS ok (±${l.accuracy.toInt()} m)"
        val q = doubleArrayOf(round(l.latitude * 1e6) / 1e6, round(l.longitude * 1e6) / 1e6)
        val last = g.pt.lastOrNull()
        if (last != null && dist(last, q) < 0.008) return
        g.pt.add(q); g.km = g.kmCalc()
        salva()
    }

    fun ferma(): Giro? {
        val g = d.cur ?: return null
        d.cur = null
        if (g.pt.size < 2) { salva(); return null }
        g.fine = System.currentTimeMillis(); g.km = g.kmCalc()
        d.giri.add(0, g); salva(); return g
    }

    /* ---- recupero dalla vecchia app (pagina web) ---- */
    fun recupera(giri: String?, nome: String?): Int {
        var n = 0
        try {
            if (!giri.isNullOrBlank() && giri != "null") {
                JsonParser.parseString(giri).asJsonArray.forEach { e ->
                    val o = e.asJsonObject
                    val id = o.get("id")?.asLong ?: System.currentTimeMillis()
                    if (d.giri.any { it.id == id }) return@forEach
                    val pts = o.getAsJsonArray("pt")?.map { p -> val a = p.asJsonArray; doubleArrayOf(a[0].asDouble, a[1].asDouble) }?.toMutableList() ?: mutableListOf()
                    val g = Giro(id = id, nome = o.get("nome")?.asString ?: "Giro", inizio = o.get("inizio")?.asLong ?: id, fine = o.get("fine")?.asLong, pt = pts)
                    g.km = g.kmCalc(); d.giri.add(g); n++
                }
                d.giri.sortByDescending { it.inizio }
            }
            if (!nome.isNullOrBlank() && nome != "null" && d.nome.isBlank()) d.nome = JsonParser.parseString(nome).asString
        } catch (_: Exception) {}
        d.migrato = true; salva(); return n
    }
}

/* ---------- dati della guida ---------- */
val BIDONI = linkedMapOf(
    "C" to "🔵 Carta e cartone", "P" to "🟡 Plastica", "V" to "🟢 Vetro e lattine", "U" to "🟤 Umido",
    "I" to "⚫ Indifferenziato", "R" to "🏭 Centro di raccolta", "G" to "🌿 Verde", "A" to "👕 Contenitori abiti",
    "F" to "💊 Contenitori farmacie", "B" to "🔋 Contenitori pile", "K" to "☎️ Ingombranti su prenotazione",
)

data class Materiale(@SerializedName("n") val n: String, @SerializedName("k") val k: String, @SerializedName("t") val t: String)

val CALENDARIO = listOf("Lunedì" to "🟤 Umido", "Martedì" to "🟡 Plastica", "Giovedì" to "🔵 Carta e cartone", "Venerdì" to "🟤 Umido", "Sabato" to "⚫ Indifferenziato")
/* giorno della settimana (Calendar.DAY_OF_WEEK) → cosa si raccoglie la mattina */
val RACCOLTA = mapOf(2 to "🟤 Umido", 3 to "🟡 Plastica", 5 to "🔵 Carta e cartone", 6 to "🟤 Umido", 7 to "⚫ Indifferenziato")

val FRAZIONI = listOf("Borghetto", "Canova", "Caretta", "Crotesi", "Fonderia", "Mairano", "Pirocchetta", "Rivetta", "San Biagio", "Torchio", "Tronconero")

data class Centro(val nome: String, val via: String, val orari: String)
val CENTRI = listOf(
    Centro("Casteggio", "Via San Maiolo", "Lun, mer e sab 8:00–12:00"),
    Centro("Voghera – Centro Multiraccolta ASM", "Strada Folciona", "Lun–sab 6:30–11:30; mar e ven anche 14:00–17:00"),
    Centro("Varzi", "Via De Gasperi", "Mar e ven 10:00–12:00"),
    Centro("Voghera – Centro di raccolta", "Strada del Postiglione (vicino al depuratore)", "Lun–ven 13:00–17:30; sab 7:30–12:30"),
    Centro("Montebello della Battaglia", "Via Mezzadra", "Orari non pubblicati online: chiedi al Comune (0383 82648) o ASM (800 233 021)"),
    Centro("Lungavilla", "Via della Repubblica", "Mar, gio e sab 9:00–12:00"),
    Centro("Casei Gerola", "", "Mer e sab 9:00–12:00"),
    Centro("Rocca Susella – centro intercomunale", "", "Riaperto dopo i lavori estivi 2026; orari: chiedi ad ASM (800 233 021)"),
)
val COMUNI = listOf("Bagnaria", "Bastida Pancarana", "Borgo Priolo", "Borgoratto Mormorolo", "Brallo di Pregola", "Casatisma", "Casei Gerola", "Casteggio", "Castelletto di Branduzzo", "Cecima", "Cervesina", "Codevilla", "Corana", "Cornale e Bastida", "Fortunago", "Godiasco Salice Terme", "Lungavilla", "Menconico", "Montebello della Battaglia", "Montesegale", "Pancarana", "Pizzale", "Ponte Nizza", "Retorbido", "Rivanazzano Terme", "Robecco Pavese", "Rocca Susella", "Romagnese", "Santa Margherita di Staffora", "Silvano Pietra", "Torrazza Coste", "Val di Nizza", "Varzi", "Verretto", "Voghera", "Zavattarello")

/* ricerche rapide di luoghi sulla mappa (OpenStreetMap) */
data class Tipo(val e: String, val t: String, val filtro: String)
val TIPI = listOf(
    Tipo("♻️", "Cassonetti", "nwr[amenity~\"recycling|waste_disposal\"]"),
    Tipo("🏭", "Centri raccolta", "nwr[recycling_type=centre]"),
    Tipo("💊", "Farmacie", "nwr[amenity=pharmacy]"),
    Tipo("🛒", "Supermercati", "nwr[shop~\"supermarket|convenience|general|deli|greengrocer|butcher|bakery\"]"),
    Tipo("☕", "Bar", "nwr[amenity~\"cafe|bar\"]"),
    Tipo("🍕", "Ristoranti", "nwr[amenity~\"restaurant|fast_food\"]"),
    Tipo("⛽", "Benzinai", "nwr[amenity=fuel]"),
    Tipo("🚻", "Bagni", "nwr[amenity=toilets]"),
    Tipo("🏧", "Bancomat", "nwr[amenity~\"atm|bank\"]"),
    Tipo("🚉", "Stazioni", "nwr[railway~\"station|halt\"]"),
    Tipo("🏥", "Ospedali", "nwr[amenity~\"hospital|clinic|doctors\"]"),
    Tipo("🅿️", "Parcheggi", "nwr[amenity=parking]"),
)

/* parole che si scrivono nella ricerca → tipo di luogo da cercare vicino */
fun tipoDaParola(q: String): Tipo? {
    val t = q.trim().lowercase()
    if (t.length < 3) return null
    val m = listOf(
        listOf("cassonett", "differenziata", "rifiut", "campana") to 0, listOf("centro raccolta", "centri raccolta", "isola ecologica", "discarica") to 1,
        listOf("farmac") to 2, listOf("supermerc", "alimentar", "spesa", "market", "panett", "macell", "frutta", "fruttivendol", "conad", "coop", "esselunga", "carrefour", "lidl", "eurospin", "despar") to 3,
        listOf("bar", "caff") to 4, listOf("ristorant", "pizzer", "trattori", "mangiare", "osteria", "kebab") to 5,
        listOf("benzin", "distribut", "carburant", "gasolio") to 6, listOf("bagn", "toilet", "wc") to 7,
        listOf("bancomat", "banca", "banche", "atm") to 8, listOf("stazion", "treno", "treni") to 9,
        listOf("ospedal", "pronto soccorso", "medic", "clinica") to 10, listOf("parchegg", "posteggi") to 11)
    for ((parole, i) in m) if (parole.any { w -> if (w.length <= 3) t == w || t.startsWith("$w ") else t.startsWith(w) || t.contains(" $w") }) return TIPI[i]
    return null
}
