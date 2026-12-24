package com.massi.nav

import android.location.Location
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint
import kotlin.math.*

/* Navigazione passo passo: segue la posizione, parla, ricalcola se esci dal percorso. */
object Guida {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    var meta by mutableStateOf<Luogo?>(null)          // destinazione scelta
    var anteprima by mutableStateOf<Percorso?>(null)  // percorso calcolato, non ancora partito
    var attiva by mutableStateOf(false)
    var alternative by mutableStateOf<List<Percorso>>(emptyList())   // le altre strade possibili (24/12)
    var tappe by mutableStateOf<List<Luogo>>(emptyList())            // fermate prima della meta (24/12)
    var perc by mutableStateOf<Percorso?>(null)
    var idx by mutableStateOf(1)                      // prossimo passo
    var aPasso by mutableStateOf(0.0)                 // metri al prossimo passo
    var resto by mutableStateOf(0.0)                  // metri all'arrivo
    var calcolo by mutableStateOf(false)
    var errore by mutableStateOf<String?>(null)
    var demo by mutableStateOf(false)                 // simulazione: la posizione si muove da sola lungo il percorso
    private var demoJob: kotlinx.coroutines.Job? = null

    private var detto1 = -1; private var detto2 = -1
    private var fuori = 0; private var ultimoRicalcolo = 0L
    private var cum = DoubleArray(0)
    var onCambio: (() -> Unit)? = null   // avvia/ferma il servizio

    fun calcola(l: Luogo, modo: String = Store.d.modo) {
        val da = Store.pos ?: GeoPoint(Store.d.ultimaLat, Store.d.ultimaLon)
        if (meta?.let { metri(it.lat, it.lon, l.lat, l.lon) > 5 } != false) tappe = emptyList()
        meta = l; calcolo = true; errore = null
        scope.launch {
            val strade = Rete.percorsi(da, GeoPoint(l.lat, l.lon), modo, tappe, true)
            val p = strade?.firstOrNull()
            calcolo = false; alternative = strade ?: emptyList()
            if (p == null) errore = "Non riesco a calcolare il percorso (serve internet)"
            anteprima = p
        }
    }

    fun scegliStrada(p: Percorso) { anteprima = p; Vista.inquadraPts = p.pts }
    fun aggiungiTappa(l: Luogo) { tappe = tappe + l; meta?.let { calcola(it) } }
    fun togliTappa(i: Int) { tappe = tappe.filterIndexed { k, _ -> k != i }; meta?.let { calcola(it) } }

    fun avvia() {
        val p = anteprima ?: return
        meta?.let { Store.recente(it.nome, it.lat, it.lon, it.e) }
        imposta(p); attiva = true; anteprima = null; alternative = emptyList()
        Voce.di("Partiamo. ${km(p.dist).replace("km", "chilometri").replace(" m", " metri")}. ${p.passi.getOrNull(1)?.voce ?: ""}")
        onCambio?.invoke()
    }

    /* DEMO: fa il viaggio da solo (più veloce del vero), con voce e indicazioni, senza camminare */
    fun avviaDemo() {
        val p = anteprima ?: return
        demo = true
        avvia()
        demoJob?.cancel()
        demoJob = scope.launch {
            val v = when (p.modo) { "auto" -> 25.0; "bici" -> 12.0; else -> 6.0 }   // metri al secondo (circa 4 volte il vero)
            var fatto = 0.0
            val tot = cum.lastOrNull() ?: 0.0
            while (attiva && demo && fatto <= tot) {
                val pp = perc ?: break
                val c = cum
                var i = 1
                while (i < pp.pts.size - 1 && i < c.size - 1 && c[i] < fatto) i++
                val a = pp.pts[i - 1]; val b = pp.pts[i]
                val seg = (c.getOrElse(i) { tot } - c.getOrElse(i - 1) { 0.0 }).takeIf { it > 0 } ?: 1.0
                val t = ((fatto - c.getOrElse(i - 1) { 0.0 }) / seg).coerceIn(0.0, 1.0)
                val l = Location("demo").apply {
                    latitude = a.latitude + (b.latitude - a.latitude) * t; longitude = a.longitude + (b.longitude - a.longitude) * t
                    accuracy = 5f; speed = v.toFloat(); time = System.currentTimeMillis()
                    bearing = ((Math.toDegrees(atan2((b.longitude - a.longitude) * cos(Math.toRadians(a.latitude)), b.latitude - a.latitude)) + 360) % 360).toFloat()
                }
                Store.onPos(l)
                if (fatto >= tot) break
                fatto = min(tot, fatto + v * 0.5)
                kotlinx.coroutines.delay(500)
            }
            if (demo && attiva) { kotlinx.coroutines.delay(1500); if (demo) ferma() }
            demo = false
        }
    }

    fun ferma() {
        demoJob?.cancel(); demo = false
        attiva = false; perc = null; anteprima = null; meta = null; errore = null; alternative = emptyList(); tappe = emptyList()
        Voce.zitto(); onCambio?.invoke()
    }

    private fun imposta(p: Percorso) {
        perc = p; idx = min(1, p.passi.size - 1); detto1 = -1; detto2 = -1; fuori = 0
        cum = DoubleArray(p.pts.size)
        for (i in 1 until p.pts.size) cum[i] = cum[i - 1] + metri(p.pts[i - 1].latitude, p.pts[i - 1].longitude, p.pts[i].latitude, p.pts[i].longitude)
        resto = p.dist
    }

    /* distanza dal percorso e posizione lungo il percorso */
    private fun proietta(p: Percorso, la: Double, lo: Double): Pair<Double, Double> {
        var best = Double.MAX_VALUE; var lungo = 0.0
        val k = cos(Math.toRadians(la)) * 111320.0
        for (i in 1 until p.pts.size) {
            val ax = p.pts[i - 1].longitude * k; val ay = p.pts[i - 1].latitude * 110540.0
            val bx = p.pts[i].longitude * k; val by = p.pts[i].latitude * 110540.0
            val px = lo * k; val py = la * 110540.0
            val dx = bx - ax; val dy = by - ay; val l2 = dx * dx + dy * dy
            val t = if (l2 == 0.0) 0.0 else ((px - ax) * dx + (py - ay) * dy) / l2
            val tt = t.coerceIn(0.0, 1.0)
            val d = hypot(px - (ax + tt * dx), py - (ay + tt * dy))
            if (d < best) { best = d; lungo = cum[i - 1] + tt * sqrt(l2) }
        }
        return best to lungo
    }

    fun aggiorna(l: Location) {
        if (!attiva) return
        val p = perc ?: return
        val (lontano, lungo) = proietta(p, l.latitude, l.longitude)
        resto = max(0.0, p.dist - lungo)
        val auto = p.modo == "auto"
        // arrivo
        val ult = p.passi.lastOrNull()
        if (ult != null && metri(l.latitude, l.longitude, ult.lat, ult.lon) < (if (auto) 35.0 else 20.0)) {
            Voce.di("Sei arrivato a destinazione"); demo = false; attiva = false; perc = null; meta = null; onCambio?.invoke(); return
        }
        // fuori percorso → ricalcolo
        if (lontano > (if (auto) 70.0 else 45.0) && l.accuracy < 50) fuori++ else fuori = 0
        if (fuori >= 3 && System.currentTimeMillis() - ultimoRicalcolo > 20000) {
            ultimoRicalcolo = System.currentTimeMillis(); fuori = 0
            val m = meta ?: return
            Voce.di("Ricalcolo il percorso")
            val mancano = tappe.filterIndexed { k, _ -> p.passi.drop(idx).any { it.tappa == k } }   // solo le tappe non ancora fatte
            scope.launch {
                val n = Rete.percorso(GeoPoint(l.latitude, l.longitude), GeoPoint(m.lat, m.lon), p.modo, mancano)
                if (n != null && attiva) { tappe = mancano; imposta(n) }
            }
            return
        }
        // passo successivo
        while (idx < p.passi.size - 1) {
            val s = p.passi[idx]
            if (metri(l.latitude, l.longitude, s.lat, s.lon) < (if (auto) 30.0 else 15.0)) idx++ else break
        }
        val s = p.passi.getOrNull(idx) ?: return
        aPasso = metri(l.latitude, l.longitude, s.lat, s.lon)
        val prima = if (auto) 300.0 else 120.0
        val ora = if (auto) 60.0 else 25.0
        if (aPasso < ora && detto2 != idx) { detto2 = idx; detto1 = idx; Voce.di(s.voce) }
        else if (aPasso < prima && detto1 != idx) { detto1 = idx; Voce.di("Tra ${(aPasso / 10).roundToInt() * 10} metri, ${s.voce.replaceFirstChar { it.lowercase() }}") }
        Log.w("Nav", "guida: passo $idx/${p.passi.size} a ${aPasso.roundToInt()} m, resto ${resto.roundToInt()} m, fuori ${lontano.roundToInt()} m")
    }

    fun minutiRestanti(): Long {
        val p = perc ?: return 0
        val v = if (p.dist > 0) p.dist / max(1.0, p.durata) else 1.25
        return (resto / v / 60).roundToLong()
    }
}
