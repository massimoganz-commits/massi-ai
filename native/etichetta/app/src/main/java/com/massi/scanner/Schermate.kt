package com.massi.scanner

import android.app.DatePickerDialog
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.net.URLEncoder
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
private val DATA = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ITALIAN)
fun dataBella(iso: String) = try { LocalDate.parse(iso).format(DATA) } catch (_: Exception) { iso }

/* ================= HOME ================= */
@Composable
fun Home(act: MainActivity) {
    val d = Store.d
    var q by remember { mutableStateOf("") }
    var risultati by remember { mutableStateOf<List<Prodotto>?>(null) }
    var cerco by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column {
                Text("Etichetta Chiara", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = C.testo)
                Text("Scopri cosa c'è davvero dentro: insetti, conservanti, additivi a rischio.", color = C.mut, fontSize = 14.sp)
            }
        }
        item {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF1E8F55), Color(0xFF2FBF71), Color(0xFF7BDCA4))))
                .clickable { act.apriScanner() }.padding(vertical = 30.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("📷", fontSize = 54.sp)
                    Text("Scansiona un prodotto", color = Color(0xFF062015), fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                    Text("Inquadra il codice a barre", color = Color(0xFF0B3A24), fontSize = 14.sp)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Bottone("⌨️ Scrivi il codice", Modifier.weight(1f)) { act.manuale.value = true }
                Bottone(if (act.daConfrontare.value != null) "⚖️ Confronto attivo" else "⚖️ Confronta", Modifier.weight(1f)) {
                    if (act.daConfrontare.value != null) { act.daConfrontare.value = null; Ui.toast("Confronto annullato") }
                    else Ui.toast("Apri un prodotto e tocca ⚖️ Confronta")
                }
            }
        }
        item {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(16.dp),
                placeholder = { Text("Cerca per nome (es. biscotti integrali)") },
                trailingIcon = { TextButton({ if (q.isNotBlank()) { cerco = true; act.lancia { risultati = Banca.perNome(q); cerco = false } } }) { Text("Cerca") } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { if (q.isNotBlank()) { cerco = true; act.lancia { risultati = Banca.perNome(q); cerco = false } } }))
        }
        if (cerco) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = C.verde) }
        risultati?.let { r ->
            item { Row(verticalAlignment = Alignment.CenterVertically) { Sezione("Risultati (${r.size})"); Spacer(Modifier.weight(1f)); TextButton({ risultati = null }) { Text("Chiudi", color = C.mut) } } }
            if (r.isEmpty()) item { Text("Nessun prodotto trovato con questo nome.", color = C.mut) }
            items(r, key = { "r" + it.code }) { p -> Store.ver.intValue; val a = remember(p.code) { analizza(p) }; RigaProdotto(p.nome, p.marca, p.immagine, a.score, a.alerts.any { it.lv == Lv.BAD }) { act.apriProdotto(p) } }
        }
        val scad = Store.inScadenza()
        if (scad.isNotEmpty()) item {
            Scheda(colore = Color(0xFF3A2A12)) {
                Text("⏰ In scadenza", fontWeight = FontWeight.Bold, color = C.giallo, fontSize = 16.sp)
                scad.sortedBy { it.exp }.take(4).forEach { Text("• " + Avvisi.testo(it), color = C.testo, fontSize = 14.sp) }
                TextButton({ act.tab.intValue = 2 }) { Text("Apri la dispensa", color = C.giallo) }
            }
        }
        if (d.storico.isNotEmpty()) {
            item { Sezione("Ultimi prodotti") }
            items(d.storico.take(6), key = { "h" + it.code }) { h -> Store.ver.intValue; RigaProdotto(h.name, h.brand, h.img, h.score, h.alarm) { apriStorico(act, h) } }
        }
        item {
            Scheda {
                Text("Come funziona", fontWeight = FontWeight.Bold, color = C.verdeChiaro)
                Text("Il punteggio da 0 a 100 unisce Nutri-Score, additivi a rischio (EFSA, IARC, regole UE) e biologico. " +
                    "Le farine di insetti autorizzate nell'UE devono essere scritte in etichetta: l'app le cerca col nome italiano, inglese e scientifico. " +
                    "Dati da Open Food Facts. Non è un parere medico.", color = C.mut, fontSize = 13.sp)
                Text("${d.scansioni} prodotti controllati finora", color = C.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

fun apriStorico(act: MainActivity, h: Storico) {
    val p = try { Prodotto(org.json.JSONObject(h.p).put("code", h.code)) } catch (_: Exception) { null }
    if (p == null || p.j.length() < 3) act.cerca(h.code) else act.apriProdotto(p)
}

@Composable
fun RigaProdotto(nome: String, marca: String, img: String, score: Int?, allarme: Boolean, extra: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.card).clickable { onClick() }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Foto(img, 54.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(nome, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, color = C.testo)
            if (marca.isNotBlank()) Text(marca, color = C.mut, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (allarme) Text("⚠️ Attenzione", color = C.rosso, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        extra?.invoke()
        Pallino(score)
    }
}

/* ================= RISULTATO ================= */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Risultato(act: MainActivity, v: Vista.Risultato) {
    val p = v.p; val a = v.a
    var dispensa by remember { mutableStateOf(false) }
    var prezzo by remember { mutableStateOf(false) }
    var alt by remember(p.code) { mutableStateOf<List<Prodotto>?>(null) }
    var cercoAlt by remember { mutableStateOf(false) }
    var pubblici by remember(p.code) { mutableStateOf<List<Banca.PrezzoPub>?>(null) }
    var additivoAperto by remember { mutableStateOf<String?>(null) }
    var rinomina by remember { mutableStateOf(false) }
    Store.ver.intValue
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton({ act.indietro() }) { Text("← Indietro", color = C.verdeChiaro, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.weight(1f))
                TextButton({ act.apriScanner() }) { Text("📷 Un altro", color = C.verdeChiaro, fontWeight = FontWeight.Bold) }
            }
        }
        if (v.offline) item { Text("📴 Senza internet: ti mostro i dati salvati l'ultima volta.", color = C.giallo, fontSize = 13.sp) }
        item {
            Scheda {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Foto(p.immagine, 92.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(SRC_LAB[p.src] ?: "Prodotto", color = C.verdeChiaro, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(p.nome, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = C.testo, modifier = Modifier.clickable { rinomina = true })
                        Text(listOf(p.marca, p.quantita).filter { it.isNotBlank() }.joinToString(" · "), color = C.mut, fontSize = 13.sp)
                        Text("Codice ${p.code}", color = C.mut, fontSize = 11.sp)
                    }
                }
                if (p.src != "book" && p.src != "custom") {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Anello(a.score, 104.dp)
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text(etichettaScore(a.score), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color(coloreScore(a.score)))
                            if (a.parziale && a.food) Text("Punteggio parziale: mancano i valori nutrizionali", color = C.mut, fontSize = 12.sp)
                            if (a.bio) Text("🌱 Biologico", color = C.verdeChiaro, fontSize = 13.sp)
                            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                p.nutri?.let { Grado(it, "Nutri-Score") }
                                if (p.nova in 1..4) Grado("${p.nova}", "NOVA")
                                p.eco?.let { Grado(it, "Eco-Score") }
                            }
                        }
                    }
                }
            }
        }
        // allarmi
        if (p.src != "book" && p.src != "custom") item {
            Column {
                if (a.alerts.isEmpty() && (a.food || p.ingredienti.isNotBlank()))
                    AllarmeRiga(Allarme(Lv.OK, "✅", "Nessun allarme", "Niente insetti, conservanti o additivi a rischio tra quelli che controlli."))
                a.alerts.sortedBy { it.lv.ordinal }.forEach { AllarmeRiga(it) }
                if (!a.food && p.ingredienti.isBlank()) Text("Per questo prodotto non ci sono ingredienti nella banca dati.", color = C.mut, fontSize = 13.sp)
            }
        }
        // azioni
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("🛒 In lista") { Store.inLista(p.nome, p.code, a.score); Ui.toast("Aggiunto alla lista della spesa") }
                Pill("🏠 In dispensa") { dispensa = true }
                Pill("⚖️ Confronta") { act.daConfrontare.value = p; Ui.toast("Ora scansiona il secondo prodotto"); act.apriScanner() }
                Pill("💶 Prezzo") { prezzo = true }
                Pill("🔊 Leggi") { Parla.dici(riassunto(p, a)) }
                Pill("📤 Invia") { act.condividi(riassunto(p, a) + "\n\nhttps://it.openfoodfacts.org/prodotto/${p.code}") }
                Pill("💬 Chiedi") { Store.d.chat.add(Msg("user", "Cosa ne pensi di questo prodotto: ${p.nome}?")); act.vista.value = Vista.Nessuna; act.tab.intValue = 3; Chat.prodotto = p; Chat.daInviare = true }
                val h = Store.d.storico.find { it.code == p.code }
                if (h != null) Pill(if (h.preferito) "⭐ Preferito" else "☆ Preferito", h.preferito) { h.preferito = !h.preferito; Store.salva() }
            }
        }
        p.libro?.let { b ->
            item {
                Scheda {
                    Sezione("📚 Libro")
                    if (b.optString("editore").isNotBlank()) Text("Editore: " + b.optString("editore"), color = C.testo)
                    if (b.optString("data").isNotBlank()) Text("Pubblicato: " + b.optString("data"), color = C.testo)
                    if (b.optString("temi").isNotBlank()) Text("Temi: " + b.optString("temi"), color = C.mut, fontSize = 13.sp)
                }
            }
        }
        // provenienza
        if (p.src != "book") item {
            Scheda {
                Sezione("🌍 Provenienza")
                val luogo = p.j.optString("manufacturing_places").trim()
                val origini = p.j.optString("origin_it").ifBlank { p.j.optString("origins") }.ifBlank { p.j.optString("origin") }.trim()
                val origTag = p.tags("origins_tags").map { Provenienza.paese(it) }.distinct()
                val bolli = p.j.optString("emb_codes").split(",").map { it.trim() }.filter { it.isNotBlank() }
                val venduto = p.tags("countries_tags").map { Provenienza.paese(it) }.distinct()
                val gs1 = Provenienza.daCodice(p.code)
                var qualcosa = false
                if (luogo.isNotBlank()) { qualcosa = true; Text("🏭 Prodotto a: $luogo", fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                if (origini.isNotBlank()) { qualcosa = true; Text("🌾 Origine degli ingredienti: $origini", fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp)) }
                else if (origTag.isNotEmpty()) { qualcosa = true; Text("🌾 Origine degli ingredienti: ${origTag.joinToString()}", fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp)) }
                bolli.take(3).forEach { b -> qualcosa = true; Text("🏷️ Stabilimento (bollo CE): $b" + (Provenienza.bollo(b)?.let { " · $it" } ?: ""), fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp)) }
                gs1?.let { qualcosa = true; Text("🔢 Codice a barre registrato in: $it", fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                    Text("Il prefisso del codice dice dov'è registrata l'azienda, non sempre dove è prodotto.", color = C.mut, fontSize = 12.sp) }
                if (venduto.isNotEmpty()) Text("🛒 Venduto in: ${venduto.take(8).joinToString()}", color = C.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                if (!qualcosa) Text("Il produttore non ha indicato la provenienza nella banca dati.", color = C.mut, fontSize = 13.sp)
                if (luogo.isNotBlank()) TextButton({ act.apri("https://www.google.com/maps/search/" + enc(luogo)) }) { Text("📍 Vedi sulla mappa", color = C.verdeChiaro) }
            }
        }
        // nutrienti
        if (a.food && p.j.optJSONObject("nutriments") != null) item {
            Scheda {
                Sezione("Valori nutrizionali (${if (p.liquido) "100 ml" else "100 g"})")
                val nl = p.livelli
                listOf(Triple("energy-kcal", "Energia", "kcal"), Triple("fat", "Grassi", "g"), Triple("saturated-fat", "di cui saturi", "g"),
                    Triple("carbohydrates", "Carboidrati", "g"), Triple("sugars", "di cui zuccheri", "g"), Triple("fiber", "Fibre", "g"),
                    Triple("proteins", "Proteine", "g"), Triple("salt", "Sale", "g")).forEach { (k, n, u) ->
                    val v2 = p.nutriente(k) ?: return@forEach
                    val lv = nl.optString(when (k) { "saturated-fat" -> "saturated-fat"; else -> k })
                    val col = when (lv) { "high" -> C.rosso; "moderate" -> C.arancio; "low" -> C.verde; else -> C.mut }
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(n, Modifier.weight(1f), color = if (n.startsWith("di cui")) C.mut else C.testo, fontSize = 15.sp)
                        if (lv.isNotBlank()) Text(mapOf("high" to "Alto", "moderate" to "Medio", "low" to "Basso")[lv] ?: "", color = col, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 10.dp))
                        Text("${numero(v2)} $u", fontWeight = FontWeight.Bold, color = C.testo)
                    }
                }
            }
        }
        // additivi
        if (a.adds.isNotEmpty()) item {
            Scheda {
                Sezione("Additivi (${a.adds.size})")
                Text("Tocca un additivo per sapere cos'è", color = C.mut, fontSize = 12.sp)
                a.adds.forEach { ad ->
                    val col = when (ad.livello) { "alto" -> C.rosso; "moderato" -> C.arancio; "basso" -> C.verde; else -> C.mut }
                    Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).background(C.card2)
                        .clickable { additivoAperto = if (additivoAperto == ad.codice) null else ad.codice }.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(col))
                            Text("  ${ad.codice}", fontWeight = FontWeight.Bold, color = C.testo)
                            Text("  ${ad.nome ?: ad.categoria}", color = C.testo, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(when (ad.livello) { "alto" -> "Alto"; "moderato" -> "Moderato"; "basso" -> "Basso"; else -> "—" }, color = col, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        if (additivoAperto == ad.codice) {
                            Text(ad.categoria, color = C.verdeChiaro, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                            Text(ad.nota.ifBlank { "Nessuna segnalazione particolare: ammesso nell'UE secondo il Regolamento CE 1333/2008." }, color = C.mut, fontSize = 13.sp)
                            TextButton({ act.apri("https://it.wikipedia.org/w/index.php?search=" + enc("${ad.codice} ${ad.nome ?: "additivo"}")) }) { Text("Approfondisci", color = C.verdeChiaro) }
                        }
                    }
                }
            }
        }
        // ingredienti
        if (p.ingredienti.isNotBlank()) item {
            Scheda {
                Sezione("Ingredienti")
                Text(p.ingredienti, color = C.testo, fontSize = 14.sp, lineHeight = 20.sp)
                val all = p.tags("allergens_tags").mapNotNull { ALLERGENI[it] }
                if (all.isNotEmpty()) Text("Allergeni: " + all.joinToString(), color = C.arancio, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                val tr = p.tags("traces_tags").mapNotNull { ALLERGENI[it] }
                if (tr.isNotEmpty()) Text("Può contenere tracce di: " + tr.joinToString(), color = C.mut, fontSize = 13.sp)
            }
        }
        // prezzi
        item {
            Scheda {
                Sezione("💶 Prezzi")
                val miei = Store.d.prezzi[p.code].orEmpty()
                if (miei.isEmpty()) Text("Non hai ancora segnato prezzi. Tocca \"💶 Prezzo\" quando lo compri.", color = C.mut, fontSize = 13.sp)
                miei.sortedBy { it.price }.forEachIndexed { i, x ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (i == 0 && miei.size > 1) "🏆 " else "• ", color = C.giallo)
                        Text("${x.shop} · ${dataBella(x.date)}", Modifier.weight(1f), color = C.testo, fontSize = 14.sp)
                        Text(euro(x.price), fontWeight = FontWeight.Bold, color = C.verdeChiaro)
                        TextButton({ Store.d.prezzi[p.code]?.remove(x); Store.salva() }) { Text("✕", color = C.mut) }
                    }
                }
                Spacer(Modifier.height(6.dp))
                when (val pb = pubblici) {
                    null -> Bottone("Prezzi segnalati da altri") { act.lancia { pubblici = Banca.prezzi(p.code) } }
                    else -> if (pb.isEmpty()) Text("Nessun prezzo segnalato online per questo codice.", color = C.mut, fontSize = 13.sp)
                    else { Text("Segnalati su Open Prices:", color = C.mut, fontSize = 13.sp); pb.sortedBy { it.price }.take(8).forEach {
                        Text("• ${euro(it.price)} — ${it.shop}${if (it.city.isNotBlank()) ", " + it.city else ""} (${dataBella(it.date)})", color = C.testo, fontSize = 13.sp) } }
                }
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bottone("🛒 Online", Modifier.weight(1f)) { act.apri("https://www.google.com/search?tbm=shop&q=" + enc(p.nome + " " + p.marca)) }
                    Bottone("📍 Vicino a me", Modifier.weight(1f)) { act.apri("https://www.google.com/maps/search/" + enc("supermercato")) }
                }
            }
        }
        // alternative
        if (a.food && p.src == "food") item {
            Scheda {
                Sezione("Alternative migliori")
                when {
                    cercoAlt -> LinearProgressIndicator(Modifier.fillMaxWidth(), color = C.verde)
                    alt == null -> Bottone("Cerca prodotti simili più sani", Modifier.fillMaxWidth(), pieno = true) { cercoAlt = true; act.lancia { alt = Banca.alternative(p); cercoAlt = false } }
                    alt!!.isEmpty() -> Text("Non ho trovato prodotti simili con un punteggio migliore.", color = C.mut, fontSize = 13.sp)
                    else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        alt!!.forEach { x -> val ax = remember(x.code) { analizza(x) }; RigaProdotto(x.nome, x.marca, x.immagine, ax.score, ax.alerts.any { it.lv == Lv.BAD }) { act.apriProdotto(x) } }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bottone("🔎 Sul web", Modifier.weight(1f)) { act.apri("https://www.google.com/search?q=" + enc("${p.nome} ${p.marca}")) }
                Bottone("Open Food Facts", Modifier.weight(1f)) { act.apri("https://it.openfoodfacts.org/prodotto/${p.code}") }
            }
        }
        item { Spacer(Modifier.height(30.dp)) }
    }
    if (dispensa) DialogDispensa(p.nome, { dispensa = false }) { exp, qta -> Store.inDispensa(p.nome, exp, p.code, a.score, qta); dispensa = false; Ui.toast("Messo in dispensa") }
    if (prezzo) DialogPrezzo({ prezzo = false }) { v2, shop -> Store.d.prezzi.getOrPut(p.code) { mutableListOf() }.add(Prezzo(v2, shop, LocalDate.now().toString())); Store.salva(); prezzo = false; Ui.toast("Prezzo salvato") }
    if (rinomina) DialogTesto("Rinomina il prodotto", p.nome, { rinomina = false }) { n ->
        Store.d.nomi[p.code] = n; Store.d.storico.find { it.code == p.code }?.name = n; Store.salva(); rinomina = false
    }
}

fun riassunto(p: Prodotto, a: Analisi): String =
    "${p.nome}${if (p.marca.isNotBlank()) " (${p.marca})" else ""}: punteggio ${a.score} su 100, ${etichettaScore(a.score).lowercase()}. " +
        if (a.alerts.isNotEmpty()) "Attenzione: " + a.alerts.joinToString(". ") { it.t } + "." else "Nessun allarme."

@Composable
fun DialogDispensa(nome: String, chiudi: () -> Unit, ok: (String, Int) -> Unit) {
    val ctx = LocalContext.current
    var exp by remember { mutableStateOf("") }
    var qta by remember { mutableIntStateOf(1) }
    AlertDialog(onDismissRequest = chiudi, containerColor = C.card, title = { Text("🏠 In dispensa") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(nome, fontWeight = FontWeight.Bold)
                Text("Quando scade?", color = C.mut)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("3 giorni" to 3L, "1 settimana" to 7L, "1 mese" to 30L, "6 mesi" to 182L).forEach { (t, g) ->
                        val v = LocalDate.now().plusDays(g).toString(); Pill(t, exp == v) { exp = v }
                    }
                }
                Bottone(if (exp.isBlank()) "📅 Scegli la data" else "📅 " + dataBella(exp), Modifier.fillMaxWidth()) {
                    val n = LocalDate.now()
                    DatePickerDialog(ctx, { _, y, m, dd -> exp = LocalDate.of(y, m + 1, dd).toString() }, n.year, n.monthValue - 1, n.dayOfMonth).show()
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Quantità", Modifier.weight(1f))
                    TextButton({ if (qta > 1) qta-- }) { Text("−", fontSize = 22.sp) }
                    Text("$qta", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    TextButton({ qta++ }) { Text("+", fontSize = 22.sp) }
                }
            }
        },
        confirmButton = { Button({ ok(exp, qta) }) { Text("Salva") } },
        dismissButton = { TextButton(chiudi) { Text("Annulla", color = C.mut) } })
}

@Composable
fun DialogPrezzo(chiudi: () -> Unit, ok: (Double, String) -> Unit) {
    var v by remember { mutableStateOf("") }
    var shop by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = chiudi, containerColor = C.card, title = { Text("💶 Quanto l'hai pagato?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(v, { v = it.replace('.', ',').filter { c -> c.isDigit() || c == ',' } }, label = { Text("Prezzo in €") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(shop, { shop = it }, label = { Text("Negozio") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                val usati = Store.d.prezzi.values.flatten().map { it.shop }.filter { it.isNotBlank() }.distinct().take(6)
                if (usati.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { usati.forEach { s -> Pill(s, shop == s) { shop = s } } }
            }
        },
        confirmButton = { Button({ v.replace(',', '.').toDoubleOrNull()?.let { ok(it, shop.ifBlank { "Negozio" }) } }, enabled = v.replace(',', '.').toDoubleOrNull() != null) { Text("Salva") } },
        dismissButton = { TextButton(chiudi) { Text("Annulla", color = C.mut) } })
}

@Composable
fun DialogTesto(titolo: String, iniziale: String, chiudi: () -> Unit, ok: (String) -> Unit) {
    var t by remember { mutableStateOf(iniziale) }
    AlertDialog(onDismissRequest = chiudi, containerColor = C.card, title = { Text(titolo) },
        text = { OutlinedTextField(t, { t = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { Button({ if (t.isNotBlank()) ok(t.trim()) }) { Text("Salva") } },
        dismissButton = { TextButton(chiudi) { Text("Annulla", color = C.mut) } })
}

/* ================= NON TROVATO / OFFLINE ================= */
@Composable
fun NonTrovato(act: MainActivity, code: String) {
    var n by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton({ act.indietro() }) { Text("← Indietro", color = C.verdeChiaro, fontWeight = FontWeight.Bold) }
        Scheda {
            Text("🤷 Prodotto non trovato", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Text("Il codice $code non è in nessuna banca dati pubblica (alimenti, cosmetici, cibo per animali, altri prodotti, libri).", color = C.mut)
            Spacer(Modifier.height(10.dp))
            Text("Dagli un nome", fontWeight = FontWeight.Bold)
            Text("Così lo salvi, ci segni i prezzi e lo metti in lista o in dispensa.", color = C.mut, fontSize = 13.sp)
            OutlinedTextField(n, { n = it }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true, placeholder = { Text("Es. Detersivo piatti limone") })
            Spacer(Modifier.height(8.dp))
            Bottone("Salva", Modifier.fillMaxWidth(), pieno = true) {
                if (n.isNotBlank()) { Store.d.nomi[code] = n.trim(); Store.salva(); act.vista.value = Vista.Nessuna; act.cerca(code) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Bottone("📷 Un altro", Modifier.weight(1f)) { act.apriScanner() }
            Bottone("Aggiungilo online", Modifier.weight(1f)) { act.apri("https://it.openfoodfacts.org/prodotto/$code") }
        }
    }
}

@Composable
fun Offline(act: MainActivity, code: String) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("📴", fontSize = 60.sp)
        Text("Nessuna connessione", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Controlla internet e riprova.", color = C.mut)
        Spacer(Modifier.height(16.dp))
        Bottone("Riprova", pieno = true) { act.vista.value = Vista.Nessuna; act.cerca(code) }
        TextButton({ act.indietro() }) { Text("Indietro", color = C.mut) }
    }
}

/* ================= CONFRONTO ================= */
@Composable
fun Confronto(act: MainActivity, pa: Prodotto, pb: Prodotto) {
    val a = remember(pa.code) { analizza(pa) }; val b = remember(pb.code) { analizza(pb) }
    val vince = when { a.score > b.score -> 0; b.score > a.score -> 1; else -> -1 }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row { TextButton({ act.indietro() }) { Text("← Indietro", color = C.verdeChiaro, fontWeight = FontWeight.Bold) } }
        Titolo("⚖️ Confronto")
        Scheda(colore = C.card2) {
            Text(when (vince) { 0 -> "🏆 Meglio: ${pa.nome}"; 1 -> "🏆 Meglio: ${pb.nome}"; else -> "Pari punteggio" }, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = C.verdeChiaro)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(pa to a, pb to b).forEachIndexed { i, (p, x) ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(if (vince == i) Color(0xFF1C3D2E) else C.card).clickable { act.apriProdotto(p) }.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Foto(p.immagine, 80.dp)
                    Text(p.nome, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 6.dp))
                    Anello(x.score, 84.dp)
                    Text("${x.alerts.size} avvisi", color = if (x.alerts.any { it.lv == Lv.BAD }) C.rosso else C.mut, fontSize = 13.sp)
                }
            }
        }
        Scheda {
            val righe = listOf(
                Triple("Nutri-Score", pa.nutri?.uppercase() ?: "—", pb.nutri?.uppercase() ?: "—"),
                Triple("NOVA", if (pa.nova > 0) "${pa.nova}" else "—", if (pb.nova > 0) "${pb.nova}" else "—"),
                Triple("Additivi", "${a.adds.size}", "${b.adds.size}"),
                Triple("A rischio", "${a.adds.count { it.livello == "alto" || it.livello == "moderato" }}", "${b.adds.count { it.livello == "alto" || it.livello == "moderato" }}"),
                Triple("Calorie (100)", pa.nutriente("energy-kcal")?.let { numero(it) } ?: "—", pb.nutriente("energy-kcal")?.let { numero(it) } ?: "—"),
                Triple("Zuccheri", pa.nutriente("sugars")?.let { numero(it) + " g" } ?: "—", pb.nutriente("sugars")?.let { numero(it) + " g" } ?: "—"),
                Triple("Grassi saturi", pa.nutriente("saturated-fat")?.let { numero(it) + " g" } ?: "—", pb.nutriente("saturated-fat")?.let { numero(it) + " g" } ?: "—"),
                Triple("Sale", pa.nutriente("salt")?.let { numero(it) + " g" } ?: "—", pb.nutriente("salt")?.let { numero(it) + " g" } ?: "—"),
                Triple("Proteine", pa.nutriente("proteins")?.let { numero(it) + " g" } ?: "—", pb.nutriente("proteins")?.let { numero(it) + " g" } ?: "—"),
            )
            righe.forEach { (n, va, vb) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Text(va, Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                    Text(n, Modifier.weight(1.3f), textAlign = TextAlign.Center, color = C.mut, fontSize = 13.sp)
                    Text(vb, Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Bottone("🔊 Leggi", Modifier.weight(1f)) {
                Parla.dici(when (vince) { 0 -> "È meglio ${pa.nome}, ${a.score} contro ${b.score}."; 1 -> "È meglio ${pb.nome}, ${b.score} contro ${a.score}."; else -> "Hanno lo stesso punteggio." })
            }
            Bottone("📤 Invia", Modifier.weight(1f)) { act.condividi("Confronto Etichetta Chiara:\n${pa.nome}: ${a.score}/100\n${pb.nome}: ${b.score}/100") }
        }
    }
}

/* ================= CRONOLOGIA ================= */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Cronologia(act: MainActivity) {
    Store.ver.intValue
    var filtro by remember { mutableIntStateOf(0) }
    var q by remember { mutableStateOf("") }
    val tutti = Store.d.storico
    val l = tutti.filter { h ->
        (q.isBlank() || h.name.contains(q, true) || h.brand.contains(q, true)) && when (filtro) { 1 -> h.preferito; 2 -> h.alarm; 3 -> h.score >= 75; else -> true }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Titolo("Cronologia", "${tutti.size} prodotti · tieni premuto per togliere") }
        item {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(16.dp), placeholder = { Text("Cerca nella cronologia") })
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Tutti", "⭐ Preferiti", "⚠️ Con allarmi", "✅ Ottimi").forEachIndexed { i, t -> Pill(t, filtro == i) { filtro = i } }
            }
        }
        if (l.isEmpty()) item { Text(if (tutti.isEmpty()) "Ancora niente: scansiona il primo prodotto!" else "Nessun prodotto con questo filtro.", color = C.mut, modifier = Modifier.padding(20.dp)) }
        items(l, key = { it.code }) { h -> Store.ver.intValue;
            Box(Modifier.combinedClickable(onClick = { apriStorico(act, h) }, onLongClick = { Ui.chiedi("Togliere \"${h.name}\" dalla cronologia?") { Store.d.storico.remove(h); Store.salva() } })) {
                RigaProdotto(h.name, h.brand, h.img, h.score, h.alarm, extra = { if (h.preferito) Text("⭐ ", fontSize = 16.sp) }) { apriStorico(act, h) }
            }
        }
        if (tutti.isNotEmpty()) item {
            TextButton({ Ui.chiedi("Svuotare tutta la cronologia?") { Store.d.storico.removeAll { !it.preferito }; Store.salva() } }) { Text("Svuota cronologia (i preferiti restano)", color = C.rosso) }
        }
    }
}

/* ================= SPESA: lista + dispensa ================= */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Spesa(act: MainActivity) {
    Store.ver.intValue
    var sotto by remember { mutableIntStateOf(if (Store.inScadenza().isNotEmpty() && Store.d.lista.none { !it.done }) 1 else 0) }
    var nuovo by remember { mutableStateOf("") }
    var nuovaDisp by remember { mutableStateOf(false) }
    var ricette by remember { mutableStateOf<String?>(null) }
    var pensa by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Titolo("Spesa") }
        item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Pill("🛒 Lista (${Store.d.lista.count { !it.done }})", sotto == 0) { sotto = 0 }; Pill("🏠 Dispensa (${Store.d.dispensa.size})", sotto == 1) { sotto = 1 } } }
        if (sotto == 0) {
            item {
                OutlinedTextField(nuovo, { nuovo = it }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(16.dp), placeholder = { Text("Aggiungi (es. latte, pane…)") },
                    trailingIcon = {
                        Row {
                            TextButton({ act.ascolta { t -> t.split(Regex(",| e ")).forEach { Store.inLista(it) } } }) { Text("🎙️") }
                            TextButton({ Store.inLista(nuovo); nuovo = "" }) { Text("Aggiungi") }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { Store.inLista(nuovo); nuovo = "" }))
            }
            val l = Store.d.lista.sortedBy { it.done }
            if (l.isEmpty()) item { Text("La lista è vuota. Scrivi, detta 🎙️ o aggiungi dai prodotti scansionati.", color = C.mut, modifier = Modifier.padding(12.dp)) }
            items(l, key = { "l" + it.id }) { v -> Store.ver.intValue;
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.card)
                    .combinedClickable(onClick = { v.done = !v.done; Store.salva() }, onLongClick = { Ui.chiedi("Togliere \"${v.name}\"?") { Store.d.lista.remove(v); Store.salva() } })
                    .padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(v.done, { v.done = it; Store.salva() }, colors = CheckboxDefaults.colors(checkedColor = C.verde))
                    Text(v.name, Modifier.weight(1f), color = if (v.done) C.mut else C.testo, textDecoration = if (v.done) TextDecoration.LineThrough else null, fontSize = 16.sp)
                    Store.d.prezzi[v.code]?.minByOrNull { it.price }?.let { Text(euro(it.price) + "  ", color = C.mut, fontSize = 12.sp) }
                    Pallino(v.score, 30.dp)
                    if (v.done) TextButton({ Store.d.lista.remove(v); Store.inDispensa(v.name, "", v.code, v.score); Ui.toast("Messo in dispensa") }) { Text("🏠", fontSize = 18.sp) }
                }
            }
            if (l.isNotEmpty()) item {
                val tot = l.filter { !it.done }.sumOf { Store.d.prezzi[it.code]?.minOfOrNull { p -> p.price } ?: 0.0 }
                Column {
                    if (tot > 0) Text("Spesa stimata (prezzi più bassi che hai segnato): ${euro(tot)}", color = C.mut, fontSize = 13.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Bottone("📤 Invia") { act.condividi("🛒 Lista della spesa\n" + l.filter { !it.done }.joinToString("\n") { "• " + it.name }) }
                        Bottone("🔊 Leggi") { Parla.dici("Da comprare: " + l.filter { !it.done }.joinToString(", ") { it.name }) }
                        Bottone("🏠 Spuntati in dispensa") { l.filter { it.done }.forEach { Store.d.lista.remove(it); Store.d.dispensa.add(Dispensa(Store.nuovoId(), it.name, "", it.code, it.score)) }; Store.salva() }
                        Bottone("🧹 Togli spuntati") { Store.d.lista.removeAll { it.done }; Store.salva() }
                        Bottone("🧭 Supermercato") { act.apri("https://www.google.com/maps/search/supermercato") }
                    }
                }
            }
        } else {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bottone("➕ Aggiungi", pieno = true) { nuovaDisp = true }
                    Bottone("📷 Scansiona") { act.apriScanner() }
                    Bottone("🍳 Cosa cucino?") {
                        if (Store.d.dispensa.isEmpty()) Ui.toast("La dispensa è vuota") else {
                            pensa = true; act.lancia {
                                val cose = Store.dispensaOrdinata().joinToString { it.name + (if (it.exp.isNotBlank()) " (scade ${it.exp})" else "") }
                                ricette = Gemini.chat(listOf(Msg("user", "Ho in dispensa: $cose. Proponi 3 ricette semplici, usando prima quello che scade prima. Per ognuna: nome, ingredienti, 3-4 passaggi brevi.")), "")
                                    ?: "Adesso non riesco a collegarmi all'assistente. Riprova tra poco."
                                pensa = false
                            }
                        }
                    }
                    Bottone("🔊 Cosa scade") {
                        val s = Store.inScadenza(7); Parla.dici(if (s.isEmpty()) "Nella prossima settimana non scade niente." else s.joinToString(". ") { Avvisi.testo(it) })
                    }
                }
            }
            if (pensa) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = C.verde) }
            ricette?.let { r -> item { Scheda(colore = C.card2) { Row { Sezione("🍳 Idee per cucinare"); Spacer(Modifier.weight(1f)); TextButton({ ricette = null }) { Text("✕", color = C.mut) } }; Text(r, fontSize = 14.sp, lineHeight = 20.sp) } } }
            val l = Store.dispensaOrdinata()
            if (l.isEmpty()) item { Text("La dispensa è vuota. Aggiungi i prodotti con la scadenza: ti avviso io prima che scadano.", color = C.mut, modifier = Modifier.padding(12.dp)) }
            items(l, key = { "d" + it.id }) { v -> Store.ver.intValue;
                val g = Store.giorni(v.exp)
                val col = when { g == null -> C.mut; g < 0 -> C.rosso; g <= Store.d.giorniAvviso -> C.arancio; else -> C.verdeChiaro }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.card)
                    .combinedClickable(onClick = { if (v.code.isNotBlank()) act.cerca(v.code) }, onLongClick = { Ui.chiedi("Togliere \"${v.name}\" dalla dispensa?") { Store.d.dispensa.remove(v); Store.salva() } })
                    .padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(v.name + if (v.qta > 1) " ×${v.qta}" else "", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Text(when { g == null -> "Senza scadenza"; g < 0 -> "Scaduto da ${-g} g · ${dataBella(v.exp)}"; g == 0L -> "Scade OGGI"; g == 1L -> "Scade domani"; else -> "Scade tra $g giorni · ${dataBella(v.exp)}" },
                            color = col, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    TextButton({
                        if (v.qta > 1) { v.qta--; Store.salva() } else { Store.d.dispensa.remove(v); Store.inLista(v.name, v.code, v.score); Ui.toast("Finito: ${v.name} → in lista") }
                    }) { Text("✓ Finito", color = C.verdeChiaro) }
                }
            }
            if (l.isNotEmpty()) item { Text("\"Finito\" lo rimette nella lista della spesa. Tieni premuto per togliere.", color = C.mut, fontSize = 12.sp) }
        }
    }
    if (nuovaDisp) {
        var n by remember { mutableStateOf("") }
        var chiedi by remember { mutableStateOf(true) }
        if (chiedi) DialogTesto("Cosa metti in dispensa?", "", { nuovaDisp = false }) { n = it; chiedi = false }
        else DialogDispensa(n, { nuovaDisp = false }) { exp, q -> Store.inDispensa(n, exp, qta = q); nuovaDisp = false }
    }
}

/* ================= ASSISTENTE ================= */
object Chat { var prodotto: Prodotto? = null; var daInviare = false }

@Composable
fun Assistente(act: MainActivity) {
    Store.ver.intValue
    val chat = Store.d.chat
    var t by remember { mutableStateOf("") }
    var pensa by remember { mutableStateOf(false) }
    val lista = rememberLazyListState()
    fun invia(testo: String?) {
        if (testo != null) { if (testo.isBlank()) return; chat.add(Msg("user", testo.trim())); Store.salva() }
        pensa = true
        act.lancia {
            val p = Chat.prodotto
            val ctx = (p?.let { "\nProdotto che l'utente sta guardando: " + riassunto(it, analizza(it)) + " Ingredienti: " + it.ingredienti.take(800) } ?: "") +
                (if (Store.d.pref.allergeni.isNotEmpty()) "\nAllergie dell'utente: " + Store.d.pref.allergeni.mapNotNull { ALLERGENI[it] }.joinToString() else "") +
                (if (Store.d.dispensa.isNotEmpty()) "\nIn dispensa: " + Store.d.dispensa.take(25).joinToString { it.name } else "")
            val r = Gemini.chat(chat, ctx) ?: "Adesso non riesco a collegarmi all'assistente. Controlla internet e riprova tra poco."
            chat.add(Msg("model", r)); while (chat.size > 60) chat.removeAt(0); Store.salva(); pensa = false
        }
    }
    LaunchedEffect(Unit) { if (Chat.daInviare) { Chat.daInviare = false; invia(null) } }
    LaunchedEffect(chat.size, pensa) { if (chat.isNotEmpty()) lista.animateScrollToItem(chat.size) }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f), state = lista, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Titolo("Assistente", Chat.prodotto?.let { "Su: " + it.nome } ?: "Chiedimi di cibo, etichette, additivi")
                    Spacer(Modifier.weight(1f))
                    if (chat.isNotEmpty()) TextButton({ Ui.chiedi("Cancellare la conversazione?") { chat.clear(); Chat.prodotto = null; Store.salva() } }) { Text("Nuova", color = C.mut) }
                }
            }
            item {
                var chiavi by remember { mutableStateOf(false) }
                TextButton({ chiavi = !chiavi }) { Text(if (chiavi) "🔑 Chiudi le chiavi" else "🔑 Chiavi AI di riserva", color = C.mut) }
                if (chiavi) ChiaviRiserva(C.mut)
            }
            if (chat.isEmpty()) item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Cos'è la farina di insetti?", "Quali additivi evitare?", "Come leggo il Nutri-Score?", "Cos'è la carne coltivata?", "Come conservo il pane più a lungo?")
                        .forEach { s -> Pill(s) { invia(s) } }
                }
            }
            items(chat.size) { i -> Store.ver.intValue;
                val m = chat[i]; val io = m.role == "user"
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (io) Arrangement.End else Arrangement.Start) {
                    Column(Modifier.widthIn(max = 310.dp).clip(RoundedCornerShape(18.dp)).background(if (io) Color(0xFF1E6B45) else C.card).padding(12.dp)) {
                        Text(m.text, fontSize = 15.sp, lineHeight = 21.sp)
                        if (!io) Row { TextButton({ Parla.dici(m.text) }, contentPadding = PaddingValues(0.dp)) { Text("🔊", fontSize = 16.sp) }; TextButton({ act.condividi(m.text) }, contentPadding = PaddingValues(0.dp)) { Text("📤", fontSize = 16.sp) } }
                    }
                }
            }
            if (pensa) item { Text("Sto pensando…", color = C.mut) }
        }
        Row(Modifier.fillMaxWidth().background(C.card).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton({ act.ascolta { invia(it) } }) { Text("🎙️", fontSize = 22.sp) }
            OutlinedTextField(t, { t = it }, Modifier.weight(1f), placeholder = { Text("Scrivi una domanda") }, maxLines = 4, shape = RoundedCornerShape(20.dp))
            TextButton({ val x = t; t = ""; invia(x) }, enabled = !pensa) { Text("Invia", fontWeight = FontWeight.Bold, color = C.verdeChiaro) }
        }
    }
}

/* ================= OPZIONI ================= */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Opzioni(act: MainActivity) {
    Store.ver.intValue
    val p = Store.d.pref
    fun s() = Store.salva()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Titolo("Opzioni")
        Scheda {
            Sezione("Cosa vuoi che ti segnali")
            Interruttore("Insetti e farine di insetti", "Anche additivi ricavati da insetti (E120, E904)", p.insetti) { p.insetti = it; s() }
            Interruttore("Carne coltivata e proteine \"senza animali\"", "Carne da cellule coltivate, fermentazione di precisione", p.sintetica) { p.sintetica = it; s() }
            Interruttore("Conservanti", "Tutti gli additivi da E200 a E299", p.conservanti) { p.conservanti = it; s() }
            Interruttore("Additivi a rischio", "Alto e moderato secondo EFSA, IARC e regole UE", p.rischio) { p.rischio = it; s() }
            Interruttore("Olio di palma", v = p.palma) { p.palma = it; s() }
            Interruttore("Cibi ultra-processati", "Gruppo NOVA 4", p.ultra) { p.ultra = it; s() }
            Interruttore("Troppo zucchero", "Più di 22,5 g ogni 100 g", p.zucchero) { p.zucchero = it; s() }
            Interruttore("Troppo sale", "Più di 1,5 g ogni 100 g", p.sale) { p.sale = it; s() }
        }
        Scheda {
            Sezione("Le tue allergie")
            Text("Se un prodotto le contiene (o può contenerne tracce) te lo dico subito.", color = C.mut, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ALLERGENI.forEach { (k, n) -> Pill(n, k in p.allergeni) { if (k in p.allergeni) p.allergeni.remove(k) else p.allergeni.add(k); s() } }
            }
        }
        Scheda {
            Sezione("Avvisi e altro")
            Interruttore("Avvisi di scadenza (ogni mattina alle 9)", v = Store.d.avvisi) { Store.d.avvisi = it; s(); Avvisi.programma() }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Avvisami ${Store.d.giorniAvviso} giorni prima", Modifier.weight(1f))
                TextButton({ if (Store.d.giorniAvviso > 0) { Store.d.giorniAvviso--; s() } }) { Text("−", fontSize = 22.sp) }
                TextButton({ if (Store.d.giorniAvviso < 14) { Store.d.giorniAvviso++; s() } }) { Text("+", fontSize = 22.sp) }
            }
            Interruttore("Vibra quando legge il codice", v = p.vibra) { p.vibra = it; s() }
            Bottone("🔔 Prova l'avviso ora", Modifier.fillMaxWidth()) { val n = Avvisi.controlla(); Ui.toast(if (n == 0) "Niente in scadenza (o notifiche spente)" else "Avviso mandato") }
        }
        Scheda {
            Sezione("Informazioni")
            Text("Etichetta Chiara 2.0 — app nativa. Dati da Open Food Facts, Open Beauty Facts, Open Pet Food Facts, Open Products Facts, Open Library e Open Prices. " +
                "Valutazioni prudenziali basate su EFSA, IARC e Regolamento CE 1333/2008. Non è un parere medico.", color = C.mut, fontSize = 13.sp)
        }
        Spacer(Modifier.height(20.dp))
    }
}
