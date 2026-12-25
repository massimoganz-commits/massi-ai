package com.massi.giro

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/* Stesso formato dei dati dell'app web, così la copia di sicurezza passa da una all'altra. */
class Ev(
    var k: String = "altro",
    var ts: Long = 0L,
    var lat: Double? = null,
    var lon: Double? = null,
    var acc: Int? = null,
    var ind: String? = null,
    var nota: String? = null,
    var n: Int? = null,
    var fotos: MutableList<String>? = null,
    var risolto: Long? = null,
) {
    fun q() = n ?: 1
    fun f(): List<String> = fotos ?: emptyList()
}

class Giro(
    var id: Long = 0L,
    var inizio: Long = 0L,
    var fine: Long? = null,
    var com: String = "",
    var mat: String = "",
    var mez: String? = null,
    var con: String? = null,
    var ev: MutableList<Ev> = mutableListOf(),
    var path: MutableList<DoubleArray>? = null,
    var pause: MutableList<LongArray>? = null,
    var inPausa: Long? = null,
    var tempi: MutableList<Long>? = null,       // ora di ogni punto del percorso (null nei giri vecchi)
    var soste: MutableList<Sosta>? = null,
    var fermo: Sosta? = null,                   // dove sono fermo adesso
    var mem: MutableList<Mem>? = null,          // foto, video, audio, note e parcheggi
)

class Ultimi(var com: String? = null, var mat: String? = null, var mez: String? = null, var con: String? = null)

/* segnalibro sulla mappa, come i Preferiti di OsmAnd */
class Segnalibro(var id: Long = 0L, var nome: String = "", var cat: String = "📍", var lat: Double = 0.0, var lon: Double = 0.0, var nota: String? = null, var ts: Long = 0L)

val CAT_SEGNALIBRI = listOf(
    "📍" to "Punto", "⭐" to "Preferito", "🏠" to "Casa", "🏢" to "Lavoro / deposito",
    "🏥" to "Ospedale", "💊" to "Farmacia", "🛒" to "Alimentari", "☕" to "Bar",
    "🍝" to "Ristorante", "⛽" to "Distributore", "🔧" to "Officina", "🅿️" to "Parcheggio",
    "🚻" to "Bagno", "♻️" to "Isola ecologica", "🗑️" to "Cassonetti", "🚛" to "Sosta camion",
    "🏫" to "Scuola", "⛪" to "Chiesa", "🚓" to "Carabinieri / Polizia", "🏧" to "Bancomat",
    "📮" to "Posta", "🐕" to "Cane", "⚠️" to "Attenzione", "🚧" to "Lavori in corso",
)

class Dati(
    var giri: MutableList<Giro> = mutableListOf(),
    var segnalibri: MutableList<Segnalibro>? = mutableListOf(),
    var cur: Giro? = null,
    var ultimi: Ultimi? = Ultimi(),
    var comExtra: MutableList<String>? = mutableListOf(),
)

data class Tipo(val k: String, val e: String, val t: String, val col: Int)

val TIPI = listOf(
    Tipo("noconf", "🚫", "Sacco non conforme", 0xFFFF5D5D.toInt()),
    Tipo("nonesp", "📭", "Non esposto", 0xFFFFB347.toInt()),
    Tipo("abband", "🛋️", "Rifiuti abbandonati", 0xFFB07CFF.toInt()),
    Tipo("rotto", "🗑️", "Contenitore rotto", 0xFF4FB3FF.toInt()),
    Tipo("sosta", "🚗", "Auto in sosta, non passo", 0xFFFFD25E.toInt()),
    Tipo("pericolo", "🐕", "Pericolo (cane, buche…)", 0xFFFF2D87.toInt()),
    Tipo("segnal", "📝", "Richiesta del cittadino", 0xFF7ED957.toInt()),
    Tipo("altro", "📌", "Altro", 0xFF9DB5A7.toInt()),
)

fun tipo(k: String) = TIPI.find { it.k == k } ?: TIPI.last()

val COMUNI = listOf(
    "Casteggio", "Montebello della Battaglia", "Bastida Pancarana", "Rivanazzano Terme", "Salice Terme",
    "Zavattarello", "Lungavilla", "Casei Gerola", "Rocca Susella", "Voghera",
)
val MATERIALI = listOf("Organico", "Carta", "Plastica e lattine", "Vetro", "Secco", "Verde", "Ingombranti")

data class Pos(val lat: Double, val lon: Double, val acc: Int)

class Gruppo(val lat: Double, val lon: Double) {
    var n = 0
    val tipi = LinkedHashMap<String, Int>()
    var ind: String? = null
    var nota: String? = null
    var ult = 0L
}

/* Scheda di una segnalazione: nuova (edit = null) o da modificare */
class Scheda(
    val k: String,
    val edit: Ev? = null,
    val via: String? = null,
    val civ: String? = null,
    val nota: String? = null,
    val pos: Pos? = null,
    val daMappa: Boolean = false,
)

private val IT = Locale.ITALIAN
fun dist(a1: Double, o1: Double, a2: Double, o2: Double): Double {
    val r = Math.PI / 180
    val dl = (a2 - a1) * r
    val dn = (o2 - o1) * r
    val h = sin(dl / 2).let { it * it } + cos(a1 * r) * cos(a2 * r) * sin(dn / 2).let { it * it }
    return 2 * 6371e3 * asin(sqrt(h))
}

fun ora(ts: Long): String = SimpleDateFormat("HH:mm", IT).format(Date(ts))
fun giorno(ts: Long): String = SimpleDateFormat("EEE d MMM", IT).format(Date(ts))
fun giornoLungo(ts: Long): String = SimpleDateFormat("EEEE d MMMM", IT).format(Date(ts))
fun dataBreve(ts: Long): String = SimpleDateFormat("dd/MM/yyyy", IT).format(Date(ts))
fun oggiIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
fun hm(m: Int) = (if (m >= 60) "${m / 60} h " else "") + "${m % 60} min"
fun f1(x: Double): String = String.format(IT, "%.1f", x)

fun Giro.km(): Double {
    val p = path ?: return 0.0
    var d = 0.0
    for (i in 1 until p.size) d += dist(p[i - 1][0], p[i - 1][1], p[i][0], p[i][1])
    return d / 1000
}

fun Giro.pausaMs(): Long =
    (pause ?: emptyList<LongArray>()).sumOf { if (it.size >= 2) it[1] - it[0] else 0L } +
        (inPausa?.let { System.currentTimeMillis() - it } ?: 0L)

fun Giro.durMin(): Int =
    (((fine ?: System.currentTimeMillis()) - inizio - pausaMs()) / 60000.0).roundToInt().coerceAtLeast(0)

/* "sacco non conforme in via Roma 12" -> tipo, via, civico, nota */
private val PAROLE = listOf(
    "pericolo" to Regex("(cane|cani|buc[ah]|pericol|ghiaccio|vespe|calabron|scivol)"),
    "sosta" to Regex("(auto|macchin|parcheggi|sosta|furgon|bloccat)"),
    "abband" to Regex("(abbandon|ingombrant|discaric|materass|divano|elettrodomest|frigo)"),
    "rotto" to Regex("(rott|spaccat|rot[ot]|ruota|coperchio|bidone .*danneggi|cassonetto .*danneggi)"),
    "nonesp" to Regex("(non espost|non c.?è|mancant|niente fuori|non l.?hanno messo|non messo)"),
    "noconf" to Regex("(non conform|sbagliat|vetro nel|plastica nel|misto|indifferenziat|sacco nero|mescolat)"),
    "segnal" to Regex("(cittadin|signor|richiest|chiede|ha chiesto|lamentel|reclamo)"),
)
private val RE_VIA = Regex(
    """\b(via|viale|piazza|piazzale|corso|strada|vicolo|largo|località|frazione)\s+([a-zà-ù' ]+?)(?:\s+(?:numero|civico|n\.?)?\s*(\d+\s?[a-z]?))?(?=$|[,.]|\s+(?:c'è|ce|con|davanti|vicino|che|il|la|un|una)\b)""",
    RegexOption.IGNORE_CASE,
)
private val RE_CIV = Regex("""\b(?:civico|numero)\s*(\d+\s?[a-z]?)""")

fun capisci(t: String): Scheda {
    val s = t.lowercase(IT)
    val k = PAROLE.firstOrNull { it.second.containsMatchIn(s) }?.first ?: "altro"
    var via = ""
    var civ = ""
    val m = RE_VIA.find(s)
    if (m != null) {
        via = (m.groupValues[1] + " " + m.groupValues[2]).trim().split(" ").filter { it.isNotEmpty() }
            .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase(IT) } }
        civ = m.groupValues[3]
    } else RE_CIV.find(s)?.let { civ = it.groupValues[1] }
    return Scheda(k, via = via, civ = civ.replace(" ", ""), nota = t.trim().replaceFirstChar { it.uppercase(IT) })
}

/* Separa "Via Roma 12" in via e civico */
fun dividiInd(ind: String?): Pair<String, String> {
    if (ind.isNullOrBlank()) return "" to ""
    val m = Regex("""^(.*?)\s+(\d+\s?\w?(?:/\w+)?)$""").find(ind)
    return if (m != null) m.groupValues[1] to m.groupValues[2] else ind to ""
}
