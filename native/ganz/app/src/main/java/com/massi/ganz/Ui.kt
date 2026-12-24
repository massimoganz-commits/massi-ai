package com.massi.ganz

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
    val fondo = Color(0xFF0E0B1A); val pan = Color(0xFF17122B); val pan2 = Color(0xFF1F1838); val linea = Color(0xFF2E2550)
    val testo = Color(0xFFF1EDFF); val mut = Color(0xFFA99FCA); val ac = Color(0xFFA78BFA); val ac2 = Color(0xFF22D3EE)
    val ok = Color(0xFF34D399); val me = Color(0xFF4C2A8C); val scuro = Color(0xFF1A1020); val rosso = Color(0xFFE0626A)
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
            Box(Modifier.padding(pad).fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF1A1035), C.fondo, Color(0xFF0A0814))))) {
                if (act.live.value) Live(act) else Chat(act)
            }
        }
    }
    Ui.domanda?.let { (t, fn) ->
        AlertDialog(onDismissRequest = { Ui.domanda = null }, containerColor = C.pan2, text = { Text(t, fontSize = 16.sp) },
            confirmButton = { TextButton({ Ui.domanda = null; fn() }) { Text("Sì", color = C.ac, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ Ui.domanda = null }) { Text("No", color = C.mut) } })
    }
}

/* ---------- volto del personaggio: respira, si illumina e pulsa con la voce ---------- */
@Composable
fun Volto(size: Dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Store.ver.intValue
    val pp = Cervello.P()
    val parla = Parla.parla.value; val ascolta = (ctx as? MainActivity)?.ascolta?.value == true
    val a = Parla.A.floatValue
    val t = rememberInfiniteTransition(label = "v")
    val ph by t.animateFloat(0f, 6.283f, infiniteRepeatable(tween(7000, easing = LinearEasing)), label = "ph")
    val giro by t.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "giro")
    val alone = if (parla) C.ac else if (ascolta) C.ok else C.ac2.copy(alpha = .5f)
    val glow by animateFloatAsState(if (parla) .4f + minOf(1f, a) * .35f else if (ascolta) .45f else .12f, tween(110), label = "g")
    val sc by animateFloatAsState(1f + (if (parla) minOf(1f, a) * .035f else 0f), tween(80), label = "s")
    Box(modifier.size(size).drawBehind {
        drawCircle(Brush.radialGradient(listOf(alone.copy(alpha = glow), Color.Transparent)), radius = this.size.minDimension * .7f)
    }, contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize(.95f).graphicsLayer { rotationZ = giro }.drawBehind {
            drawCircle(Brush.sweepGradient(listOf(C.ac, C.ac2, Color(0xFFF472B6), C.ac)), radius = this.size.minDimension / 2)
        })
        Box(Modifier.fillMaxSize(.89f).scale(sc).clip(CircleShape).background(C.pan2).semantics { contentDescription = "Volto di ${pp.n}" }, contentAlignment = Alignment.Center) {
            Text(pp.n.take(1), fontSize = (size.value * .35f).sp, color = C.ac, fontWeight = FontWeight.Bold)
            AsyncImage(pp.img, null, Modifier.fillMaxSize().graphicsLayer {
                val k = if (parla || ascolta) 1f else .6f
                scaleX = 1.05f; scaleY = 1.05f
                translationY = (Math.sin(ph * 1.3) * .006 * k * this.size.height).toFloat()
                rotationZ = (Math.sin(ph.toDouble()) * .7 * k).toFloat()
            }, contentScale = ContentScale.Crop)
        }
    }
}

/* scelta del personaggio: tondi con foto, nome e dialetto */
@Composable
fun Personaggi(onScelto: () -> Unit = {}) {
    Store.ver.intValue
    LazyRow(contentPadding = PaddingValues(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(Cervello.PERS) { x ->
            val on = x.id == Store.d.opt.pers
            Column(Modifier.width(78.dp).clip(RoundedCornerShape(16.dp)).background(if (on) C.ac.copy(alpha = .18f) else C.pan)
                .border(1.5.dp, if (on) C.ac else C.linea, RoundedCornerShape(16.dp)).semantics { contentDescription = "Parla con ${x.n}" }
                .clickable { Store.d.opt.pers = x.id; Store.salva(); Parla.dici(x.saluto); onScelto() }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(54.dp).clip(CircleShape).background(C.pan2), contentAlignment = Alignment.Center) {
                    Text(x.n.take(1), color = C.ac, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    AsyncImage(x.img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                Text(x.n, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = C.testo, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                Text(x.c, fontSize = 11.sp, color = C.mut, maxLines = 1)
            }
        }
    }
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
            Text("Ganz", Modifier.weight(1f).padding(start = 12.dp), fontWeight = FontWeight.Bold, fontSize = 24.sp, color = C.testo)
            Etichetta(if (Store.d.opt.voce) "Voce sì" else "Voce no") {
                Tasto(if (Store.d.opt.voce) "🔊" else "🔇", "Risposte a voce", acceso = Store.d.opt.voce) {
                    Store.d.opt.voce = !Store.d.opt.voce; Store.salva(); if (!Store.d.opt.voce) Parla.ferma()
                    Ui.toast(if (Store.d.opt.voce) "Risposte lette a voce" else "Risposte solo scritte")
                }
            }
            Spacer(Modifier.width(6.dp))
            Etichetta("Parla") { Tasto("〰", "Live: parla con ${Cervello.P().n}") { act.iniziaLive() } }
            Spacer(Modifier.width(6.dp))
            Etichetta("Nuova") { Tasto("＋", "Nuova conversazione") { Parla.ferma(); Store.nuova() } }
        }
        // volto e stato
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Volto(92.dp, Modifier.clickable { act.iniziaLive() })
            Column(Modifier.padding(start = 12.dp)) {
                Text(Cervello.P().n + " · " + Cervello.P().c, fontWeight = FontWeight.SemiBold, fontSize = 19.sp)
                Text(when {
                    act.ascolta.value -> "Ti ascolto…"; Parla.stato.value.isNotBlank() -> Parla.stato.value
                    act.pensa.value != null -> act.pensa.value!!; else -> "Tocca il mio volto per parlare"
                }, color = if (act.ascolta.value) C.ok else C.mut, fontSize = 13.sp)
            }
        }
        HorizontalDivider(color = C.linea.copy(alpha = .6f))
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = lista, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (m.isEmpty()) item {
                Store.ver.intValue
                val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY); val sal = if (h < 12) "Buongiorno" else if (h < 18) "Buon pomeriggio" else "Buonasera"
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Fumetto(act, Msg("model", "$sal Massi, sono ${Cervello.P().n}. Chiedimi qualsiasi cosa, a voce o scritta: cerco anche su internet e ti dico le fonti."), salva = false) {}
                    Text("Con chi vuoi parlare?", color = C.mut, fontSize = 13.sp)
                    Personaggi()
                }
            }
            items(m.size) { i -> Fumetto(act, m[i]) { vedi = it } }
            if (act.pensa.value != null) item {
                Row(Modifier.clip(RoundedCornerShape(18.dp)).background(C.pan).border(1.dp, C.linea, RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically) { Puntini(); Text("  " + act.pensa.value!!, color = C.mut, fontSize = 14.sp) }
            }
        }
        // risposte rapide
        val qr = listOf("Buongiorno", "Ultime notizie", "Che tempo fa?", "Timer 5 minuti", "Ricordami alle 18 di chiamare Francesco", "Portami a Pavia",
            "Domani le scuole sono chiuse?", "C'è ghiaccio sulle strade?", "Accendi la torcia", "Apri WhatsApp", "Quanto fa 18 per 23", "Chi è Alessandro Volta?", "Dammi un'idea per un video YouTube", "Quali sono i miei compiti?")
        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(qr) { q ->
                Text(q, Modifier.clip(RoundedCornerShape(50)).background(C.pan).border(1.dp, C.linea, RoundedCornerShape(50)).clickable { act.chiedi(q, false) }
                    .padding(horizontal = 13.dp, vertical = 8.dp), color = C.mut, fontSize = 13.sp)
            }
        }
        if (extra) {
            Row(Modifier.fillMaxWidth().background(C.pan).padding(horizontal = 8.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                Allegato("🖼️", "Foto") { extra = false; act.scegliFoto { u -> val q = t; t = ""; act.conFoto(u, q) } }
                Allegato("📷", "Scatta") { extra = false; act.fotocamera(false) { n -> val q = t; t = ""; act.conFotoSalvata(n, q) } }
                Allegato("📍", "Posizione") { extra = false; act.mandaPosizione() }
                Allegato("🎤", "Vocale") { extra = false; act.registraVocale() }
            }
        }
        // barra di scrittura
        Row(Modifier.fillMaxWidth().background(C.fondo).padding(horizontal = 10.dp, vertical = 8.dp).navigationBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
            Tasto("🎙️", "Parla con ${Cervello.P().n}", tondo = true, acceso = act.ascolta.value, coloreAcceso = C.ok) { act.microfono() }
            Spacer(Modifier.width(6.dp))
            Tasto(if (extra) "✕" else "＋", "Allegati: foto, posizione, vocale", tondo = true, acceso = extra) { extra = !extra }
            Spacer(Modifier.width(6.dp))
            OutlinedTextField(t, { t = it }, Modifier.weight(1f), placeholder = { Text("Scrivi a ${Cervello.P().n}…") }, maxLines = 5, shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = C.pan, unfocusedContainerColor = C.pan, unfocusedBorderColor = C.linea, focusedBorderColor = C.ac))
            Spacer(Modifier.width(6.dp))
            Box(Modifier.size(46.dp).clip(CircleShape).background(if (t.isBlank()) C.pan2 else C.ac).semantics { contentDescription = "Invia" }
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
                    FilledTonalButton({ Ui.toast(if (Vocale.scarica(ctx, Store.f(n), "Ganz_$n", "image/jpeg")) "Foto salvata in Download › Ganz" else "Non riesco a salvarla") }) { Text("⬇ Scarica") }
                    FilledTonalButton({ Vocale.condividi(ctx, Store.f(n), "Ganz_$n", "image/jpeg") }) { Text("↗ Condividi") }
                }
            }
        }
    }
}

@Composable
fun Tasto(e: String, desc: String, tondo: Boolean = false, acceso: Boolean = false, coloreAcceso: Color = C.ac, fn: () -> Unit) {
    val sh = if (tondo) CircleShape else RoundedCornerShape(12.dp)
    Box(Modifier.size(if (tondo) 44.dp else 40.dp).clip(sh).background(if (acceso) coloreAcceso else C.pan).border(1.dp, if (acceso) coloreAcceso else C.linea, sh)
        .semantics { contentDescription = desc }.clickable { fn() }, contentAlignment = Alignment.Center) {
        Text(e, fontSize = 18.sp, color = if (acceso) C.scuro else C.testo)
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
            Column(Modifier.widthIn(max = 310.dp).clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = if (io) 18.dp else 6.dp, bottomEnd = if (io) 6.dp else 18.dp))
                .background(if (io) C.me else C.pan).then(if (io) Modifier else Modifier.border(1.dp, C.linea, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 18.dp)))
                .combinedClickable(onClick = {}, onLongClick = { if (salva) menu = true }).padding(horizontal = 14.dp, vertical = 10.dp)) {
                x.img?.takeIf { it.isNotBlank() }?.let { n ->
                    AsyncImage(Store.f(n), null, Modifier.widthIn(max = 280.dp).heightIn(max = 230.dp).clip(RoundedCornerShape(12.dp)).clickable { apri(n) }, contentScale = ContentScale.Fit)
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
                        Text("⬇ Scarica", Modifier.clickable { Ui.toast(if (Vocale.scarica(ctx, au, "Massi_" + x.audio, "audio/amr")) "Vocale salvato in Download › Ganz" else "Non riesco a salvarlo") }.padding(end = 12.dp, top = 2.dp, bottom = 4.dp), color = C.ac, fontSize = 12.sp)
                        Text("↗ Condividi", Modifier.clickable { Vocale.condividi(ctx, au, "Massi_" + x.audio, "audio/amr") }.padding(top = 2.dp, bottom = 4.dp), color = C.ac, fontSize = 12.sp)
                    }
                }
                Text(x.t, fontSize = if (au != null) 13.sp else 15.sp, lineHeight = 22.sp, color = if (au != null) C.mut else C.testo)
                x.a?.takeIf { it.isNotEmpty() }?.let { az ->
                    FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        az.forEach { a ->
                            Text(a.l, Modifier.clip(RoundedCornerShape(50)).background(C.ac).clickable { act.apri(a.u) }.padding(horizontal = 12.dp, vertical = 6.dp),
                                color = C.scuro, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    if (!io) FlowRow(Modifier.weight(1f)) {
                        val attivo = Parla.suona.value == x.t
                        Text(if (attivo && Parla.stato.value.startsWith("Sta pensando")) "⏳ Preparo…" else if (attivo) "■ Ferma" else "▶ Ascolta", Modifier.padding(top = 6.dp).clickable { if (attivo) Parla.ferma() else Parla.dici(x.t) }, color = C.ac, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(if (prepara) "  ⏳" else "   ⬇ Scarica", Modifier.padding(top = 6.dp).clickable(enabled = !prepara) {
                            prepara = true
                            act.lifecycleScope.launch {
                                val f = Vocale.file(ctx, x.t); prepara = false
                                Ui.toast(if (f != null && Vocale.scarica(ctx, f, "Ganz_" + ORA2.format(Date(if (x.ts > 0) x.ts else System.currentTimeMillis())) + ".wav")) "Vocale salvato in Download › Ganz" else "Non riesco a creare il vocale adesso")
                            }
                        }, color = C.ac, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("   ↗ Condividi", Modifier.padding(top = 6.dp).clickable(enabled = !prepara) {
                            prepara = true
                            act.lifecycleScope.launch {
                                val f = Vocale.file(ctx, x.t); prepara = false
                                if (f != null) Vocale.condividi(ctx, f, "Ganz_" + ORA2.format(Date(if (x.ts > 0) x.ts else System.currentTimeMillis())) + ".wav") else Ui.toast("Non riesco a creare il vocale adesso")
                            }
                        }, color = C.ac, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    } else Spacer(Modifier.weight(1f))
                    if (x.ts > 0) Text(ORA.format(Date(x.ts)), Modifier.padding(top = 6.dp, start = 10.dp), fontSize = 11.sp, color = C.mut, maxLines = 1, softWrap = false)
                }
            }
            DropdownMenu(menu, { menu = false }, containerColor = C.pan2) {
                DropdownMenuItem({ Text("📋 Copia") }, {
                    menu = false; ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Ganz", x.t)); Ui.toast("Copiato")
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
    Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(Cervello.P().n, fontWeight = FontWeight.Bold, fontSize = 26.sp, modifier = Modifier.padding(top = 8.dp))
        Text(when {
            act.ascolta.value -> "🎙️ Ti ascolto…"; Parla.stato.value.isNotBlank() -> Parla.stato.value
            act.pensa.value != null -> act.pensa.value!!; else -> "Live: parla quando vuoi"
        }, color = if (act.ascolta.value) C.ok else C.mut)
        Spacer(Modifier.weight(1f))
        Volto(300.dp, Modifier.clickable { if (act.ascolta.value) Unit else act.ascolta() })
        Spacer(Modifier.height(22.dp))
        val ultimo = if (act.ascolta.value || act.sentito.value.isNotBlank()) act.sentito.value.ifBlank { act.liveTesto.value }
            else Store.chat()?.m?.lastOrNull()?.takeIf { it.r == "model" }?.t ?: act.liveTesto.value
        Text(ultimo, color = C.testo.copy(alpha = .85f), fontSize = 17.sp, textAlign = TextAlign.Center, maxLines = 6, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.heightIn(min = 60.dp).padding(horizontal = 8.dp))
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Button({ if (act.ascolta.value) Unit else act.ascolta() }, Modifier.height(52.dp), shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = C.pan2, contentColor = C.testo)) { Text("🎙️ Parla", fontSize = 16.sp) }
            Button({ act.fineLive() }, Modifier.height(52.dp), shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = C.rosso, contentColor = Color.White)) { Text("Chiudi Live", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        }
        Spacer(Modifier.height(18.dp))
    }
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
                3 -> Elenco(Store.d.mem, "Es. il mio gatto si chiama Pandoro", "Aggiungi", "Cose che Ganz sa di te e usa nelle risposte. In chat: \"ricordati che…\".", "Ancora niente.", spunta = false, inFondo = true)
                else -> Impostazioni(act)
            }
        }
    }
}

@Composable
fun ListaChat(act: MainActivity) {
    val l = Store.d.chats.toList()
    Column {
        Button({ Parla.ferma(); Store.nuova(); act.pannello.value = false }, Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp)) { Text("+ Nuova conversazione", fontWeight = FontWeight.SemiBold) }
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
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.pan2).then(if (cur) Modifier.border(1.dp, C.ac, RoundedCornerShape(12.dp)) else Modifier)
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
        Text("Personaggio", color = C.mut, fontSize = 13.sp)
        Personaggi()
        Text("Voce", color = C.mut, fontSize = 13.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Scelta("✨ Gemini naturale", o.v == "__gemini") { o.v = "__gemini"; prova("Ciao Massi, questa è la mia voce.") }
            Scelta("🎙️ Microsoft naturale (sempre gratis)", o.v != "__gemini") { o.v = "telefono"; prova("Ciao Massi, questa è la mia voce.") }
        }
        if (o.v == "__gemini") {
            Interruttore("Voce del personaggio", "Ogni personaggio ha la sua voce; spenta = scegli tu il timbro", !o.gvFissa) { o.gvFissa = !it; prova(Cervello.P().saluto) }
            if (o.gvFissa) {
                Text("Timbro della voce naturale", color = C.mut, fontSize = 13.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Cervello.VOCI.forEach { (k, n) -> Scelta(n, o.gv == k) { o.gv = k; prova("Ciao Massi, questa è la mia voce.") } }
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
        Text("Ganz usa Gemini e cerca sul web citando le fonti. Chat, note e compiti restano sul tuo telefono. Promemoria e timer suonano anche ad app chiusa.", color = C.mut, fontSize = 12.sp)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun Interruttore(t: String, sub: String, v: Boolean, fn: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.pan2).clickable { fn(!v) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(t, fontWeight = FontWeight.SemiBold); Text(sub, color = C.mut, fontSize = 12.sp) }
        Switch(v, fn, colors = SwitchDefaults.colors(checkedTrackColor = C.ac, checkedThumbColor = Color.White))
    }
}

@Composable
fun Scelta(t: String, on: Boolean, fn: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(if (on) C.ac else C.pan2).clickable { fn() }.padding(horizontal = 14.dp, vertical = 9.dp)) {
        Text(t, color = if (on) C.scuro else C.testo, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
fun Allegato(e: String, n: String, fn: () -> Unit) {
    Column(Modifier.width(56.dp).clip(RoundedCornerShape(12.dp)).semantics { contentDescription = n }.clickable { fn() }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(C.pan2).border(1.dp, C.linea, CircleShape), contentAlignment = Alignment.Center) { Text(e, fontSize = 21.sp) }
        Text(n, fontSize = 11.sp, color = C.mut, textAlign = TextAlign.Center, maxLines = 1)
    }
}
