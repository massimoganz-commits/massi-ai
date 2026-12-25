package com.massi.giro

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun NumeriTab(act: MainActivity) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val v = Store.ver.intValue
    var com by rememberSaveable { mutableStateOf("") }
    var per by rememberSaveable { mutableStateOf("30") }
    val gs = remember(v, com, per) { Store.tutti().filter { nelPeriodo(it, per.toInt(), com) } }
    val ev = gs.flatMap { it.ev }
    val min = gs.sumOf { it.durMin() }
    val km = gs.sumOf { it.km() }
    val veri = gs.filter { it.com != Store.FUORI }   // le segnalazioni fatte senza giro non contano come giri
    val conProb = veri.count { it.ev.isNotEmpty() }
    val ris = ev.count { it.risolto != null }

    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { u ->
        if (u != null) scope.launch { try { Azioni.scrivi(ctx, u, Azioni.csv()); Ui.toast("Tabella salvata") } catch (_: Exception) { Ui.toast("Non riesco a salvare") } }
    }
    val bak = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u ->
        if (u != null) scope.launch {
            Ui.toast("Preparo la copia con le foto…")
            try { val n = Azioni.copiaSicurezza(ctx, u); Ui.toast("Copia salvata (con $n foto)") } catch (_: Exception) { Ui.toast("Non riesco a salvare") }
        }
    }
    val rip = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) scope.launch {
            val n = Azioni.caricaCopia(ctx, u)
            Ui.toast(if (n == null) "File non valido" else "Copia caricata: $n giri")
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Numeri del giro", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Scelta("Comune", com, opzioniComuni(), Modifier.weight(1f)) { com = it }
            Scelta("Periodo", per, listOf("7" to "Ultima settimana", "30" to "Ultimi 30 giorni", "365" to "Ultimo anno", "0" to "Tutto"), Modifier.weight(1f)) { per = it }
        }
        val kpi = listOf(
            "Giri" to "${veri.size}",
            "Segnalazioni" to "${ev.size}",
            "Ore di giro" to f1(min / 60.0),
            "Km fatti" to f1(km),
            "Media per giro" to if (veri.isEmpty()) "0" else f1(veri.sumOf { it.ev.size }.toDouble() / veri.size),
            "Giri senza problemi" to if (veri.isEmpty()) "0%" else "${Math.round((veri.size - conProb) * 100.0 / veri.size)}%",
            "Problemi risolti" to "$ris",
            "Ancora aperti" to "${ev.size - ris}",
        )
        kpi.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (l, n) ->
                    Riquadro(Modifier.weight(1f)) {
                        Piccolo(l)
                        Text(n, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Titolo2("Problemi più frequenti")
        val ct = LinkedHashMap<String, Int>()
        ev.forEach { ct[it.k] = (ct[it.k] ?: 0) + it.q() }
        Barre(ct.entries.sortedByDescending { it.value }.map { "${tipo(it.key).e} ${tipo(it.key).t}" to it.value })

        Titolo2("Strade con più problemi")
        val cs = LinkedHashMap<String, Pair<Int, MutableSet<String>>>()
        for (g in gs) for (e in g.ev) {
            val ind = e.ind ?: continue
            val st = ind.replace(Regex("\\s+\\d+\\w*$"), "") + " · " + g.com
            val o = cs[st] ?: (0 to mutableSetOf<String>())
            o.second.add(e.k)
            cs[st] = (o.first + 1) to o.second
        }
        val top = cs.entries.sortedByDescending { it.value.first }.take(6)
        if (top.isEmpty()) Piccolo("Servono segnalazioni con GPS.")
        top.forEach { RigaInfo(it.key, it.value.second.joinToString(" ") { k -> tipo(k).e } + " " + it.value.first) }

        Titolo2("Per comune")
        val cc = LinkedHashMap<String, Int>()
        gs.forEach { cc[it.com] = (cc[it.com] ?: 0) + it.ev.size }
        Barre(cc.entries.sortedByDescending { it.value }.map { it.key to it.value })

        Titolo2("Esporta")
        Bottone("📄 Tabella per l'ufficio (CSV)", Modifier.fillMaxWidth()) { csv.launch("giro-segnalazioni-${oggiIso()}.csv") }
        Bottone("💾 Copia di sicurezza (con le foto)", Modifier.fillMaxWidth()) { bak.launch("giro-copia-${oggiIso()}.json") }
        Bottone("📂 Carica copia (anche quella dell'app web)", Modifier.fillMaxWidth()) {
            Ui.chiedi("Caricare una copia? I giri di adesso verranno sostituiti.") { rip.launch(arrayOf("application/json", "text/plain", "*/*")) }
        }

        Titolo2("Azzera")
        Bottone("🧹 Azzera tutto (giri, foto, segnalazioni)", Modifier.fillMaxWidth(), col = Rosso) {
            Ui.chiedi("Cancellare TUTTI i giri, le segnalazioni e le foto? Prima conviene fare la Copia di sicurezza.") {
                Ui.chiedi("Sicuro? Non si può tornare indietro.") {
                    if (Store.d.cur != null) act.fermaServizio()
                    Store.azzera()
                    Ui.toast("🧹 Tutto azzerato")
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
fun Barre(dati: List<Pair<String, Int>>) {
    if (dati.isEmpty()) { Piccolo("Ancora niente."); return }
    val mx = maxOf(1, dati.maxOf { it.second })
    dati.forEach { (t, n) ->
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(t, Modifier.weight(1.3f), fontSize = 14.sp, maxLines = 2)
            Box(Modifier.weight(2f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(n.toFloat() / mx).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.primary))
            }
            Text("$n", Modifier.width(30.dp), textAlign = TextAlign.End, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        }
    }
}
