package com.massi.giro

import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.gson.Gson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

/* Tutti i dati e la logica del giro. I dati restano sul telefono, in un file. */
object Store {
    lateinit var app: Context
    var d = Dati()
    val gson = Gson()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    val ver = mutableIntStateOf(0)
    var pos by mutableStateOf<Pos?>(null)
    var gpsOk by mutableStateOf<Boolean?>(null)
    var gpsTxt by mutableStateOf("GPS…")
    var vicino by mutableStateOf<Gruppo?>(null)
    var ultimo by mutableStateOf<Giro?>(null)
    var scheda by mutableStateOf<Scheda?>(null)
    var navGiro by mutableStateOf<Giro?>(null)
    var nuovoSegnalibro by mutableStateOf<Pair<org.osmdroid.util.GeoPoint, String>?>(null)
    var noti: List<Gruppo> = emptyList()

    private val avvisati = HashSet<String>()
    private var lastGps = 0L
    private val file get() = File(app.filesDir, "giro.json")
    val fotoDir: File get() = File(app.filesDir, "foto").apply { mkdirs() }
    fun fotoFile(id: String) = File(fotoDir, "$id.jpg")
    fun nuovoId() = "f" + System.currentTimeMillis().toString(36) + (Math.random() * 1e8).toLong().toString(36)

    fun init(c: Context) {
        Riserve.init(c)
        if (::app.isInitialized) return
        app = c.applicationContext
        try {
            if (file.exists()) d = gson.fromJson(file.readText(), Dati::class.java) ?: Dati()
        } catch (_: Exception) {
            try { file.copyTo(File(app.filesDir, "giro-rotto.json"), true) } catch (_: Exception) {}
        }
        sistema()
        d.cur?.let { noti = puntiNoti(it.com) }
    }

    @Suppress("SENSELESS_COMPARISON")
    fun sistema() {
        if (d.giri == null) d.giri = mutableListOf()
        val tutti = d.giri.toMutableList().also { l -> d.cur?.let { l.add(it) } }
        for (g in tutti) {
            if (g.ev == null) g.ev = mutableListOf()
            if (g.com == null) g.com = ""
            if (g.mat == null) g.mat = ""
            g.ev.removeAll { it == null }
            for (e in g.ev) if (e.k == null) e.k = "altro"
        }
        d.giri.removeAll { it == null }
    }

    fun touch() { ver.intValue++ }

    fun save() {
        touch()
        try {
            val tmp = File(app.filesDir, "giro.tmp")
            tmp.writeText(gson.toJson(d))
            if (!tmp.renameTo(file)) { file.writeText(tmp.readText()); tmp.delete() }
        } catch (_: Exception) {
            Ui.toast("Memoria piena: elimina giri vecchi")
        }
    }

    fun tutti(): List<Giro> = d.giri + listOfNotNull(d.cur)

    /* ===== GPS ===== */
    fun onPos(l: Location) {
        val now = System.currentTimeMillis()
        if (l.provider == LocationManager.GPS_PROVIDER) lastGps = now
        else if (now - lastGps < 15000) return
        val p = Pos(l.latitude, l.longitude, l.accuracy.roundToInt())
        pos = p
        gpsOk = true
        gpsTxt = "GPS ±${p.acc} m"
        traccia(p)
        vicini(p)
    }

    private fun r5(x: Double) = (x * 1e5).roundToInt() / 1e5
    private fun r6(x: Double) = Math.round(x * 1e6) / 1e6

    private fun traccia(p: Pos) {
        val g = d.cur ?: return
        if (p.acc > 60 || g.inPausa != null) { touch(); return }
        val sosta = Scatola.passo(g, r6(p.lat), r6(p.lon), System.currentTimeMillis())
        val path = g.path ?: mutableListOf<DoubleArray>().also { g.path = it }
        if (path.isEmpty() && g.tempi == null) g.tempi = mutableListOf()
        val l = path.lastOrNull()
        if (l == null || dist(l[0], l[1], p.lat, p.lon) > 25) {
            path.add(doubleArrayOf(r5(p.lat), r5(p.lon))); g.tempi?.add(System.currentTimeMillis())
            if (sosta || path.size % 5 == 0) save() else touch()
        } else touch()
    }

    /* punti con problemi ricorrenti (giri passati, non risolti) */
    fun puntiNoti(com: String?): List<Gruppo> {
        val pts = d.giri.filter { com == null || it.com == com }.flatMap { it.ev }
            .filter { it.lat != null && it.lon != null && it.risolto == null }.sortedBy { it.ts }
        val gr = mutableListOf<Gruppo>()
        for (p in pts) {
            var c = gr.find { dist(it.lat, it.lon, p.lat!!, p.lon!!) < 40 }
            if (c == null) { c = Gruppo(p.lat!!, p.lon!!); gr.add(c) }
            c.n++
            c.tipi[p.k] = (c.tipi[p.k] ?: 0) + 1
            if (p.ind != null) c.ind = p.ind
            if (p.nota != null) c.nota = p.nota
            c.ult = p.ts
        }
        return gr
    }

    private fun vicini(p: Pos) {
        if (d.cur == null) { vicino = null; return }
        var best: Gruppo? = null
        var bd = 1e9
        for (c in noti) {
            val x = dist(p.lat, p.lon, c.lat, c.lon)
            if (x < 60 && x < bd) { best = c; bd = x }
        }
        vicino = best
        if (best != null) {
            val key = String.format(Locale.US, "%.4f,%.4f", best.lat, best.lon)
            if (avvisati.add(key)) vib(longArrayOf(0, 200, 100, 200))
        }
    }

    fun risolviZona(c: Gruppo) {
        val t = System.currentTimeMillis()
        for (g in d.giri) for (e in g.ev) if (e.lat != null && e.risolto == null && dist(c.lat, c.lon, e.lat!!, e.lon!!) < 40) e.risolto = t
        noti = puntiNoti(d.cur?.com)
        vicino = null
        save()
    }

    fun vib(p: LongArray) {
        try {
            val v: Vibrator = if (Build.VERSION.SDK_INT >= 31)
                app.getSystemService(VibratorManager::class.java).defaultVibrator
            else @Suppress("DEPRECATION") (app.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
            v.vibrate(VibrationEffect.createWaveform(p, -1))
        } catch (_: Exception) {}
    }

    /* ===== giro ===== */
    fun inizia(com: String, mat: String, mez: String, con: String) {
        if (com !in COMUNI && d.comExtra?.contains(com) != true) {
            d.comExtra = ((d.comExtra ?: mutableListOf()) + com).takeLast(15).toMutableList()
        }
        val now = System.currentTimeMillis()
        d.cur = Giro(id = now, inizio = now, com = com, mat = mat, mez = mez, con = con)
        d.ultimi = Ultimi(com, mat, mez, con)
        ultimo = null
        noti = puntiNoti(com)
        avvisati.clear()
        vicino = null
        save()
        if (Turni.d.timer == null && Turni.g(oggiK())?.t.isNullOrEmpty()) {
            Turni.timerAvvia()
            Ui.toast("▶ Giro iniziato e timer del turno acceso: buon lavoro!")
        } else Ui.toast("▶ Giro iniziato: buon lavoro!")
    }

    fun pausa() {
        val g = d.cur ?: return
        val ip = g.inPausa
        if (ip != null) {
            g.pause = (g.pause ?: mutableListOf()).also { it.add(longArrayOf(ip, System.currentTimeMillis())) }
            g.inPausa = null
            Ui.toast("▶ Giro ripreso")
        } else {
            Scatola.fine(g)   // la pausa si segna a parte: non deve contare anche come sosta
            g.inPausa = System.currentTimeMillis()
            Ui.toast("⏸ Pausa: tempo e percorso fermi")
        }
        save()
    }

    /* foto e segnalazioni funzionano anche senza un giro in corso: finiscono in una pagina del giorno, "Fuori giro" (26/12, chiesto da Massi) */
    const val FUORI = "Fuori giro"
    @Volatile var libera: Pos? = null        // dove sono quando non c'è un giro
    fun qui(): Pos? = pos?.takeIf { d.cur != null } ?: libera ?: pos
    fun raccogli(): Giro {
        d.cur?.let { return it }
        val oggi = dataBreve(System.currentTimeMillis())
        d.giri.lastOrNull { it.com == FUORI && dataBreve(it.inizio) == oggi }?.let { return it }
        val now = System.currentTimeMillis()
        return Giro(id = now, inizio = now, fine = now, com = FUORI, mat = "Foto e segnalazioni").also { d.giri.add(it) }
    }

    fun segna(k: String, p: Pos?, ind: String? = null, nota: String? = null, n: Int? = null, fotos: MutableList<String>? = null): Ev? {
        val g = raccogli()
        val e = Ev(
            k = k, ts = System.currentTimeMillis(),
            lat = p?.let { r6(it.lat) }, lon = p?.let { r6(it.lon) }, acc = p?.acc,
            ind = ind, nota = nota, n = n, fotos = fotos,
        )
        g.ev.add(e)
        save()
        vib(longArrayOf(0, 40))
        accoda(e)
        return e
    }

    fun giroDi(e: Ev): Giro? = tutti().find { g -> g.ev.any { it === e } }

    fun elimina(e: Ev) {
        val g = giroDi(e) ?: return
        g.ev.removeAll { it === e }
        e.f().forEach { fotoFile(it).delete() }
        save()
    }

    fun chiudi(): Giro? {
        val g = d.cur ?: return null
        g.inPausa?.let { ip -> g.pause = (g.pause ?: mutableListOf()).also { it.add(longArrayOf(ip, System.currentTimeMillis())) }; g.inPausa = null }
        g.fine = System.currentTimeMillis()
        Scatola.fermaAudio(); Scatola.fine(g)
        d.giri.add(g)
        while (d.giri.size > 300) d.giri.removeAt(0).also { Scatola.svuota(it) }.ev.forEach { e -> e.f().forEach { fotoFile(it).delete() } }
        d.cur = null
        vicino = null
        ultimo = g
        save()
        try { Turni.daGiro(g) } catch (_: Exception) {}
        return g
    }

    /* ===== segnalibri ===== */
    fun segnalibri(): MutableList<Segnalibro> = d.segnalibri ?: mutableListOf<Segnalibro>().also { d.segnalibri = it }

    fun aggiungiSegnalibro(nome: String, cat: String, lat: Double, lon: Double, nota: String?) {
        val now = System.currentTimeMillis()
        segnalibri().add(Segnalibro(now, nome.ifBlank { "Segnalibro" }, cat, r6(lat), r6(lon), nota, now))
        save()
        Ui.toast("⭐ Segnalibro salvato: ${nome.ifBlank { "Segnalibro" }}")
    }

    fun eliminaSegnalibro(sl: Segnalibro) {
        segnalibri().removeAll { it.id == sl.id }
        save()
    }

    fun eliminaGiro(g: Giro) {
        g.ev.forEach { e -> e.f().forEach { fotoFile(it).delete() } }
        Scatola.svuota(g)
        d.giri.removeAll { it === g }
        if (ultimo === g) ultimo = null
        save()
    }

    fun azzera() {
        fotoDir.listFiles()?.forEach { it.delete() }
        Scatola.dir.listFiles()?.forEach { it.delete() }
        d.giri.clear()
        d.cur = null
        ultimo = null
        vicino = null
        noti = emptyList()
        save()
    }

    /* ===== indirizzi da OpenStreetMap, uno alla volta ===== */
    private val coda = ArrayDeque<Ev>()
    private var lavora = false
    fun accoda(e: Ev) {
        if (e.ind != null || e.lat == null) return
        coda.add(e)
        if (lavora) return
        lavora = true
        scope.launch {
            while (coda.isNotEmpty()) {
                val x = coda.removeFirst()
                if (x.ind != null || x.lat == null) continue
                val v = Geo.via(x.lat!!, x.lon!!)
                if (v != null) {
                    x.ind = listOf(v.first, v.second).filter { it.isNotBlank() }.joinToString(" ")
                    save()
                }
                delay(1200)
            }
            lavora = false
        }
    }

    fun riprovaIndirizzi() { d.cur?.ev?.filter { it.ind == null && it.lat != null }?.forEach { accoda(it) } }
}
