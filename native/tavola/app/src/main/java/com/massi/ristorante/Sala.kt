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
        Chips(zone, Ui.zona) { Ui.zona = it }
        Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("$occ/${d.tav.size} tavoli · $cop coperti", color = Col.mut, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Pallino(Col.occ); Text(" occupato  ", fontSize = 11.sp, color = Col.mut)
            Pallino(Col.conto); Text(" conto  ", fontSize = 11.sp, color = Col.mut)
            Pallino(Col.pren); Text(" prenotato", fontSize = 11.sp, color = Col.mut)
        }
        LazyVerticalGrid(GridCells.Adaptive(100.dp), Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

@Composable
fun Pallino(c: Color) { Box(Modifier.size(9.dp).clip(CircleShape).background(c)) }

@Composable
fun TavoloBox(t: Tavolo, o: Ordine?, p: Pren?) {
    Store.ver.intValue
    val c = when { o?.conto == true -> Col.conto; o != null -> Col.occ; p != null -> Col.pren; else -> null }
    val pronti = o?.righe?.any { it.stato == "pronto" } == true
    val info = when {
        o != null -> "${o.coperti} pers · ${eur(totali(o).tot)}\n${ago(o.aperto)}"
        p != null -> "${p.ora} ${p.nome}"
        else -> "${t.posti} posti"
    }
    Column(
        Modifier.heightIn(min = 96.dp).clip(RoundedCornerShape(16.dp))
            .background(if (c != null) c.copy(alpha = 0.16f) else Col.libero)
            .border(if (c != null) 2.dp else 1.dp, c ?: MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .clickable { Ui.tavolo = t.id }
            .semantics(mergeDescendants = true) { contentDescription = "Tavolo ${t.nome}" }
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.nome, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = c ?: Col.testo, modifier = Modifier.weight(1f))
            if (pronti) Text("🔔", fontSize = 18.sp)
        }
        Text(info, fontSize = 12.sp, color = Col.mut, lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
    val tt = totali(o)
    val piatti = d.menu.filter { if (q.isNotBlank()) it.nome.contains(q.trim(), true) else it.cat == Ui.curCat }
    Pagina(nomeOrdine(o), if (o.asporto == true) (o.ora ?: "") else "${o.coperti} pers", { Ui.tavolo = null }) {
        item { Chips(d.cat, Ui.curCat) { Ui.curCat = it; q = "" } }
        item {
            OutlinedTextField(q, { q = it }, placeholder = { Text("🔎 Cerca piatto…") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
        }
        if (piatti.isEmpty()) item { Vuoto("Nessun piatto.") }
        items(piatti.chunked(2)) { r ->
            Store.ver.intValue
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                r.forEach { p -> PiattoBox(p, o, Modifier.weight(1f)) }
                if (r.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (bozza.isNotEmpty()) {
            item { Titolo("Da mandare (${bozza.sumOf { it.qta }})") }
            items(bozza.toList(), key = { "b" + it.id }) { r -> Store.ver.intValue; RigaOrdine(o, r) }
            item { Bottone("📤 Manda in cucina e al bar", Modifier.fillMaxWidth(), 1) { Store.invia(o); Ui.toast("Comanda inviata 👨‍🍳") } }
        }
        if (inviate.isNotEmpty()) {
            item { Titolo("Già ordinato") }
            items(inviate.toList(), key = { "i" + it.id }) { r -> Store.ver.intValue; RigaOrdine(o, r) }
        }
        item {
            Store.ver.intValue
            val t2 = totali(o)
            Scheda {
                Riga2("Piatti", eur(t2.sub))
                if (t2.cop > 0) Riga2("Coperto ${o.coperti} × ${eur(d.loc.coperto)}", eur(t2.cop))
                if (t2.sconto > 0) Riga2("Sconto", "−" + eur(t2.sconto))
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Riga2("Totale", eur(t2.tot), grande = true)
            }
        }
        item {
            val b = mutableListOf(Triple<String, Int, () -> Unit>("💶 Conto", 2) { apriConto(tid) })
            if (o.asporto != true) {
                b.add(Triple("👥 Persone", 0) {
                    Ui.scrivi("Numero di persone", o.coperti.toString(), true) { s -> val n = num(s).toInt(); if (n > 0) { o.coperti = n; Store.salva() } }
                })
                b.add(Triple("🔀 Sposta", 0) {
                    if (d.tav.none { d.ordini[it.id] == null }) Ui.toast("Nessun tavolo libero") else Ui.sposta = tid
                })
            }
            b.add(Triple("🗑️ Annulla", 3) {
                Ui.chiedi("Annullare il tavolo e cancellare l'ordine?") { d.ordini.remove(tid); Store.salva(); Ui.tavolo = null }
            })
            Bottoni(*b.toTypedArray())
        }
        item { if (tt.tot == 0.0 && o.righe.isEmpty()) Text("Tocca i piatti qui sopra per aggiungerli all'ordine.", color = Col.mut, fontSize = 13.sp) }
    }
}

fun apriConto(tid: String) {
    val o = Store.d.ordini[tid] ?: return
    if (o.righe.isEmpty()) { Ui.toast("Il conto è vuoto"); return }
    val vai = { o.conto = true; Store.salva(); Ui.conto = tid }
    if (o.righe.any { it.stato == "bozza" }) Ui.chiedi("Ci sono piatti non ancora mandati in cucina. Li metto comunque nel conto?") { vai() } else vai()
}

@Composable
fun PiattoBox(p: Piatto, o: Ordine, modifier: Modifier) {
    Store.ver.intValue
    val n = o.righe.filter { it.piatto == p.id && it.stato == "bozza" }.sumOf { it.qta }
    Box(modifier.heightIn(min = 70.dp).clip(RoundedCornerShape(14.dp))
        .background(if (n > 0) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer)
        .border(1.dp, if (n > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
        .clickable { Store.aggiungi(o, p) }.padding(10.dp)) {
        Column {
            Text(p.nome, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                color = if (p.on) MaterialTheme.colorScheme.onSurface else Col.mut)
            Text(if (p.on) eur(p.prezzo) else "Esaurito", fontSize = 13.sp, color = if (p.on) Col.mut else MaterialTheme.colorScheme.error)
        }
        if (n > 0) Text("$n", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            modifier = Modifier.align(Alignment.TopEnd).clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(horizontal = 7.dp, vertical = 1.dp))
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
    var mode by remember(tid) { mutableStateOf("intero") }
    var parti by remember(tid) { mutableIntStateOf(if (o.asporto == true) 2 else maxOf(2, o.coperti)) }
    val sel = remember(tid) { mutableStateMapOf<String, Int>() }
    var sc by remember(tid) { mutableStateOf(if (o.sconto > 0) o.sconto.toString().removeSuffix(".0") else "") }
    val tt = totali(o)
    val resta = tt.tot - (o.pagato ?: 0.0)
    Pagina("Conto · " + nomeOrdine(o).removePrefix("🥡 "), null, { Ui.conto = null }) {
        item {
            Scheda {
                o.righe.forEach { Riga2("${it.qta} × ${it.nome}", eur(it.prezzo * it.qta)) }
                if (tt.cop > 0) Riga2("Coperto ${o.coperti} × ${eur(d.loc.coperto)}", eur(tt.cop))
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
        item {
            Scheda {
                Riga2("Totale", eur(tt.tot), grande = true)
                if ((o.pagato ?: 0.0) > 0) { Riga2("Già pagato", eur(o.pagato!!)); Riga2("Resta", eur(resta), forte = true) }
                Text("di cui IVA ${d.loc.iva.toInt()}%: ${eur(tt.tot - tt.tot / (1 + d.loc.iva / 100))}", fontSize = 13.sp, color = Col.mut)
            }
        }
        item {
            Chips(listOf("intero", "romana", "piatti"), mode, { mapOf("intero" to "Conto unico", "romana" to "Alla romana", "piatti" to "Per piatti")[it]!! }) { mode = it }
        }
        if (mode == "romana") {
            item {
                Chips((2..10).map { "$it" }, "$parti", { "$it persone" }) { parti = it.toInt() }
            }
            item {
                val q = tt.tot / parti
                val arr = ceil(q * 2) / 2
                Scheda {
                    Riga2("$parti ×", eur(q), grande = true)
                    Text("Arrotondato: ${eur(arr)} a testa (avanzo ${eur(arr * parti - tt.tot)})", fontSize = 13.sp, color = Col.mut)
                }
            }
        }
        if (mode == "piatti") {
            item { Text("Scegli cosa paga questa persona", color = Col.mut, fontSize = 14.sp) }
            items(o.righe.toList(), key = { "s" + it.id }) { r ->
                Selettore(r.nome, "${eur(r.prezzo)} · ordinati ${r.qta}", sel[r.id] ?: 0, r.qta) { sel[r.id] = it }
            }
            if (o.asporto != true) item { Selettore("Coperto", eur(d.loc.coperto), sel["cop"] ?: 0, o.coperti) { sel["cop"] = it } }
            item {
                val s = o.righe.sumOf { (sel[it.id] ?: 0) * it.prezzo } + (if (o.asporto == true) 0.0 else d.loc.coperto * (sel["cop"] ?: 0))
                Scheda { Riga2("Paga", eur(s), grande = true) }
                Spacer(Modifier.height(8.dp))
                Bottone("✅ Incassa questa parte", Modifier.fillMaxWidth(), 1) {
                    if (s <= 0) { Ui.toast("Scegli almeno un piatto"); return@Bottone }
                    Ui.scegli("Come paga ${eur(s)}?", METODI.map { it.first }) { m ->
                        o.pagato = (o.pagato ?: 0.0) + s
                        if (o.parziali == null) o.parziali = mutableListOf()
                        o.parziali!!.add(Parz(s, m)); sel.clear(); Store.salva(); Ui.toast("Incassati ${eur(s)}")
                        if ((o.pagato ?: 0.0) >= totali(o).tot - 0.005) Store.chiudi(tid, null)
                    }
                }
            }
        }
        item { Titolo(if ((o.pagato ?: 0.0) > 0) "Pagamento del resto (${eur(resta)})" else "Pagamento") }
        item {
            Bottoni(*METODI.map { (m, ic) -> Triple<String, Int, () -> Unit>("$ic ${if (m == "Carta") "Carta / POS" else if (m == "Buono") "Buono pasto" else m}", 2) { Store.chiudi(tid, m) } }.toTypedArray())
        }
        item {
            Bottoni(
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
        }
        item { Text("Il preconto non è uno scontrino fiscale: lo scontrino va emesso con il registratore telematico.", fontSize = 12.sp, color = Col.mut) }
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
