package com.massi.amiche

import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object C {
    val fondo = Color(0xFF111B21); val barra = Color(0xFF1F2C34); val mia = Color(0xFF6B2E8F); val sua = Color(0xFF202C33)
    val rosa = Color(0xFFFF6FAE); val viola = Color(0xFFA978FF); val testo = Color(0xFFF1F5F7); val mut = Color(0xFF8FA0AA); val linea = Color(0xFF2A3942)
    val verde = Color(0xFF25D366); val rosso = Color(0xFFFF5470); val blu = Color(0xFF53BDEB)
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
            val c = act.c()
            when {
                act.schermo.value == "profilo" -> Profilo(act)
                act.schermo.value == "rubrica" -> Rubrica(act)
                c == null -> Elenco(act)
                act.schermo.value == "scheda" -> Scheda(act, c)
                act.schermo.value == "voce" || act.schermo.value == "video" -> Chiamata(act, c, act.schermo.value == "video")
                act.schermo.value == "chat" -> ChatView(act, c)
                else -> Elenco(act)
            }
        }
    }
    act.creando.value?.let { n ->
        Dialog({}) {
            Column(Modifier.clip(RoundedCornerShape(20.dp)).background(C.barra).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = C.rosa); Spacer(Modifier.height(14.dp))
                Text(n, fontWeight = FontWeight.Bold, fontSize = 20.sp); Text("Sto creando il contatto…", color = C.mut)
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
fun Avatar(c: Contatto, size: Dp, modifier: Modifier = Modifier) {
    val h = (c.lei.sumOf { it.code } % 360).toFloat()
    Box(modifier.size(size).clip(CircleShape).background(Brush.linearGradient(listOf(Color.hsv(h, .5f, .9f), Color.hsv((h + 50) % 360, .7f, .6f)))), contentAlignment = Alignment.Center) {
        Text(c.lei.take(1), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = (size.value / 2.2).sp)
        Store.fotoDi(c)?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

/* foto col pallino verde "online": c'era nella versione web, perso il 14/12 passando all'app, rimesso il 25/12 */
@Composable
fun AvatarOnline(c: Contatto, size: Dp, modifier: Modifier = Modifier, bordo: Color = C.fondo) {
    Box(Modifier.size(size)) {
        Avatar(c, size, modifier)
        Box(Modifier.align(Alignment.BottomEnd).size(size * .3f).clip(CircleShape).background(bordo).padding(2.dp).clip(CircleShape).background(Color(0xFF3ED68C)).semantics { contentDescription = "online" })
    }
}

private val ORA = SimpleDateFormat("HH:mm", Locale.ITALY)
private val GIORNO = SimpleDateFormat("EEEE d MMMM", Locale.ITALY)
private val BREVE = SimpleDateFormat("dd/MM/yy", Locale.ITALY)
fun ora(ts: Long): String = ORA.format(Date(ts))
fun quando(ts: Long): String {
    val oggi = GIORNO.format(Date()); val ieri = GIORNO.format(Date(System.currentTimeMillis() - 86_400_000))
    return when (GIORNO.format(Date(ts))) { oggi -> ora(ts); ieri -> "Ieri"; else -> BREVE.format(Date(ts)) }
}
fun durata(s: Double): String { val t = s.toInt(); return "%d:%02d".format(t / 60, t % 60) }

fun anteprima(m: Msg): String = (if (m.da == "io") "Tu: " else "") + when (m.tipo) {
    "voce" -> "🎤 Messaggio vocale"; "foto" -> "📷 Foto" + if (m.t.isNotBlank()) " · " + m.t else ""; "pos" -> "📍 Posizione: ${m.luogo}"
    "mail" -> "✉️ Email: ${m.ogg}"; "canz" -> "🎵 ${m.titolo}"; "sticker" -> m.t; else -> m.t
}

fun relazione(c: Contatto) = when (Store.rel(c)) { "amica" -> "Amica"; "ex" -> "Ex"; else -> "Fidanzata" }

/* ================= ELENCO CHAT ================= */
@Composable
fun Elenco(act: MainActivity) {
    Store.ver.intValue
    var cerca by remember { mutableStateOf("") }
    var cartella by remember { mutableStateOf("Tutte") }
    val ids = Store.elenco()
    val lista = ids.mapNotNull { Store.contatto(it) }.filter { c ->
        val ch = Store.chat(c.id)
        (cerca.isBlank() || c.lei.contains(cerca, true)) && when (cartella) {
            "Non lette" -> ch.nonLetti > 0; "Fidanzate" -> Store.rel(c) == "fidanzata"; "Amiche" -> Store.rel(c) == "amica"; "Ex" -> Store.rel(c) == "ex"; else -> true
        }
    }.sortedWith(compareByDescending<Contatto> { it.id in Store.g.pin }.thenByDescending { Store.chat(it.id).m.lastOrNull()?.ts ?: 0L })
    val altre = if (cerca.length >= 2) Store.rubrica.filter { it.lei.startsWith(cerca, true) && it.id !in ids }.take(8) else emptyList()
    var nuova by remember { mutableStateOf(false) }
    var storia by remember { mutableStateOf<Int?>(null) }
    storia?.let { i -> Storie(act, ids.mapNotNull { Store.contatto(it) }.take(20), i) { storia = null } }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().background(C.barra).padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Amiche", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            TextButton({ act.schermo.value = "rubrica" }) { Text("📇 Rubrica", color = C.testo) }
            Box(Modifier.size(38.dp).clip(CircleShape).background(C.sua).clickable { act.schermo.value = "profilo" }, contentAlignment = Alignment.Center) {
                val f = Store.g.foto
                if (f.isNotBlank() && Store.f(f).exists()) AsyncImage(Store.f(f), "Profilo", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Text("👤", fontSize = 18.sp)
            }
        }
        Column(Modifier.background(C.barra).padding(horizontal = 12.dp).padding(bottom = 8.dp)) {
            OutlinedTextField(cerca, { cerca = it }, Modifier.fillMaxWidth(), placeholder = { Text("Cerca o crea un contatto") }, singleLine = true, shape = RoundedCornerShape(24.dp),
                leadingIcon = { Text("🔍") }, colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = C.sua, unfocusedContainerColor = C.sua, unfocusedBorderColor = Color.Transparent, focusedBorderColor = C.viola))
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Tutte", "Non lette", "Fidanzate", "Amiche", "Ex").forEach { k ->
                    val n = if (k == "Non lette") ids.count { Store.chat(it).nonLetti > 0 } else 0
                    Scelta(if (n > 0) "$k $n" else k, cartella == k) { cartella = k }
                }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            if (cerca.isNotBlank() && Store.contatto(cerca) == null && lista.none { it.lei.equals(cerca.trim().split(" ").first(), true) }) item {
                Riga({ act.crea(cerca); cerca = "" }) {
                    Box(Modifier.size(52.dp).clip(CircleShape).background(Brush.linearGradient(listOf(C.rosa, C.viola))), contentAlignment = Alignment.Center) { Text("✨", fontSize = 22.sp) }
                    Column(Modifier.padding(start = 12.dp)) {
                        Text("Crea \"${cerca.trim().split(" ").first().replaceFirstChar { it.uppercase() }}\"", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("Gemini inventa età, carattere, aspetto e foto. Puoi aggiungere indicazioni: es. \"Monica bionda 40 anni ex\"", color = C.mut, fontSize = 13.sp)
                    }
                }
            }
            if (cerca.isBlank()) item(key = "storie") { FilaStorie(ids.mapNotNull { Store.contatto(it) }.take(20)) { storia = it } }
            items(lista, key = { it.id }) { c -> RigaChat(act, c) }
            if (altre.isNotEmpty()) {
                item { Text("Dalla rubrica", color = C.verde, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp, 12.dp, 16.dp, 4.dp)) }
                items(altre, key = { "r" + it.id }) { c -> RigaRubrica(act, c) }
            }
            if (lista.isEmpty() && altre.isEmpty() && cerca.isBlank()) item { Text("Nessuna chat qui.", color = C.mut, modifier = Modifier.fillMaxWidth().padding(30.dp), textAlign = TextAlign.Center) }
            item { Text("🔒 Le chat restano solo sul tuo telefono. Sono intelligenze artificiali.", color = C.mut, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(20.dp)) }
        }
    }
}

/* ================= STORIE (dalla versione web) ================= */
val DIDASCALIE = listOf("☀️ Buongiorno a chi dico io", "Mood di oggi ✨", "Pensando a qualcuno 💭", "Serata tranquilla 🍷", "Oggi mi sento bella 💄", "Chi mi porta un caffè? ☕", "Che giornata… 🙈", "Un po' di relax 🌸", "Ti aspetto 😏", "Felice così 🥰")
private fun oggi() = SimpleDateFormat("yyyy-MM-dd", Locale.ITALY).format(Date())
private fun giornoMese() = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH)
fun fotoStoria(c: Contatto): Any? {
    val ch = Store.chat(c.id)
    val l = (ch.m.filter { it.da == "lei" && it.tipo == "foto" && it.file.isNotBlank() }.map { it.file } + ch.album).filter { Store.f(it).exists() }
    return if (l.isEmpty()) Store.fotoDi(c) else Store.f(l[(giornoMese() + c.id.length) % l.size])
}

@Composable
fun FilaStorie(l: List<Contatto>, apri: (Int) -> Unit) {
    Store.ver.intValue
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        l.forEachIndexed { i, c ->
            val vista = Store.g.viste[c.id] == oggi()
            Column(Modifier.width(72.dp).clickable { apri(i) }.clearAndSetSemantics { contentDescription = "Storia di ${c.lei}" }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(68.dp)) {
                    Box(Modifier.fillMaxSize().clip(CircleShape).background(if (vista) Brush.linearGradient(listOf(C.linea, C.mut)) else Brush.linearGradient(listOf(Color(0xFFFF7AA8), Color(0xFFC04AD8)))), contentAlignment = Alignment.Center) { Avatar(c, 61.dp) }
                    Box(Modifier.align(Alignment.BottomEnd).size(18.dp).clip(CircleShape).background(C.fondo).padding(2.5.dp).clip(CircleShape).background(Color(0xFF3ED68C)))
                }
                Text(c.lei, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
fun Storie(act: MainActivity, l: List<Contatto>, prima: Int, chiudi: () -> Unit) {
    val ctx = LocalContext.current
    var i by remember { mutableIntStateOf(prima) }
    var t by remember(i) { mutableStateOf("") }
    val c = l.getOrNull(i)
    if (c == null) { LaunchedEffect(Unit) { chiudi() }; return }
    val cap = DIDASCALIE[(giornoMese() + i) % DIDASCALIE.size]
    // il tempo si conta coi secondi veri (con le animazioni del telefono spente scappavano via) e parte quando la foto è arrivata
    var tempo by remember(i) { mutableFloatStateOf(0f) }
    var pronta by remember(i) { mutableStateOf(false) }
    val ferma = t.isNotEmpty()
    val foto = remember(i) { fotoStoria(c) }
    LaunchedEffect(i) { Store.g.viste[c.id] = oggi(); Store.salvaG() }
    LaunchedEffect(i) { kotlinx.coroutines.delay(8000); pronta = true }   // senza rete non si resta fermi
    LaunchedEffect(i, ferma, pronta) { if (!ferma && pronta) { while (tempo < 1f) { kotlinx.coroutines.delay(50); tempo += 50f / 6000f }; if (i < l.size - 1) i++ else chiudi() } }
    Dialog(chiudi, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(10.dp, 10.dp, 10.dp, 4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                l.indices.forEach { k ->
                    Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(Color(0x55FFFFFF))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(if (k < i) 1f else if (k == i) tempo.coerceIn(0f, 1f) else 0f).background(Color.White))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                AvatarOnline(c, 40.dp, bordo = Color.Black)
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(c.lei, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
                    Text("online", color = Color(0xFF3ED68C), fontSize = 12.sp)
                }
                (foto as? java.io.File)?.let { f ->
                    IconButton({ Ui.toast(if (Condividi.scarica(ctx, f, f.name)) "Salvata in Download › Amiche" else "Non riesco a salvarla") }, Modifier.semantics { contentDescription = "Scarica la storia" }) { Text("⬇", color = Color.White, fontSize = 20.sp) }
                    IconButton({ Condividi.foto(ctx, f, cap) }, Modifier.semantics { contentDescription = "Condividi la storia" }) { Text("↗", color = Color.White, fontSize = 20.sp) }
                }
                IconButton(chiudi, Modifier.semantics { contentDescription = "Chiudi la storia" }) { Text("✕", color = Color.White, fontSize = 22.sp) }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                foto?.let { key(i) { AsyncImage(it, "Storia", Modifier.fillMaxSize(), contentScale = ContentScale.Fit, onSuccess = { pronta = true }, onError = { e -> android.util.Log.w("Amiche", "storia: ${e.result.throwable}"); pronta = true }) } }
                if (!pronta) CircularProgressIndicator(color = C.rosa)
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxHeight().clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) { if (i > 0) i-- })
                    Box(Modifier.weight(2f).fillMaxHeight().clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) { if (i < l.size - 1) i++ else chiudi() })
                }
                Text(cap, Modifier.align(Alignment.BottomCenter).padding(20.dp).clip(RoundedCornerShape(12.dp)).background(Color(0x88000000)).padding(horizontal = 12.dp, vertical = 6.dp), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
            Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(t, { t = it }, Modifier.weight(1f), placeholder = { Text("Rispondi alla storia…") }, singleLine = true, shape = RoundedCornerShape(24.dp))
                IconButton({ if (t.isNotBlank()) { val x = t.trim(); chiudi(); act.rispondiStoria(c, cap, x) } }, Modifier.semantics { contentDescription = "Invia risposta" }) {
                    Box(Modifier.size(42.dp).clip(CircleShape).background(C.verde), contentAlignment = Alignment.Center) { Text("➤", color = Color.White, fontSize = 18.sp) }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Riga(click: () -> Unit, lungo: (() -> Unit)? = null, content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().combinedClickable(onClick = click, onLongClick = lungo).padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, content = content)
}

@Composable
fun RigaChat(act: MainActivity, c: Contatto) {
    Store.ver.intValue   // se cambiano i dati si ridisegna subito (25/12: restavano le scritte di prima)
    val ch = Store.chat(c.id); val ult = ch.m.lastOrNull(); val pin = c.id in Store.g.pin
    var menu by remember { mutableStateOf(false) }
    var grande by remember { mutableStateOf(false) }
    Box {
        Riga({ act.apri(c.id) }, { menu = true }) {
            AvatarOnline(c, 52.dp, Modifier.clickable { grande = true })
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(c.lei, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f), maxLines = 1)
                    Text(ult?.let { quando(it.ts) } ?: "", fontSize = 12.sp, color = if (ch.nonLetti > 0) C.verde else C.mut)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val st = act.stato[c.id]
                    Text(when (st) { "scrive" -> "sta scrivendo…"; "registra" -> "sta registrando un vocale…"; "foto" -> "sta mandando una foto…"; else -> ult?.let { anteprima(it) } ?: "${c.eta} anni · ${relazione(c)}" },
                        color = if (st != null) C.verde else C.mut, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (pin) Text("📌", fontSize = 13.sp)
                    if (ch.nonLetti > 0) Box(Modifier.padding(start = 6.dp).clip(CircleShape).background(C.verde).padding(horizontal = 7.dp, vertical = 2.dp)) {
                        Text("${ch.nonLetti}", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        DropdownMenu(menu, { menu = false }) {
            DropdownMenuItem({ Text(if (pin) "Togli in alto" else "📌 Fissa in alto") }, { menu = false; if (pin) Store.g.pin.remove(c.id) else Store.g.pin.add(c.id); Store.salvaG() })
            DropdownMenuItem({ Text("Segna come letta") }, { menu = false; ch.nonLetti = 0; Store.salvaChat(ch) })
            DropdownMenuItem({ Text("Info contatto") }, { menu = false; act.attiva.value = c.id; act.schermo.value = "scheda" })
            DropdownMenuItem({ Text("Elimina chat", color = C.rosso) }, { menu = false; Ui.chiedi("Eliminare la chat con ${c.lei}?") { Store.elimina(c.id) } })
        }
    }
    if (grande) FotoGrande(c) { grande = false }
}

@Composable
fun FotoGrande(c: Contatto, chiudi: () -> Unit) {
    Dialog(chiudi) {
        Column(Modifier.clip(RoundedCornerShape(16.dp)).background(C.barra)) {
            Text(c.lei, Modifier.padding(12.dp), fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Box(Modifier.fillMaxWidth().aspectRatio(1f)) { Avatar(c, 300.dp, Modifier.fillMaxSize().clip(RoundedCornerShape(0.dp))) }
        }
    }
}

@Composable
fun RigaRubrica(act: MainActivity, c: Contatto) {
    Riga({ act.apri(c.id) }) {
        AvatarOnline(c, 46.dp)
        Column(Modifier.padding(start = 12.dp)) {
            Text(c.lei, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text("${c.eta} anni · ${relazione(c)} · ${c.bio}", color = C.mut, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/* ================= RUBRICA ================= */
@Composable
fun Rubrica(act: MainActivity) {
    Store.ver.intValue   // se cambiano i dati si ridisegna subito (25/12: restavano le scritte di prima)
    var cerca by remember { mutableStateOf("") }
    var rel by remember { mutableStateOf("") }
    val l = (Store.g.extra + Store.rubrica).filter { (cerca.isBlank() || it.lei.contains(cerca, true)) && (rel.isBlank() || it.rel == rel) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().background(C.barra).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton({ act.schermo.value = "elenco" }) { Text("← Chat", color = C.rosa, fontWeight = FontWeight.Bold) }
            Text("Rubrica · ${l.size}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        Column(Modifier.background(C.barra).padding(horizontal = 12.dp).padding(bottom = 8.dp)) {
            OutlinedTextField(cerca, { cerca = it }, Modifier.fillMaxWidth(), placeholder = { Text("Cerca un nome") }, singleLine = true, shape = RoundedCornerShape(24.dp))
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("" to "Tutte", "fidanzata" to "Fidanzate", "amica" to "Amiche", "ex" to "Ex").forEach { (k, n) -> Scelta(n, rel == k) { rel = k } }
            }
        }
        LazyColumn(Modifier.weight(1f)) { items(l, key = { it.id }) { c -> RigaRubrica(act, c) } }
    }
}

/* ================= CHAT ================= */
@Composable
fun ChatView(act: MainActivity, c: Contatto) {
    val ctx = LocalContext.current
    Store.ver.intValue
    val ch = Store.chat(c.id); val m = ch.m
    var t by remember(c.id) { mutableStateOf("") }
    var vedi by remember { mutableStateOf<String?>(null) }
    var mail by remember { mutableStateOf<Msg?>(null) }
    var re by remember(c.id) { mutableStateOf<Msg?>(null) }
    var extra by remember { mutableStateOf(false) }
    val st = act.stato[c.id]
    val lista = rememberLazyListState()
    LaunchedEffect(c.id, m.size, st) { if (m.isNotEmpty()) lista.animateScrollToItem(m.size) }
    LaunchedEffect(c.id, m.size) { if (ch.nonLetti > 0) { ch.nonLetti = 0; Store.salvaChat(ch) } }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().background(C.barra).padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ act.schermo.value = "elenco"; act.attiva.value = "" }) { Text("←", fontSize = 22.sp) }
            AvatarOnline(c, 42.dp, Modifier.clickable { act.schermo.value = "scheda" }, C.barra)
            Column(Modifier.weight(1f).padding(start = 10.dp).clickable { act.schermo.value = "scheda" }) {
                Text(c.lei, fontWeight = FontWeight.Bold, fontSize = 18.sp, maxLines = 1)
                Text(when (st) { "scrive" -> "sta scrivendo…"; "registra" -> "sta registrando un vocale…"; "foto" -> "sta mandando una foto…"; else -> "online" },
                    color = if (st != null) C.verde else C.mut, fontSize = 13.sp)
            }
            IconButton({ act.conPermessi(true) { act.schermo.value = "video" } }) { Text("📹", fontSize = 22.sp) }
            IconButton({ act.conPermessi(false) { act.schermo.value = "voce" } }) { Text("📞", fontSize = 22.sp) }
        }
        BarraFerma()
        LazyColumn(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF0B141A)), state = lista,
            contentPadding = PaddingValues(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item {
                Text("🔒 ${c.lei} è un'intelligenza artificiale. La chat resta solo sul tuo telefono.", color = Color(0xFFE9D9A6), fontSize = 12.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF182229)).padding(8.dp))
            }
            items(m.size) { i ->
                val x = m[i]
                if (i == 0 || GIORNO.format(Date(m[i - 1].ts)) != GIORNO.format(Date(x.ts)))
                    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                        Text(GIORNO.format(Date(x.ts)).replaceFirstChar { it.uppercase() }, Modifier.clip(RoundedCornerShape(10.dp)).background(C.sua).padding(horizontal = 10.dp, vertical = 4.dp), fontSize = 12.sp, color = C.mut)
                    }
                Fumetto(act, c, ch, x, { vedi = it }, { mail = it }, { re = it })
            }
            if (st != null) item {
                Box(Modifier.clip(RoundedCornerShape(16.dp)).background(C.sua).padding(horizontal = 14.dp, vertical = 10.dp)) { Puntini() }
            }
        }
        re?.let { r ->
            Row(Modifier.fillMaxWidth().background(C.barra).padding(start = 10.dp, top = 6.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(4.dp).height(36.dp).background(C.rosa))
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(if (r.da == "io") "Tu" else c.lei, color = C.rosa, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(anteprima(r).removePrefix("Tu: "), color = C.mut, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton({ re = null }) { Text("✕", color = C.mut) }
            }
        }
        if (extra) {
            Column(Modifier.fillMaxWidth().background(C.barra).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Allegato("🖼️", "Foto") { extra = false; act.scegliFoto(false) { l -> act.lancia { val n = withContext(Dispatchers.IO) { Store.daUri(ctx, l[0], Store.id("i") + ".jpg") }; if (n != null) { val tt = t; t = ""; act.invia(c, tt, n, re?.t ?: ""); re = null } } } }
                    Allegato("📸", "Chiedi selfie") { extra = false; act.invia(c, "Mi mandi una foto? 😍") }
                    Allegato("📍", "Dove sei?") { extra = false; act.invia(c, "Dove sei adesso? Mandami la posizione") }
                    Allegato("✉️", "Email") { extra = false; act.invia(c, "Mi scrivi una mail, una lettera tutta per me?") }
                    Allegato("🎵", "Canzone") { extra = false; act.invia(c, "Dedicami una canzone") }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MainActivity.STK.forEach { e -> Text(e, fontSize = 30.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { extra = false; act.sticker(c, e) }.padding(4.dp)) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(C.barra).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ extra = !extra }) { Text(if (extra) "✕" else "＋", fontSize = 24.sp, color = C.rosa) }
            OutlinedTextField(t, { t = it }, Modifier.weight(1f), placeholder = { Text("Messaggio") }, maxLines = 5, shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = C.sua, unfocusedContainerColor = C.sua, unfocusedBorderColor = Color.Transparent, focusedBorderColor = C.viola))
            if (t.isBlank()) IconButton({ act.detta { d -> act.invia(c, d, re = re?.t ?: "", daVoce = true); re = null } }) { Text("🎙️", fontSize = 22.sp) }
            else IconButton({ val tt = t; t = ""; act.invia(c, tt, re = re?.t ?: ""); re = null }) {
                Box(Modifier.size(42.dp).clip(CircleShape).background(C.verde), contentAlignment = Alignment.Center) { Text("➤", color = Color.White, fontSize = 18.sp) }
            }
        }
    }
    vedi?.let { n ->
        Dialog({ vedi = null }, DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black).clickable { vedi = null }, contentAlignment = Alignment.Center) {
                AsyncImage(Store.f(n), null, Modifier.fillMaxWidth(), contentScale = ContentScale.Fit)
                Row(Modifier.align(Alignment.BottomCenter).padding(24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton({ Ui.toast(if (Condividi.scarica(ctx, Store.f(n), n)) "Salvata in Download › Amiche" else "Non riesco a salvarla") }) { Text("⬇ Scarica") }
                    FilledTonalButton({ Condividi.file(ctx, Store.f(n), "image/jpeg") }) { Text("↗ Condividi") }
                }
            }
        }
    }
    mail?.let { x ->
        Dialog({ mail = null }, DialogProperties(usePlatformDefaultWidth = false)) {
            Column(Modifier.fillMaxSize().background(Color(0xFFF7F3EE)).verticalScroll(rememberScrollState()).padding(20.dp)) {
                TextButton({ mail = null }) { Text("← Indietro", color = Color(0xFF6B2E8F)) }
                Text(x.ogg, color = Color(0xFF222222), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Da: ${c.lei} · ${SimpleDateFormat("d MMMM, HH:mm", Locale.ITALY).format(Date(x.ts))}", color = Color(0xFF777777), fontSize = 13.sp, modifier = Modifier.padding(vertical = 10.dp))
                Text(x.t, color = Color(0xFF222222), fontSize = 17.sp, lineHeight = 26.sp)
                TastiMessaggio(act, c, x, Color(0xFF6B2E8F))
                Spacer(Modifier.height(20.dp))
                Button({ mail = null; t = "Ho letto la tua email… " }) { Text("Rispondi") }
            }
        }
    }
}

@Composable
fun Allegato(e: String, n: String, fn: () -> Unit) {
    Column(Modifier.width(62.dp).clickable { fn() }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(C.sua), contentAlignment = Alignment.Center) { Text(e, fontSize = 22.sp) }
        Text(n, fontSize = 11.sp, color = C.mut, textAlign = TextAlign.Center, maxLines = 2)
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

fun tile(lat: Double, lon: Double, z: Int = 15): String {
    val n = 1 shl z; val x = ((lon + 180) / 360 * n).toInt(); val r = Math.toRadians(lat)
    val y = ((1 - Math.log(Math.tan(r) + 1 / Math.cos(r)) / Math.PI) / 2 * n).toInt()
    return "https://tile.openstreetmap.org/$z/$x/$y.png"
}

/* il testo di un messaggio, da leggere, scaricare o condividere */
fun testoDi(x: Msg): String = when (x.tipo) {
    "mail" -> x.ogg + "\n\n" + x.t
    "pos" -> listOf(x.t, "${x.luogo}, ${x.citta}", "https://www.google.com/maps/search/?api=1&query=${x.lat},${x.lon}").filter { it.isNotBlank() }.joinToString("\n")
    "canz" -> listOf(x.t, "🎵 ${x.titolo} · ${x.artista}").filter { it.isNotBlank() }.joinToString("\n")
    else -> x.t
}

/* Leggi, Scarica e Condividi sotto ogni messaggio, come già c'erano sotto i vocali (Massi, 25/12) */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TastiMessaggio(act: MainActivity, c: Contatto, x: Msg, colore: Color = C.mut) {
    val ctx = LocalContext.current
    val idv = "leggi" + x.id
    val foto = x.file.takeIf { x.tipo == "foto" && it.isNotBlank() }?.let { Store.f(it) }?.takeIf { it.exists() }
    val daLeggere = when (x.tipo) { "pos" -> x.t.ifBlank { x.luogo }; "canz" -> x.t.ifBlank { "${x.titolo}, di ${x.artista}" }; "mail" -> x.ogg + ". " + x.t; else -> x.t }
    val suona = Audio.suona.value == idv; val prep = Audio.prepara.value == idv
    FlowRow(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        if (daLeggere.isNotBlank()) TextButton({
            if (suona || prep) Audio.annulla()
            else {
                val f = Store.f("$idv.wav")
                if (f.exists()) Audio.play(idv, f, daLeggere, c.eta)
                else Audio.avvia(idv, act.lancia { val n = Cervello.voce(c, daLeggere, idv); Audio.prepara.value = null; Audio.play(idv, n, daLeggere, c.eta) })
            }
        }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text(if (prep) "⏳ Annulla" else if (suona) "⏹ Ferma" else "🔊 Leggi", fontSize = 12.sp, color = colore) }
        TextButton({
            val ok = if (foto != null) Condividi.scarica(ctx, foto, "${c.lei}_${x.id}.jpg") else Condividi.scaricaTesto(ctx, testoDi(x), "${c.lei}_${x.id}.txt")
            Ui.toast(if (ok) "Salvato in Download › Amiche" else "Non riesco a salvarlo")
        }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("⬇ Scarica", fontSize = 12.sp, color = colore) }
        TextButton({ if (foto != null) Condividi.foto(ctx, foto, x.t) else Condividi.testo(ctx, testoDi(x)) }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("↗ Condividi", fontSize = 12.sp, color = colore) }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun Fumetto(act: MainActivity, c: Contatto, ch: Chat, x: Msg, apri: (String) -> Unit, apriMail: (Msg) -> Unit, rispondiA: (Msg) -> Unit) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val io = x.da == "io"
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (io) Arrangement.End else Arrangement.Start) {
        Box {
            Column(horizontalAlignment = if (io) Alignment.End else Alignment.Start) {
                val sticker = x.tipo == "sticker"
                Column(Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = if (io) 14.dp else 4.dp, bottomEnd = if (io) 4.dp else 14.dp))
                    .background(if (sticker) Color.Transparent else if (io) C.mia else C.sua).combinedClickable(onClick = { if (x.tipo == "mail") apriMail(x) }, onLongClick = { menu = true })
                    .padding(horizontal = 10.dp, vertical = 7.dp)) {
                    if (x.re.isNotBlank()) Text(x.re, Modifier.padding(bottom = 4.dp).clip(RoundedCornerShape(6.dp)).background(Color(0x33000000)).padding(6.dp), fontSize = 13.sp, color = C.mut, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    when (x.tipo) {
                        "sticker" -> Text(x.t, fontSize = 56.sp)
                        "foto" -> {
                            if (x.file.isNotBlank()) AsyncImage(Store.f(x.file), null, Modifier.widthIn(max = 260.dp).heightIn(max = 340.dp).clip(RoundedCornerShape(10.dp)).clickable { apri(x.file) }, contentScale = ContentScale.Fit)
                            else Text("📷 Foto", color = C.mut)
                            if (x.t.isNotBlank()) Text(x.t, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                        "pos" -> {
                            Box(Modifier.size(250.dp, 130.dp).clip(RoundedCornerShape(10.dp)).clickable { Condividi.apri(ctx, "geo:${x.lat},${x.lon}?q=${x.lat},${x.lon}(" + URLEncoder.encode(x.luogo, "UTF-8") + ")") }) {
                                AsyncImage(tile(x.lat, x.lon), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                Text("📍", fontSize = 30.sp, modifier = Modifier.align(Alignment.Center))
                            }
                            Text(x.luogo, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp)); Text(x.citta, color = C.mut, fontSize = 13.sp)
                            TextButton({ Condividi.apri(ctx, "geo:${x.lat},${x.lon}?q=${x.lat},${x.lon}(" + URLEncoder.encode(x.luogo, "UTF-8") + ")") }, contentPadding = PaddingValues(0.dp)) { Text("Apri nelle mappe", color = C.blu) }
                            if (x.t.isNotBlank()) Text(x.t, fontSize = 15.sp)
                        }
                        "mail" -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("✉️", fontSize = 30.sp)
                                Column(Modifier.padding(start = 8.dp)) {
                                    Text(x.ogg, fontWeight = FontWeight.Bold); Text(x.t.take(70).replace("\n", " ") + "…", color = C.mut, fontSize = 13.sp)
                                    Text("Tocca per leggere", color = C.blu, fontSize = 12.sp)
                                }
                            }
                        }
                        "canz" -> {
                            Row(Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0x33000000)).clickable {
                                Condividi.apri(ctx, "https://www.youtube.com/results?search_query=" + URLEncoder.encode("${x.titolo} ${x.artista}", "UTF-8"))
                            }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(C.rosso), contentAlignment = Alignment.Center) { Text("▶", color = Color.White, fontSize = 20.sp) }
                                Column(Modifier.padding(start = 10.dp)) { Text(x.titolo, fontWeight = FontWeight.Bold); Text(x.artista, color = C.mut, fontSize = 13.sp) }
                            }
                            if (x.t.isNotBlank()) Text(x.t, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                        "voce" -> {
                            val f = x.file.takeIf { it.isNotBlank() }?.let { Store.f(it) }?.takeIf { it.exists() }
                            val attivo = Audio.suona.value == x.id
                            val prep = Audio.prepara.value == x.id
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!io) Avatar(c, 34.dp)
                                IconButton({
                                    when {
                                        attivo || prep -> Audio.annulla()
                                        f != null -> Audio.play(x.id, f, x.t, c.eta)
                                        // vocale senza file (era voce del telefono): lo rifà con la voce bella e lo tiene
                                        else -> Audio.avvia(x.id, act.lancia {
                                            val n = Cervello.voce(c, x.t, x.id)
                                            if (n != null) { x.file = n.name; x.tel = false; Store.salvaChat(ch) }
                                            Audio.prepara.value = null
                                            Audio.play(x.id, n, x.t, c.eta)
                                        })
                                    }
                                }, modifier = Modifier.semantics { contentDescription = if (attivo || prep) "Ferma vocale" else "Ascolta vocale" }) {
                                    Text(if (prep) "⏹" else if (attivo) "⏸" else "▶", fontSize = 22.sp, color = C.rosa)
                                }
                                Onda(attivo, Modifier.width(110.dp).height(24.dp))
                                Text(" " + durata(x.dur), fontSize = 12.sp, color = C.mut)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                TextButton({ x.mostra = !x.mostra; Store.salvaChat(ch) }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text(if (x.mostra) "Nascondi testo" else "Mostra testo", fontSize = 12.sp, color = C.mut) }
                                if (f != null && f.exists()) {
                                    TextButton({ Ui.toast(if (Condividi.scarica(ctx, f, "${c.lei}_${x.id}.wav")) "Salvato in Download › Amiche" else "Non riesco a salvarlo") }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("⬇ Scarica", fontSize = 12.sp, color = C.mut) }
                                    TextButton({ Condividi.file(ctx, f, "audio/wav") }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("↗ Condividi", fontSize = 12.sp, color = C.mut) }
                                }
                            }
                            if (x.mostra) Text(x.t, fontSize = 14.sp, color = C.mut)
                        }
                        else -> Text(x.t, fontSize = 15.sp, lineHeight = 21.sp)
                    }
                    if (x.tipo != "voce" && x.tipo != "sticker" && (!io || x.tipo == "foto")) TastiMessaggio(act, c, x)
                    Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                        Text(ora(x.ts), fontSize = 11.sp, color = C.mut)
                        if (io) Text(if (x.letto) " ✓✓" else " ✓", fontSize = 11.sp, color = if (x.letto) C.blu else C.mut)
                    }
                }
                val r = if (io) x.reazLei else x.reaz
                if (r.isNotBlank()) Text(r, Modifier.offset(y = (-6).dp).clip(RoundedCornerShape(12.dp)).background(C.barra).padding(horizontal = 6.dp, vertical = 1.dp), fontSize = 15.sp)
            }
            DropdownMenu(menu, { menu = false }) {
                Row(Modifier.padding(horizontal = 8.dp)) {
                    listOf("❤️", "😂", "😮", "😢", "🙏", "👍", "🔥").forEach { e ->
                        Text(e, fontSize = 26.sp, modifier = Modifier.clip(CircleShape).clickable {
                            menu = false
                            if (io) x.reazLei = if (x.reazLei == e) "" else e
                            else { x.reaz = if (x.reaz == e) "" else e; if (x.reaz.isNotBlank() && Math.random() < .5) act.lancia { kotlinx.coroutines.delay(1500); act.manda(c, listOf("🥰", "Ti è piaciuto eh 😏", "❤️❤️", "Lo sapevo 😘").random(), false) } }
                            Store.salvaChat(ch)
                        }.padding(4.dp))
                    }
                }
                DropdownMenuItem({ Text("↩ Rispondi") }, { menu = false; rispondiA(x) })
                DropdownMenuItem({ Text("📋 Copia") }, { menu = false; clip.setText(AnnotatedString(x.t)) })
                DropdownMenuItem({ Text("🗑 Elimina", color = C.rosso) }, { menu = false; ch.m.remove(x); Store.salvaChat(ch) })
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

/* ================= SCHEDA CONTATTO ================= */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Scheda(act: MainActivity, c: Contatto) {
    val ctx = LocalContext.current
    Store.ver.intValue
    val ch = Store.chat(c.id)
    var voce by remember(c.id) { mutableStateOf(Store.voce(c)) }
    var tono by remember(c.id) { mutableStateOf(Store.tono(c)) }
    var rel by remember(c.id) { mutableStateOf(Store.rel(c)) }
    var freq by remember(c.id) { mutableIntStateOf(ch.freq) }
    var prova by remember { mutableStateOf(false) }
    var grande by remember { mutableStateOf(false) }
    fun salva() { ch.voce = voce; ch.tono = tono; ch.rel = rel; ch.freq = freq; Store.salvaChat(ch) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton({ salva(); act.schermo.value = "chat" }) { Text("← Chat", color = C.rosa, fontWeight = FontWeight.Bold) }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Avatar(c, 140.dp, Modifier.clickable { grande = true })
            Text(c.lei, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            Text("${c.eta} anni · ${relazione(c)}", color = C.mut)
            Text("${c.aspetto.replaceFirstChar { it.uppercase() }}. ${c.bio.replaceFirstChar { it.uppercase() }}.", color = C.mut, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
            TextButton({ act.scegliFoto(false) { l -> act.lancia { withContext(Dispatchers.IO) { Store.daUri(ctx, l[0], "p_${c.id}_${System.currentTimeMillis()}.jpg") }?.let { ch.foto = it; Store.salvaChat(ch) } } } }) { Text("Cambia foto profilo", color = C.rosa) }
        }
        Text("Chi è per te", color = C.mut)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Cervello.REL.forEach { (k, n) -> Scelta(n, rel == k) { rel = k } } }
        Text("La sua voce", color = C.mut)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Cervello.VOCI.forEach { (k, n) -> Scelta(n, voce == k) { voce = k } } }
        Text("Carattere", color = C.mut)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Cervello.TONI.forEach { (k, n) -> Scelta(n, tono == k) { tono = k } } }
        Text("Ti scrive da sola", color = C.mut)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf(90 to "Spesso", 240 to "Ogni tanto", 600 to "Poco", 100000 to "Mai").forEach { (k, n) -> Scelta(n, freq == k) { freq = k } } }
        Text("Le sue foto (te le manda ogni tanto; se l'album è vuoto ti manda selfie generati)", color = C.mut, fontSize = 13.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ch.album.forEachIndexed { i, n ->
                Box {
                    AsyncImage(Store.f(n), null, Modifier.size(84.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                    Text("✕", Modifier.align(Alignment.TopEnd).clip(CircleShape).background(Color(0xAA000000)).clickable { ch.album.removeAt(i); ch.inviate.clear(); Store.salvaChat(ch) }.padding(horizontal = 6.dp), color = Color.White)
                }
            }
            Box(Modifier.size(84.dp).clip(RoundedCornerShape(12.dp)).border(2.dp, C.linea, RoundedCornerShape(12.dp)).clickable {
                act.scegliFoto(true) { l -> act.lancia { withContext(Dispatchers.IO) { l.forEach { u -> Store.daUri(ctx, u, Store.id("a") + ".jpg")?.let { ch.album.add(it) } } }; Store.salvaChat(ch) } }
            }, contentAlignment = Alignment.Center) { Text("＋", fontSize = 28.sp, color = C.rosa) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton({
                salva(); prova = true
                act.lancia { val f = Cervello.voce(c, "Ciao ${Store.g.io}, mi senti bene? Questa è la mia voce.", "prova" + System.currentTimeMillis()); prova = false; Audio.play("prova", f, "Ciao ${Store.g.io}, mi senti bene?", c.eta) }
            }, Modifier.weight(1f), enabled = !prova) { Text(if (prova) "…" else "🔊 Senti la voce") }
            FilledTonalButton({ Ui.chiedi("Svuotare la chat con ${c.lei}?") { ch.m.clear(); Store.salvaChat(ch) } }, Modifier.weight(1f)) { Text("Svuota chat") }
        }
        OutlinedButton({ Ui.chiedi("Eliminare ${c.lei} e la sua chat?") { Store.elimina(c.id); act.attiva.value = ""; act.schermo.value = "elenco" } }, Modifier.fillMaxWidth()) { Text("Elimina contatto", color = C.rosso) }
        Button({ salva(); act.schermo.value = "chat"; Ui.toast("Salvato") }, Modifier.fillMaxWidth().height(50.dp)) { Text("Salva", fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(20.dp))
    }
    if (grande) FotoGrande(c) { grande = false }
}

/* ================= PROFILO (tu) ================= */
@Composable
fun Profilo(act: MainActivity) {
    val ctx = LocalContext.current
    Store.ver.intValue
    val g = Store.g
    var io by remember { mutableStateOf(g.io) }; var info by remember { mutableStateOf(g.info) }; var chiave by remember { mutableStateOf(g.chiave) }
    fun salva() { g.io = io.ifBlank { "Massi" }; g.info = info; g.chiave = chiave.trim(); Store.salvaG() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton({ salva(); act.schermo.value = "elenco" }) { Text("← Chat", color = C.rosa, fontWeight = FontWeight.Bold) }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(120.dp).clip(CircleShape).background(C.sua).clickable {
                act.scegliFoto(false) { l -> act.lancia { withContext(Dispatchers.IO) { Store.daUri(ctx, l[0], "io_${System.currentTimeMillis()}.jpg") }?.let { g.foto = it; Store.salvaG() } } }
            }, contentAlignment = Alignment.Center) {
                if (g.foto.isNotBlank() && Store.f(g.foto).exists()) AsyncImage(Store.f(g.foto), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Text("👤", fontSize = 50.sp)
            }
            Text("Tocca per cambiare la tua foto", color = C.mut, fontSize = 13.sp)
        }
        OutlinedTextField(io, { io = it.take(20) }, Modifier.fillMaxWidth(), label = { Text("Il tuo nome") }, singleLine = true)
        OutlinedTextField(info, { info = it.take(600) }, Modifier.fillMaxWidth(), label = { Text("Cose che sanno di te (tutte)") }, minLines = 3,
            placeholder = { Text("es. lavoro nella raccolta rifiuti, turni da 6:20, ho due gatti Pandoro e Ultimo") })
        OutlinedTextField(chiave, { chiave = it }, Modifier.fillMaxWidth(), label = { Text("Chiave Gemini (facoltativa)") }, singleLine = true, visualTransformation = Nascosta,
            supportingText = { Text("Vuota = usa il tuo server. Con la chiave chiama Google direttamente.") })
        PrendiChiave("Gemini")
        ChiaviRiserva(C.mut)
        val n = Store.elenco().sumOf { Store.chat(it).m.size }
        Text("${Store.elenco().size} chat · $n messaggi · ${Store.rubrica.size + g.extra.size} contatti in rubrica", color = C.mut, fontSize = 13.sp)
        Text("Niente suoni, niente vibrazioni, niente notifiche: i messaggi li vedi aprendo l'app.", color = C.mut, fontSize = 13.sp)
        Button({ salva(); act.schermo.value = "elenco"; Ui.toast("Salvato") }, Modifier.fillMaxWidth().height(50.dp)) { Text("Salva", fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun Scelta(t: String, on: Boolean, fn: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(if (on) C.verde.copy(alpha = .25f) else C.sua).clickable { fn() }.padding(horizontal = 14.dp, vertical = 8.dp)) {
        Text(t, color = if (on) C.verde else C.testo, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
fun AvatarParla(c: Contatto, parla: Boolean, size: Dp) {
    val t = rememberInfiniteTransition(label = "a")
    val s by t.animateFloat(1f, if (parla) 1.08f else 1.02f, infiniteRepeatable(tween(if (parla) 280 else 1600), RepeatMode.Reverse), label = "s")
    val g by t.animateFloat(.2f, if (parla) .9f else .35f, infiniteRepeatable(tween(if (parla) 420 else 1800), RepeatMode.Reverse), label = "g")
    Box(contentAlignment = Alignment.Center) {
        Box(Modifier.size(size * 1.25f).scale(s).clip(CircleShape).background(Brush.radialGradient(listOf(C.rosa.copy(alpha = g), Color.Transparent))))
        Avatar(c, size, Modifier.scale(s))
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
