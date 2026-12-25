package com.massi.scatto

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.roundToInt

/* ================= GALLERIA ================= */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Galleria(act: MainActivity) {
    Store.ver.intValue
    var filtro by remember { mutableStateOf("tutte") }
    val tutte = Store.d.foto.toList()
    val l = if (filtro == "tutte") tutte else tutte.filter { it.cat == filtro }
    LazyVerticalGrid(GridCells.Adaptive(112.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // intestazione con sfumatura e statistiche
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF2B1D0E), Color(0xFF3A2410), Color(0xFF1C1C20))))
                    .border(1.dp, C.acc.copy(alpha = .35f), RoundedCornerShape(26.dp)).padding(18.dp)) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(C.acc, Color(0xFFE5683B)))), contentAlignment = Alignment.Center) {
                                Text("◉", fontSize = 24.sp, color = Color(0xFF2A1A00), fontWeight = FontWeight.Black)
                            }
                            Column(Modifier.padding(start = 12.dp)) {
                                Text("Scatto", fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp)
                                Text("STUDIO FOTOGRAFICO", fontSize = 11.sp, color = C.acc, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        if (tutte.isEmpty()) Text("Scegli le foto: le valuto una per una, trovo le sfocate, gli occhi chiusi e i doppioni, poi le correggi come in uno studio.", color = C.mut, fontSize = 14.sp, lineHeight = 20.sp)
                        else Riepilogo()
                        Spacer(Modifier.height(14.dp))
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brush.horizontalGradient(listOf(C.acc, Color(0xFFE5683B))))
                            .clickable { act.scegliFoto() }.padding(vertical = 14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Text("＋  Aggiungi foto", color = Color(0xFF2A1A00), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                        }
                    }
                }
                if (tutte.isNotEmpty()) {
                    // categorie come tessere colorate
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Tessera("Tutte", "${tutte.size}", "🖼️", C.acc, filtro == "tutte") { filtro = "tutte" }
                        listOf(Triple("buona", "Da tenere", "✅"), Triple("rivedere", "Da rivedere", "🤔"), Triple("scartare", "Da scartare", "🗑️"), Triple("doppione", "Doppioni", "👯"))
                            .forEach { (k, t, e) -> Tessera(t, "${Store.conta(k)}", e, coloreCat(k), filtro == k) { filtro = k } }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Azione("🤖", "Giudizio AI") { act.giudizioAi(l.take(40)) }
                        Azione("📤", "Condividi le buone") {
                            val b = Store.d.foto.filter { it.cat == "buona" }.take(30).map { Uri.parse(it.uri) }
                            if (b.isEmpty()) Ui.toast("Nessuna foto da tenere") else File2.condividi(act, b)
                        }
                        if (filtro == "scartare" || filtro == "doppione") Azione("🧹", "Togli dalla lista") { Ui.chiedi("Togliere ${l.size} foto da Scatto? Restano nella galleria del telefono.") { l.toList().forEach { Store.togli(it) } } }
                    }
                    Text(if (l.isEmpty()) "Nessuna foto in questa categoria" else "Tocca per aprire · tieni premuto per ⭐", color = C.mut, fontSize = 12.sp)
                }
            }
        }
        if (tutte.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.fillMaxWidth().padding(vertical = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🎞️", fontSize = 56.sp)
                Text("Ancora nessuna foto", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(top = 8.dp))
                Text("Puoi anche condividerle a Scatto dalla Galleria o da Google Foto.", color = C.mut, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp, start = 20.dp, end = 20.dp))
            }
        }
        items(l, key = { it.id }) { f -> Store.ver.intValue; Miniatura(f, Modifier.combinedClickable(onClick = { act.aperta.value = f.id },
            onLongClick = { f.preferita = !f.preferita; Store.salva(); Ui.toast(if (f.preferita) "⭐ Aggiunta alle preferite" else "Tolta dalle preferite") })) }
    }
}

@Composable
fun Riepilogo() {
    Store.ver.intValue
    val n = Store.d.foto.size; val b = Store.conta("buona"); val pc = if (n > 0) b.toFloat() / n else 0f
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val st = 9.dp.toPx()
                    drawArc(C.linea, -90f, 360f, false, Offset(st / 2, st / 2), Size(size.width - st, size.height - st), style = Stroke(st))
                    drawArc(C.ok, -90f, 360f * pc, false, Offset(st / 2, st / 2), Size(size.width - st, size.height - st), style = Stroke(st, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("$b", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp); Text("buone", fontSize = 10.sp, color = C.mut) }
            }
            Column(Modifier.padding(start = 14.dp)) {
                Text("$n foto controllate", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("$b da tenere · ${Store.conta("rivedere")} da rivedere · ${Store.conta("scartare")} da scartare · ${Store.conta("doppione")} doppioni", color = C.mut, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun Miniatura(f: Foto, m: Modifier) {
    val c = coloreCat(f.cat)
    Box(m.aspectRatio(1f).clip(RoundedCornerShape(18.dp)).background(C.card2)) {
        AsyncImage(Store.miniatura(f), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, Color(0xAA000000)))))
        Box(Modifier.align(Alignment.BottomStart).padding(7.dp).clip(RoundedCornerShape(50)).background(Color(0xCC111113)).border(1.dp, c.copy(alpha = .8f), RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 3.dp)) {
            val v = f.ai?.let { "%.1f".format(it.voto) } ?: "${f.score}"
            Text((if (f.ai != null) "✦ " else "") + v, color = f.ai?.let { if (it.voto >= 7) C.ok else if (it.voto >= 5) C.mid else C.bad } ?: coloreScore(f.score), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.align(Alignment.TopStart).padding(8.dp).size(10.dp).clip(CircleShape).background(c))
        Row(Modifier.align(Alignment.TopEnd).padding(4.dp)) {
            if (f.grade?.neutro() == false) Text("🎨", fontSize = 13.sp)
            if (f.preferita) Text("⭐", fontSize = 14.sp)
        }
    }
}

@Composable
fun Tessera(t: String, n: String, e: String, c: Color, on: Boolean, fn: () -> Unit) {
    Column(Modifier.width(104.dp).clip(RoundedCornerShape(18.dp)).background(if (on) c.copy(alpha = .22f) else C.card)
        .border(if (on) 2.dp else 1.dp, if (on) c else C.linea, RoundedCornerShape(18.dp)).clickable { fn() }.padding(12.dp)) {
        Text(e, fontSize = 20.sp)
        Text(n, fontSize = 24.sp, fontWeight = FontWeight.Black, color = if (on) c else C.testo)
        Text(t, fontSize = 12.sp, color = C.mut, maxLines = 1)
    }
}

@Composable
fun Azione(e: String, t: String, fn: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(50)).background(C.card).border(1.dp, C.linea, RoundedCornerShape(50)).clickable { fn() }.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(e, fontSize = 15.sp); Text("  $t", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

/* ================= MIGLIORI ================= */
@Composable
fun Migliori(act: MainActivity) {
    Store.ver.intValue
    val l = Store.d.foto.filter { it.cat == "buona" || it.preferita }.sortedByDescending { (it.ai?.voto?.times(10) ?: it.score.toDouble()) + if (it.preferita) 15 else 0 }
    LazyVerticalGrid(GridCells.Fixed(2), Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column { Text("Le migliori", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold); Text("Da tenere e preferite, dalla più bella. Tieni premuto in Foto per mettere ⭐.", color = C.mut, fontSize = 13.sp) }
        }
        if (l.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { Text("Ancora nessuna. Scegli delle foto nella scheda Foto.", color = C.mut, modifier = Modifier.padding(16.dp)) }
        items(l, key = { "m" + it.id }) { f -> Store.ver.intValue;
            Column(Modifier.clip(RoundedCornerShape(14.dp)).background(C.card).clickable { act.aperta.value = f.id }) {
                Miniatura(f, Modifier)
                Text(f.ai?.soggetto?.takeIf { it.isNotBlank() } ?: f.nome, Modifier.padding(8.dp), fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/* ================= OPZIONI ================= */
@Composable
fun Opzioni(act: MainActivity) {
    Store.ver.intValue
    var k by remember { mutableStateOf(Store.d.chiave) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Opzioni", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        Scheda {
            Titoletto("Quanto sono severo")
            Slider(Store.d.severita, { Store.d.severita = it; Store.salva() }, valueRange = .6f..1.5f, colors = SliderDefaults.colors(thumbColor = C.acc, activeTrackColor = C.acc))
            Text(when { Store.d.severita < .85f -> "Buono: scarto solo le foto proprio sbagliate"; Store.d.severita > 1.2f -> "Molto severo: tengo solo le foto ottime"; else -> "Normale" }, color = C.mut, fontSize = 13.sp)
            Text("Vale per le foto che aggiungi da ora.", color = C.mut, fontSize = 12.sp)
        }
        Scheda {
            Titoletto("Intelligenza artificiale")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Giudizio AI automatico sulle nuove foto (prime 40)", Modifier.weight(1f))
                Switch(Store.d.aiAuto, { Store.d.aiAuto = it; Store.salva() }, colors = SwitchDefaults.colors(checkedTrackColor = C.acc))
            }
            Spacer(Modifier.height(8.dp))
            Text("Chiave Gemini gratuita (facoltativa): con la tua chiave l'AI vede la foto direttamente e senza limiti del server comune.", color = C.mut, fontSize = 13.sp)
            OutlinedTextField(k, { k = it.trim() }, Modifier.fillMaxWidth().padding(top = 6.dp), singleLine = true, placeholder = { Text("AIza…") }, visualTransformation = Nascosta)
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bottone("Salva chiave") { Store.d.chiave = k; Store.salva(); Ui.toast("Chiave salvata") }
                Bottone("Prendi la chiave Gemini") { try { act.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))) } catch (_: Exception) {} }
            }
            ChiaviRiserva(C.mut)
            if (Gemini.ultimoErrore.isNotBlank()) Text("Ultimo errore: ${Gemini.ultimoErrore}", color = C.mut, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Scheda {
            Titoletto("Cronologia")
            Text("${Store.d.foto.size} foto in Scatto. Toglierle da qui non le cancella dal telefono.", color = C.mut, fontSize = 13.sp)
            Bottone("🗑️ Svuota Scatto", Modifier.padding(top = 8.dp)) { Ui.chiedi("Togliere tutte le foto da Scatto? Restano nella galleria.") { Store.d.foto.toList().forEach { Store.miniatura(it).delete() }; Store.d.foto.clear(); Store.salva() } }
        }
        Text("Scatto 3.0 nativa — giudizio tecnico e volti sul telefono (ML Kit), giudizio da esperto con Gemini.", color = C.mut, fontSize = 12.sp)
    }
}

/* ================= STUDIO (una foto) ================= */
@Composable
fun Studio(act: MainActivity, f: Foto) {
    Store.ver.intValue   // se cambiano i dati si ridisegna subito (25/12: restavano le scritte di prima)
    var pagina by remember(f.id) { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton({ act.aperta.value = null }) { Text("← Foto", color = C.acc, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.weight(1f))
            val l = Store.d.foto; val i = l.indexOf(f)
            TextButton({ if (i > 0) act.aperta.value = l[i - 1].id }, enabled = i > 0) { Text("‹", fontSize = 24.sp) }
            Text("${i + 1}/${l.size}", color = C.mut, fontSize = 13.sp)
            TextButton({ if (i < l.size - 1) act.aperta.value = l[i + 1].id }, enabled = i < l.size - 1) { Text("›", fontSize = 24.sp) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(16.dp)).background(C.card).padding(4.dp)) {
            listOf("🔍  Valuta", "🎨  Colore", "📣  Social").forEachIndexed { n, t ->
                Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (pagina == n) Brush.horizontalGradient(listOf(C.acc, Color(0xFFE5683B))) else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)))
                    .clickable { pagina = n }.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                    Text(t, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = if (pagina == n) Color(0xFF2A1A00) else C.mut)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        when (pagina) { 0 -> Valuta(act, f); 1 -> ColoreUi(act, f); else -> SocialUi(act, f) }
    }
}

@Composable
fun Grande(f: Foto, max: Int = 1400): Bitmap? {
    val ctx = LocalContext.current
    var b by remember(f.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(f.id) { b = withContext(Dispatchers.IO) { Img.carica(ctx, Uri.parse(f.uri), max) } }
    return b
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Valuta(act: MainActivity, f: Foto) {
    Store.ver.intValue
    val b = Grande(f)
    var lavoro by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.fillMaxWidth().heightIn(min = 200.dp).clip(RoundedCornerShape(16.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
            if (b != null) Image(b.asImageBitmap(), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
            else AsyncImage(Store.miniatura(f), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        }
        Scheda {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${f.score}", fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, color = coloreScore(f.score))
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text("Giudizio tecnico", fontWeight = FontWeight.Bold)
                    Text("${f.w}×${f.h} · ${"%.1f".format(f.w * f.h / 1e6)} MP", color = C.mut, fontSize = 12.sp)
                }
                Etichetta(Store.CAT[f.cat] ?: f.cat, coloreCat(f.cat))
            }
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                f.motivi.forEach { Etichetta(it, C.mut) }
                f.dupOf?.let { Etichetta("👯 Simile a un'altra più nitida", C.blu) }
            }
            Text("Sposta in:", color = C.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Store.CAT.forEach { (k, t) -> Pill(t, f.cat == k) { f.cat = k; f.manuale = true; Store.salva() } }
                Pill(if (f.preferita) "⭐ Preferita" else "☆ Preferita", f.preferita) { f.preferita = !f.preferita; Store.salva() }
            }
        }
        val a = f.ai
        if (a == null) {
            if (lavoro) LinearProgressIndicator(Modifier.fillMaxWidth(), color = C.acc)
            else Bottone("🤖 Analisi completa AI (da esperto)", Modifier.fillMaxWidth(), pieno = true) {
                lavoro = true
                act.lancia {
                    val r = withContext(Dispatchers.IO) { Img.carica(act, Uri.parse(f.uri), 1280) }?.let { Gemini.analizza(it) }
                    if (r != null) { f.ai = r; Store.catDaAi(f); Store.salva() } else Ui.toast("Analisi AI non riuscita: ${Gemini.ultimoErrore}")
                    lavoro = false
                }
            }
        } else {
            Scheda {
                Text("🤖 Giudizio AI: ${"%.1f".format(a.voto)}/10" + when (a.tenere) { true -> " · da tenere"; false -> " · da scartare"; else -> "" }, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp,
                    color = if (a.voto >= 7) C.ok else if (a.voto >= 5) C.mid else C.bad)
                Text(a.giudizio, Modifier.padding(top = 4.dp))
                if (a.soggetto.isNotBlank()) Text("Soggetto: ${a.soggetto}", color = C.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            }
            Scheda {
                listOf("Esposizione" to a.esposizione, "Messa a fuoco" to a.messa_a_fuoco, "Composizione" to a.composizione, "Luce" to a.luce, "Colori" to a.colori)
                    .filter { it.second.isNotBlank() }.forEach { (k, v) -> Text("$k: ", fontWeight = FontWeight.Bold, color = C.acc, fontSize = 14.sp); Text(v, fontSize = 14.sp, modifier = Modifier.padding(bottom = 6.dp)) }
                if (a.occhi_chiusi == true) Text("Occhi chiusi rilevati", color = C.bad, fontWeight = FontWeight.Bold)
            }
            Elenco("👍 Punti forti", a.punti_forti); Elenco("⚠️ Problemi", a.problemi); Elenco("💡 Consigli", a.consigli)
            Scheda {
                val p = a.probabilita_ai.roundToInt()
                Text("🧪 Fatta con l'AI? $p%", fontWeight = FontWeight.Bold)
                LinearProgressIndicator({ p / 100f }, Modifier.fillMaxWidth().padding(vertical = 6.dp), color = if (p > 60) C.bad else if (p > 30) C.mid else C.ok, trackColor = C.linea)
                Text(a.motivi_ai, color = C.mut, fontSize = 13.sp)
            }
            TextButton({ f.ai = null; Store.salva() }) { Text("Rifai l'analisi AI", color = C.mut) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Bottone("📤 Condividi", Modifier.weight(1f)) { File2.condividi(act, listOf(Uri.parse(f.uri))) }
            Bottone("🗑️ Togli", Modifier.weight(1f)) { Ui.chiedi("Togliere questa foto da Scatto? Resta nella galleria.") { act.aperta.value = null; Store.togli(f) } }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
fun Elenco(t: String, l: List<String>) {
    if (l.isEmpty()) return
    Scheda { Text(t, fontWeight = FontWeight.Bold); l.forEach { Text("• $it", fontSize = 14.sp, modifier = Modifier.padding(top = 3.dp)) } }
}

/* ---------- Colore ---------- */
@Composable
fun ColoreUi(act: MainActivity, f: Foto) {
    val ctx = LocalContext.current
    val src = Grande(f, 1100)
    var g by remember(f.id) { mutableStateOf(f.grade?.copia() ?: Grade()) }
    var ver by remember { mutableIntStateOf(0) }
    var out by remember(f.id) { mutableStateOf<Bitmap?>(null) }
    var originale by remember { mutableStateOf(false) }
    var isto by remember { mutableStateOf<Array<IntArray>?>(null) }
    var salvo by remember { mutableStateOf(false) }
    var ritagli by remember { mutableStateOf<List<Pair<String, Bitmap>>?>(null) }
    LaunchedEffect(src, ver) {
        val s = src ?: return@LaunchedEffect
        delay(60)
        val gg = g.copia()
        val r = withContext(Dispatchers.Default) { if (gg.neutro()) s else Colore.applica(s, gg) }
        out = r; isto = withContext(Dispatchers.Default) { Colore.istogramma(r) }
    }
    fun cambia(fn: (Grade) -> Unit) { fn(g); f.grade = g.copia(); ver++ }
    fun salvaStato() { f.grade = g.copia(); Store.salva() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.fillMaxWidth().heightIn(min = 200.dp).clip(RoundedCornerShape(16.dp)).background(Color.Black)
            .pointerInput(Unit) { detectTapGestures(onPress = { originale = true; tryAwaitRelease(); originale = false }) }, contentAlignment = Alignment.Center) {
            val show = if (originale) src else out ?: src
            if (show != null) Image(show.asImageBitmap(), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth) else CircularProgressIndicator(color = C.acc)
            if (originale) Text("ORIGINALE", Modifier.align(Alignment.TopStart).padding(8.dp).background(Color(0xAA000000)).padding(4.dp), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Text("Tieni premuta la foto per vedere l'originale", color = C.mut, fontSize = 12.sp)
        isto?.let { Istogramma(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Bottone("✨ Auto", Modifier.weight(1f), pieno = true) {
                val s = src ?: return@Bottone
                act.lancia { val m = withContext(Dispatchers.Default) { Tecnica.misure(Bitmap.createScaledBitmap(s, 480, (480f * s.height / s.width).roundToInt().coerceAtLeast(1), true)) }; g = Colore.auto(m); salvaStato(); ver++ }
            }
            Bottone("↺ Azzera", Modifier.weight(1f)) { g = Grade(); f.grade = null; Store.salva(); ver++ }
        }
        Scheda {
            Titoletto("Look")
            var anteprime by remember(src) { mutableStateOf<Map<String, Bitmap>>(emptyMap()) }
            LaunchedEffect(src) {
                val s0 = src ?: return@LaunchedEffect
                val p = withContext(Dispatchers.Default) { Bitmap.createScaledBitmap(s0, 150, (150f * s0.height / s0.width).roundToInt().coerceAtLeast(1), true) }
                anteprime = withContext(Dispatchers.Default) { LOOKS.associate { (k, _, lg) -> k to (if (k == "none") p else Colore.applica(p, lg)) } }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LOOKS.forEach { (k, n, lg) ->
                    val on = g.look == k
                    Column(Modifier.width(84.dp).clickable { g = lg.copia().also { it.look = k }; salvaStato(); ver++ }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(84.dp, 64.dp).clip(RoundedCornerShape(12.dp)).background(C.card2).border(if (on) 2.5.dp else 0.dp, if (on) C.acc else Color.Transparent, RoundedCornerShape(12.dp))) {
                            anteprime[k]?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                        }
                        Text(n, fontSize = 11.sp, color = if (on) C.acc else C.mut, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
        Scheda {
            Titoletto("Ruote colore (trascina) · Lift / Gamma / Gain")
            Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                listOf("Ombre" to g.lift, "Medi" to g.gam, "Luci" to g.gain).forEach { (t, r) ->
                    RuotaColore(t, r) { x, y -> cambia { r.x = x; r.y = y } }
                }
            }
            Cursore("Luminosità ombre", g.lift.l, -50f, 50f, { cambia { g -> g.lift.l = it } }, ::salvaStato)
            Cursore("Luminosità medi", g.gam.l, -50f, 50f, { cambia { g -> g.gam.l = it } }, ::salvaStato)
            Cursore("Luminosità luci", g.gain.l, -50f, 50f, { cambia { g -> g.gain.l = it } }, ::salvaStato)
        }
        Scheda {
            Titoletto("Regolazioni")
            Cursore("Esposizione", g.ev, -2f, 2f, { cambia { g -> g.ev = it } }, ::salvaStato, dec = true)
            Cursore("Contrasto", g.con, -100f, 100f, { cambia { g -> g.con = it } }, ::salvaStato)
            Cursore("Alte luci", g.hi, -100f, 100f, { cambia { g -> g.hi = it } }, ::salvaStato)
            Cursore("Ombre", g.sh, -100f, 100f, { cambia { g -> g.sh = it } }, ::salvaStato)
            Cursore("Bianchi", g.wh, -100f, 100f, { cambia { g -> g.wh = it } }, ::salvaStato)
            Cursore("Neri", g.bl, -100f, 100f, { cambia { g -> g.bl = it } }, ::salvaStato)
            Cursore("Temperatura", g.temp, -100f, 100f, { cambia { g -> g.temp = it } }, ::salvaStato)
            Cursore("Tinta", g.tint, -100f, 100f, { cambia { g -> g.tint = it } }, ::salvaStato)
            Cursore("Saturazione", g.sat, -100f, 100f, { cambia { g -> g.sat = it } }, ::salvaStato)
            Cursore("Vividezza", g.vib, -100f, 100f, { cambia { g -> g.vib = it } }, ::salvaStato)
            Cursore("Nitidezza", g.sharp, 0f, 100f, { cambia { g -> g.sharp = it } }, ::salvaStato)
            Cursore("Vignetta", g.vig, 0f, 100f, { cambia { g -> g.vig = it } }, ::salvaStato)
        }
        if (salvo) LinearProgressIndicator(Modifier.fillMaxWidth(), color = C.acc)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Bottone("💾 Salva in galleria", Modifier.weight(1f), pieno = true) {
                salvo = true
                act.lancia {
                    val u = withContext(Dispatchers.Default) { finale(ctx, f)?.let { File2.salvaInGalleria(ctx, it, "Scatto_" + System.currentTimeMillis()) } }
                    salvo = false; Ui.toast(if (u != null) "Salvata in Immagini › Scatto" else "Non riesco a salvarla")
                }
            }
            Bottone("📤 Condividi", Modifier.weight(1f)) {
                salvo = true
                act.lancia {
                    val u = withContext(Dispatchers.Default) { finale(ctx, f, 2400)?.let { File2.perCondividere(ctx, it, "scatto_" + f.id) } }
                    salvo = false; if (u != null) File2.condividi(ctx, listOf(u))
                }
            }
        }
        Scheda {
            Titoletto("📐 Ritagli per i social")
            Text("Centrati sul volto o sul soggetto, con i colori che hai scelto.", color = C.mut, fontSize = 13.sp)
            val r = ritagli
            if (r == null) Bottone("Prepara i ritagli", Modifier.fillMaxWidth().padding(top = 8.dp)) {
                salvo = true
                act.lancia {
                    ritagli = withContext(Dispatchers.Default) { finale(ctx, f, 2400)?.let { b -> Ritagli.FORMATI.map { (n, rr) -> n to Ritagli.taglia(b, rr.first, rr.second, f.volto) } } } ?: emptyList()
                    salvo = false
                }
            } else {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    r.forEach { (n, b) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(b.asImageBitmap(), null, Modifier.height(120.dp).clip(RoundedCornerShape(8.dp)).clickable {
                                File2.condividi(ctx, listOf(File2.perCondividere(ctx, b, "scatto_${f.id}_${n.replace(':', 'x')}")))
                            }, contentScale = ContentScale.Fit)
                            Text(n, fontSize = 12.sp, color = C.mut)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bottone("💾 Salva tutti", Modifier.weight(1f)) {
                        act.lancia { withContext(Dispatchers.IO) { r.forEach { (n, b) -> File2.salvaInGalleria(ctx, b, "Scatto_${n.replace(':', 'x')}_" + System.currentTimeMillis()) } }; Ui.toast("Salvati ${r.size} ritagli in Immagini › Scatto") }
                    }
                    Bottone("📤 Condividi tutti", Modifier.weight(1f)) {
                        File2.condividi(ctx, r.map { (n, b) -> File2.perCondividere(ctx, b, "scatto_${f.id}_${n.replace(':', 'x')}") })
                    }
                }
                Text("Tocca un ritaglio per condividerlo da solo.", color = C.mut, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

/* foto finale con i colori, alla risoluzione più alta possibile senza esaurire la memoria */
fun finale(ctx: Context, f: Foto, max: Int = 4096): Bitmap? {
    val b = Img.carica(ctx, Uri.parse(f.uri), max) ?: return null
    val g = f.grade
    return if (g == null || g.neutro()) b else try { Colore.applica(b, g) } catch (_: OutOfMemoryError) { Img.carica(ctx, Uri.parse(f.uri), 2400)?.let { Colore.applica(it, g) } }
}

@Composable
fun Cursore(t: String, v: Float, min: Float, max: Float, on: (Float) -> Unit, fine: () -> Unit, dec: Boolean = false) {
    Column(Modifier.padding(vertical = 2.dp)) {
        Row { Text(t, Modifier.weight(1f), fontSize = 14.sp); Text(if (dec) "%.2f".format(v) else "${v.roundToInt()}", color = if (v != 0f) C.acc else C.mut, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
        Slider(v, on, valueRange = min..max, onValueChangeFinished = fine, modifier = Modifier.height(30.dp),
            colors = SliderDefaults.colors(thumbColor = C.acc, activeTrackColor = C.acc, inactiveTrackColor = C.linea))
    }
}

@Composable
fun RuotaColore(t: String, r: Ruota, on: (Float, Float) -> Unit) {
    var p by remember(r) { mutableStateOf(Offset(r.x, r.y)) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(92.dp).pointerInput(r) {
            fun set(o: Offset) {
                val c = size.width / 2f; var x = (o.x - c) / c; var y = (o.y - c) / c
                val d = hypot(x, y); if (d > 1f) { x /= d; y /= d }
                p = Offset(x, y); on(x * .6f, y * .6f)
            }
            detectDragGestures(onDragStart = { set(it) }) { ch, _ -> set(ch.position) }
        }.pointerInput(r) { detectTapGestures(onDoubleTap = { p = Offset.Zero; on(0f, 0f) }) }) {
            val c = size.width / 2
            drawCircle(Brush.sweepGradient(listOf(Color.Red, Color.Magenta, Color.Blue, Color.Cyan, Color.Green, Color.Yellow, Color.Red), Offset(c, c)), c, alpha = .55f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFF26262B), Color.Transparent), Offset(c, c), c), c)
            drawCircle(Color.White, 7.dp.toPx(), Offset(c + p.x / .6f * c * .6f, c + p.y / .6f * c * .6f), style = Stroke(2.5f.dp.toPx()))
        }
        Text(t, fontSize = 12.sp, color = C.mut)
    }
}

@Composable
fun Istogramma(h: Array<IntArray>) {
    Canvas(Modifier.fillMaxWidth().height(70.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF0B0B0C))) {
        val mx = h.maxOf { a -> (2 until a.size - 2).maxOf { a[it] } }.coerceAtLeast(1)
        listOf(Color(0xAAFF3B30), Color(0xAA2ECC55), Color(0xAA2F7BFF)).forEachIndexed { k, col ->
            val path = Path().apply {
                moveTo(0f, size.height)
                h[k].forEachIndexed { i, v -> lineTo(i / 63f * size.width, size.height - minOf(1f, v.toFloat() / mx) * (size.height - 4)) }
                lineTo(size.width, size.height); close()
            }
            drawPath(path, col)
        }
    }
}

/* ---------- Social ---------- */
@Composable
fun SocialUi(act: MainActivity, f: Foto) {
    val ctx = LocalContext.current
    Store.ver.intValue
    var lavoro by remember { mutableStateOf(false) }
    val s = f.social
    val tags = s?.hashtag?.joinToString(" ") { "#" + it.removePrefix("#").replace(" ", "") } ?: ""
    fun copia(t: String) { (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("testo", t)); Ui.toast("Copiato") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(Store.miniatura(f), null, Modifier.size(70.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
            Column(Modifier.padding(start = 12.dp)) { Text("📣 Pronta per i social", fontWeight = FontWeight.Bold, fontSize = 17.sp); Text("Titolo, didascalie e hashtag scritti guardando la foto.", color = C.mut, fontSize = 13.sp) }
        }
        if (lavoro) LinearProgressIndicator(Modifier.fillMaxWidth(), color = C.acc)
        if (s == null) Bottone("📣 Scrivi titolo, testi e hashtag", Modifier.fillMaxWidth(), pieno = true) {
            lavoro = true
            act.lancia {
                val r = withContext(Dispatchers.IO) { Img.carica(ctx, Uri.parse(f.uri), 1024) }?.let { Gemini.social(it) }
                if (r != null) { f.social = r; Store.salva() } else Ui.toast("Non riesco a preparare i testi adesso: ${Gemini.ultimoErrore}")
                lavoro = false
            }
        } else {
            Scheda {
                Text(s.titolo, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                if (s.orario.isNotBlank()) Text("🕒 ${s.orario}", color = C.mut, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                if (s.formato.isNotBlank()) Text("📐 ${s.formato}", color = C.mut, fontSize = 13.sp)
            }
            Blocco("Instagram", s.instagram + "\n\n" + tags) { copia(it) }
            Blocco("Facebook", s.facebook) { copia(it) }
            Blocco("TikTok / Reel", s.tiktok + "\n" + tags.split(" ").take(5).joinToString(" ")) { copia(it) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bottone("📤 Foto + testo", Modifier.weight(1f), pieno = true) {
                    act.lancia {
                        val u = withContext(Dispatchers.Default) { finale(ctx, f, 2400)?.let { File2.perCondividere(ctx, it, "scatto_" + f.id) } }
                        if (u != null) { copia(s.instagram + "\n\n" + tags); File2.condividi(ctx, listOf(u), s.instagram + "\n\n" + tags) }
                    }
                }
                Bottone("🔄 Rifai", Modifier.weight(1f)) { f.social = null; Store.salva() }
            }
            Text("Il testo viene anche copiato: se il social non lo prende, incollalo tu.", color = C.mut, fontSize = 12.sp)
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
fun Blocco(t: String, v: String, copia: (String) -> Unit) {
    if (v.isBlank()) return
    Scheda {
        Row(verticalAlignment = Alignment.CenterVertically) { Text(t, Modifier.weight(1f), fontWeight = FontWeight.Bold, color = C.acc); TextButton({ copia(v) }) { Text("📋 Copia") } }
        Text(v.trim(), fontSize = 14.sp, lineHeight = 20.sp)
    }
}
