package com.massi.giro

import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

val COL_TIPO = mapOf(
    "L" to Color(0xFF0F9488), "F" to Color(0xFFD97706), "R" to Color(0xFF94A3B8),
    "P" to Color(0xFF7C3AED), "X" to Color(0xFFDC2626),
)

/* Scheda di un giorno del calendario */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GiornoDialog(k: String) {
    val ctx = LocalContext.current
    val base = remember { Turni.bozza ?: Turni.g(k)?.copia() ?: Giorno() }
    val ore = Turni.ore
    var tipo by remember { mutableStateOf(base.t ?: "") }
    var entrata by remember { mutableStateOf(base.entrata ?: "") }
    var uscita by remember { mutableStateOf(base.uscita ?: "") }
    var oreT by remember { mutableStateOf(hmm(base.o ?: ore)) }
    var str by remember { mutableStateOf(base.s?.let { hmm(it) } ?: "") }
    var extra by remember { mutableStateOf(base.ex == true) }
    var co by remember { mutableStateOf(base.co ?: "") }
    var dv by remember { mutableStateOf(base.dv ?: "") }
    var cm by remember { mutableStateOf(base.cm ?: "") }
    var cn by remember { mutableStateOf(base.cn ?: "") }
    var no by remember { mutableStateOf(base.no ?: "") }
    val ma = remember { mutableStateListOf<String>().apply { addAll(base.ma ?: emptyList()) } }
    var copiaTxt by remember { mutableStateOf("↩️ Copia comune, camion e colleghi dall'ultimo turno") }

    fun calcola() {
        val a = toMin(entrata) ?: return
        val b = toMin(uscita) ?: return
        var tot = b - a
        if (tot <= 0) tot += 1440
        oreT = hmm(minOf(tot, ore))
        str = if (tot > ore) hmm(tot - ore) else ""
    }

    fun scegliOra(attuale: String, fatto: (String) -> Unit) {
        val m = toMin(attuale) ?: (5 * 60)
        TimePickerDialog(ctx, { _, h, mi -> fatto(h.toString().padStart(2, '0') + ":" + mi.toString().padStart(2, '0')) }, m / 60, m % 60, true).show()
    }

    fun chiudi() { Turni.aperto = null; Turni.bozza = null }

    fun salva(t: String?) {
        if (t == "") { Turni.metti(k, null); chiudi(); Ui.toast("Giorno cancellato"); return }
        val g = Giorno()
        g.t = t ?: tipo.ifEmpty { null }
        val o = toMin(oreT); val s = toMin(str)
        g.o = if (o != null && o != ore) o else null
        g.s = s?.takeIf { it > 0 }
        g.entrata = entrata.ifBlank { null }; g.uscita = uscita.ifBlank { null }
        g.ex = if (extra) true else null
        g.co = co.trim().ifBlank { null }; g.dv = dv.trim().ifBlank { null }; g.cm = cm.trim().ifBlank { null }
        g.cn = cn.trim().ifBlank { null }; g.no = no.trim().ifBlank { null }
        g.ma = if (ma.isEmpty()) null else ma.toMutableList()
        if (g.t == null && (g.s != null || g.o != null || g.hasInfo())) g.t = "L"
        Turni.metti(k, g)
        chiudi()
        Ui.toast("✅ ${fmt(k, "EEE d MMM")}: " + (if (g.t == "L") hmm(Turni.lavorate(g)) else NOMI[g.t] ?: "salvato"))
    }

    Dialog(onDismissRequest = { chiudi() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            Modifier.fillMaxWidth(0.95f).imePadding(), shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(Modifier.heightIn(max = altezzaFinestra()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // la parte lunga scorre, i tasti in fondo restano sempre in vista (25/12: sul Vivo finivano sotto il bordo)
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(giornoLungo(k), fontSize = 21.sp, fontWeight = FontWeight.Bold)
                if (Turni.bozza != null) Piccolo("Ho compilato i dati che ho capito: controlla e premi Salva.")
                Piccolo("Tocca un tipo per segnarlo subito, oppure compila sotto e premi Salva.")
                listOf("L", "F", "R", "P", "X", "").chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { t ->
                            val c = COL_TIPO[t] ?: Color(0xFF555555)
                            Button(
                                { salva(t) }, Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = c, contentColor = Color.White),
                                border = if (tipo == t && t.isNotEmpty()) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else null,
                                contentPadding = PaddingValues(4.dp),
                            ) { Text(NOMI[t] ?: "Cancella", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Bottone("🕐 Entrata " + entrata.ifBlank { "--:--" }, Modifier.weight(1f)) { scegliOra(entrata) { entrata = it; calcola() } }
                    Bottone("🕑 Uscita " + uscita.ifBlank { "--:--" }, Modifier.weight(1f)) { scegliOra(uscita.ifBlank { entrata }) { uscita = it; calcola() } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Campo("Ore turno (h:mm)", oreT, hmm(ore), Modifier.weight(1f)) { oreT = it.take(5) }
                    Campo("Straordinario", str, "0:00", Modifier.weight(1f)) { str = it.take(5) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(extra, { extra = it })
                    Text("Turno extra / mercato", fontSize = 15.sp)
                }
                TextButton({
                    val u = Turni.ultimoTurno(k)
                    if (u == null) copiaTxt = "Nessun turno precedente da copiare"
                    else {
                        val g = u.second
                        co = g.co ?: ""; cm = g.cm ?: ""; cn = g.cn ?: ""; dv = g.dv ?: ""
                        ma.clear(); ma.addAll(g.ma ?: emptyList())
                        copiaTxt = "✅ Copiato dal " + fmt(u.first, "dd/MM")
                    }
                }) { Text(copiaTxt) }
                CampoSugg("Comune", co, (Turni.usati { it.co } + COMUNI_ZONA).distinct()) { co = it }
                Piccolo("Materiale raccolto")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MAT.forEach { m ->
                        FilterChip(m in ma, { if (m in ma) ma.remove(m) else ma.add(m) }, label = { Text(m) })
                    }
                }
                CampoSugg("Dove (via / giro)", dv, Turni.usati { it.dv }) { dv = it }
                CampoSugg("Camion", cm, Turni.usati { it.cm }) { cm = it }
                CampoSugg("Con chi hai lavorato", cn, Turni.usati { it.cn }) { cn = it }
                Campo("Note", no, "es. guasto camion, giro saltato…", righe = 2) { no = it }
            }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bottone("Chiudi", Modifier.weight(1f)) { chiudi() }
                    Button({ salva(null) }, Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(14.dp)) {
                        Text("Salva", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                    }
                }
            }
        }
    }
}

/* campo con suggerimenti presi dai turni già scritti */
@Composable
fun CampoSugg(label: String, v: String, sugg: List<String>, onChange: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Campo(label, v) { onChange(it) }
        val f = sugg.filter { it.isNotBlank() && !it.equals(v, true) && (v.isBlank() || it.contains(v, true)) }.take(8)
        if (f.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            f.forEach { s -> AssistChip({ onChange(s) }, label = { Text(s, fontSize = 13.sp) }) }
        }
    }
}
