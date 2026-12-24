package com.massi.nav

import android.content.Context
import android.location.Location
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.gson.Gson
import org.osmdroid.util.GeoPoint
import java.io.File
import kotlin.math.*

// seg: pezzo di registrazione (cambia dopo ogni pausa: fra due pezzi non si conta la distanza)
data class Pt(val lat: Double = 0.0, val lon: Double = 0.0, val t: Long = 0L, val alt: Double = 0.0, val seg: Int = 0)

data class Traccia(
    val id: Long = 0L, var nome: String = "", val inizio: Long = 0L, var fine: Long = 0L,
    val pts: MutableList<Pt> = mutableListOf(),
    var pausaDa: Long = 0L,     // >0 = in pausa da quel momento
    var pausaMs: Long = 0L,     // tempo totale passato in pausa (non conta nella durata)
    var seg: Int = 0,
) {
    val inPausa get() = pausaDa > 0
    fun km(): Double { var s = 0.0; for (i in 1 until pts.size) if (pts[i].seg == pts[i - 1].seg) s += metri(pts[i - 1].lat, pts[i - 1].lon, pts[i].lat, pts[i].lon); return s / 1000 }
    fun durata(): Long {
        val ora = if (fine > 0) fine else System.currentTimeMillis()
        return (ora - inizio - pausaMs - (if (pausaDa > 0) ora - pausaDa else 0L)).coerceAtLeast(0L)
    }
}

data class Preferito(val id: Long = 0L, var nome: String = "", var e: String = "⭐", val lat: Double = 0.0, val lon: Double = 0.0)

data class Dati(
    var tracce: MutableList<Traccia> = mutableListOf(),
    var preferiti: MutableList<Preferito> = mutableListOf(),
    var recenti: MutableList<Preferito> = mutableListOf(),
    var cur: Traccia? = null,
    var modo: String = "piedi",
    var voce: Boolean = true,
    var strato: Int = 0,
    var ultimaLat: Double = 45.0128, var ultimaLon: Double = 9.1253,
    // impostazioni (20/12)
    var tema: String = "auto",          // auto, chiaro, scuro
    var unita: String = "km",           // km, mi
    var gira: Boolean = false,          // mappa che gira con te durante la guida (24/12)
    var noAutostrada: Boolean = false,  // percorsi in auto senza autostrada (24/12)
    var mappaAvvio: Int = 0,            // mappa con cui si apre l'app
    var icona: String = "freccia",      // icona che si muove durante la guida (MEZZI/ANIMALI in Mappa.kt)
    var cronologia: MutableList<String> = mutableListOf(),   // ultime ricerche scritte
    var radioPref: MutableList<Stazione> = mutableListOf(),  // radio preferite
)

fun metri(la1: Double, lo1: Double, la2: Double, lo2: Double): Double {
    val r = 6371000.0
    val dLa = Math.toRadians(la2 - la1); val dLo = Math.toRadians(lo2 - lo1)
    val a = sin(dLa / 2).pow(2) + cos(Math.toRadians(la1)) * cos(Math.toRadians(la2)) * sin(dLo / 2).pow(2)
    return 2 * r * asin(sqrt(min(1.0, a)))
}

fun km(m: Double): String = if (Store.d.unita == "mi") {
    if (m < 160.9) "${(m * 3.28084 / 10).roundToInt() * 10} ft" else String.format("%.1f mi", m / 1609.34).replace('.', ',')
} else if (m < 1000) "${(m / 10).roundToInt() * 10} m" else String.format("%.1f km", m / 1000).replace('.', ',')
fun velo(mps: Float): String = if (Store.d.unita == "mi") "${(mps * 2.23694f).roundToInt()} mph" else "${(mps * 3.6f).roundToInt()} km/h"
fun tempo(ms: Long): String { val m = ms / 60000; return if (m < 60) "$m min" else "${m / 60} h ${m % 60} min" }

object Store {
    private lateinit var file: File
    private val gson = Gson()
    var d = Dati()
    val ver = mutableIntStateOf(0)

    // posizione dal vivo
    var pos by mutableStateOf<GeoPoint?>(null)
    var rotta by mutableStateOf(-1f)
    var velo by mutableStateOf(0f)
    var precisione by mutableStateOf(0f)
    var gpsTxt by mutableStateOf("Cerco il GPS…")

    fun init(ctx: Context) {
        if (::file.isInitialized) return
        file = File(ctx.filesDir, "nav.json")
        try { if (file.exists()) d = gson.fromJson(file.readText(), Dati::class.java) ?: Dati() } catch (e: Exception) { Log.w("Nav", "lettura: $e") }
        d.strato = d.mappaAvvio.coerceIn(0, 3)
        @Suppress("SENSELESS_COMPARISON") if (d.cronologia == null) d.cronologia = mutableListOf()
        @Suppress("SENSELESS_COMPARISON") if (d.radioPref == null) d.radioPref = mutableListOf()   // Gson lascia null i campi nuovi se il file è vecchio
        Voce.init(ctx.applicationContext)
    }

    fun salva() {
        try { val t = File(file.parentFile, "nav.tmp"); t.writeText(gson.toJson(d)); t.renameTo(file) } catch (e: Exception) { Log.w("Nav", "salva: $e") }
        ver.intValue++
    }

    fun tocca() { ver.intValue++ }

    private var ultimoSalvataggio = 0L
    private var ultimoPunto: Location? = null

    fun onPos(l: Location) {
        if (Guida.demo && l.provider != "demo") return   // durante la demo il GPS vero non sposta il punto blu
        val p = GeoPoint(l.latitude, l.longitude)
        pos = p
        if (l.hasBearing() && l.speed > 0.7f) rotta = l.bearing
        else if (!l.hasBearing()) ultimoPunto?.let { u -> if (u.distanceTo(l) > 5f) rotta = (u.bearingTo(l) + 360f) % 360f }   // GPS senza direzione: la calcolo dagli ultimi due punti
        if (ultimoPunto == null || ultimoPunto!!.distanceTo(l) > 5f) ultimoPunto = Location(l)
        velo = if (l.hasSpeed()) l.speed else 0f
        precisione = l.accuracy
        gpsTxt = "GPS ±${l.accuracy.roundToInt()} m"
        d.ultimaLat = l.latitude; d.ultimaLon = l.longitude
        val c = d.cur
        if (c != null && !c.inPausa && l.accuracy < 40) {
            val u = c.pts.lastOrNull()
            if (u == null || u.seg != c.seg || metri(u.lat, u.lon, l.latitude, l.longitude) >= 4) {
                c.pts.add(Pt(l.latitude, l.longitude, System.currentTimeMillis(), l.altitude, c.seg))
                if (System.currentTimeMillis() - ultimoSalvataggio > 20000) { ultimoSalvataggio = System.currentTimeMillis(); salva() } else tocca()
            }
        }
        Guida.aggiorna(l)
        Segnala.vicino(l)
    }

    fun cercato(q: String) {
        d.cronologia.removeAll { it.equals(q, true) }; d.cronologia.add(0, q)
        while (d.cronologia.size > 12) d.cronologia.removeAt(d.cronologia.size - 1)
        salva()
    }

    fun recente(nome: String, lat: Double, lon: Double, e: String) {
        d.recenti.removeAll { it.nome == nome || metri(it.lat, it.lon, lat, lon) < 30 }
        d.recenti.add(0, Preferito(System.currentTimeMillis(), nome, e, lat, lon))
        while (d.recenti.size > 15) d.recenti.removeAt(d.recenti.size - 1)
        salva()
    }
}
