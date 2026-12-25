@file:OptIn(ExperimentalMaterial3Api::class)

package com.massi.ristorante

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil

/* ---------- Sala ---------- */
@Composable
fun Sala() {
    Store.ver.intValue; Ui.tick
    val d = Store.d
    val zone = listOf("Tutte") + d.tav.map { it.zona }.distinct()
    if (Ui.zona !in zone) Ui.zona = "Tutte"
    val occ = d.tav.count { d.ordini[it.id] != null }
    val cop = d.ordini.values.filter { it.asporto != true }.sumOf { it.coperti }
    val prenOggi = d.pren.filter { it.data == oggi() && it.arrivati != true && !it.tav.isNullOrBlank() }
    val asp = d.ordini.values.count { it.asporto == true }
    val lista = d.tav.filter { Ui.zona == "Tutte" || it.zona == Ui.zona }.toList()
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
            Column(Modifier.weight(1f)) {
                Text("$occ occupati su ${d.tav.size}", color = Col.mut, fontSize = 15.sp)
                if (cop > 0) Text("$cop persone a tavola", color = Col.mut, fontSize = 13.sp)
            }
            Button(onClick = { aggiungiTavoliDialogo() }, shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White)) {
                Text("+ Tavolo", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (zone.size > 2) Chips(zone, Ui.zona) { Ui.zona = it }
        LazyVerticalGrid(GridCells.Fixed(3), Modifier.weight(1f),
            contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Bottone("🥡 Asporto / delivery" + (if (asp > 0) " ($asp)" else ""), Modifier.fillMaxWidth()) { Ui.asporto = true }
            }
            items(lista, key = { it.id }) { t ->
                Store.ver.intValue; Ui.tick
                TavoloBox(t, Store.d.ordini[t.id], prenOggi.find { it.tav == t.id })
            }
        }
    }
}

fun aggiungiTavoliDialogo() {
    val d = Store.d
    Ui.scrivi("Quanti tavoli aggiungo?", "1", true) { s ->
        val n = num(s).toInt()
        if (n < 1) return@scrivi
        val zone = (d.tav.map { it.zona }.distinct().ifEmpty { listOf("Sala") }) + "➕ Nuova zona"
        val dopo: (String) -> Unit = { z ->
            Ui.scrivi("Posti per tavolo", "4", true) { p ->
                Store.aggiungiTavoli(n, z, num(p).toInt().takeIf { it > 0 } ?: 4)
                Ui.toast(if (n == 1) "Tavolo aggiunto" else "Aggiunti $n tavoli")
            }
        }
        if (zone.size == 2) dopo(zone[0]) else Ui.scegli("In quale zona?", zone) { z ->
            if (z.startsWith("➕")) Ui.scrivi("Nome della zona (es. Veranda)", "") { nz -> if (nz.isNotBlank()) dopo(nz.trim()) } else dopo(z)
        }
    }
}

@Composable
fun Pallino(c: Color) { Box(Modifier.size(9.dp).clip(CircleShape).background(c)) }

@Composable
fun TavoloBox(t: Tavolo, o: Ordine?, p: Pren?) {
    Store.ver.intValue
    val c = when { o?.conto == true -> Col.conto; o != null -> Col.occ; p != null -> Col.pren; else -> Col.ok }
    val stato = when { o?.conto == true -> "Conto"; o != null -> "Occupato"; p != null -> "Prenotato"; else -> "Libero" }
    val pronti = o?.righe?.any { it.stato == "pronto" } == true
    Column(
        Modifier.heightIn(min = 118.dp).clip(RoundedCornerShape(18.dp))
            .background(if (o != null) c.copy(alpha = 0.10f) else Col.libero)
            .border(2.dp, c.copy(alpha = if (o != null) 1f else 0.8f), RoundedCornerShape(18.dp))
            .clickable { Ui.tavolo = t.id }
            .semantics(mergeDescendants = true) { contentDescription = "Tavolo ${t.nome}" }
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.nome, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Col.testo, maxLines = 1)
            if (pronti) Text(" 🔔", fontSize = 16.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text(stato, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(c).padding(horizontal = 10.dp, vertical = 3.dp))
        Spacer(Modifier.height(4.dp))
        when {
            o != null -> {
                Text("${o.coperti} pers · ${o.righe.sumOf { it.qta }} piatti", fontSize = 12.sp, color = Col.mut, maxLines = 1)
                Text(eur(totali(o).tot), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = c)
            }
            p != null -> Text("${p.ora} ${p.nome}", fontSize = 12.sp, color = Col.mut, maxLines = 1, overflow = TextOverflow.Ellipsis)
            else -> Text("${t.posti} posti", fontSize = 12.sp, color = Col.mut)
        }
    }
}

/* ---------- Tavolo ---------- */
@Composable
fun TavoloPagina(tid: String) {
    Store.ver.intValue
    val d = Store.d
    val t = d.tav.find { it.id == tid }
    val o = d.ordini[tid]
    if (o == null) {
        if (t == null) { LaunchedEffect(tid) { Ui.tavolo = null }; return }
        ApriTavolo(t); return
    }
    if (Ui.curCat !in d.cat) Ui.curCat = d.cat.firstOrNull() ?: ""
    var q by remember(tid) { mutableStateOf("") }
    val bozza = o.righe.filter { it.stato == "bozza" }
    val inviate = o.righe.filter { it.stato != "bozza" }
    val piatti = d.menu.filter { if (q.isNotBlank()) it.nome.contains(q.trim(), true) else it.cat == Ui.curCat }
    val cambiaPersone = { Ui.scrivi("Numero di persone", o.coperti.toString(), true) { s -> val n = num(s).toInt(); if (n > 0) { o.coperti = n; Store.salva() } } }
    Pagina(nomeOrdine(o), if (o.asporto == true) (o.ora ?: "") else "${o.coperti} " + (if (o.coperti == 1) "persona" else "persone"), { Ui.tavolo = null },
        onExtra = if (o.asporto == true) null else cambiaPersone,
        bottom = {
            Store.ver.intValue
            val tt = totali(o)
            Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        val n = o.righe.sumOf { it.qta }
                        Text("$n " + (if (n == 1) "piatto" else "piatti"), color = Col.mut, fontSize = 14.sp)
                        Text(eur(tt.tot), fontSize = 26.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Button(onClick = { apriConto(tid) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.height(54.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = Color.White)) {
                        Text("Conto", fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp))
                    }
                }
            }
        }) {
        item { Chips(d.cat, Ui.curCat, { "${emojiCat(it)} $it" }) { Ui.curCat = it; q = "" } }
        item {
            OutlinedTextField(q, { q = it }, placeholder = { Text("🔎 Cerca piatto…") }, singleLine = true, shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Cerca piatto" })
        }
        if (piatti.isEmpty()) item { Vuoto("Nessun piatto.") }
        items(piatti.toList(), key = { "p" + it.id }) { p -> Store.ver.intValue; PiattoRiga(p, o) }
        if (bozza.isNotEmpty()) {
            item { Bottone("📤 Manda in cucina e al bar (${bozza.sumOf { it.qta }})", Modifier.fillMaxWidth().padding(top = 8.dp), 1) { Store.invia(o); Ui.toast("Comanda inviata 👨‍🍳") } }
        }
        if (inviate.isNotEmpty()) {
            item { Titolo("Già ordinato") }
            items(inviate.toList(), key = { "i" + it.id }) { r -> Store.ver.intValue; RigaOrdine(o, r) }
        }
        if (o.righe.isNotEmpty()) item {
            Store.ver.intValue
            val t2 = totali(o)
            Scheda {
                Text("Per portata", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(4.dp))
                perPortata(o.righe.map { r -> (d.menu.find { it.id == r.piatto }?.cat ?: "Altro") to r.prezzo * r.qta })
                    .forEach { (c, v) -> Riga2("${emojiCat(c)} $c", eur(v)) }
                if (t2.cop > 0) Riga2("Coperto ${o.coperti} × ${eur(d.loc.coperto)}", eur(t2.cop))
                if (t2.sconto > 0) Riga2("Sconto", "−" + eur(t2.sconto))
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Riga2("Totale", eur(t2.tot), grande = true)
            }
        }
        item {
            val b = mutableListOf<Triple<String, Int, () -> Unit>>()
            if (o.asporto != true) {
                b.add(Triple("👥 Persone", 0) { cambiaPersone() })
                b.add(Triple("🔀 Sposta", 0) {
                    if (d.tav.none { d.ordini[it.id] == null }) Ui.toast("Nessun tavolo libero") else Ui.sposta = tid
                })
            }
            b.add(Triple("🗑️ Annulla", 3) {
                Ui.chiedi("Annullare il tavolo e cancellare l'ordine?") { d.ordini.remove(tid); Store.salva(); Ui.tavolo = null }
            })
            Bottoni(*b.toTypedArray())
        }
    }
}

fun apriConto(tid: String) {
    val o = Store.d.ordini[tid] ?: return
    if (o.righe.isEmpty()) { Ui.toast("Il conto è vuoto"); return }
    val vai = { o.conto = true; Store.salva(); Ui.conto = tid }
    if (o.righe.any { it.stato == "bozza" }) Ui.chiedi("Ci sono piatti non ancora mandati in cucina. Li metto comunque nel conto?") { vai() } else vai()
}

/* riga del menu come in "Ordine Trattoria": nome, prezzo e + verde; se già scelto − 1 + e nota */
@Composable
fun PiattoRiga(p: Piatto, o: Ordine) {
    Store.ver.intValue
    val r = o.righe.find { it.piatto == p.id && it.stato == "bozza" }
    val n = o.righe.filter { it.piatto == p.id && it.stato == "bozza" }.sumOf { it.qta }
    Column {
        Row(Modifier.fillMaxWidth().clickable { Store.aggiungi(o, p) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.nome, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, color = if (p.on) MaterialTheme.colorScheme.onSurface else Col.mut)
                Text(if (p.on) eur(p.prezzo) else "Esaurito", fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    color = if (p.on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                if (!r?.note.isNullOrBlank()) Text("📝 ${r!!.note}", fontSize = 13.sp, color = Col.conto)
            }
            if (n > 0 && r != null) {
                TondoC("−", "Meno ${p.nome}", Col.occ) { r.qta--; if (r.qta <= 0) o.righe.remove(r); Store.salva() }
                Text("$n", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(horizontal = 10.dp))
                TondoC("+", "Più ${p.nome}", Col.ok) { Store.aggiungi(o, p) }
                Spacer(Modifier.width(6.dp))
                Tondo("📝", "Nota") { Ui.scrivi("Nota per la cucina (es. senza cipolla, ben cotta)", r.note ?: "") { r.note = it.trim(); Store.salva() } }
            } else TondoC("+", "Aggiungi ${p.nome}", Col.ok) { Store.aggiungi(o, p) }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    }
}

@Composable
fun TondoC(t: String, desc: String, c: Color, on: () -> Unit) {
    Box(Modifier.size(42.dp).clip(CircleShape).background(c).clickable { on() }
        .semantics { contentDescription = desc }, contentAlignment = Alignment.Center) {
        Text(t, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

@Composable
fun RigaOrdine(o: Ordine, r: Riga) {
    Store.ver.intValue
    Scheda {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(r.nome, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(eur(r.prezzo) + (if (!r.note.isNullOrBlank()) " · ${r.note}" else ""), fontSize = 13.sp, color = Col.mut)
                when (r.stato) {
                    "nuovo" -> Pill("In attesa", Col.pren)
                    "cottura" -> Pill("In preparazione", Col.conto)
                    "pronto" -> Pill("Pronto", Col.ok)
                    "servito" -> Pill("Servito", Col.mut)
                }
            }
            if (r.stato == "bozza") {
                Tondo("✎", "Nota") { Ui.scrivi("Nota per la cucina (es. senza cipolla, ben cotta)", r.note ?: "") { r.note = it.trim(); Store.salva() } }
                Tondo("−", "Meno") { r.qta--; if (r.qta <= 0) o.righe.remove(r); Store.salva() }
                Text("${r.qta}", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(horizontal = 6.dp))
                Tondo("+", "Più") { r.qta++; Store.salva() }
            } else {
                Text("×${r.qta}", fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.padding(horizontal = 8.dp))
                Tondo("✕", "Togli ${r.nome}") { Ui.chiedi("Togliere \"${r.nome}\" dal conto?") { o.righe.remove(r); Store.salva() } }
            }
        }
    }
}

@Composable
fun Tondo(t: String, desc: String, on: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest).clickable { on() }
        .semantics { contentDescription = desc }, contentAlignment = Alignment.Center) {
        Text(t, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun ApriTavolo(t: Tavolo) {
    Store.ver.intValue   // se cambiano i dati si ridisegna subito (25/12: restavano le scritte di prima)
    val p = Store.d.pren.find { it.data == oggi() && it.tav == t.id && it.arrivati != true }
    var n by remember(t.id) { mutableStateOf((p?.pers ?: t.posti).toString()) }
    Pagina("Tavolo ${t.nome}", t.zona, { Ui.tavolo = null }) {
        if (p != null) item { Scheda { Text("📅 Prenotato: ${p.nome} alle ${p.ora} · ${p.pers} persone", fontSize = 15.sp) } }
        item { Text("Quante persone si siedono?", fontSize = 17.sp, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 8.dp)) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..8).chunked(4).forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        r.forEach { x ->
                            val on = n == x.toString()
                            Box(Modifier.weight(1f).height(58.dp).clip(RoundedCornerShape(14.dp))
                                .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                .clickable { n = x.toString() }.semantics { contentDescription = "$x persone" }, contentAlignment = Alignment.Center) {
                                Text("$x", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        }
        item { Campo("Oppure scrivi il numero", n, true) { n = it.filter { c -> c.isDigit() } } }
        item { Bottone("🍽️ Apri tavolo", Modifier.fillMaxWidth(), 1) { Store.apri(t.id, num(n).toInt()) } }
    }
}

@Composable
fun SpostaPagina(tid: String) {
    Store.ver.intValue
    val d = Store.d
    val o = d.ordini[tid]
    if (o == null) { LaunchedEffect(tid) { Ui.sposta = null }; return }
    val liberi = d.tav.filter { d.ordini[it.id] == null }
    Pagina("Sposta su quale tavolo?", null, { Ui.sposta = null }) {
        items(liberi.chunked(3)) { r ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                r.forEach { x ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Col.libero)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .clickable {
                            d.ordini.remove(tid); o.tav = x.id; d.ordini[x.id] = o; Store.salva()
                            Ui.sposta = null; Ui.tavolo = x.id; Ui.toast("Spostato al tavolo ${x.nome}")
                        }.semantics(mergeDescendants = true) { contentDescription = "Sposta al tavolo ${x.nome}" }.padding(12.dp)) {
                        Text(x.nome, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Col.testo)
                        Text(x.zona, fontSize = 12.sp, color = Col.mut)
                    }
                }
                repeat(3 - r.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/* ---------- Asporto ---------- */
@Composable
fun AsportoPagina(act: MainActivity) {
    Store.ver.intValue
    val l = Store.d.ordini.values.filter { it.asporto == true }.toList()
    var nome by remember { mutableStateOf("") }
    var ora by remember { mutableStateOf("") }
    var tel by remember { mutableStateOf("") }
    Pagina("Asporto e delivery", null, { Ui.asporto = false }) {
        if (l.isEmpty()) item { Text("Nessun ordine da asporto aperto.", color = Col.mut, modifier = Modifier.padding(vertical = 8.dp)) }
        items(l, key = { it.tav }) { o ->
            Store.ver.intValue
            Card(onClick = { Ui.tavolo = o.tav }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("🥡 ${o.nome ?: "Cliente"}", fontWeight = FontWeight.Bold)
                        Text("${o.ora ?: ""} ${o.tel ?: ""} · ${o.righe.size} righe", fontSize = 13.sp, color = Col.mut)
                    }
                    Text(eur(totali(o).tot), fontWeight = FontWeight.Bold)
                }
            }
        }
        item { Titolo("Nuovo ordine") }
        item { Campo("Nome", nome) { nome = it } }
        item { Bottone(if (ora.isBlank()) "🕒 Ora del ritiro" else "🕒 Ritiro alle $ora", Modifier.fillMaxWidth()) { act.scegliOra(ora.ifBlank { "20:00" }) { ora = it } } }
        item { Campo("Telefono / indirizzo", tel) { tel = it } }
        item {
            Bottone("Apri ordine", Modifier.fillMaxWidth(), 1) {
                if (nome.isBlank()) { Ui.toast("Scrivi il nome del cliente"); return@Bottone }
                val id = "asp-" + uid()
                Store.d.ordini[id] = Ordine(uid(), id, 0, System.currentTimeMillis(), asporto = true, nome = nome.trim(), ora = ora, tel = tel.trim())
                Store.salva(); nome = ""; ora = ""; tel = ""
                Ui.tavolo = id
            }
        }
    }
}

/* ---------- Conto ---------- */
@Composable
fun ContoPagina(tid: String, act: MainActivity) {
    Store.ver.intValue
    val d = Store.d
    val o = d.ordini[tid]
    if (o == null) { LaunchedEffect(tid) { Ui.conto = null }; return }
    var mode by remember(tid) { mutableStateOf(if (o.assegna.isNullOrEmpty()) "intero" else "persona") }
    var parti by remember(tid) { mutableIntStateOf(if (o.asporto == true) 2 else maxOf(2, o.coperti)) }
    var sc by remember(tid) { mutableStateOf(if (o.sconto > 0) o.sconto.toString().removeSuffix(".0") else "") }
    val tt = totali(o)
    val resta = tt.tot - (o.pagato ?: 0.0)
    val rt = !d.loc.rtIp.isNullOrBlank()
    Pagina("Conto · " + nomeOrdine(o).removePrefix("🥡 "), null, { Ui.conto = null }) {
        item {
            Scheda {
                o.righe.forEach { r ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(r.nome, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                            Text("${eur(r.prezzo)} × ${r.qta}", fontSize = 13.sp, color = Col.mut)
                        }
                        Text(eur(r.prezzo * r.qta), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Riga2("Subtotale", eur(tt.sub))
                if (tt.cop > 0) Riga2("Coperto (${o.coperti} × ${eur(d.loc.coperto)})", eur(tt.cop))
                if (tt.sconto > 0) Riga2("Sconto", "−" + eur(tt.sconto))
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Totale", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                    Text(eur(tt.tot), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                if ((o.pagato ?: 0.0) > 0) { Riga2("Già pagato", eur(o.pagato!!)); Riga2("Resta", eur(resta), forte = true) }
                Text("di cui IVA ${d.loc.iva.toInt()}%: ${eur(tt.tot - tt.tot / (1 + d.loc.iva / 100))}", fontSize = 13.sp, color = Col.mut)
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Campo("Sconto", sc, true, Modifier.weight(1f)) { sc = it; o.sconto = num(it); Store.salva() }
                listOf("€", "%").forEach { x ->
                    FilterChip(selected = (o.scontoTipo ?: "€") == x, onClick = { o.scontoTipo = x; Store.salva() }, label = { Text(x, fontSize = 16.sp) })
                }
            }
        }
        item { Titolo("Dividi il conto") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("intero" to "Unico", "romana" to "Parti uguali", "persona" to "Per persona").forEach { (k, t) ->
                    val on = mode == k
                    Box(Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        .clickable { mode = k }.semantics { contentDescription = t }, contentAlignment = Alignment.Center) {
                        Text(t, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        if (mode == "romana") {
            item { Chips((2..20).map { "$it" }, "$parti", { "$it persone" }) { parti = it.toInt() } }
            item {
                val q = tt.tot / parti
                val arr = ceil(q * 2) / 2
                Scheda {
                    Text("$parti persone", color = Col.mut, fontSize = 14.sp)
                    Text("${eur(q)} a persona", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text("Arrotondato: ${eur(arr)} a testa (avanzo ${eur(arr * parti - tt.tot)})", fontSize = 13.sp, color = Col.mut)
                }
            }
        }
        if (mode == "persona") {
            val n = persone(o)
            val pagati = o.pagatiP ?: mutableListOf()
            item { Text("Tocca P1, P2… sotto ogni piatto per dire chi lo paga. Quello che non assegni si divide tra tutti; il coperto lo paga ognuno.", color = Col.mut, fontSize = 13.sp) }
            o.righe.forEach { r ->
                for (k in 0 until r.qta) {
                    val key = "${r.id}:$k"
                    item(key = "u$key") {
                        Store.ver.intValue
                        val cur = o.assegna?.get(key) ?: 0
                        Scheda {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(r.nome + if (r.qta > 1) " (${k + 1})" else "", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                                Text(eur(r.prezzo), color = Col.mut)
                            }
                            Spacer(Modifier.height(6.dp))
                            Chips((1..n).map { "$it" }, "$cur", { "P$it" }) { v ->
                                val p = v.toInt()
                                if (p in pagati) { Ui.toast("P$p ha già pagato"); return@Chips }
                                if (o.assegna == null) o.assegna = mutableMapOf()
                                if (cur == p) o.assegna!!.remove(key) else o.assegna!![key] = p
                                Store.salva()
                            }
                        }
                    }
                }
            }
            item {
                Store.ver.intValue
                val qq = quote(o)
                val nonPagati = (1..n).filter { it !in pagati }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..n).forEach { p ->
                        val ultimo = nonPagati.size == 1 && nonPagati[0] == p
                        val imp = if (ultimo) resta else qq[p - 1]
                        Scheda {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Persona $p", fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                                if (p in pagati) Pill("Pagato ✓", Col.ok)
                                else Text(eur(imp), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            val mie = o.righe.flatMap { r -> (0 until r.qta).filter { o.assegna?.get("${r.id}:$it") == p }.map { r.nome } }
                            if (mie.isNotEmpty()) Text(mie.groupingBy { it }.eachCount().entries.joinToString(", ") { (k, v) -> if (v > 1) "$v × $k" else k }, fontSize = 13.sp, color = Col.mut)
                            if (p !in pagati) {
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Contanti" to "💶 Contanti", "Carta / POS" to "💳 Carta").forEach { (m, t) ->
                                        Bottone(t, Modifier.weight(1f), 2) {
                                            o.pagato = (o.pagato ?: 0.0) + imp
                                            if (o.parziali == null) o.parziali = mutableListOf()
                                            o.parziali!!.add(Parz(imp, m))
                                            if (o.pagatiP == null) o.pagatiP = mutableListOf()
                                            o.pagatiP!!.add(p); Store.salva()
                                            if (d.loc.rtAuto == true && rt) Rt.scontrino(o, m, imp, "QUOTA PERSONA $p")
                                            Ui.toast("Persona $p: incassati ${eur(imp)}")
                                            if (o.pagatiP!!.size >= n || (o.pagato ?: 0.0) >= totali(o).tot - 0.005) Store.chiudi(tid, null)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (mode != "persona") {
            item { Titolo(if ((o.pagato ?: 0.0) > 0) "Incassa il resto (${eur(resta)})" else "Incassa e chiudi il tavolo") }
            item {
                Bottoni(*METODI.map { (m, ic) -> Triple<String, Int, () -> Unit>("$ic $m", 2) { Store.chiudi(tid, m) } }.toTypedArray())
            }
        }
        item {
            val b = mutableListOf<Triple<String, Int, () -> Unit>>(
                Triple("🧮 Calcola resto", 0) {
                    Ui.scrivi("Il cliente dà (€)", (ceil(resta / 5) * 5).toInt().toString(), true) { v -> Ui.toast("Resto: " + eur(num(v) - resta)) }
                },
                Triple("🖨️ Preconto", 0) { act.stampa(Store.htmlPreconto(o)) },
                Triple("💬 WhatsApp", 0) {
                    val tel = (o.tel ?: "").filter { it.isDigit() || it == '+' }
                    act.whatsapp(if (o.asporto == true && tel.length >= 8) tel.filter { it.isDigit() } else "", Store.testoConto(o, if (mode == "romana") parti else null))
                },
                Triple("📤 Condividi", 0) { act.condividi(Store.testoConto(o, if (mode == "romana") parti else null)) },
            )
            if (rt && d.loc.rtAuto != true) b.add(Triple("🧾 Scontrino alla cassa", 0) {
                Ui.scegli("Pagato come?", METODI.map { it.first }) { m -> Rt.scontrino(o, m, null) }
            })
            Bottoni(*b.toTypedArray())
        }
        item {
            Text(if (rt) "Cassa collegata: ${d.loc.rtIp}" + (if (d.loc.rtAuto == true) " · lo scontrino parte da solo quando incassi" else "")
                 else "Il preconto non è uno scontrino fiscale. Per stampare lo scontrino vero collega la cassa in ⚙️ Impostazioni.", fontSize = 12.sp, color = Col.mut)
        }
    }
}

@Composable
fun Selettore(nome: String, sotto: String, v: Int, max: Int, on: (Int) -> Unit) {
    Scheda {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(nome, fontWeight = FontWeight.SemiBold); Text(sotto, fontSize = 13.sp, color = Col.mut) }
            Tondo("−", "Meno $nome") { on((v - 1).coerceAtLeast(0)) }
            Text("$v", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(horizontal = 8.dp))
            Tondo("+", "Più $nome") { on((v + 1).coerceAtMost(max)) }
        }
    }
}

/* ---------- Cucina ---------- */
@Composable
fun Cucina(act: MainActivity) {
    Store.ver.intValue; Ui.tick
    val d = Store.d
    val kf = Ui.kf
    val gruppi = d.ordini.values.map { o -> o to o.righe.filter { it.stato in listOf("nuovo", "cottura", "pronto") && (kf == "tutti" || it.dest == kf) } }
        .filter { it.second.isNotEmpty() }.sortedBy { g -> g.second.minOf { it.t ?: 0L } }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Chips(listOf("tutti", "cucina", "pizzeria", "bar"), kf, { if (it == "tutti") "Tutto" else DEST[it]!! }) { Ui.kf = it }
        if (gruppi.isNotEmpty()) Text("${gruppi.size} comande", color = Col.mut, fontSize = 14.sp, modifier = Modifier.padding(vertical = 4.dp))
        androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (gruppi.isEmpty()) item { Vuoto("Nessuna comanda da preparare 👌") }
            items(gruppi, key = { it.first.tav }) { (o, r) ->
                Store.ver.intValue; Ui.tick
                Comanda(o, r, act)
            }
        }
    }
}

@Composable
fun Comanda(o: Ordine, r: List<Riga>, act: MainActivity) {
    val c = when { r.any { it.stato == "nuovo" } -> Col.pren; r.any { it.stato == "cottura" } -> Col.conto; else -> Col.ok }
    val t0 = r.minOf { it.t ?: System.currentTimeMillis() }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer)
        .border(2.dp, c, RoundedCornerShape(16.dp)).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(nomeOrdine(o), fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
            Text("${hm(t0)} · ${ago(t0)}", fontSize = 13.sp, color = Col.mut)
        }
        Spacer(Modifier.height(6.dp))
        r.forEach { x ->
            Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${x.qta} × ", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                Column(Modifier.weight(1f)) {
                    Text(x.nome, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                    if (!x.note.isNullOrBlank()) Text("— ${x.note}", fontSize = 13.sp, color = Col.occ)
                }
                when (x.stato) { "nuovo" -> Pill("nuovo", Col.pren); "cottura" -> Pill("in preparazione", Col.conto); else -> Pill("pronto", Col.ok) }
            }
        }
        Spacer(Modifier.height(8.dp))
        val b = mutableListOf<Triple<String, Int, () -> Unit>>()
        if (r.any { it.stato == "nuovo" }) b.add(Triple("🔥 In preparazione", 0) { passa(o, "cottura", act) })
        if (r.any { it.stato != "pronto" }) b.add(Triple("✅ Pronto", 2) { passa(o, "pronto", act) })
        if (r.any { it.stato == "pronto" }) b.add(Triple("🍽️ Servito", 0) { passa(o, "servito", act) })
        Bottoni(*b.toTypedArray())
    }
}

fun passa(o: Ordine, to: String, act: MainActivity) {
    val from = mapOf("cottura" to listOf("nuovo"), "pronto" to listOf("nuovo", "cottura"), "servito" to listOf("pronto"))[to]!!
    o.righe.forEach { if (it.stato in from && (Ui.kf == "tutti" || it.dest == Ui.kf)) it.stato = to }
    Store.salva()
    if (to == "pronto") { Ui.toast("🔔 " + (if (o.asporto == true) "Asporto pronto" else nomeOrdine(o) + " pronto")); act.vibra() }
}
