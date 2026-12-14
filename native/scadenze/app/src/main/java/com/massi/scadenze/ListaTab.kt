package com.massi.scadenze

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ListaTab(act: MainActivity) {
    Store.ver.intValue
    var cerca by remember { mutableStateOf("") }
    val filtro = Store.d.filtro ?: "tutte"
    val tutte = Store.ordinate()
    val cats = CAT.keys.filter { k -> tutte.any { it.cat == k } }
    val l = tutte.filter { (filtro == "tutte" || it.cat == filtro) && (cerca.isBlank() || it.nome.contains(cerca.trim(), true) || (it.note ?: "").contains(cerca.trim(), true)) }
    val subito = l.filter { giorni(it.data) <= 0 }
    val settimana = l.filter { giorni(it.data) in 1L..7L }
    val mese = l.filter { giorni(it.data) in 8L..31L }
    val dopo = l.filter { giorni(it.data) > 31 }
    val (tm, t30) = Store.totali()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 100.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Scadenze", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                TextButton({
                    act.ascolta { f ->
                        if (f != null) act.inBackground {
                            Ui.toast("Capisco «$f»…")
                            val r = Gemini.frase(f)
                            Store.scheda = Voce(nome = r?.nome ?: "", data = r?.data ?: oggi().toString(), imp = r?.imp ?: 0.0,
                                rip = r?.rip ?: "no", cat = r?.cat ?: "altro", note = r?.note ?: "")
                        }
                    }
                }) { Text("🎤 Dimmi", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Totale("Da pagare questo mese", euro(tm), Modifier.weight(1f))
                Totale("Prossimi 30 giorni", euro(t30), Modifier.weight(1f))
            }
        }
        if (!Ui.permessoNotifiche) item {
            Riquadro {
                Text("🔔 Attiva i promemoria", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Piccolo("Ti avviso sul telefono prima che le cose scadano, anche con l'app chiusa.")
                Button({ act.chiediNotifiche() }) { Text("Attiva") }
            }
        }
        if (tutte.size > 4) item {
            OutlinedTextField(cerca, { cerca = it }, Modifier.fillMaxWidth(), placeholder = { Text("🔍 Cerca") }, singleLine = true, shape = RoundedCornerShape(14.dp))
        }
        if (cats.size > 1) item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Chip("Tutte", filtro == "tutte") { Store.d.filtro = "tutte"; Store.salva() } }
                items(cats) { k -> Chip("${CAT[k]!!.first} ${CAT[k]!!.second}", filtro == k) { Store.d.filtro = k; Store.salva() } }
            }
        }
        if (l.isEmpty()) item {
            Riquadro {
                Text(if (tutte.isEmpty()) "Nessuna scadenza" else "Niente da mostrare", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Piccolo(if (tutte.isEmpty()) "Aggiungi affitto, bollette, bollo e abbonamenti: ti avviso io prima che scadano. Puoi anche fotografare la bolletta o dirlo a voce." else "Cambia categoria o ricerca.")
                if (tutte.isEmpty()) Button({ Store.scheda = Voce(data = oggi().toString()) }) { Text("Aggiungi la prima") }
            }
        }
        gruppo("⚠️ Da pagare subito", subito)
        gruppo("Questa settimana", settimana)
        gruppo("Entro un mese", mese)
        gruppo("Più avanti", dopo)

        val p = Store.d.pag.takeLast(10).reversed()
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Titolo("Pagamenti fatti", Modifier.weight(1f))
                if (p.isNotEmpty()) TextButton({ if (Store.annullaUltimo()) Ui.toast("Ultimo pagamento annullato") }) { Text("Annulla l'ultimo") }
            }
        }
        if (p.isEmpty()) item { Piccolo("Quando segni \"Pagato\", lo ritrovi qui.") }
        else item {
            Riquadro {
                val f = DateTimeFormatter.ofPattern("d MMM", ITL)
                p.forEach { x ->
                    Row {
                        Text(Instant.ofEpochMilli(x.ts).atZone(ZoneId.systemDefault()).toLocalDate().format(f), color = Col.mut, modifier = Modifier.width(64.dp), fontSize = 14.sp)
                        Text(x.nome, Modifier.weight(1f), fontSize = 14.sp, maxLines = 1)
                        if (x.imp > 0) Text(euro(x.imp), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.gruppo(t: String, l: List<Voce>) {
    if (l.isEmpty()) return
    item(key = "h$t") {
        val tot = l.sumOf { it.imp }
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
            Text(t, Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (t.startsWith("⚠")) Col.rosso else Col.mut)
            if (tot > 0) Text(euro(tot), fontSize = 14.sp, color = Col.mut, fontWeight = FontWeight.SemiBold)
        }
    }
    items(l, key = { it.id }) { RigaVoce(it) }
}

@Composable
fun Totale(t: String, n: String, mod: Modifier = Modifier) {
    Surface(mod, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Column(Modifier.padding(14.dp)) {
            Text(t, color = Col.mut, fontSize = 13.sp)
            Text(n, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}
