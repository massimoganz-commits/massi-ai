package com.massi.erika

import android.net.Uri
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object C {
    val fondo = Color(0xFF1A1024); val barra = Color(0xFF2A1638); val mia = Color(0xFF7B3FA8); val sua = Color(0xFF2E2140)
    val rosa = Color(0xFFFF7EB6); val viola = Color(0xFFB57BFF); val testo = Color(0xFFFFF3FA); val mut = Color(0xFFC8B4D6); val linea = Color(0xFF3B2A4F)
    val verde = Color(0xFF34D399); val rosso = Color(0xFFFF5470)
}

@Composable
fun Tema(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = C.rosa, onPrimary = Color(0xFF3A0020), background = C.fondo, onBackground = C.testo,
        surface = C.fondo, onSurface = C.testo, surfaceVariant = C.sua, onSurfaceVariant = C.mut, surfaceContainer = C.barra,
        surfaceContainerHigh = C.sua, surfaceContainerHighest = C.sua, outline = C.linea, secondaryContainer = C.sua), content = content)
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
    Scaffold(containerColor = C.fondo, snackbarHost = { SnackbarHost(snack) }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (act.schermo.value) {
                "impostazioni" -> Impostazioni(act)
                "voce", "video" -> Chiamata(act, act.schermo.value == "video")
                else -> Chat(act)
            }
        }
    }
    Ui.domanda?.let { (t, fn) ->
        AlertDialog(onDismissRequest = { Ui.domanda = null }, containerColor = C.barra, text = { Text(t, fontSize = 16.sp) },
            confirmButton = { TextButton({ Ui.domanda = null; fn() }) { Text("Sì", color = C.rosa, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ Ui.domanda = null }) { Text("No", color = C.mut) } })
    }
}

@Composable
fun Avatar(size: Dp, modifier: Modifier = Modifier) {
    val f = Store.d.foto
    Box(modifier.size(size).clip(CircleShape).background(Brush.linearGradient(listOf(C.rosa, C.viola))), contentAlignment = Alignment.Center) {
        if (f.isNotBlank() && Store.f(f).exists()) AsyncImage(Store.f(f), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(Store.d.opt.lei.take(1), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = (size.value / 2.2).sp)
    }
}

private val ORA = SimpleDateFormat("HH:mm", Locale.ITALY)
private val GIORNO = SimpleDateFormat("EEEE d MMMM", Locale.ITALY)
fun ora(ts: Long): String = ORA.format(Date(ts))
fun durata(s: Double): String { val t = s.toInt(); return "%d:%02d".format(t / 60, t % 60) }

/* ================= CHAT ================= */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Chat(act: MainActivity) {
    val ctx = LocalContext.current
    Store.ver.intValue
    val m = Store.d.m.toList()
    var t by remember { mutableStateOf("") }
    var vedi by remember { mutableStateOf<String?>(null) }
    val lista = rememberLazyListState()
    LaunchedEffect(m.size, act.scrive.value, act.registra.value) { if (m.isNotEmpty()) lista.animateScrollToItem(m.size) }
    Column(Modifier.fillMaxSize()) {
        // intestazione
        Row(Modifier.fillMaxWidth().background(C.barra).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(44.dp, Modifier.clickable { act.schermo.value = "impostazioni" })
            Column(Modifier.weight(1f).padding(start = 10.dp).clickable { act.schermo.value = "impostazioni" }) {
                Text(Store.d.opt.lei, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(when { act.scrive.value -> "sta scrivendo…"; act.registra.value -> "sta registrando un vocale…"; else -> "online" },
                    color = if (act.scrive.value || act.registra.value) C.rosa else C.mut, fontSize = 13.sp)
            }
            IconButton({ act.conPermessi(true) { act.schermo.value = "video" } }) { Text("📹", Modifier.semantics { contentDescription = "Videochiamata" }, fontSize = 22.sp) }
            IconButton({ act.conPermessi(false) { act.schermo.value = "voce" } }) { Text("📞", Modifier.semantics { contentDescription = "Chiamata" }, fontSize = 22.sp) }
            IconButton({ act.schermo.value = "impostazioni" }) { Text("⋮", Modifier.semantics { contentDescription = "Impostazioni" }, fontSize = 24.sp, color = C.mut) }
        }
        BarraFerma()
        LazyColumn(Modifier.weight(1f).fillMaxWidth().background(Brush.verticalGradient(listOf(C.fondo, Color(0xFF221432)))), state = lista,
            contentPadding = PaddingValues(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (m.isEmpty()) item {
                Text("🔒 La chat resta solo sul tuo telefono. ${Store.d.opt.lei} è un'intelligenza artificiale.", color = C.mut, fontSize = 13.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(20.dp))
            }
            items(m.size) { i ->
                val x = m[i]
                if (i == 0 || GIORNO.format(Date(m[i - 1].ts)) != GIORNO.format(Date(x.ts)))
                    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                        Text(GIORNO.format(Date(x.ts)).replaceFirstChar { it.uppercase() }, Modifier.clip(RoundedCornerShape(10.dp)).background(C.sua).padding(horizontal = 10.dp, vertical = 4.dp), fontSize = 12.sp, color = C.mut)
                    }
                Fumetto(act, x) { vedi = it }
            }
            if (act.scrive.value || act.registra.value) item {
                Box(Modifier.clip(RoundedCornerShape(16.dp)).background(C.sua).padding(horizontal = 14.dp, vertical = 10.dp)) { Puntini() }
            }
        }
        // barra di scrittura
        Row(Modifier.fillMaxWidth().background(C.barra).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ act.scegliFoto(false) { l -> act.lancia { val n = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Store.daUri(ctx, l[0], Store.id("i") + ".jpg") }; if (n != null) { val tt = t; t = ""; act.invia(tt, n) } } } }) { Text("＋", fontSize = 24.sp, color = C.rosa) }
            OutlinedTextField(t, { t = it }, Modifier.weight(1f), placeholder = { Text("Messaggio") }, maxLines = 5, shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = C.sua, unfocusedContainerColor = C.sua, unfocusedBorderColor = Color.Transparent, focusedBorderColor = C.viola))
            if (t.isBlank()) IconButton({ act.detta() }) { Text("🎙️", fontSize = 22.sp) }
            else IconButton({ val tt = t; t = ""; act.invia(tt) }) {
                Box(Modifier.size(42.dp).clip(CircleShape).background(C.rosa), contentAlignment = Alignment.Center) { Text("➤", color = Color.White, fontSize = 18.sp) }
            }
        }
    }
    vedi?.let { n ->
        Dialog({ vedi = null }, DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black).clickable { vedi = null }, contentAlignment = Alignment.Center) {
                AsyncImage(Store.f(n), null, Modifier.fillMaxWidth(), contentScale = ContentScale.Fit)
                Row(Modifier.align(Alignment.BottomCenter).padding(24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton({ Ui.toast(if (Condividi.scarica(ctx, Store.f(n), n)) "Salvata in Download › Erika" else "Non riesco a salvarla") }) { Text("⬇ Scarica") }
                    FilledTonalButton({ Condividi.file(ctx, Store.f(n), "image/jpeg") }) { Text("↗ Condividi") }
                }
            }
        }
    }
}

@Composable
fun Puntini() {
    val t = rememberInfiniteTransition(label = "p")
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (0..2).forEach { i ->
            val a by t.animateFloat(.3f, 1f, infiniteRepeatable(tween(500, delayMillis = i * 160), RepeatMode.Reverse), label = "d$i")
            Box(Modifier.size(8.dp).clip(CircleShape).background(C.mut.copy(alpha = a)))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Fumetto(act: MainActivity, x: Msg, apri: (String) -> Unit) {
    Store.ver.intValue
    val ctx = LocalContext.current
    val io = x.da == "io"
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (io) Arrangement.End else Arrangement.Start) {
        Column(Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = if (io) 16.dp else 4.dp, bottomEnd = if (io) 4.dp else 16.dp))
            .background(if (io) C.mia else C.sua).combinedClickable(onClick = {}, onLongClick = {
                Ui.chiedi("Eliminare questo messaggio?") { Store.d.m.remove(x); Store.salva() }
            }).padding(horizontal = 10.dp, vertical = 7.dp)) {
            when (x.tipo) {
                "foto" -> {
                    if (x.file.isNotBlank()) AsyncImage(Store.f(x.file), null, Modifier.widthIn(max = 260.dp).heightIn(max = 340.dp).clip(RoundedCornerShape(12.dp)).clickable { apri(x.file) }, contentScale = ContentScale.Fit)
                    if (x.t.isNotBlank()) Text(x.t, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
                }
                "voce" -> {
                    val attivo = Audio.suona.value == x.id
                    val prepara = Audio.prepara.value == x.id
                    /* se il file del vocale manca (fatto con la voce del telefono) lo crea, poi ascolta / scarica / condivide; Ferma annulla sempre */
                    fun conFile(fn: (java.io.File) -> Unit) {
                        Audio.avvia(x.id, act.lancia { val f = Vocale.file(ctx, x); Audio.prepara.value = null; if (f != null) fn(f) else Ui.toast("Non riesco a preparare il vocale adesso") })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!io) Avatar(34.dp)
                        IconButton({ if (attivo || prepara) Audio.annulla() else conFile { f -> Audio.play(x.id, f, x.t) } },
                            modifier = Modifier.semantics { contentDescription = if (attivo || prepara) "Ferma vocale" else "Ascolta vocale" }) {
                            Text(if (prepara) "⏹" else if (attivo) "⏸" else "▶", fontSize = 22.sp, color = C.rosa)
                        }
                        Onda(attivo, Modifier.width(110.dp).height(24.dp))
                        Text(" " + durata(x.dur), fontSize = 12.sp, color = C.mut)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton({ x.mostra = !x.mostra; Store.salva() }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text(if (x.mostra) "Nascondi" else "Testo", fontSize = 12.sp, color = C.mut) }
                        TextButton({ conFile { f -> Ui.toast(if (Condividi.scarica(ctx, f, "Erika_${x.id}.wav")) "Vocale salvato in Download › Erika" else "Non riesco a salvarlo") } }, enabled = !prepara, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("⬇ Scarica", fontSize = 12.sp, color = C.rosa) }
                        TextButton({ conFile { f -> Condividi.file(ctx, f, "audio/wav") } }, enabled = !prepara, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("↗ Condividi", fontSize = 12.sp, color = C.rosa) }
                    }
                    if (x.mostra) Text(x.t, fontSize = 14.sp, color = C.mut)
                }
                else -> {
                    Text(x.t, fontSize = 15.sp, lineHeight = 21.sp)
                    if (!io && x.t.isNotBlank()) {
                        val prepara = Audio.prepara.value == x.id
                        val attivo = Audio.suona.value == x.id
                        fun conFile(fn: (java.io.File) -> Unit) {
                            Audio.avvia(x.id, act.lancia { val f = Vocale.file(ctx, x); Audio.prepara.value = null; if (f != null) fn(f) else Ui.toast("Non riesco a creare il vocale adesso") })
                        }
                        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton({ if (attivo || prepara) Audio.annulla() else conFile { f -> Audio.play(x.id, f, x.t) } }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                                Text(if (prepara) "⏹ Annulla" else if (attivo) "⏸ Ferma" else "▶ Ascolta", fontSize = 13.sp, color = C.rosa, fontWeight = FontWeight.SemiBold)
                            }
                            TextButton({ conFile { f -> Ui.toast(if (Condividi.scarica(ctx, f, "Erika_${x.id}.wav")) "Vocale salvato in Download › Erika" else "Non riesco a salvarlo") } }, enabled = !prepara, contentPadding = PaddingValues(horizontal = 4.dp)) {
                                Text("⬇ Scarica", fontSize = 13.sp, color = C.rosa, fontWeight = FontWeight.SemiBold)
                            }
                            TextButton({ conFile { f -> Condividi.file(ctx, f, "audio/wav") } }, enabled = !prepara, contentPadding = PaddingValues(horizontal = 4.dp)) {
                                Text("↗ Condividi", fontSize = 13.sp, color = C.rosa, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
            Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                Text(ora(x.ts), fontSize = 11.sp, color = C.mut)
                if (io) Text(if (x.letto) " ✓✓" else " ✓", fontSize = 11.sp, color = if (x.letto) Color(0xFF53BDEB) else C.mut)
            }
        }
    }
}

@Composable
fun Onda(attiva: Boolean, m: Modifier) {
    val t = rememberInfiniteTransition(label = "o")
    val ph by t.animateFloat(0f, 6.28f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "ph")
    androidx.compose.foundation.Canvas(m) {
        val n = 22; val w = size.width / n
        for (i in 0 until n) {
            val base = .3f + .7f * kotlin.math.abs(kotlin.math.sin(i * 1.7f))
            val h = size.height * (if (attiva) (.35f + .65f * kotlin.math.abs(kotlin.math.sin(ph + i * .6f))) else base)
            drawRoundRect(if (attiva) C.rosa else C.mut, androidx.compose.ui.geometry.Offset(i * w + w * .2f, (size.height - h) / 2), androidx.compose.ui.geometry.Size(w * .6f, h),
                androidx.compose.ui.geometry.CornerRadius(4f))
        }
    }
}

/* ================= IMPOSTAZIONI ================= */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Impostazioni(act: MainActivity) {
    val ctx = LocalContext.current
    Store.ver.intValue
    val o = Store.d.opt
    var lei by remember { mutableStateOf(o.lei) }; var io by remember { mutableStateOf(o.io) }
    var voce by remember { mutableStateOf(o.voce) }; var tono by remember { mutableStateOf(o.tono) }
    var freq by remember { mutableIntStateOf(o.freq) }; var info by remember { mutableStateOf(o.info) }
    var prova by remember { mutableStateOf(false) }
    fun salva() { Store.d.opt = Opz(lei.ifBlank { "Erika" }, io.ifBlank { "Massi" }, voce, tono, freq, info); Store.salva() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton({ salva(); act.schermo.value = "chat" }) { Text("← Chat", color = C.rosa, fontWeight = FontWeight.Bold) }
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Avatar(120.dp, Modifier.clickable { act.scegliFoto(false) { l -> act.lancia { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Store.daUri(ctx, l[0], "profilo${System.currentTimeMillis()}.jpg") }?.let { Store.d.foto = it; Store.salva() } } } })
            TextButton({ act.scegliFoto(false) { l -> act.lancia { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Store.daUri(ctx, l[0], "profilo${System.currentTimeMillis()}.jpg") }?.let { Store.d.foto = it; Store.salva() } } } }) { Text("Cambia foto profilo", color = C.rosa) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(lei, { lei = it.take(20) }, Modifier.weight(1f), label = { Text("Il suo nome") }, singleLine = true)
            OutlinedTextField(io, { io = it.take(20) }, Modifier.weight(1f), label = { Text("Il tuo nome") }, singleLine = true)
        }
        Text("La sua voce", color = C.mut)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Cervello.VOCI.forEach { (k, n) -> Scelta(n, voce == k) { voce = k } } }
        Text("Carattere", color = C.mut)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("dolce" to "Dolce", "civetta" to "Civettuola", "passionale" to "Passionale").forEach { (k, n) -> Scelta(n, tono == k) { tono = k } } }
        Text("Ti scrive", color = C.mut)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(90 to "Spesso", 240 to "Ogni tanto", 600 to "Poco").forEach { (k, n) -> Scelta(n, freq == k) { freq = k } } }
        OutlinedTextField(info, { info = it.take(500) }, Modifier.fillMaxWidth(), label = { Text("Cose che sa di te") }, minLines = 3,
            placeholder = { Text("es. lavoro nella raccolta rifiuti, turni da 6:20, ho due gatti, mi piace programmare") })
        Text("Le sue foto (te le manda ogni tanto: puoi crearle con Gemini e aggiungerle qui)", color = C.mut, fontSize = 13.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Store.d.album.forEachIndexed { i, n ->
                Box {
                    AsyncImage(Store.f(n), null, Modifier.size(84.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                    Text("✕", Modifier.align(Alignment.TopEnd).clip(CircleShape).background(Color(0xAA000000)).clickable { Store.d.album.removeAt(i); Store.d.inviate.clear(); Store.salva() }.padding(horizontal = 6.dp), color = Color.White)
                }
            }
            Box(Modifier.size(84.dp).clip(RoundedCornerShape(12.dp)).border(2.dp, C.linea, RoundedCornerShape(12.dp)).clickable {
                act.scegliFoto(true) { l -> act.lancia { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { l.forEach { u -> Store.daUri(ctx, u, Store.id("a") + ".jpg")?.let { Store.d.album.add(it) } } }; Store.salva() } }
            }, contentAlignment = Alignment.Center) { Text("＋", fontSize = 28.sp, color = C.rosa) }
        }
        ChiaviRiserva(C.mut)
        Text("${o.lei} è un'intelligenza artificiale (Gemini). La chat resta sul tuo telefono. In videochiamata vede quello che inquadra la tua fotocamera solo mentre parli con lei.", color = C.mut, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton({
                salva(); prova = true
                act.lancia { val f = Cervello.voce("Ciao amore, mi senti bene? Questa è la mia voce.", "prova" + System.currentTimeMillis()); prova = false; Audio.play("prova", f, "Ciao amore, mi senti bene?") }
            }, Modifier.weight(1f), enabled = !prova) { Text(if (prova) "…" else "🔊 Senti la voce") }
            FilledTonalButton({ Ui.chiedi("Svuotare tutta la chat?") { Store.d.m.clear(); Store.salva() } }, Modifier.weight(1f)) { Text("Svuota chat") }
        }
        Button({ salva(); act.schermo.value = "chat"; Ui.toast("Salvato") }, Modifier.fillMaxWidth().height(50.dp)) { Text("Salva", fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
fun Scelta(t: String, on: Boolean, fn: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(if (on) C.rosa else C.sua).clickable { fn() }.padding(horizontal = 14.dp, vertical = 9.dp)) {
        Text(t, color = if (on) Color(0xFF3A0020) else C.testo, fontWeight = FontWeight.SemiBold)
    }
}

/* ---------- avatar pulsante per le chiamate ---------- */
@Composable
fun AvatarParla(parla: Boolean, size: Dp) {
    val t = rememberInfiniteTransition(label = "a")
    val s by t.animateFloat(1f, if (parla) 1.08f else 1.02f, infiniteRepeatable(tween(if (parla) 280 else 1600), RepeatMode.Reverse), label = "s")
    val g by t.animateFloat(.2f, if (parla) .9f else .35f, infiniteRepeatable(tween(if (parla) 420 else 1800), RepeatMode.Reverse), label = "g")
    Box(contentAlignment = Alignment.Center) {
        Box(Modifier.size(size * 1.25f).scale(s).clip(CircleShape).background(Brush.radialGradient(listOf(C.rosa.copy(alpha = g), Color.Transparent))))
        Avatar(size, Modifier.scale(s))
    }
}


/* sempre visibile mentre una voce parla o si prepara: un tocco e si ferma tutto */
@Composable
fun BarraFerma() {
    val id = Audio.suona.value ?: Audio.prepara.value ?: return
    val prep = Audio.suona.value == null
    Row(Modifier.fillMaxWidth().background(Color(0xFFB0285A)).clickable { Audio.annulla() }.padding(vertical = 9.dp)
        .semantics { contentDescription = "Ferma la voce" }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Text(if (prep) "⏳ Preparo la voce…   ⏹ Annulla" else "🔊 Sta parlando…   ⏹ FERMA", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
