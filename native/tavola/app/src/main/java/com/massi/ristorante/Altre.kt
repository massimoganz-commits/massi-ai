@file:OptIn(ExperimentalMaterial3Api::class)

package com.massi.ristorante

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

/* ---------- Menu ---------- */
@Composable
fun MenuTab() {
    Store.ver.intValue
    val d = Store.d
    if (Ui.mcat !in d.cat) Ui.mcat = d.cat.firstOrNull() ?: ""
    val l = d.menu.filter { it.cat == Ui.mcat }.toList()
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Chips(d.cat.toList(), Ui.mcat, { c -> "$c ${d.menu.count { it.cat == c }}" }, extra = {
            AssistChip(onClick = {
                Ui.scrivi("Nome della nuova categoria", "") { n ->
                    val x = n.trim(); if (x.isNotEmpty() && x !in d.cat) { d.cat.add(x); Ui.mcat = x; Store.salva() }
                }
            }, label = { Text("＋ Categoria") })
        }) { Ui.mcat = it }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (l.isEmpty()) item { Vuoto("Nessun piatto. Tocca «Nuovo piatto» per aggiungerne.") }
            items(l, key = { it.id }) { p ->
                Store.ver.intValue
                Card(onClick = { Ui.piatto = p.copy() }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface)) {
                    Row(Modifier.padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.nome, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(listOfNotNull(DEST[p.dest ?: "cucina"], p.desc?.takeIf { it.isNotBlank() }).joinToString(" · "), fontSize = 12.sp, color = Col.mut)
                        }
                        Text(eur(p.prezzo), fontWeight = FontWeight.Bold)
                        Switch(checked = p.on, onCheckedChange = { p.on = it; Store.salva(); Ui.toast(if (it) "${p.nome} di nuovo disponibile" else "${p.nome}: esaurito") },
                            modifier = Modifier.padding(start = 8.dp).semantics { contentDescription = "Disponibile ${p.nome}" })
                    }
                }
            }
        }
    }
}

@Composable
fun PiattoPagina(p: Piatto) {
    val d = Store.d
    val nuovo = p.id.isEmpty()
    var nome by remember(p) { mutableStateOf(p.nome) }
    var prezzo by remember(p) { mutableStateOf(if (nuovo) "" else p.prezzo.toString().removeSuffix(".0").replace('.', ',')) }
    var cat by remember(p) { mutableStateOf(p.cat.ifBlank { d.cat.firstOrNull() ?: "" }) }
    var dest by remember(p) { mutableStateOf(p.dest ?: "cucina") }
    var on by remember(p) { mutableStateOf(p.on) }
    var desc by remember(p) { mutableStateOf(p.desc ?: "") }
    Pagina(if (nuovo) "Nuovo piatto" else "Modifica piatto", null, { Ui.piatto = null }) {
        item { Campo("Nome", nome) { nome = it } }
        item { Campo("Prezzo €", prezzo, true) { prezzo = it } }
        item { Text("Categoria", color = Col.mut, fontSize = 13.sp) }
        item { Chips(d.cat.toList(), cat) { cat = it } }
        item { Text("Va in", color = Col.mut, fontSize = 13.sp) }
        item { Chips(DEST.keys.toList(), dest, { DEST[it]!! }) { dest = it } }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Disponibile", modifier = Modifier.weight(1f), fontSize = 16.sp, color = MaterialTheme.colorScheme.onBackground)
                Switch(on, { on = it })
            }
        }
        item { Campo("Descrizione / allergeni (es. glutine, latte)", desc) { desc = it } }
        item {
            val b = mutableListOf(Triple<String, Int, () -> Unit>("💾 Salva", 1) {
                if (nome.isBlank()) { Ui.toast("Scrivi il nome del piatto") } else {
                    val x = Piatto(if (nuovo) uid() else p.id, cat, nome.trim(), num(prezzo), dest, desc.trim(), on)
                    val i = d.menu.indexOfFirst { it.id == x.id }
                    if (i >= 0) d.menu[i] = x else d.menu.add(x)
                    Ui.mcat = cat; Store.salva(); Ui.piatto = null; Ui.toast("Piatto salvato")
                }
            })
            if (!nuovo) b.add(Triple("🗑️ Elimina", 3) {
                Ui.chiedi("Eliminare ${p.nome}?") { d.menu.removeAll { it.id == p.id }; Store.salva(); Ui.piatto = null }
            })
            Bottoni(*b.toTypedArray())
        }
    }
}

/* ---------- Prenotazioni ---------- */
@Composable
fun PrenTab(act: MainActivity) {
    Store.ver.intValue
    val d = Store.d
    val giorno = Ui.pdata
    val l = d.pren.filter { it.data == giorno }.sortedBy { it.ora }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tondo("◀", "Giorno prima") { Ui.pdata = LocalDate.parse(giorno).minusDays(1).toString() }
            TextButton(onClick = { act.scegliData(giorno) { Ui.pdata = it } }, modifier = Modifier.weight(1f)) {
                Text(dataBella(giorno).replaceFirstChar { it.uppercase() } + if (giorno == oggi()) " · oggi" else "", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
            Tondo("▶", "Giorno dopo") { Ui.pdata = LocalDate.parse(giorno).plusDays(1).toString() }
        }
        if (giorno != oggi()) TextButton(onClick = { Ui.pdata = oggi() }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Torna a oggi") }
        if (l.isNotEmpty()) Text("${l.size} prenotazioni · ${l.sumOf { it.pers }} persone", color = Col.mut, fontSize = 14.sp)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (l.isEmpty()) item { Vuoto("Nessuna prenotazione per questo giorno.") }
            items(l, key = { it.id }) { p ->
                Store.ver.intValue
                Card(onClick = { Ui.pren = p.copy() }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${p.ora} · ${p.nome} · ${p.pers} pers", fontWeight = FontWeight.Bold)
                            val tv = d.tav.find { it.id == p.tav }
                            Text(listOfNotNull(if (tv != null) "Tavolo ${tv.nome}" else "tavolo da assegnare", p.tel?.takeIf { it.isNotBlank() }, p.note?.takeIf { it.isNotBlank() }).joinToString(" · "),
                                fontSize = 13.sp, color = Col.mut)
                        }
                        if (p.arrivati == true) Pill("Arrivati", Col.ok)
                    }
                }
            }
        }
    }
}

@Composable
fun PrenPagina(p: Pren, act: MainActivity) {
    val d = Store.d
    val nuovo = p.id.isEmpty()
    var nome by remember(p) { mutableStateOf(p.nome) }
    var pers by remember(p) { mutableStateOf(p.pers.toString()) }
    var data by remember(p) { mutableStateOf(p.data.ifBlank { oggi() }) }
    var ora by remember(p) { mutableStateOf(p.ora) }
    var tel by remember(p) { mutableStateOf(p.tel ?: "") }
    var tav by remember(p) { mutableStateOf(p.tav ?: "") }
    var note by remember(p) { mutableStateOf(p.note ?: "") }
    Pagina(if (nuovo) "Nuova prenotazione" else "Prenotazione", null, { Ui.pren = null }) {
        item { Campo("Nome", nome) { nome = it } }
        item { Campo("Persone", pers, true) { pers = it.filter { c -> c.isDigit() } } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bottone("📅 " + dataBella(data), Modifier.weight(1.4f)) { act.scegliData(data) { data = it } }
                Bottone("🕒 $ora", Modifier.weight(1f)) { act.scegliOra(ora) { ora = it } }
            }
        }
        item { Campo("Telefono", tel) { tel = it } }
        item { Text("Tavolo", color = Col.mut, fontSize = 13.sp) }
        item { Chips(listOf("") + d.tav.map { it.id }, tav, { id -> if (id.isEmpty()) "Da assegnare" else d.tav.find { it.id == id }?.let { "${it.nome} · ${it.posti}p" } ?: "?" }) { tav = it } }
        item { Campo("Note (allergie, compleanno, seggiolone…)", note) { note = it } }
        item {
            val b = mutableListOf(Triple<String, Int, () -> Unit>("💾 Salva", 1) {
                if (nome.isBlank()) { Ui.toast("Scrivi il nome") } else {
                    val x = Pren(if (nuovo) uid() else p.id, nome.trim(), maxOf(1, num(pers).toInt()), data, ora, tel.trim(), tav, note.trim(), p.arrivati)
                    val i = d.pren.indexOfFirst { it.id == x.id }
                    if (i >= 0) d.pren[i] = x else d.pren.add(x)
                    Ui.pdata = data; Store.salva(); Ui.pren = null; Ui.toast("Prenotazione salvata")
                }
            })
            if (!nuovo && tel.isNotBlank()) b.add(Triple("💬 Conferma", 0) {
                act.whatsapp(tel.filter { it.isDigit() }, "Ciao $nome, confermiamo la prenotazione da ${d.loc.nome} per $pers persone ${dataBella(data)} alle $ora. A presto!")
            })
            if (!nuovo) b.add(Triple(if (p.arrivati == true) "↩️ Non arrivati" else "✅ Arrivati", 0) {
                d.pren.find { it.id == p.id }?.arrivati = p.arrivati != true; Store.salva(); Ui.pren = null
            })
            if (!nuovo) b.add(Triple("🗑️ Cancella", 3) {
                Ui.chiedi("Cancellare la prenotazione?") { d.pren.removeAll { it.id == p.id }; Store.salva(); Ui.pren = null }
            })
            Bottoni(*b.toTypedArray())
        }
    }
}

/* ---------- Incassi ---------- */
@Composable
fun Cassa() {
    Store.ver.intValue
    val d = Store.d
    val t = oggi()
    val y = LocalDate.now().minusDays(1).toString()
    val w = LocalDate.now().minusDays(6).toString()
    val per = Ui.periodo
    val l = d.storico.filter { s ->
        when (per) { "oggi" -> s.data == t; "ieri" -> s.data == y; "7" -> s.data >= w; "mese" -> s.data.take(7) == t.take(7); else -> s.data.take(4) == t.take(4) }
    }
    val tot = l.sumOf { it.tot }
    val cop = l.sumOf { it.coperti }
    val pay = linkedMapOf<String, Double>(); l.forEach { s -> s.pag.forEach { pay[it.metodo] = (pay[it.metodo] ?: 0.0) + it.imp } }
    val top = linkedMapOf<String, Pair<Int, Double>>()
    l.forEach { s -> s.righe.forEach { r -> val x = top[r.nome] ?: (0 to 0.0); top[r.nome] = (x.first + r.qta) to (x.second + r.qta * r.prezzo) } }
    val tl = top.entries.sortedByDescending { it.value.first }.take(8)
    val mx = tl.firstOrNull()?.value?.first ?: 1
    val nomi = linkedMapOf("oggi" to "Oggi", "ieri" to "Ieri", "7" to "7 giorni", "mese" to "Questo mese", "anno" to "Anno")
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp), contentPadding = PaddingValues(bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Chips(nomi.keys.toList(), per, { nomi[it]!! }) { Ui.periodo = it } }
        item {
            val k = listOf("Incasso" to eur(tot), "Conti" to "${l.size}", "Coperti" to "$cop", "Scontrino medio" to eur(if (l.isNotEmpty()) tot / l.size else 0.0))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                k.chunked(2).forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        r.forEach { (a, b) ->
                            Card(Modifier.weight(1f), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface)) {
                                Column(Modifier.padding(14.dp)) { Text(a, fontSize = 12.sp, color = Col.mut); Text(b, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }
        }
        item {
            Scheda {
                Text("Pagamenti", fontWeight = FontWeight.Bold, fontSize = 16.sp); Spacer(Modifier.height(6.dp))
                if (pay.isEmpty()) Text("Nessun incasso nel periodo.", color = Col.mut, fontSize = 14.sp)
                pay.entries.sortedByDescending { it.value }.forEach { (k, v) -> Riga2(k, eur(v)); Barra(if (tot > 0) (v / tot).toFloat() else 0f); Spacer(Modifier.height(4.dp)) }
            }
        }
        item {
            Scheda {
                Text("Più venduti", fontWeight = FontWeight.Bold, fontSize = 16.sp); Spacer(Modifier.height(6.dp))
                if (tl.isEmpty()) Text("Ancora niente.", color = Col.mut, fontSize = 14.sp)
                tl.forEach { (k, v) -> Riga2(k, "${v.first} · ${eur(v.second)}"); Barra(v.first.toFloat() / mx); Spacer(Modifier.height(4.dp)) }
            }
        }
        if (l.isNotEmpty()) item { Titolo("Conti chiusi") }
        items(l.reversed().take(80), key = { it.id }) { s ->
            Card(onClick = { Ui.storico = s }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.tav, fontWeight = FontWeight.Bold)
                        Text("${dataOra(s.ora)} · ${s.coperti} pers · ${s.pag.joinToString(" + ") { it.metodo }}", fontSize = 13.sp, color = Col.mut)
                    }
                    Text(eur(s.tot), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun StoricoPagina(s: Conto) {
    Pagina(s.tav, null, { Ui.storico = null }) {
        item { Text("${dataOra(s.ora)} · ${s.coperti} persone · al tavolo ${((s.ora - s.aperto) / 60000).coerceAtLeast(0)} min", color = Col.mut, fontSize = 14.sp) }
        item {
            Scheda {
                s.righe.forEach { Riga2("${it.qta} × ${it.nome}", eur(it.qta * it.prezzo)) }
                if (s.sconto > 0) Riga2("Sconto", "−" + eur(s.sconto))
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Riga2("Totale", eur(s.tot), grande = true)
                s.pag.forEach { Riga2(it.metodo, eur(it.imp)) }
            }
        }
        item {
            Bottone("🗑️ Elimina dallo storico", Modifier.fillMaxWidth(), 3) {
                Ui.chiedi("Eliminare questo conto dallo storico?") { Store.d.storico.removeAll { it.id == s.id }; Store.salva(); Ui.storico = null }
            }
        }
    }
}

/* ---------- Impostazioni ---------- */
@Composable
fun Impostazioni(act: MainActivity) {
    Store.ver.intValue
    val d = Store.d
    var nome by remember { mutableStateOf(d.loc.nome ?: "") }
    var ind by remember { mutableStateOf(d.loc.indirizzo ?: "") }
    var cop by remember { mutableStateOf(d.loc.coperto.toString().removeSuffix(".0").replace('.', ',')) }
    var iva by remember { mutableStateOf(d.loc.iva.toInt().toString()) }
    Pagina("Impostazioni", null, { Ui.impostazioni = false }) {
        item { Campo("Nome del locale", nome) { nome = it } }
        item { Campo("Indirizzo (per il preconto)", ind) { ind = it } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Campo("Coperto €", cop, true, Modifier.weight(1f)) { cop = it }
                Campo("IVA %", iva, true, Modifier.weight(1f)) { iva = it }
            }
        }
        item {
            Bottone("💾 Salva", Modifier.fillMaxWidth(), 1) {
                d.loc.nome = nome.trim().ifBlank { "Tavola" }; d.loc.indirizzo = ind.trim(); d.loc.coperto = num(cop); d.loc.iva = num(iva)
                Store.salva(); Ui.toast("Salvato")
            }
        }
        item { Titolo("Tavoli (${d.tav.size})") }
        items(d.tav.toList(), key = { it.id }) { t ->
            Store.ver.intValue
            Scheda {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text("Tavolo ${t.nome}", fontWeight = FontWeight.SemiBold); Text("${t.zona} · ${t.posti} posti", fontSize = 13.sp, color = Col.mut) }
                    Tondo("✏️", "Modifica tavolo ${t.nome}") {
                        Ui.scrivi("Nome o numero del tavolo", t.nome) { n ->
                            Ui.scrivi("Zona (es. Sala, Dehors, Veranda)", t.zona) { z ->
                                Ui.scrivi("Posti", t.posti.toString(), true) { p ->
                                    t.nome = n.trim().ifBlank { t.nome }; t.zona = z.trim().ifBlank { t.zona }; t.posti = num(p).toInt().takeIf { it > 0 } ?: t.posti; Store.salva()
                                }
                            }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Tondo("✕", "Elimina tavolo ${t.nome}") {
                        if (d.ordini[t.id] != null) Ui.toast("Il tavolo è occupato")
                        else Ui.chiedi("Eliminare il tavolo ${t.nome}?") { d.tav.removeAll { it.id == t.id }; Store.salva() }
                    }
                }
            }
        }
        item {
            Bottone("＋ Aggiungi tavolo", Modifier.fillMaxWidth()) {
                Ui.scrivi("Nome o numero del nuovo tavolo", "${d.tav.size + 1}") { n ->
                    if (n.isNotBlank()) Ui.scrivi("Zona", d.tav.lastOrNull()?.zona ?: "Sala") { z ->
                        d.tav.add(Tavolo(uid(), n.trim(), z.trim().ifBlank { "Sala" }, 4)); Store.salva()
                    }
                }
            }
        }
        item { Titolo("Dati") }
        item { Text("I dati restano su questo telefono. Fai un backup per non perderli o per passarli a un altro telefono o tablet (va bene anche col sito Tavola).", color = Col.mut, fontSize = 13.sp) }
        item {
            Bottoni(
                Triple("💾 Salva backup", 0) { act.salvaBackup() },
                Triple("📂 Carica backup", 0) { act.caricaBackup() },
                Triple("📤 Manda backup", 0) { act.mandaBackup() },
                Triple("📊 Incassi per Excel", 0) { act.salvaCsv() },
            )
        }
        item {
            Bottone("♻️ Ricomincia da zero", Modifier.fillMaxWidth(), 3) {
                Ui.chiedi("Cancello tavoli aperti, storico e prenotazioni? Menu e tavoli restano.") {
                    d.ordini.clear(); d.storico.clear(); d.pren.clear(); Store.salva(); Ui.impostazioni = false; Ui.toast("Fatto")
                }
            }
        }
    }
}
