package com.massi.giro

import com.google.gson.annotations.SerializedName
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/* Stesso formato dell'app web, così la copia di sicurezza passa da una all'altra. */
class Giorno(
    var t: String? = null,          // L lavoro, F ferie, R riposo, P permesso, X festivo
    var o: Int? = null,             // minuti del turno se diversi dal normale
    var s: Int? = null,             // minuti di straordinario
    var co: String? = null,         // comune
    var ma: MutableList<String>? = null, // materiale
    var dv: String? = null,         // dove (via / giro)
    var cm: String? = null,         // camion
    var cn: String? = null,         // con chi
    @SerializedName("in") var entrata: String? = null,
    @SerializedName("out") var uscita: String? = null,
    var ex: Boolean? = null,        // turno extra / mercato
    var no: String? = null,         // note
) {
    fun hasInfo() = listOf(co, dv, cm, cn, no, entrata, uscita).any { !it.isNullOrBlank() } || !ma.isNullOrEmpty() || ex == true
    fun copia(): Giorno = Turni.gson.fromJson(Turni.gson.toJson(this), Giorno::class.java)
}

class Conf(var ore: Int = 380, var ferie: Int = 26, var riposo: Int = 0, var avvisi: Boolean? = true, var oraAvviso: Int? = 13)
class TimerT(var start: Long = 0L, var k: String = "", var av: Int? = null, var av2: Int? = null)
class DatiTurni(
    var conf: Conf = Conf(),
    var giorni: MutableMap<String, Giorno> = LinkedHashMap(),
    var timer: TimerT? = null,
    var avvisoGiorno: String? = null,
)

val ITL: Locale = Locale.ITALIAN

val NOMI = mapOf("L" to "Lavoro", "F" to "Ferie", "R" to "Riposo", "P" to "Permesso", "X" to "Festivo")

val COMUNI_ZONA = listOf(
    "Bagnaria", "Bastida Pancarana", "Borgo Priolo", "Borgoratto Mormorolo", "Brallo di Pregola", "Casatisma", "Casei Gerola",
    "Casteggio", "Castelletto di Branduzzo", "Cecima", "Cervesina", "Codevilla", "Corana", "Cornale e Bastida", "Fortunago",
    "Godiasco Salice Terme", "Lungavilla", "Menconico", "Montebello della Battaglia", "Montesegale", "Pancarana", "Pizzale",
    "Ponte Nizza", "Retorbido", "Rivanazzano Terme", "Robecco Pavese", "Rocca Susella", "Romagnese", "Santa Margherita di Staffora",
    "Silvano Pietra", "Torrazza Coste", "Val di Nizza", "Varzi", "Verretto", "Voghera", "Zavattarello",
)
val MAT = listOf("🟡 Plastica", "🔵 Carta", "🟢 Vetro e lattine", "🟤 Organico", "⚫ Indifferenziato", "🌿 Verde", "🛋️ Ingombranti", "🧹 Spazzamento")

fun hmm(m: Int?): String { val x = m ?: 0; val a = Math.abs(x); return (if (x < 0) "−" else "") + "${a / 60}:" + (a % 60).toString().padStart(2, '0') }

fun toMin(s: String?): Int? {
    val t = s?.trim()?.replace('.', ':')?.replace(',', ':') ?: return null
    if (t.isEmpty()) return null
    val p = t.split(":")
    val h = p[0].toIntOrNull() ?: return null
    val m = if (p.size > 1) p[1].toIntOrNull() ?: 0 else 0
    return h * 60 + m
}

/* mese da 0 a 11, come nell'app web */
fun key(y: Int, m: Int, d: Int) = "$y-" + (m + 1).toString().padStart(2, '0') + "-" + d.toString().padStart(2, '0')
fun keyDi(c: Calendar) = key(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
fun oggiK() = keyDi(Calendar.getInstance())
fun calDi(k: String): Calendar = Calendar.getInstance().apply {
    val p = k.split("-"); clear(); set(p[0].toInt(), p[1].toInt() - 1, p[2].toInt(), 12, 0)
}
fun fmt(k: String, pattern: String): String = SimpleDateFormat(pattern, ITL).format(calDi(k).time)
fun giornoLungo(k: String) = fmt(k, "EEEE d MMMM").replaceFirstChar { it.uppercase(ITL) }
fun giornoBreve(k: String) = fmt(k, "EEE d MMM")
fun nomeMese(y: Int, m: Int): String =
    SimpleDateFormat("MMMM yyyy", ITL).format(Calendar.getInstance().apply { clear(); set(y, m, 1) }.time).replaceFirstChar { it.uppercase(ITL) }
fun hhmm(ts: Long): String = SimpleDateFormat("HH:mm", ITL).format(Date(ts))
fun giorniNelMese(y: Int, m: Int) = Calendar.getInstance().apply { clear(); set(y, m, 1) }.getActualMaximum(Calendar.DAY_OF_MONTH)
/* 0 = lunedì … 6 = domenica */
fun primoGiorno(y: Int, m: Int) = (Calendar.getInstance().apply { clear(); set(y, m, 1) }.get(Calendar.DAY_OF_WEEK) + 5) % 7
/* 0 = domenica … 6 = sabato, come JavaScript */
fun giornoSett(k: String) = calDi(k).get(Calendar.DAY_OF_WEEK) - 1

fun pasqua(y: Int): Calendar {
    val a = y % 19; val b = y / 100; val c = y % 100; val d = b / 4; val e = b % 4; val f = (b + 8) / 25; val g = (b - f + 1) / 3
    val h = (19 * a + b - d - g + 15) % 30; val i = c / 4; val k = c % 4; val l = (32 + 2 * e + 2 * i - h - k) % 7
    val m = (a + 11 * h + 22 * l) / 451; val mo = (h + l - 7 * m + 114) / 31; val da = ((h + l - 7 * m + 114) % 31) + 1
    return Calendar.getInstance().apply { clear(); set(y, mo - 1, da, 12, 0) }
}

fun festivi(y: Int): Set<String> {
    val f = listOf("01-01", "01-06", "04-25", "05-01", "06-02", "08-15", "11-01", "12-08", "12-25", "12-26").map { "$y-$it" }.toMutableSet()
    val p = pasqua(y).apply { add(Calendar.DAY_OF_MONTH, 1) }
    f.add(keyDi(p))
    return f
}

val GIORNI = listOf("domenica", "lunedì", "martedì", "mercoledì", "giovedì", "venerdì", "sabato")
