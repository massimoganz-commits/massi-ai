package com.massi.giro

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.gson.Gson
import java.io.File
import java.util.Calendar
import kotlin.math.roundToInt

/* DatiTurni e regole dei turni. Tutto resta sul telefono, in un file. */
object Turni {
    lateinit var app: Context
    val gson = Gson()
    var d = DatiTurni()
    val ver = mutableIntStateOf(0)

    private val oggi = Calendar.getInstance()
    var Y by mutableIntStateOf(oggi.get(Calendar.YEAR))
    var M by mutableIntStateOf(oggi.get(Calendar.MONTH))
    var aperto by mutableStateOf<String?>(null)        // giorno aperto nella scheda
    var bozza by mutableStateOf<Giorno?>(null)         // dati proposti dalla voce, da rivedere
    var voce by mutableStateOf(false)

    private val file get() = File(app.filesDir, "turni.json")

    fun init(c: Context) {
        if (::app.isInitialized) return
        app = c.applicationContext
        try { if (file.exists()) d = gson.fromJson(file.readText(), DatiTurni::class.java) ?: DatiTurni() } catch (_: Exception) {
            try { file.copyTo(File(app.filesDir, "turni-rotto.json"), true) } catch (_: Exception) {}
        }
        sistema()
    }

    @Suppress("SENSELESS_COMPARISON")
    fun sistema() {
        if (d.conf == null) d.conf = Conf()
        if (d.giorni == null) d.giorni = LinkedHashMap()
        if (d.conf.ore <= 0) d.conf.ore = 380
        d.giorni = LinkedHashMap(d.giorni.filterValues { it != null })
    }

    fun save() {
        ver.intValue++
        try {
            val tmp = File(app.filesDir, "turni.tmp")
            tmp.writeText(gson.toJson(d))
            if (!tmp.renameTo(file)) { file.writeText(tmp.readText()); tmp.delete() }
        } catch (_: Exception) { Ui.toast("Non riesco a salvare: memoria piena?") }
    }

    val ore get() = d.conf.ore
    fun oreG(g: Giorno) = g.o ?: ore
    fun lavorate(g: Giorno) = (if (g.t == "L") oreG(g) else 0) + (g.s ?: 0)
    fun g(k: String): Giorno? = d.giorni[k]

    fun vaiA(k: String) { val p = k.split("-"); Y = p[0].toInt(); M = p[1].toInt() - 1 }
    fun mese(delta: Int) {
        var m = M + delta; var y = Y
        if (m < 0) { m = 11; y-- }
        if (m > 11) { m = 0; y++ }
        Y = y; M = m
    }

    fun giorniMese(y: Int = Y, m: Int = M): List<Pair<String, Giorno>> {
        val pre = key(y, m, 1).dropLast(2)
        return d.giorni.entries.filter { it.key.startsWith(pre) }.sortedBy { it.key }.map { it.key to it.value }
    }

    fun giorniAnno(y: Int = Y): List<Pair<String, Giorno>> =
        d.giorni.entries.filter { it.key.startsWith("$y-") }.sortedBy { it.key }.map { it.key to it.value }

    /* salva un giorno: g = dati nuovi; null o vuoto = cancella */
    fun metti(k: String, g: Giorno?) {
        if (g == null || (g.t.isNullOrEmpty() && (g.s ?: 0) == 0 && !g.hasInfo())) d.giorni.remove(k)
        else d.giorni[k] = g.copia()
        save()
        Avvisi.aggiornaPromemoria()
    }

    /* tipo veloce (Lavoro normale, Ferie…) mantenendo gli altri dati */
    fun segnaTipo(k: String, t: String) {
        val g = g(k)?.copia() ?: Giorno()
        g.t = t
        metti(k, g)
    }

    /* "Settimana tipo": riempie i giorni vuoti del mese */
    fun settimanaTipo(): Int {
        val fest = festivi(Y)
        var c = 0
        for (dd in 1..giorniNelMese(Y, M)) {
            val k = key(Y, M, dd)
            if (!g(k)?.t.isNullOrEmpty()) continue
            val gg = g(k)?.copia() ?: Giorno()
            gg.t = when { k in fest -> "X"; giornoSett(k) == d.conf.riposo -> "R"; else -> "L" }
            d.giorni[k] = gg
            c++
        }
        save()
        return c
    }

    fun svuotaMese(): Int {
        val pre = key(Y, M, 1).dropLast(2)
        val ks = d.giorni.keys.filter { it.startsWith(pre) }
        ks.forEach { d.giorni.remove(it) }
        save()
        return ks.size
    }

    fun ultimoTurno(prima: String): Pair<String, Giorno>? =
        d.giorni.entries.filter { it.key < prima && (it.value.co != null || it.value.cm != null || it.value.cn != null) }
            .maxByOrNull { it.key }?.let { it.key to it.value }

    fun usati(f: (Giorno) -> String?): List<String> =
        d.giorni.entries.sortedByDescending { it.key }.mapNotNull { f(it.value)?.takeIf { s -> s.isNotBlank() } }.distinct().take(30)

    /* ===== timer del turno ===== */
    fun timerAvvia() {
        d.timer = TimerT(System.currentTimeMillis(), oggiK())
        save()
        Avvisi.timerAcceso()
    }

    fun timerFerma(): String {
        val tm = d.timer ?: return ""
        val now = System.currentTimeMillis()
        val min = ((now - tm.start) / 60000.0).roundToInt()
        if (min < 1) { d.timer = null; save(); Avvisi.timerSpento(); return "Meno di un minuto: non l'ho segnato come turno" }
        val k = tm.k
        val g = g(k)?.copia() ?: Giorno()
        val prima = if (g.t == "L" && g.entrata != null && g.uscita != null) oreG(g) + (g.s ?: 0) else 0
        val tot = prima + min
        g.t = "L"
        if (prima == 0 || g.entrata == null) g.entrata = hhmm(tm.start)
        g.uscita = hhmm(now)
        val base = minOf(tot, ore)
        g.o = if (base != ore) base else null
        g.s = if (tot > ore) tot - ore else null
        d.giorni[k] = g
        d.timer = null
        save()
        Avvisi.timerSpento()
        vaiA(k)
        return "Segnato: ${hmm(tot)} di lavoro" + (if (tot > ore) " (straordinario ${hmm(tot - ore)})" else "") + " il " + fmt(k, "dd/MM")
    }

    /* ===== riepilogo del mese da condividere ===== */
    fun riepilogo(y: Int = Y, m: Int = M): String {
        val gs = giorniMese(y, m)
        var oreT = 0; var str = 0; var gg = 0; var fer = 0; var per = 0
        val co = LinkedHashMap<String, Int>(); val ma = LinkedHashMap<String, Int>(); val cm = LinkedHashMap<String, Int>()
        for ((_, g) in gs) {
            if (g.t == "L") { gg++; oreT += oreG(g) }
            str += g.s ?: 0
            if (g.t == "F") fer++
            if (g.t == "P") per++
            g.co?.let { co[it] = (co[it] ?: 0) + 1 }
            g.cm?.let { cm[it] = (cm[it] ?: 0) + 1 }
            g.ma?.forEach { ma[it] = (ma[it] ?: 0) + 1 }
        }
        fun lista(o: Map<String, Int>) = o.entries.sortedByDescending { it.value }.joinToString("\n") { "  · ${it.key}: ${it.value} " + if (it.value == 1) "giorno" else "giorni" }
        val sb = StringBuilder("🗓️ Turni ${nomeMese(y, m)}\nGiorni di lavoro: $gg\nOre: ${hmm(oreT + str)} (straordinari ${hmm(str)})\nFerie: $fer · Permessi: $per")
        if (co.isNotEmpty()) sb.append("\n\nComuni:\n").append(lista(co))
        if (ma.isNotEmpty()) sb.append("\n\nMateriale:\n").append(lista(ma))
        if (cm.isNotEmpty()) sb.append("\n\nCamion:\n").append(lista(cm))
        val det = gs.filter { it.second.t == "L" }.joinToString("\n") { (k, g) ->
            k.takeLast(2) + ": " + listOfNotNull(hmm(oreG(g) + (g.s ?: 0)), g.co, g.ma?.joinToString(" ")?.ifBlank { null }, g.cm, g.cn?.let { "con $it" }).joinToString(" · ")
        }
        if (det.isNotEmpty()) sb.append("\n\nGiorno per giorno:\n").append(det)
        return sb.toString()
    }

    fun descr(g: Giorno): String = listOfNotNull(
        if (g.entrata != null && g.uscita != null) "${g.entrata}–${g.uscita}" else null,
        g.co, g.cm?.let { "🚛 $it" }, g.cn?.let { "👥 $it" }, g.dv, if (g.ex == true) "⭐ extra" else null, g.no?.let { "📝 $it" },
    ).joinToString(" · ")

    /* copia di sicurezza (anche quella fatta con la vecchia app Turni) */
    suspend fun ripristina(ctx: Context, u: android.net.Uri): Int? {
        val txt = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            try { ctx.contentResolver.openInputStream(u)?.use { it.readBytes().toString(Charsets.UTF_8) } } catch (_: Exception) { null }
        } ?: return null
        val nd = try { gson.fromJson(txt, DatiTurni::class.java) } catch (_: Exception) { null } ?: return null
        @Suppress("SENSELESS_COMPARISON")
        if (nd.giorni == null || nd.giorni.isEmpty()) return null
        d = nd
        sistema()
        save()
        Avvisi.aggiornaPromemoria()
        if (d.timer != null) Avvisi.timerAcceso()
        return d.giorni.size
    }

    /* ===== unione con Giro: a fine giro il giorno si segna da solo ===== */
    private val MAT_GIRO = mapOf(
        "Organico" to "🟤 Organico", "Carta" to "🔵 Carta", "Plastica e lattine" to "🟡 Plastica", "Vetro" to "🟢 Vetro e lattine",
        "Secco" to "⚫ Indifferenziato", "Verde" to "🌿 Verde", "Ingombranti" to "🛋️ Ingombranti",
    )

    fun daGiro(gr: Giro) {
        val k = keyDi(Calendar.getInstance().apply { timeInMillis = gr.inizio })
        val g = g(k)?.copia() ?: Giorno()
        if (g.t.isNullOrEmpty()) g.t = "L"
        if (g.co.isNullOrBlank()) g.co = gr.com
        if (g.cm.isNullOrBlank() && !gr.mez.isNullOrBlank()) g.cm = gr.mez
        if (g.cn.isNullOrBlank() && !gr.con.isNullOrBlank()) g.cn = gr.con
        MAT_GIRO[gr.mat]?.let { m -> val l = g.ma ?: mutableListOf(); if (m !in l) l.add(m); g.ma = l }
        val nota = "Giro ${gr.mat} ${gr.com}: ${gr.ev.size} segnalazioni, ${f1(gr.km())} km"
        g.no = listOfNotNull(g.no?.takeIf { it.isNotBlank() && !it.contains(nota) }, nota).joinToString(" · ")
        metti(k, g)
    }
}
