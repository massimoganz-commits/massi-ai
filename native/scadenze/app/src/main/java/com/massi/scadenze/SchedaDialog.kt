package com.massi.scadenze

import android.app.DatePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SchedaDialog(act: MainActivity, v0: Voce) {
    val nuova = v0.id.isBlank()
    var nome by remember { mutableStateOf(v0.nome) }
    var data by remember { mutableStateOf(v0.data.ifBlank { oggi().toString() }) }
    var imp by remember { mutableStateOf(if (v0.imp > 0) fmtImp(v0.imp) else "") }
    var rip by remember { mutableStateOf(v0.rip) }
    var cat by remember { mutableStateOf(v0.cat) }
    var pre by remember { mutableStateOf(v0.pre) }
    var note by remember { mutableStateOf(v0.note ?: "") }
    var leggo by remember { mutableStateOf(false) }
    val ctx = LocalContext.current

    fun riempi(r: Gemini.Letto?) {
        if (r == null) { Ui.toast("Non riesco a leggerla: serve internet, o rifai la foto più dritta"); return }
        r.nome?.let { nome = it }; r.imp?.let { imp = fmtImp(it) }; r.data?.let { data = it }
        r.cat?.let { cat = it }; r.rip?.let { rip = it }; r.note?.let { if (note.isBlank()) note = it }
        Ui.toast("Letta: controlla i dati e salva")
    }
    fun foto(camera: Boolean) = act.fotoBolletta(camera) { u ->
        if (u != null) { leggo = true; act.inBackground { riempi(Gemini.foto(act, u)); leggo = false } }
    }
    fun voce() {
        val v = Voce(v0.id, nome.trim(), data, parseImp(imp), rip, cat, pre, note.trim())
        if (v.nome.isBlank()) { Ui.toast("Scrivi cosa scade"); return }
        Store.metti(v); Store.scheda = null
        Ui.toast(if (nuova) "Aggiunta: ${v.nome}, ${dataBella(v.data)}" else "Salvata")
    }
    fun corrente() = Voce(v0.id, nome.trim().ifBlank { "Scadenza" }, data, parseImp(imp), rip, cat, pre, note.trim())

    Dialog({ Store.scheda = null }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize().imePadding(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Row(Modifier.padding(8.dp, 8.dp, 16.dp, 0.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton({ Store.scheda = null }) { Text("✕", fontSize = 22.sp) }
                    Text(if (nuova) "Nuova scadenza" else "Modifica", Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Button({ voce() }) { Text("Salva", fontWeight = FontWeight.Bold) }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (nuova) {
                        if (leggo) Riquadro { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 3.dp); Text("   Leggo la bolletta…", fontWeight = FontWeight.Bold) } }
                        else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button({ foto(true) }, Modifier.weight(1f)) { Text("📷 Foto bolletta") }
                            OutlinedButton({ foto(false) }, Modifier.weight(1f)) { Text("🖼️ Dalla galleria") }
                        }
                        Piccolo("Oppure scegli:")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PRESET.forEach { (n, c, r) -> Chip(n, nome == n) { nome = n; cat = c; rip = r } }
                        }
                    }
                    OutlinedTextField(nome, { nome = it.take(60) }, Modifier.fillMaxWidth(), label = { Text("Cosa scade") }, singleLine = true,
                        shape = RoundedCornerShape(14.dp), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val d = dd(data)
                        Surface(
                            Modifier.weight(1f).height(64.dp).clickable {
                                DatePickerDialog(ctx, { _, y, m, g -> data = java.time.LocalDate.of(y, m + 1, g).toString() }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                            },
                            shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant,
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Column(Modifier.padding(horizontal = 14.dp), verticalArrangement = Arrangement.Center) {
                                Text("Quando scade", fontSize = 12.sp, color = Col.mut)
                                Text(d.format(DateTimeFormatter.ofPattern("EEE d MMM yyyy", ITL)), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            }
                        }
                        OutlinedTextField(imp, { imp = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(10) }, Modifier.weight(1f),
                            label = { Text("Importo €") }, singleLine = true, shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Oggi" to 0L, "Domani" to 1L, "Fine mese" to -1L, "+1 mese" to 30L).forEach { (t, n) ->
                            Chip(t, false) {
                                val o = oggi()
                                data = when (n) { -1L -> o.withDayOfMonth(o.lengthOfMonth()); 30L -> dd(data).plusMonths(1); else -> o.plusDays(n) }.toString()
                            }
                        }
                    }
                    Text("Si ripete", fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        RIP.forEach { (k, t) -> Chip(t, rip == k) { rip = k } }
                    }
                    Text("Tipo", fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CAT.forEach { (k, p) -> Chip("${p.first} ${p.second}", cat == k) { cat = k } }
                    }
                    Text("Avvisami", fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PRE.forEach { (k, t) -> Chip(t, pre == k) { pre = k } }
                    }
                    OutlinedTextField(note, { note = it.take(300) }, Modifier.fillMaxWidth(), label = { Text("Note (IBAN, codice cliente…)") },
                        minLines = 2, shape = RoundedCornerShape(14.dp))
                    OutlinedButton({ act.calendario(corrente()) }, Modifier.fillMaxWidth()) { Text("📅 Metti anche nel calendario del telefono") }
                    if (!nuova) {
                        Button({
                            Store.metti(corrente()); Store.scheda = null
                            Store.paga(v0.id)?.let { m -> Ui.toast(m, "Annulla") { Store.annullaUltimo() } }
                        }, Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)) {
                            Text("✓ Segna pagato", fontWeight = FontWeight.Bold)
                        }
                        val storia = Store.d.pag.filter { it.id == v0.id || it.nome == v0.nome }.takeLast(6).reversed()
                        if (storia.isNotEmpty()) Riquadro {
                            Text("Pagata prima", fontWeight = FontWeight.Bold)
                            val f = DateTimeFormatter.ofPattern("d MMM yyyy", ITL)
                            storia.forEach { p ->
                                Row {
                                    Text(java.time.Instant.ofEpochMilli(p.ts).atZone(java.time.ZoneId.systemDefault()).toLocalDate().format(f), Modifier.weight(1f), color = Col.mut)
                                    if (p.imp > 0) Text(euro(p.imp), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        TextButton({
                            Ui.chiedi("Eliminare «${v0.nome}»?") {
                                val x = Store.elimina(v0.id); Store.scheda = null
                                if (x != null) Ui.toast("Eliminata", "Annulla") { Store.d.v.add(x); Store.salva() }
                            }
                        }) { Text("🗑️ Elimina", color = Col.rosso) }
                    }
                    Spacer(Modifier.height(30.dp))
                }
            }
        }
    }
}

fun parseImp(s: String): Double {
    val t = s.trim()
    if (t.isEmpty()) return 0.0
    // "1.234,50" o "1234.5" o "45,90"
    val n = if (t.contains(',')) t.replace(".", "").replace(',', '.') else if (t.count { it == '.' } > 1) t.replace(".", "") else t
    return n.toDoubleOrNull() ?: 0.0
}

fun fmtImp(d: Double): String = if (d % 1.0 == 0.0) d.toLong().toString() else String.format(java.util.Locale.ITALY, "%.2f", d)
