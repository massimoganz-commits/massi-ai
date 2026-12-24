package com.massi.nav

import android.location.Location
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.floor

/* Segnalazioni in tempo reale condivise tra tutti gli utenti (incidenti, lavori, traffico, controlli).
   Stesso canale e stesso formato dell'app web Scanner (scanner/index.html): ntfy.sh, gratis e senza account.
   La scadenza è automatica: si leggono solo i messaggi delle ultime 2 ore, e ogni tipo ha la sua durata. */
data class TipoSegn(val k: String, val e: String, val nome: String, val minuti: Int, val voce: String)
val TIPI_SEGN = listOf(
    TipoSegn("incidente", "💥", "Incidente", 120, "un incidente"),
    TipoSegn("lavori", "🚧", "Lavori", 120, "dei lavori"),
    TipoSegn("coda", "🚗", "Traffico", 60, "traffico"),
    TipoSegn("polizia", "🚓", "Controlli", 60, "un controllo"),
)
data class Segnalazione(val id: String, val tipo: TipoSegn, val lat: Double, val lon: Double, val t: Long)

object Segnala {
    var tutte by mutableStateOf<List<Segnalazione>>(emptyList())
    private val dette = mutableSetOf<String>()
    private var cella = ""

    // shortcut: una sola cella di 1°×1° (quella dove sei), come Scanner; ai bordi della cella non vedi quelle accanto
    private fun cellaDi(la: Double, lo: Double) = "${floor(la).toInt()}_${floor(lo).toInt()}"
    // sul telefono virtuale delle prove automatiche un canale a parte, per non mandare segnalazioni finte agli utenti veri
    private val prova = android.os.Build.FINGERPRINT.contains("generic") || android.os.Build.PRODUCT.contains("sdk")
    private fun canale(c: String) = "etichettachiara-segnalazioni-v1-" + (if (prova) "prova-" else "") + c.replaceFirst('-', 'm')
    private var avviata = false

    fun vive(s: Segnalazione) = System.currentTimeMillis() - s.t < s.tipo.minuti * 60000L

    fun avvia() { if (avviata) return; avviata = true; Guida.scope.launch { while (true) { leggi(); delay(60000) } } }

    suspend fun leggi() = withContext(Dispatchers.IO) {
        val la = Store.pos?.latitude ?: Store.d.ultimaLat; val lo = Store.pos?.longitude ?: Store.d.ultimaLon
        val c = cellaDi(la, lo)
        try {
            val txt = Rete.get("https://ntfy.sh/${canale(c)}/json?poll=1&since=2h", 12000)
            val l = mutableListOf<Segnalazione>()
            val voti = mutableMapOf<String, IntArray>()   // id -> [sì, no], come in Scanner
            for (riga in txt.lines()) {
                if (riga.isBlank()) continue
                val m = try { JsonParser.parseString(riga).asJsonObject } catch (_: Exception) { continue }
                if (m.get("event")?.asString != "message") continue
                val d = try { JsonParser.parseString(m.get("message").asString).asJsonObject } catch (_: Exception) { continue }
                if (d.get("k")?.asString == "v") { d.get("id")?.asString?.let { voti.getOrPut(it) { IntArray(2) }[if (d.get("ok")?.asBoolean == true) 0 else 1]++ }; continue }
                leggiUna(m.get("id").asString, m.get("time").asLong * 1000, d)?.let { l.add(it) }
            }
            // 2 "non c'è più" (più uno per ogni "c'è ancora") la tolgono
            val buone = l.filter { s -> vive(s) && voti[s.id].let { v -> v == null || v[1] < 2 + v[0] } }
            withContext(Dispatchers.Main) { cella = c; tutte = buone }
            Log.w("Nav", "segnalazioni: ${l.size} nella cella $c")
        } catch (e: Exception) { Log.w("Nav", "segnalazioni: $e") }
    }

    private fun leggiUna(id: String, t: Long, d: JsonObject): Segnalazione? {
        if (d.get("k")?.asString != "r") return null
        val tipo = TIPI_SEGN.firstOrNull { it.k == d.get("t")?.asString } ?: return null
        val la = d.get("la")?.asDouble ?: return null; val lo = d.get("lo")?.asDouble ?: return null
        if (!la.isFinite() || !lo.isFinite() || la !in -90.0..90.0 || lo !in -180.0..180.0) return null
        return Segnalazione(id, tipo, la, lo, t)
    }

    fun manda(tipo: TipoSegn) {
        val p = Store.pos ?: run { Ui.toast("Aspetto il GPS per sapere dove sei…"); return }
        Guida.scope.launch {
            val ok: String? = withContext(Dispatchers.IO) {
                try {
                    val corpo = JsonObject().apply { addProperty("k", "r"); addProperty("t", tipo.k); addProperty("la", p.latitude); addProperty("lo", p.longitude); addProperty("n", "") }
                    val c = URL("https://ntfy.sh/" + canale(cellaDi(p.latitude, p.longitude))).openConnection() as HttpURLConnection
                    c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 8000; c.readTimeout = 10000
                    c.outputStream.use { it.write(corpo.toString().toByteArray()) }
                    val r = c.responseCode
                    val id = if (r in 200..299) try { JsonParser.parseString(c.inputStream.bufferedReader().use { it.readText() }).asJsonObject.get("id")?.asString } catch (_: Exception) { null } else null
                    c.disconnect(); if (r in 200..299) (id ?: "") else null
                } catch (e: Exception) { Log.w("Nav", "manda segnalazione: $e"); null }
            }
            if (ok != null) {
                dette.add(ok)   // la mia segnalazione non deve avvisare me
                Ui.toast("${tipo.e} ${tipo.nome} segnalato a tutti. Grazie!")
                tutte = tutte + Segnalazione("mia-" + System.currentTimeMillis(), tipo, p.latitude, p.longitude, System.currentTimeMillis())
                dette.add(tutte.last().id)
                leggi()
            } else Ui.toast("Non riesco a mandare la segnalazione (serve internet)")
        }
    }

    /* avviso vocale quando ti avvicini (una volta sola per segnalazione) */
    fun vicino(l: Location) {
        val auto = Guida.attiva && Guida.perc?.modo == "auto" || l.speed > 8f
        val soglia = if (auto) 500.0 else 150.0
        for (s in tutte) {
            if (s.id in dette || !vive(s)) continue
            val m = metri(l.latitude, l.longitude, s.lat, s.lon)
            if (m < soglia) {
                dette.add(s.id)
                Voce.di("Attenzione: segnalato ${s.tipo.voce} tra ${km(m).replace(" m", " metri").replace("km", "chilometri")}")
                Ui.toast("${s.tipo.e} ${s.tipo.nome} a ${km(m)}")
            }
        }
        // cambio di cella: rileggo subito
        if (cellaDi(l.latitude, l.longitude) != cella && cella.isNotEmpty()) { cella = cellaDi(l.latitude, l.longitude); Guida.scope.launch { leggi() } }
    }

    /* distanza minima dal percorso (per la lista "lungo il percorso") */
    fun dalPercorso(s: Segnalazione, p: Percorso): Double = p.pts.minOfOrNull { metri(it.latitude, it.longitude, s.lat, s.lon) } ?: Double.MAX_VALUE
}
