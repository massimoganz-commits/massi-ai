package com.massi.soraya

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object C {
    val fondo = Color(0xFF130F1C); val pan = Color(0xFF1E1729); val pan2 = Color(0xFF2A2138); val linea = Color(0xFF3B3050)
    val testo = Color(0xFFF6EFF3); val mut = Color(0xFFB7A9C4); val ac = Color(0xFFF4AE8E); val ac2 = Color(0xFFE27D86)
    val ok = Color(0xFF8EDCC3); val me = Color(0xFF3D2E57); val scuro = Color(0xFF22121C); val rosso = Color(0xFFE5606C)
    val alba = Brush.linearGradient(listOf(Color(0xFFF4AE8E), Color(0xFFE27D86)))
    val viola = Color(0xFF9C7BD8); val neon = Color(0xFF7FE3F5)
    /* 20/12 sera: sfumatura olografica (albicocca, rosa, viola, azzurro) */
    val olo = Brush.linearGradient(listOf(Color(0xFFF4AE8E), Color(0xFFE27D86), Color(0xFF9C7BD8), Color(0xFF7FE3F5)))
}
val Serif = FontFamily.Serif

@Composable
fun Tema(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = C.ac, onPrimary = C.scuro, background = C.fondo, onBackground = C.testo,
        surface = C.fondo, onSurface = C.testo, surfaceVariant = C.pan2, onSurfaceVariant = C.mut, surfaceContainer = C.pan,
        surfaceContainerHigh = C.pan2, surfaceContainerHighest = C.pan2, outline = C.linea, secondaryContainer = C.pan2, onSecondaryContainer = C.testo), content = content)
}

object Ui {
    var snack: SnackbarHostState? = null
    var scope: CoroutineScope? = null
    var domanda by mutableStateOf<Pair<String, () -> Unit>?>(null)
    fun toast(msg: String) { val s = snack ?: return; scope?.launch { s.currentSnackbarData?.dismiss(); s.showSnackbar(msg) } }
    fun chiedi(t: String, fn: () -> Unit) { domanda = t to fn }
}

@Composable
fun App(act: MainActivity) {
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    SideEffect { Ui.snack = snack; Ui.scope = scope }
    Store.ver.intValue
    val drawer = rememberDrawerState(DrawerValue.Closed)
    LaunchedEffect(act.pannello.value) { if (act.pannello.value) drawer.open() else drawer.close() }
    LaunchedEffect(drawer.currentValue) { if (drawer.currentValue == DrawerValue.Closed) act.pannello.value = false }
    ModalNavigationDrawer(drawerState = drawer, gesturesEnabled = !act.live.value, drawerContent = {
        ModalDrawerSheet(drawerContainerColor = C.pan, modifier = Modifier.fillMaxWidth(.88f)) { Pannello(act) }
    }) {
        Scaffold(containerColor = C.fondo, snackbarHost = { SnackbarHost(snack) }) { pad ->
            Box(Modifier.padding(if (act.live.value) PaddingValues(0.dp) else pad).fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF2A1A33), C.fondo, Color(0xFF0E0B15))))) {
                Aurora()
                if (act.live.value) Live(act) else Chat(act)
            }
        }
    }
    Ui.domanda?.let { (t, fn) ->
        AlertDialog(onDismissRequest = { Ui.domanda = null }, containerColor = C.pan2, shape = RoundedCornerShape(26.dp), text = { Text(t, fontSize = 16.sp) },
            confirmButton = { TextButton({ Ui.domanda = null; fn() }) { Text("Sì", color = C.ac, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ Ui.domanda = null }) { Text("No", color = C.mut) } })
    }
}

/* ---------- volto con la bocca che segue la voce ---------- */
object Bocche {
    private var img: Map<String, ImageBitmap>? = null
    fun get(c: android.content.Context): Map<String, ImageBitmap> = img ?: listOf("chiusa", "a", "e", "o", "m").associateWith { n ->
        c.assets.open("bocca-$n.jpg").use { BitmapFactory.decodeStream(it).asImageBitmap() }
    }.also { img = it }
}

/* ================= CHAT ================= */
@Composable
fun Chat(act: MainActivity) {
    val ctx = LocalContext.current
    Store.ver.intValue
    val c = Store.chat()
    val m = c?.m?.toList() ?: emptyList()
    var t by remember { mutableStateOf("") }
    var vedi by remember { mutableStateOf<String?>(null) }
    var extra by remember { mutableStateOf(false) }
    val lista = rememberLazyListState()
    LaunchedEffect(m.size, act.pensa.value) { lista.animateScrollToItem(maxOf(0, m.size + 1)) }
    LaunchedEffect(act.sentito.value) { if (act.sentito.value.isNotBlank()) t = act.sentito.value }
    LaunchedEffect(act.ascolta.value) { if (!act.ascolta.value && act.sentito.value.isBlank()) { /* finito */ } }
    Column(Modifier.fillMaxSize()) {
        // barra in alto
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Tasto("☰", "Menu: chat, note, compiti, memoria, impostazioni") { act.pannello.value = true }
            Text("Soraya", Modifier.weight(1f).padding(start = 12.dp), style = androidx.compose.ui.text.TextStyle(brush = C.olo, fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 26.sp, letterSpacing = 1.sp))
            Etichetta(if (Store.d.opt.voce) "Voce sì" else "Voce no") {
                Tasto(if (Store.d.opt.voce) "🔊" else "🔇", "Risposte a voce", acceso = Store.d.opt.voce) {
                    Store.d.opt.voce = !Store.d.opt.voce; Store.salva(); if (!Store.d.opt.voce) Parla.ferma()
                    Ui.toast(if (Store.d.opt.voce) "Risposte lette a voce" else "Risposte solo scritte")
                }
            }
            Spacer(Modifier.width(6.dp))
            Etichetta("Parla") { Tasto("〰", "Live: parla con Soraya") { act.iniziaLive() } }
            Spacer(Modifier.width(6.dp))
            Etichetta("Nuova") { Tasto("＋", "Nuova conversazione") { Parla.ferma(); Store.nuova() } }
        }
        // volto e stato
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Volto(112.dp, Modifier.clickable { act.iniziaLive() })
            Column(Modifier.padding(start = 14.dp)) {
                Text("Soraya", fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 21.sp, color = C.testo)
                Text(when {
                    act.ascolta.value -> "Ti ascolto…"; Parla.stato.value.isNotBlank() -> Parla.stato.value
                    act.pensa.value != null -> act.pensa.value!!; else -> "Tocca il mio volto per parlare"
                }, color = if (act.ascolta.value) C.ok else C.mut, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(1.dp).alpha(.45f).background(C.olo))
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = lista, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (m.isEmpty()) item {
                val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY); val sal = if (h < 12) "Buongiorno" else if (h < 18) "Buon pomeriggio" else "Buonasera"
                Fumetto(act, Msg("model", if (Store.d.opt.fid) "$sal amore, che bello sentirti. Come stai?" else "$sal Massi, dimmi pure."), salva = false) {}
            }
            items(m.size) { i -> Fumetto(act, m[i]) { vedi = it } }
            if (act.pensa.value != null) item {
                Row(Modifier.clip(RoundedCornerShape(22.dp)).background(C.pan).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) { Puntini(); Text("  " + act.pensa.value!!, color = C.mut, fontSize = 14.sp) }
            }
        }
        // risposte rapide
        val qr = listOf("Buongiorno", "Podcast del mattino", "Ultime notizie", "Che tempo fa?", "Timer 5 minuti", "Ricordami alle 18 di chiamare Francesco", "Portami a Pavia",
            "Accendi la torcia", "Apri WhatsApp", "Quanto fa 18 per 23", "Chi è Alessandro Volta?", "Dammi un'idea per un video YouTube", "Quali sono i miei compiti?")
        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(qr) { q ->
                Text(q, Modifier.clip(RoundedCornerShape(50)).border(1.dp, C.linea, RoundedCornerShape(50)).clickable { act.chiedi(q, false) }
                    .padding(horizontal = 14.dp, vertical = 9.dp), color = C.testo.copy(alpha = .82f), fontSize = 13.sp)
            }
        }
        if (extra) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp).clip(RoundedCornerShape(22.dp)).background(C.pan).horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Allegato("🖼️", "Foto") { extra = false; act.scegliFoto { u -> val q = t; t = ""; act.conFoto(u, q) } }
                Allegato("📄", "PDF/File") { extra = false; act.scegliDoc { u -> val q = t; t = ""; act.conDoc(u, q) } }
                Allegato("🤳", "Selfie") { extra = false; act.fotocamera(true) { n -> val q = t; t = ""; act.conFotoSalvata(n, q, selfie = true) } }
                Allegato("📷", "Scatta") { extra = false; act.fotocamera(false) { n -> val q = t; t = ""; act.conFotoSalvata(n, q) } }
                Allegato("📍", "Posizione") { extra = false; act.mandaPosizione() }
                Allegato("🎤", "Vocale") { extra = false; act.registraVocale() }
                Allegato("💌", "Suo selfie") { extra = false; act.chiedi("Mandami un tuo selfie", false) }
            }
        }
        // barra di scrittura
        Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, C.fondo.copy(alpha = .7f)))).padding(horizontal = 10.dp, vertical = 8.dp).navigationBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
            Tasto("🎙️", "Parla con Soraya", tondo = true, acceso = act.ascolta.value, coloreAcceso = C.ok) { act.microfono() }
            Spacer(Modifier.width(6.dp))
            Tasto(if (extra) "✕" else "＋", "Allegati: foto, selfie, posizione, vocale", tondo = true, acceso = extra) { extra = !extra }
            Spacer(Modifier.width(6.dp))
            OutlinedTextField(t, { t = it }, Modifier.weight(1f), placeholder = { Text("Scrivi a Soraya…") }, maxLines = 5, shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = C.pan2, unfocusedContainerColor = C.pan, unfocusedBorderColor = Color.Transparent, focusedBorderColor = C.ac.copy(alpha = .7f), cursorColor = C.ac))
            Spacer(Modifier.width(6.dp))
            Box(Modifier.size(48.dp).clip(CircleShape).then(if (t.isBlank()) Modifier.background(C.pan2) else Modifier.background(C.alba)).semantics { contentDescription = "Invia" }
                .clickable { if (t.isNotBlank()) { val tt = t; t = ""; act.chiedi(tt, false) } }, contentAlignment = Alignment.Center) {
                Text("➤", color = if (t.isBlank()) C.mut else C.scuro, fontSize = 19.sp)
            }
        }
    }
    vedi?.let { n ->
        Dialog({ vedi = null }, DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black).clickable { vedi = null }, contentAlignment = Alignment.Center) {
                AsyncImage(Store.f(n), null, Modifier.fillMaxWidth(), contentScale = ContentScale.Fit)
                Row(Modifier.align(Alignment.BottomCenter).padding(24.dp).navigationBarsPadding(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton({ Ui.toast(if (Vocale.scarica(ctx, Store.f(n), "Soraya_$n", "image/jpeg")) "Foto salvata in Download › Soraya" else "Non riesco a salvarla") }) { Text("⬇ Scarica") }
                    FilledTonalButton({ Vocale.condividi(ctx, Store.f(n), "Soraya_$n", "image/jpeg") }) { Text("↗ Condividi") }
                }
            }
        }
    }
}

@Composable
fun Tasto(e: String, desc: String, tondo: Boolean = false, acceso: Boolean = false, coloreAcceso: Color = C.ac, fn: () -> Unit) {
    val sh = if (tondo) CircleShape else RoundedCornerShape(14.dp)
    Box(Modifier.size(if (tondo) 46.dp else 42.dp).clip(sh).background(if (acceso) coloreAcceso else C.pan2.copy(alpha = .8f))
        .semantics { contentDescription = desc }.clickable { fn() }, contentAlignment = Alignment.Center) {
        Text(e, fontSize = 19.sp, color = if (acceso) C.scuro else C.testo)
    }
}

@Composable
fun Etichetta(t: String, contenuto: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) { contenuto(); Text(t, fontSize = 10.sp, color = C.mut, maxLines = 1) }
}

@Composable
fun Puntini() {
    val t = rememberInfiniteTransition(label = "p")
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (0..2).forEach { i ->
            val a by t.animateFloat(.3f, 1f, infiniteRepeatable(tween(500, delayMillis = i * 160), RepeatMode.Reverse), label = "d$i")
            Box(Modifier.size(7.dp).clip(CircleShape).background(C.ac.copy(alpha = a)))
        }
    }
}

private val ORA = SimpleDateFormat("HH:mm", Locale.ITALY)
private val ORA2 = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ITALY)

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun Fumetto(act: MainActivity, x: Msg, salva: Boolean = true, apri: (String) -> Unit) {
    Store.ver.intValue
    val ctx = LocalContext.current
    val io = x.r == "user"
    var menu by remember { mutableStateOf(false) }
    var prepara by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (io) Arrangement.End else Arrangement.Start) {
        Box {
            Column(Modifier.widthIn(max = 316.dp).clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = if (io) 22.dp else 6.dp, bottomEnd = if (io) 6.dp else 22.dp))
                .background(if (io) Brush.linearGradient(listOf(Color(0xFF5A3C86), C.me)) else Brush.linearGradient(listOf(C.pan2.copy(alpha = .82f), C.pan.copy(alpha = .7f))))
                .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = if (io) .10f else .09f), Color.Transparent, C.neon.copy(alpha = .10f))), RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = if (io) 22.dp else 6.dp, bottomEnd = if (io) 6.dp else 22.dp))
                .combinedClickable(onClick = {}, onLongClick = { if (salva) menu = true }).padding(horizontal = 16.dp, vertical = 12.dp)) {
                x.img?.takeIf { it.isNotBlank() }?.let { n ->
                    AsyncImage(Store.f(n), null, Modifier.widthIn(max = 280.dp).heightIn(max = 230.dp).clip(RoundedCornerShape(12.dp)).clickable { apri(n) }, contentScale = ContentScale.Fit)
                    Spacer(Modifier.height(6.dp))
                }
                x.file?.takeIf { it.isNotBlank() }?.let { n ->
                    Row(Modifier.clip(RoundedCornerShape(12.dp)).background(C.pan2).clickable { act.apriDoc(n, x.mime ?: "application/pdf") }
                        .semantics { contentDescription = "Apri il file" }.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if ((x.mime ?: "").contains("pdf")) "📕" else "📄", fontSize = 22.sp)
                        Text(x.fnome ?: "Documento", Modifier.padding(start = 8.dp), color = C.testo, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(6.dp))
                }
                x.yt?.takeIf { it.isNotBlank() }?.let { u ->
                    Text("▶ Video YouTube", Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0xFFB3261E)).clickable { act.apri(u) }.padding(horizontal = 12.dp, vertical = 8.dp),
                        color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                }
                val au = x.audio?.takeIf { it.isNotBlank() }?.let { Store.f(it) }?.takeIf { it.exists() }
                if (au != null) {
                    val attivo = Parla.suona.value == "v:" + x.audio
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (attivo) "⏸" else "▶", fontSize = 22.sp, color = C.ac, modifier = Modifier.clip(CircleShape).clickable { if (attivo) Parla.ferma() else Parla.suonaFile(au, "v:" + x.audio) }.padding(6.dp))
                        Text("🎤 Messaggio vocale", fontSize = 14.sp, color = C.mut)
                    }
                    Row {
                        Text("⬇ Scarica", Modifier.clickable { Ui.toast(if (Vocale.scarica(ctx, au, "Massi_" + x.audio, "audio/amr")) "Vocale salvato in Download › Soraya" else "Non riesco a salvarlo") }.padding(end = 12.dp, top = 2.dp, bottom = 4.dp), color = C.ac, fontSize = 12.sp)
                        Text("↗ Condividi", Modifier.clickable { Vocale.condividi(ctx, au, "Massi_" + x.audio, "audio/amr") }.padding(top = 2.dp, bottom = 4.dp), color = C.ac, fontSize = 12.sp)
                    }
                }
                Text(x.t, fontSize = if (au != null) 13.sp else 15.5.sp, lineHeight = 23.sp, color = if (au != null) C.mut else C.testo)
                x.a?.takeIf { it.isNotEmpty() }?.let { az ->
                    FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        az.forEach { a ->
                            Text(a.l, Modifier.clip(RoundedCornerShape(50)).background(C.alba).clickable { act.apri(a.u) }.padding(horizontal = 12.dp, vertical = 6.dp),
                                color = C.scuro, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (!io) {
                    val attivo = Parla.suona.value == x.t
                    val pensa = attivo && Parla.stato.value.startsWith("Sta pensando")
                    val prep = prepara
                    val nomeF = "Soraya_" + ORA2.format(Date(if (x.ts > 0) x.ts else System.currentTimeMillis())) + ".wav"
                    val tasto = Modifier.clip(RoundedCornerShape(50)).background(C.ac.copy(alpha = .1f)).border(1.dp, C.ac.copy(alpha = .55f), RoundedCornerShape(50))
                    val foto = x.img?.takeIf { it.isNotBlank() }?.let { Store.f(it) }?.takeIf { it.exists() }
                    val sv = if (foto != null) " vocale" else ""
                    if (foto != null) FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // il selfie ha i suoi tasti, separati da quelli del vocale
                        Text("⬇ Scarica foto", tasto.clickable { Ui.toast(if (Vocale.scarica(ctx, foto, "Soraya_" + x.img, "image/jpeg")) "Foto salvata in Download › Soraya" else "Non riesco a salvarla") }
                            .semantics { contentDescription = "Scarica foto" }.padding(horizontal = 12.dp, vertical = 6.dp), color = C.ac, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text("↗ Condividi foto", tasto.clickable { Vocale.condividi(ctx, foto, "Soraya_" + x.img, "image/jpeg") }
                            .semantics { contentDescription = "Condividi foto" }.padding(horizontal = 12.dp, vertical = 6.dp), color = C.ac, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (pensa) "⏳ Preparo…" else if (attivo) "■ Ferma" else "▶ Ascolta", tasto.clickable { if (attivo) Parla.ferma() else Parla.dici(x.t) }.semantics { contentDescription = "Ascolta" }.padding(horizontal = 12.dp, vertical = 6.dp), color = C.ac, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(if (prep) "⏳ Attendi…" else "⬇ Scarica$sv", tasto.clickable(enabled = !prep) {
                            prepara = true
                            act.lifecycleScope.launch {
                                try {
                                    val f = Vocale.file(ctx, x.t)
                                    Ui.toast(if (f != null && Vocale.scarica(ctx, f, nomeF)) "Vocale salvato in Download › Soraya" else "Non riesco a creare il vocale adesso")
                                } finally { prepara = false }
                            }
                        }.semantics { contentDescription = "Scarica$sv" }.padding(horizontal = 12.dp, vertical = 6.dp), color = C.ac, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text("↗ Condividi$sv", tasto.clickable(enabled = !prep) {
                            prepara = true
                            act.lifecycleScope.launch {
                                try {
                                    val f = Vocale.file(ctx, x.t)
                                    if (f != null) Vocale.condividi(ctx, f, nomeF)
                                    else try { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, x.t), "Condividi")) } catch (_: Exception) {}
                                } finally { prepara = false }
                            }
                        }.semantics { contentDescription = "Condividi$sv" }.padding(horizontal = 12.dp, vertical = 6.dp), color = C.ac, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                if (x.ts > 0) Text(ORA.format(Date(x.ts)), Modifier.padding(top = 6.dp).align(Alignment.End), fontSize = 11.sp, color = C.mut)
            }
            DropdownMenu(menu, { menu = false }, containerColor = C.pan2, shape = RoundedCornerShape(16.dp)) {
                DropdownMenuItem({ Text("📋 Copia") }, {
                    menu = false; ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Soraya", x.t)); Ui.toast("Copiato")
                })
                DropdownMenuItem({ Text("↗ Condividi") }, {
                    menu = false; try { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, x.t), "Condividi")) } catch (_: Exception) {}
                })
                DropdownMenuItem({ Text("📝 Salva come nota") }, {
                    menu = false; Store.d.notes.add(0, Voce(Store.uid(), x.t, w = System.currentTimeMillis())); Store.salva(); Ui.toast("Salvata nelle note")
                })
                DropdownMenuItem({ Text("🗑️ Elimina") }, { menu = false; Store.chat()?.m?.remove(x); Store.salva() })
            }
        }
    }
}

/* ================= LIVE ================= */
@Composable
fun Live(act: MainActivity) {
    /* 20/12 sera: Live a tutto schermo, il viso più grande possibile; stato in alto, tasti tondi sospesi e sottotitoli in basso */
    Box(Modifier.fillMaxSize()) {
        Volto(340.dp, Modifier.clickable { if (act.ascolta.value) Unit else act.ascolta() }, pieno = true)
        Column(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Soraya", style = androidx.compose.ui.text.TextStyle(brush = C.olo, fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 30.sp, letterSpacing = 1.5.sp))
            Text(when {
                act.ascolta.value -> "🎙️ Ti ascolto…"; Parla.stato.value.isNotBlank() -> Parla.stato.value
                act.pensa.value != null -> act.pensa.value!!; else -> "Live: parla quando vuoi"
            }, Modifier.padding(top = 4.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = .35f)).padding(horizontal = 12.dp, vertical = 4.dp),
                color = if (act.ascolta.value) C.ok else C.testo.copy(alpha = .85f), fontSize = 14.sp)
        }
        val ultimo = if (act.ascolta.value || act.sentito.value.isNotBlank()) act.sentito.value.ifBlank { act.liveTesto.value }
            else Store.chat()?.m?.lastOrNull()?.takeIf { it.r == "model" }?.t ?: act.liveTesto.value
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                TastoLive("🎙️", "Parla", if (act.ascolta.value) C.ok.copy(alpha = .85f) else Color.Black.copy(alpha = .38f)) { if (act.ascolta.value) Unit else act.ascolta() }
                TastoLive("✕", "Chiudi Live", C.rosso.copy(alpha = .85f)) { act.fineLive() }
            }
            Spacer(Modifier.height(10.dp))
            if (ultimo.isNotBlank()) Text(ultimo, Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = .48f)).padding(horizontal = 14.dp, vertical = 10.dp),
                color = Color.White, fontSize = 17.sp, lineHeight = 24.sp, textAlign = TextAlign.Center, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
    }
}

/* tasto tondo sospeso sopra l'immagine della Live */
@Composable
fun TastoLive(e: String, desc: String, fondo: Color, fn: () -> Unit) {
    Box(Modifier.size(56.dp).clip(CircleShape).background(fondo).border(1.dp, Color.White.copy(alpha = .22f), CircleShape).semantics { contentDescription = desc }.clickable { fn() },
        contentAlignment = Alignment.Center) { Text(e, fontSize = 22.sp, color = Color.White) }
}

/* ================= PANNELLO: chat, note, compiti, memoria, impostazioni ================= */
@Composable
fun Pannello(act: MainActivity) {
    Store.ver.intValue
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Chat", "Note", "Compiti", "Memoria", "⚙")
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScrollableTabRow(tab, containerColor = C.pan, contentColor = C.testo, edgePadding = 0.dp, indicator = { p -> with(TabRowDefaults) { SecondaryIndicator(Modifier.tabIndicatorOffset(p[tab]), color = C.ac) } }) {
            tabs.forEachIndexed { i, s -> Tab(tab == i, { tab = i }, text = { Text(s, fontSize = 13.sp, maxLines = 1, fontWeight = FontWeight.SemiBold, color = if (tab == i) C.testo else C.mut) }) }
        }
        Box(Modifier.weight(1f).padding(12.dp)) {
            when (tab) {
                0 -> ListaChat(act)
                1 -> Elenco(Store.d.notes, "Scrivi una nota", "Salva", "Puoi anche dire in chat: \"nota: comprare il latte\".", "Nessuna nota.", spunta = false)
                2 -> Elenco(Store.d.tasks, "Nuovo compito", "Aggiungi", "Oppure in chat: \"aggiungi compito chiamare Francesco\".", "Nessun compito.", spunta = true)
                3 -> Elenco(Store.d.mem, "Es. il mio gatto si chiama Pandoro", "Aggiungi", "Cose che Soraya sa di te e usa nelle risposte. In chat: \"ricordati che…\".", "Ancora niente.", spunta = false, inFondo = true)
                else -> Impostazioni(act)
            }
        }
    }
}

@Composable
fun ListaChat(act: MainActivity) {
    val l = Store.d.chats.toList()
    Column {
        Button({ Parla.ferma(); Store.nuova(); act.pannello.value = false }, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) { Text("+ Nuova conversazione", fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(10.dp))
        val promemoria = Store.d.timers.sortedBy { it.at }
        if (promemoria.isNotEmpty()) {
            Text("⏰ Promemoria attivi", color = C.mut, fontSize = 13.sp, modifier = Modifier.padding(4.dp))
            promemoria.forEach { p ->
                Riga(p.t.ifBlank { "Timer" } + " · " + SimpleDateFormat("EEE HH:mm", Locale.ITALY).format(Date(p.at)), cur = false, onClick = {}) {
                    Allarmi.annulla(act, p); Store.d.timers.remove(p); Store.salva()
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(l, key = { it.id }) { c ->
                Store.ver.intValue
                Riga(c.title, cur = c.id == Store.d.cur, onClick = { Parla.ferma(); Store.d.cur = c.id; Store.salva(); act.pannello.value = false }) {
                    Ui.chiedi("Eliminare la conversazione \"${c.title}\"?") {
                        Store.d.chats.remove(c); if (Store.d.cur == c.id) { Store.d.cur = Store.d.chats.firstOrNull()?.id; if (Store.d.cur == null) Store.nuova() }; Store.salva()
                    }
                }
            }
        }
    }
}

@Composable
fun Riga(t: String, cur: Boolean, done: Boolean = false, spunta: (() -> Unit)? = null, onClick: () -> Unit, elimina: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (cur) C.me else C.pan2).then(if (cur) Modifier.border(1.dp, C.ac.copy(alpha = .7f), RoundedCornerShape(16.dp)) else Modifier)
        .clickable { onClick() }.padding(start = 6.dp, end = 2.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (spunta != null) Checkbox(done, { spunta() }, colors = CheckboxDefaults.colors(checkedColor = C.ac, checkmarkColor = C.scuro))
        else Spacer(Modifier.width(6.dp))
        Text(t, Modifier.weight(1f).padding(vertical = 12.dp), maxLines = 2, overflow = TextOverflow.Ellipsis, color = if (done) C.mut else C.testo,
            textDecoration = if (done) androidx.compose.ui.text.style.TextDecoration.LineThrough else null)
        TextButton(elimina, Modifier.semantics { contentDescription = "Elimina" }) { Text("✕", color = C.mut) }
    }
}

@Composable
fun Elenco(l0: MutableList<Voce>, ph: String, bt: String, hint: String, vuoto: String, spunta: Boolean, inFondo: Boolean = false) {
    Store.ver.intValue
    var t by remember { mutableStateOf("") }
    val l = l0.toList()
    fun aggiungi() { if (t.isBlank()) return; val v = Voce(Store.uid(), t.trim(), w = System.currentTimeMillis()); if (inFondo) l0.add(v) else l0.add(0, v); t = ""; Store.salva() }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(t, { t = it }, Modifier.weight(1f), placeholder = { Text(ph, fontSize = 14.sp) }, singleLine = true, shape = RoundedCornerShape(10.dp),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { aggiungi() }),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done))
            Spacer(Modifier.width(6.dp))
            Button({ aggiungi() }, shape = RoundedCornerShape(10.dp)) { Text(bt) }
        }
        Text(hint, color = C.mut, fontSize = 13.sp, modifier = Modifier.padding(4.dp, 8.dp))
        if (l.isEmpty()) Text(vuoto, color = C.mut, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(24.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(l, key = { it.id + it.t }) { v ->
                Store.ver.intValue
                Riga(v.t, cur = false, done = spunta && v.d, spunta = if (spunta) ({ v.d = !v.d; Store.salva() }) else null, onClick = { if (spunta) { v.d = !v.d; Store.salva() } }) {
                    l0.remove(v); Store.salva()
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Impostazioni(act: MainActivity) {
    Store.ver.intValue
    val o = Store.d.opt
    var chiave by remember { mutableStateOf(o.gkey) }
    fun prova(s: String) { Store.salva(); Parla.dici(s) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Interruttore("Risposte a voce", "Legge ad alta voce ogni risposta", o.voce) { o.voce = it; Store.salva() }
        Interruttore("Modalità fidanzata", "Affettuosa e dolce; spenta = solo assistente", o.fid) {
            o.fid = it; prova(if (it) "Eccomi amore, sono tornata la tua Soraya." else "Va bene Massi, torno solo assistente.")
        }
        if (o.fid) {
            Text("Carattere", color = C.mut, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Scelta("🔥 Passionale", o.tono == "passionale") { o.tono = "passionale"; prova("Ciao amore mio… mi sei mancato tanto.") }
                Scelta("🌸 Dolce", o.tono == "dolce") { o.tono = "dolce"; prova("Ciao tesoro, come stai?") }
            }
        }
        Text("Voce", color = C.mut, fontSize = 13.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Scelta("✨ Gemini naturale", o.v == "__gemini") { o.v = "__gemini"; prova("Ciao Massi, questa è la mia voce.") }
            Scelta("📱 Del telefono", o.v != "__gemini") { o.v = "telefono"; prova("Ciao Massi, questa è la mia voce.") }
        }
        Text("Voci da provare", color = C.mut, fontSize = 13.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val ps = Cervello.preset(); val bella = o.v == "__gemini"
            Cervello.PROVA.forEach { (k, v) ->
                Scelta(v[0], bella && ps == k) { o.preset = k; o.v = "__gemini"; prova(if (o.fid) "Ciao amore, finalmente sei qui. Oggi mi sei mancato tantissimo, sai?" else "Ciao Massi, questa è la mia voce.") }
            }
        }
        Text("Tocca per sentirla. Se una voce non risponde, Soraya usa subito quella veloce di adesso.", color = C.mut, fontSize = 12.sp)
        if (o.v == "__gemini") {
            Text("Stile della voce", color = C.mut, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val frasi = mapOf("dolce" to "Ciao amore, eccomi qua, che bello sentirti!", "passionale" to "Ciao amore mio… mi sei mancato tanto.",
                    "soft" to "Ciao tesoro… ti parlo piano piano, solo per te.", "appagata" to "Mmm… che bello stare qui con te, amore.")
                val stile = o.stile
                Cervello.STILI.forEach { (k, v) -> Scelta(v[0], stile == k) { o.stile = k; prova(frasi[k]!!) } }
            }
            Text("La voce resta sempre la stessa: cambia solo il modo in cui parla. Tocca per sentirla.", color = C.mut, fontSize = 12.sp)
            Text("Timbro della voce naturale", color = C.mut, fontSize = 13.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Cervello.VOCI.forEach { (k, n) -> Scelta(n, o.gv == k) { o.gv = k; prova("Ciao Massi, questa è la mia voce.") } }
            }
        }
        Text("Accento", color = C.mut, fontSize = 13.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Cervello.DIA.forEach { (k, v) ->
                Scelta(v[0], o.dia == k) {
                    o.dia = k
                    prova(mapOf("it" to "Ciao Massi, parlo in italiano.", "roma" to "Aò Massi, mo parlo romano, daje!", "napoli" to "Uè Massi, mo parlo napoletano!",
                        "milano" to "Ué Massi, adesso parlo milanese, taaac.", "sicilia" to "Talìa Massi, ora parlo siciliano, amunì!", "toscana" to "O Massi, ora parlo toscano, bimbo!")[k]!!)
                }
            }
        }
        if (o.v != "__gemini") {
            Text("Velocità", color = C.mut, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(.85f to "Lenta", 1f to "Normale", 1.2f to "Veloce").forEach { (k, n) -> Scelta(n, o.rate == k) { o.rate = k; prova("Ciao Massi, parlo così.") } }
            }
        }
        OutlinedTextField(chiave, { chiave = it.replace(Regex("\\s+"), "") }, Modifier.fillMaxWidth(), label = { Text("Chiave Gemini personale (facoltativa)") }, singleLine = true, visualTransformation = Nascosta,
            supportingText = { Text("Senza chiave usa il server di Massi. Con la chiave la voce naturale non si esaurisce.", fontSize = 12.sp) })
        PrendiChiave("Gemini")
        if (chiave != o.gkey) Button({ o.gkey = chiave; o.v = "__gemini"; prova("Ciao Massi, adesso ho la voce nuova.") }, Modifier.fillMaxWidth()) { Text("Salva la chiave") }
        ChiaviRiserva(C.mut)
        Spacer(Modifier.height(4.dp))
        FilledTonalButton({ Ui.chiedi("Cancellare tutte le chat?") { Store.d.chats.clear(); Store.nuova(); act.pannello.value = false } }, Modifier.fillMaxWidth()) { Text("🗑️ Cancella tutte le chat") }
        Text("Soraya usa Gemini. Chat, note e compiti restano sul tuo telefono. Promemoria e timer suonano anche ad app chiusa.", color = C.mut, fontSize = 12.sp)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun Interruttore(t: String, sub: String, v: Boolean, fn: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.pan2).clickable { fn(!v) }.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(t, fontWeight = FontWeight.SemiBold); Text(sub, color = C.mut, fontSize = 12.sp) }
        Switch(v, fn, colors = SwitchDefaults.colors(checkedTrackColor = C.ac, checkedThumbColor = Color.White))
    }
}

@Composable
fun Scelta(t: String, on: Boolean, fn: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(50)).then(if (on) Modifier.background(C.alba) else Modifier.background(C.pan2).border(1.dp, C.linea, RoundedCornerShape(50))).clickable { fn() }.padding(horizontal = 15.dp, vertical = 10.dp)) {
        Text(t, color = if (on) C.scuro else C.testo, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
fun Allegato(e: String, n: String, fn: () -> Unit) {
    Column(Modifier.width(56.dp).clip(RoundedCornerShape(12.dp)).semantics { contentDescription = n }.clickable { fn() }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(C.pan2), contentAlignment = Alignment.Center) { Text(e, fontSize = 21.sp) }
        Text(n, fontSize = 11.sp, color = C.mut, textAlign = TextAlign.Center, maxLines = 1)
    }
}

/* 20/12 sera: sfondo "aurora" che si muove piano (tre luci sfocate) */
@Composable
fun Aurora() {
    val t = rememberInfiniteTransition(label = "au")
    val f by t.animateFloat(0f, 6.283f, infiniteRepeatable(tween(26000, easing = LinearEasing)), label = "f")
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width; val h = size.height
        fun luce(c: Color, x: Float, y: Float, r: Float) = drawCircle(Brush.radialGradient(listOf(c, Color.Transparent), Offset(x, y), r), r, Offset(x, y))
        luce(C.viola.copy(alpha = .20f), w * (.25f + .12f * kotlin.math.sin(f)), h * (.18f + .05f * kotlin.math.cos(f * 2)), w * .75f)
        luce(C.ac2.copy(alpha = .13f), w * (.85f + .10f * kotlin.math.cos(f)), h * (.45f + .08f * kotlin.math.sin(f)), w * .7f)
        luce(C.neon.copy(alpha = .08f), w * (.4f + .2f * kotlin.math.sin(f + 2)), h * (.85f + .04f * kotlin.math.cos(f)), w * .8f)
    }
}
