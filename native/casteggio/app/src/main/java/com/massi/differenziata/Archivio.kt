package com.massi.differenziata

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ArchivioTab() {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    var fc by remember { mutableStateOf("") }
    var fs by remember { mutableStateOf("") }
    var ord by remember { mutableStateOf("new") }
    val all = Store.items.filter { !it.bidone() }
    val bidoni = Store.items.filter { it.bidone() }
    var l = (if (fc == "cassonetto") bidoni else all).filter { i ->
        (fc.isBlank() || i.categoria == fc) && (fs.isBlank() || i.stato == fs) &&
            (q.isBlank() || listOf(i.titolo, i.testo, i.luogo, i.nome, i.c().joinToString(" ") { it.testo ?: "" }).joinToString(" ").contains(q.trim(), true))
    }
    l = when (ord) { "old" -> l.reversed(); "voti" -> l.sortedByDescending { it.v() }; "com" -> l.sortedByDescending { it.c().size }; else -> l }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("📋 Archivio", Modifier.weight(1f), color = cs.onSurface, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                TextButton({ scope.launch { Store.caricando = true; val ok = Rete.carica(); Store.caricando = false; Ui.toast(if (ok) "Archivio aggiornato" else "Senza internet: vedi l'ultimo salvato") } }) {
                    Text(if (Store.caricando) "…" else "⟳ Aggiorna", fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            val ok = all.count { it.risolta() }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("${all.size}" to "segnalazioni", "${all.size - ok}" to "da risolvere", "$ok" to "risolte").forEachIndexed { k, (v, t) ->
                    Surface(Modifier.weight(1f), shape = RoundedCornerShape(16.dp), color = if (k == 1) Color(0x33EA580C) else if (k == 2) Color(0x3316A34A) else cs.surfaceContainer) {
                        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(v, color = cs.onSurface, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold); Stretto(t, cs.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item { Campo("🔎 Cerca via, parola, nome…", q) { q = it } }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pillola("Tutte", fc.isBlank()) { fc = "" }
                Pillola("🟩 Cassonetti (${bidoni.size})", fc == "cassonetto") { fc = if (fc == "cassonetto") "" else "cassonetto"; fs = "" }
                CATS.filter { it.k != "cassonetto" }.forEach { c -> Pillola("${c.e} ${c.t}", fc == c.k) { fc = if (fc == c.k) "" else c.k } }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pillola("Ogni stato", fs.isBlank()) { fs = "" }
                STATI.forEach { (k, v) -> Pillola(v.replaceFirstChar { it.uppercase() }, fs == k) { fs = if (fs == k) "" else k } }
                Text("  ", color = cs.onSurface)
                listOf("new" to "🆕 Recenti", "old" to "Vecchie", "voti" to "✋ Più segnalate", "com" to "💬 Commentate").forEach { (k, t) -> Pillola(t, ord == k) { ord = k } }
            }
        }
        if (l.isEmpty()) item {
            Column(Modifier.fillMaxWidth().padding(30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🌱", fontSize = 44.sp)
                Testo(if (all.isEmpty() && Store.items.isNotEmpty() && fc != "cassonetto") "Nessun problema segnalato, per ora." else if (Store.items.isEmpty()) (if (Store.offline) "Archivio non raggiungibile: riprova tra poco." else "Carico l'archivio…") else if (fc == "cassonetto") "Nessun cassonetto segnato. Tocca la mappa dove ne vedi uno." else "Nessuna segnalazione trovata.", muto = true)
                Spacer(Modifier.height(8.dp))
                Bottone("➕ Fai tu la prima") { Ui.tab = 2 }
            }
        }
        items(l, key = { it.id }) { s -> SegnRiga(s) { Store.aperta = s.id } }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
fun SegnRiga(s: Segn, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = cs.surfaceContainer, onClick = onClick) {
        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(88.dp).clip(RoundedCornerShape(14.dp)).background(cs.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                Text(s.cat().e, fontSize = 34.sp)
                s.f().firstOrNull()?.let { AsyncImage(img(it, 240), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(s.tit(), color = cs.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${s.cat().e} ${s.cat().t} · ${quando(s.data)}", color = cs.onSurfaceVariant, fontSize = 12.sp, maxLines = 1)
                s.luogo?.takeIf { it.isNotBlank() }?.let { Text("📍 $it", color = cs.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!s.bidone()) Stato(s.stato)
                    Text("✋ ${s.v()}  💬 ${s.c().size}", color = cs.onSurfaceVariant, fontSize = 13.sp)
                }
            }
        }
    }
}

/* ================= dettaglio di una segnalazione ================= */
@Composable
fun Dettaglio(s: Segn, act: MainActivity, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var grande by remember { mutableStateOf<String?>(null) }
    var com by remember { mutableStateOf("") }
    var cnome by remember { mutableStateOf(Store.d.nome) }
    var risolto by remember { mutableStateOf(false) }
    var cfoto by remember { mutableStateOf<List<Pair<String, Bitmap>>>(emptyList()) }
    var invio by remember { mutableStateOf(false) }
    val votato = Store.d.voti.contains(s.id)
    val link = Rete.SITO + "?id=" + java.net.URLEncoder.encode(s.id, "UTF-8")
    Store.ver.intValue

    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = cs.background) {
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("←", Modifier.clickable(onClick = onClose).padding(10.dp).semantics { contentDescription = "Indietro" }, fontSize = 24.sp, color = cs.onSurface)
                    Text("Segnalazione", Modifier.weight(1f), color = cs.onSurface, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    if (!s.bidone()) Stato(s.stato)
                    Spacer(Modifier.width(8.dp))
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (s.f().isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(s.f()) { f ->
                            AsyncImage(img(f), "Foto", Modifier.height(240.dp).widthIn(min = 180.dp, max = 330.dp).clip(RoundedCornerShape(16.dp)).background(cs.surfaceContainerHigh).clickable { grande = f },
                                contentScale = ContentScale.Crop)
                        }
                    }
                    Text(s.tit(), color = cs.onSurface, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Testo("${s.cat().e} ${s.cat().t} · ${quando(s.data)} · da ${s.nome?.ifBlank { null } ?: "Anonimo"}", muto = true, size = 13)
                    s.testo?.takeIf { it.isNotBlank() }?.let { Testo(it, size = 16) }
                    s.luogo?.takeIf { it.isNotBlank() }?.let { Testo("📍 $it", bold = true) }
                    if (s.lat != null && s.lng != null) {
                        Box(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, cs.outline, RoundedCornerShape(14.dp))) {
                            OsmMap(Modifier.fillMaxSize(), centro = org.osmdroid.util.GeoPoint(s.lat, s.lng), zoom = 17.0) { m ->
                                m.overlays.add(pin(m, s.lat, s.lng, s.cat().e, statoCol(s.stato), 38, onClick = null))
                            }
                        }
                    }
                    s.risposta?.takeIf { it.isNotBlank() }?.let {
                        Surface(shape = RoundedCornerShape(12.dp), color = cs.primaryContainer) {
                            Column(Modifier.padding(12.dp)) { Text("Aggiornamento ufficiale", color = cs.onPrimaryContainer, fontWeight = FontWeight.Bold); Text(it, color = cs.onPrimaryContainer) }
                        }
                    }
                    if (Store.d.pin.isNotBlank()) Gestione(s)
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Bottone((if (s.bidone()) "✋ Confermo (${s.v()})" else "✋ Anch'io (${s.v()})"), sec = votato, enabled = !votato && !invio) {
                            invio = true
                            scope.launch {
                                val (it, err) = Rete.azione(JsonObject().apply { addProperty("action", "vote"); addProperty("id", s.id) })
                                invio = false
                                if (it != null) { Store.d.voti.add(s.id); Store.salva(); Store.aggiorna(it); Ui.toast("Grazie, il problema conta di più") } else Ui.toast(err ?: "Errore")
                            }
                        }
                        Bottone("📤 Condividi", sec = true) { Azioni.condividi(ctx, "${s.tit()} – Casteggio Pulita\n$link") }
                        Bottone("✉️ Email ad ASM", sec = true) {
                            Azioni.email(ctx, "info@asmvoghera.it", "Segnalazione Casteggio: ${s.tit()}", buildString {
                                append("Buongiorno,\nsegnalo a Casteggio: ${s.tit()}\n")
                                s.luogo?.takeIf { it.isNotBlank() }?.let { append("Luogo: $it\n") }
                                if (s.lat != null) append("Posizione: https://www.google.com/maps?q=${s.lat},${s.lng}\n")
                                append("\n${s.testo ?: ""}\n\nFoto e dettagli: $link\n\nGrazie.")
                            })
                        }
                        if (s.lat != null && s.lng != null) {
                            Bottone("🗺️ Sulla mappa", sec = true) { onClose(); Mappa.scelto = Luogo(s.tit(), s.luogo ?: "", s.lat, s.lng, s.cat().e); Store.vaiA = doubleArrayOf(s.lat, s.lng, 18.0); Ui.tab = 0 }
                            Bottone("🧭 Vai", sec = true) { Azioni.naviga(ctx, s.lat, s.lng, s.tit()) }
                            Bottone("👀 Street View", sec = true) { Azioni.apri(ctx, "https://www.google.com/maps/@?api=1&map_action=pano&viewpoint=${s.lat},${s.lng}") }
                        }
                    }

                    HorizontalDivider(color = cs.outline)
                    Text("💬 Commenti (${s.c().size})", color = cs.onSurface, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    if (s.c().isEmpty()) Testo("Nessun commento. Scrivi tu il primo.", muto = true)
                    s.c().forEach { k ->
                        Surface(shape = RoundedCornerShape(14.dp), color = cs.surfaceContainer) {
                            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row { Text(k.nome ?: "Anonimo", color = cs.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp); Spacer(Modifier.width(8.dp)); Text(quando(k.data), color = cs.onSurfaceVariant, fontSize = 12.sp) }
                                k.testo?.takeIf { it.isNotBlank() }?.let { Text(it, color = cs.onSurface, fontSize = 15.sp) }
                                if (!k.foto.isNullOrEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    k.foto.forEach { f -> AsyncImage(img(f, 300), null, Modifier.size(80.dp).clip(RoundedCornerShape(10.dp)).clickable { grande = f }, contentScale = ContentScale.Crop) }
                                }
                            }
                        }
                    }
                    Campo("Scrivi un commento", com, "È ancora così? È stato risolto?", righe = 2) { com = it.take(1000) }
                    fun prendi(camera: Boolean) = act.foto(camera) { uris -> scope.launch {
                                val n = withContext(Dispatchers.IO) { uris.mapNotNull { Azioni.fotoDataUrl(ctx, it) } }
                                cfoto = (cfoto + n).take(2); if (uris.size + cfoto.size > 2) Ui.toast("Massimo 2 foto")
                            } }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Bottone("📷 Scatta", Modifier.weight(1f), sec = true) { prendi(true) }
                        Bottone("🖼️ Galleria", Modifier.weight(1f), sec = true) { prendi(false) }
                    }
                    if (!s.bidone()) Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(risolto, { risolto = it }); Text("Per me è risolto (lo conferma chi gestisce)", color = cs.onSurface, modifier = Modifier.clickable { risolto = !risolto })
                    }
                    if (cfoto.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        cfoto.forEachIndexed { i, (_, b) -> Image(b.asImageBitmap(), null, Modifier.size(70.dp).clip(RoundedCornerShape(10.dp)).clickable { cfoto = cfoto.filterIndexed { j, _ -> j != i } }, contentScale = ContentScale.Crop) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Campo("Nome", cnome, "Anonimo", Modifier.weight(1f)) { cnome = it.take(40) }
                        Bottone(if (invio) "…" else "Invia", enabled = !invio) {
                            if (com.isBlank() && cfoto.isEmpty()) { Ui.toast("Scrivi il commento o metti una foto"); return@Bottone }
                            Store.d.nome = cnome.trim(); Store.salva(); invio = true
                            scope.launch {
                                val b = JsonObject().apply {
                                    addProperty("action", "comment"); addProperty("id", s.id); addProperty("testo", com.trim()); addProperty("nome", cnome.trim())
                                    addProperty("risolto", risolto); add("foto", JsonArray().apply { cfoto.forEach { add(it.first) } })
                                }
                                val (it, err) = Rete.azione(b); invio = false
                                if (it != null) { Store.aggiorna(it); com = ""; cfoto = emptyList(); risolto = false; Ui.toast("💬 Commento pubblicato") } else Ui.toast(err ?: "Errore")
                            }
                        }
                    }
                    Spacer(Modifier.height(30.dp))
                }
            }
        }
    }
    grande?.let { f ->
        Dialog({ grande = null }, DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black).clickable { grande = null }, contentAlignment = Alignment.Center) {
                AsyncImage(img(f, 2000), "Foto grande", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                Text("✕", Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp), color = Color.White, fontSize = 26.sp)
            }
        }
    }
}

/* gestione (solo con il PIN: tieni premuto il titolo nella Guida) */
@Composable
fun Gestione(s: Segn) {
    Store.ver.intValue   // se cambiano i dati si ridisegna subito (25/12: restavano le scritte di prima)
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var st by remember { mutableStateOf(s.stato ?: "aperta") }
    var r by remember { mutableStateOf(s.risposta ?: "") }
    Scheda {
        Testo("🔐 Gestione: la vedi solo tu", bold = true)
        fun metti(nuovo: String) { st = nuovo; scope.launch {
            val (it, err) = Rete.azione(JsonObject().apply { addProperty("action", "admin"); addProperty("pin", Store.d.pin); addProperty("id", s.id); addProperty("stato", nuovo); addProperty("risposta", r) })
            if (it != null) { Store.aggiorna(it); Ui.toast(if (nuovo == "risolta") "✅ Chiusa: tutti la vedono risolta" else "Salvato") } else Ui.toast(err ?: "Errore")
        } }
        if (!s.bidone()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Bottone("🔧 Ci lavoro", Modifier.weight(1f), sec = true) { metti("lavorazione") }
            Bottone("✅ Risolta", Modifier.weight(1f)) { metti("risolta") }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { STATI.forEach { (k, v) -> Pillola(v, st == k) { st = k } } }
        Campo("Aggiornamento ufficiale", r, righe = 2) { r = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Bottone("Salva") { scope.launch {
                val (it, err) = Rete.azione(JsonObject().apply { addProperty("action", "admin"); addProperty("pin", Store.d.pin); addProperty("id", s.id); addProperty("stato", st); addProperty("risposta", r) })
                if (it != null) { Store.aggiorna(it); Ui.toast("Salvato") } else Ui.toast(err ?: "Errore")
            } }
            Bottone("Nascondi", sec = true) { Ui.chiedi("Nascondere questa segnalazione?") { scope.launch {
                val (_, err) = Rete.azione(JsonObject().apply { addProperty("action", "admin"); addProperty("pin", Store.d.pin); addProperty("id", s.id); addProperty("nascondi", true) })
                if (err == null) { Store.items = Store.items.filter { it.id != s.id }; Store.salvaArchivio(); Store.aperta = null } else Ui.toast(err)
            } } }
        }
    }
}
