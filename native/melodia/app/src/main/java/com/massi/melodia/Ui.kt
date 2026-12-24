package com.massi.melodia

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object C {
    val bg = Color(0xFF120C1C); val pan = Color(0xFF1C1429); val pan2 = Color(0xFF261B37); val line = Color(0xFF352750)
    val tx = Color(0xFFF6EFFA); val mut = Color(0xFFA998BD); val ac = Color(0xFFFF8A5C); val ac2 = Color(0xFFE0457B)
    val ok = Color(0xFF79D6A8); val scuro = Color(0xFF22101A)
    val grad = Brush.horizontalGradient(listOf(ac, ac2))
}

@Composable
fun Tema(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = C.ac, onPrimary = C.scuro, background = C.bg, onBackground = C.tx,
        surface = C.pan, onSurface = C.tx, surfaceVariant = C.pan2, onSurfaceVariant = C.mut, secondary = C.ac2, outline = C.line), content = content)
}

object Ui {
    var snack: SnackbarHostState? = null
    var scope: CoroutineScope? = null
    var pro by mutableStateOf(false)
    var impostazioni by mutableStateOf(false)
    var generi by mutableStateOf(false)
    var lingue by mutableStateOf(false)
    var scarica by mutableStateOf<Song?>(null)
    var rinomina by mutableStateOf<Song?>(null)
    var elimina by mutableStateOf<Song?>(null)
    var suInCima by mutableIntStateOf(0)
    var altre by mutableStateOf(false)
    var menu by mutableStateOf<Song?>(null)
    var desc by mutableStateOf("")
    var extra by mutableStateOf("")
    var own by mutableStateOf(false)
    var ownT by mutableStateOf("")
    fun cambiaTesto(s: Song) {
        own = true; ownT = s.lyrics; desc = (s.desc ?: "").ifBlank { s.title }
        if (GEN.any { it.n == s.genre }) Store.gn = s.genre
        VOC.indexOfFirst { it.first == s.voice }.let { if (it >= 0) Store.vi = it }
        Store.ver.intValue++; suInCima++; toast("Correggi il testo e premi Crea")
    }
    fun toast(msg: String) { val s = snack ?: return; scope?.launch { s.currentSnackbarData?.dismiss(); s.showSnackbar(msg) } }
}

@Composable
fun App(act: MainActivity) {
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    SideEffect { Ui.snack = snack; Ui.scope = scope }
    LaunchedEffect(Unit) { while (true) { delay(500); Lettore.aggiorna() } }
    LaunchedEffect(Unit) { if (Store.pcode.isNotBlank()) Rete.crediti(Store.pcode)?.let { Store.pcred = it; Store.ver.intValue++ } }
    Scaffold(containerColor = C.bg, snackbarHost = { SnackbarHost(snack) },
        bottomBar = { if (Lettore.cur != null) Barra() }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) { Pagina(act) }
    }
    if (Ui.generi) Generi()
    if (Ui.lingue) Lingue()
    if (Ui.pro) Pro()
    if (Ui.impostazioni) Impostazioni()
    Ui.scarica?.let { Scarica(it) }
    Ui.rinomina?.let { Rinomina(it) }
    Ui.menu?.let { Menu(it) }
    Ui.elimina?.let { s ->
        AlertDialog(onDismissRequest = { Ui.elimina = null }, containerColor = C.pan,
            title = { Text("Eliminare \"${s.title}\"?", color = C.tx) },
            text = { Text("La canzone sparisce da questo telefono.", color = C.mut) },
            confirmButton = { TextButton(onClick = { if (Lettore.cur == s.id) Lettore.chiudi(); Store.elimina(s); Ui.elimina = null; Ui.toast("Eliminata") }) { Text("Elimina", color = Color(0xFFFF6B7A)) } },
            dismissButton = { TextButton(onClick = { Ui.elimina = null }) { Text("Annulla", color = C.mut) } })
    }
}

@Composable
fun Chip(t: String, on: Boolean, tratteggio: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.padding(end = 8.dp, bottom = 8.dp).clip(RoundedCornerShape(50))
        .then(if (on) Modifier.background(C.ac) else Modifier.background(C.pan2).border(1.dp, if (tratteggio) C.mut else C.line, RoundedCornerShape(50)))
        .clickable(onClick = onClick).padding(horizontal = 13.dp, vertical = 7.dp)) {
        Text(t, fontSize = 14.sp, color = if (on) C.scuro else if (tratteggio) C.tx else C.mut, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
fun Campo(v: String, onV: (String) -> Unit, ph: String, modifier: Modifier = Modifier, righe: Int = 1, password: Boolean = false) {
    OutlinedTextField(v, onV, modifier.fillMaxWidth().semantics { contentDescription = ph.lines().first() }, placeholder = { Text(ph, color = C.mut) }, minLines = righe, maxLines = if (righe > 1) 14 else 1,
        singleLine = righe == 1, shape = RoundedCornerShape(14.dp), textStyle = TextStyle(color = C.tx, fontSize = 15.sp),
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = C.bg, unfocusedContainerColor = C.bg, focusedBorderColor = C.ac, unfocusedBorderColor = C.line, cursorColor = C.ac))
}

@Composable
fun Etichetta(t: String) = Text(t, fontSize = 13.sp, color = C.mut, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Pagina(act: MainActivity) {
    Store.ver.intValue
    val ctx = LocalContext.current
    val desc = Ui.desc; val extra = Ui.extra; val own = Ui.own; val ownT = Ui.ownT
    var q by rememberSaveable { mutableStateOf("") }
    val lista = rememberLazyListState()
    LaunchedEffect(Ui.suInCima) { if (Ui.suInCima > 0) lista.animateScrollToItem(0) }

    LazyColumn(state = lista, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        item {
            Store.ver.intValue
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Melodia", style = TextStyle(brush = C.grad, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold), modifier = Modifier.weight(1f))
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(C.pan).border(1.dp, C.line, RoundedCornerShape(12.dp))
                    .clickable { Ui.impostazioni = true }.semantics { contentDescription = "Impostazioni" }, contentAlignment = Alignment.Center) { Text("⚙️", fontSize = 18.sp) }
            }
            Text("1. Scrivi di cosa parla  2. Scegli il genere  3. Premi Crea", color = C.mut)
        }
        item {
            Store.ver.intValue
            val altre = Ui.altre || own
            Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.pan).border(1.dp, C.line, RoundedCornerShape(20.dp)).padding(16.dp)) {
                Text("Di cosa parla la canzone?", fontWeight = FontWeight.SemiBold, color = C.tx, modifier = Modifier.padding(bottom = 8.dp))
                Campo(desc, { Ui.desc = it }, "Es. una canzone allegra sul mio gatto Pandoro che ruba il cibo dal tavolo", righe = 3)
                Text("Nessuna idea? Toccane una:", fontSize = 13.sp, color = C.mut, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                FlowRow {
                    IDEE.forEach { (t, d) -> Chip(t, false) { Ui.desc = d; Store.ver.intValue++ } }
                    Chip("🎲 Sorprendimi", false, true) { val x = IDEE.random(); Ui.desc = x.second; Store.scegliGenere(FAV.random()); Ui.toast("Idea: ${x.first}") }
                }
                Etichetta("Genere")
                val gn = Store.gn
                FlowRow {
                    (listOf(gn) + Store.grec + FAV).distinct().take(7).forEach { n -> Chip(n, n == gn) { Store.scegliGenere(n) } }
                    Chip("🌍 Altri generi (${GEN.size})", false, true) { Ui.generi = true }
                }
                if (own) {
                    Etichetta("Il tuo testo (puoi correggerlo)")
                    Campo(ownT, { Ui.ownT = it }, "[verse]\nPrima strofa…\n\n[chorus]\nRitornello…", righe = 9)
                }
                Box(Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.grad)
                    .clickable(enabled = !Crea.lavoro) { Crea.nuova(desc, own, ownT, extra) { } }.padding(18.dp), contentAlignment = Alignment.Center) {
                    Text(if (Crea.lavoro) "⏳ Sto creando…" else "✨ Crea la canzone", color = C.scuro, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                }
                if (Crea.passo > 0) Progresso()
                if (Crea.errore.isNotBlank()) Text(Crea.errore, color = Color(0xFFFFD5E2), fontSize = 14.sp, modifier = Modifier.padding(top = 12.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp)).background(Color(0xFF3A1626)).border(1.dp, Color(0xFF7A2A46), RoundedCornerShape(14.dp)).padding(12.dp))
                Row(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { Ui.altre = !Ui.altre }
                    .padding(vertical = 8.dp).semantics { contentDescription = "Altre opzioni" }, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("⚙️ Altre opzioni", color = C.tx, fontWeight = FontWeight.SemiBold)
                        Text("${VOC[Store.vi].first} · ${DUR[Store.di].first} · ${Store.lingua().n} · ${if (Store.eng == "pro") "Pro" else "Gratis"}", fontSize = 13.sp, color = C.mut)
                    }
                    Text(if (altre) "▴" else "▾", color = C.mut, fontSize = 20.sp)
                }
                if (altre) Opzioni(extra, own)
            }
        }
        item {
            Store.ver.intValue
            Text("Le mie canzoni", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = C.tx, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp))
            if (Store.songs.size > 3) Campo(q, { q = it }, "🔎 Cerca tra le canzoni")
        }
        val qq = q.trim().lowercase()
        val L = Store.songs.toList().filter { qq.isBlank() || (it.title + " " + it.genre + " " + it.lyrics).lowercase().contains(qq) }
        if (L.isEmpty()) item { Text(if (qq.isNotBlank()) "Nessuna canzone trovata." else "Qui troverai le tue canzoni. Tocca una canzone per ascoltarla.", color = C.mut, modifier = Modifier.fillMaxWidth().padding(28.dp)) }
        items(L, key = { it.id }) { s -> Store.ver.intValue; Riga(s, act) }
        item {
            Store.ver.intValue
            Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                OutlinedButton(onClick = { act.importa.launch(arrayOf("audio/*")) }, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, C.mut),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = C.tx)) { Text("＋ Aggiungi una canzone dal telefono") }
                val n = Store.songs.size
                Text("Salvate su questo telefono: $n " + if (n == 1) "canzone" else "canzoni", fontSize = 12.sp, color = C.mut, modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}

val IDEE = listOf(
    "🎂 Compleanno" to "una canzone di buon compleanno allegra e simpatica per una persona speciale",
    "❤️ Dedica d'amore" to "una dedica d'amore dolce e romantica per la persona che amo",
    "🐱 I miei gatti" to "una canzone allegra sui miei gatti Pandoro e Ultimo che mi svegliano alle tre di notte per mangiare",
    "😴 Ninna nanna" to "una ninna nanna dolce e lenta per far addormentare un bambino",
    "💪 Grinta" to "una canzone di motivazione per alzarsi presto e non mollare mai",
    "🎉 Festa" to "una canzone da festa con gli amici, da ballare tutti insieme",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Opzioni(extra: String, own: Boolean) {
    Store.ver.intValue
    Column {
                Etichetta("Lingua del testo")
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.bg).border(1.dp, C.line, RoundedCornerShape(14.dp))
                    .clickable { Ui.lingue = true }.padding(horizontal = 14.dp, vertical = 13.dp).semantics { contentDescription = "Lingua del testo: ${Store.lingua().n}" }) {
                    Text(Store.lingua().n, color = C.tx, modifier = Modifier.weight(1f)); Text("▾", color = C.mut)
                }
                Etichetta("Voce")
                val vi = Store.vi
                FlowRow { VOC.forEachIndexed { i, v -> Chip(v.first, vi == i) { Store.vi = i; Store.ver.intValue++ } } }
                Etichetta("Durata")
                val di = Store.di
                FlowRow { DUR.forEachIndexed { i, v -> Chip(v.first, di == i) { Store.di = i; Store.ver.intValue++ } } }
                Etichetta("Stile in più (facoltativo)")
                Campo(extra, { Ui.extra = it }, "Es. sax, anni 80, voce roca, molto lenta")
                HorizontalDivider(Modifier.padding(top = 14.dp), color = C.line)
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Ho già il testo, uso il mio", color = C.tx, modifier = Modifier.weight(1f))
                    Switch(own, { Ui.own = it }, modifier = Modifier.semantics { contentDescription = "Ho già il testo" },
                        colors = SwitchDefaults.colors(checkedTrackColor = C.ac, checkedThumbColor = Color.White, uncheckedTrackColor = C.line, uncheckedThumbColor = Color.White, uncheckedBorderColor = C.line))
                }
                OutlinedButton(onClick = { Crea.scriviSolo(Ui.desc) { _, l -> Ui.own = true; Ui.ownT = l } }, Modifier.padding(top = 8.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, C.line), colors = ButtonDefaults.outlinedButtonColors(containerColor = C.pan2, contentColor = C.tx)) {
                    Text(if (Crea.soloTesto) "⏳ Scrivo il testo…" else "📝 Scrivi solo il testo, lo correggo io", fontWeight = FontWeight.SemiBold)
                }
                Etichetta("Qualità")
                val eng = Store.eng
                FlowRow {
                    Chip("Gratis", eng != "pro") { Store.eng = "free"; Store.ver.intValue++ }
                    Chip("✦ Pro · qualità alta", eng == "pro") { Store.eng = "pro"; Store.ver.intValue++; if (Store.pcode.isBlank()) Ui.pro = true }
                }
                val info = if (Store.eng != "pro") "Gratis con Hugging Face. Per una qualità molto più alta prova ✦ Pro."
                    else if (Store.pcode.isNotBlank()) "Codice Pro ${Store.pcode} · canzoni rimaste: ${if (Store.pcred < 0) "…" else Store.pcred} · ricarica"
                    else "Per usare Pro compra un pacchetto (da 1,99 €)."
                Text(info, fontSize = 13.sp, color = C.mut, modifier = Modifier.clickable { Ui.pro = true }.padding(vertical = 4.dp))
    }
}

@Composable
fun Progresso() {
    Column(Modifier.padding(top = 14.dp)) {
        listOf("Scrivo il testo", Crea.scritta2, "Preparo la canzone").forEachIndexed { i, t ->
            val n = i + 1
            val (seg, col) = when { Crea.passo > n -> "✓ " to C.ok; Crea.passo == n -> "◌ " to C.tx; else -> "○ " to C.mut }
            Text(seg + t, fontSize = 14.sp, color = col, modifier = Modifier.padding(vertical = 2.dp))
        }
        LinearProgressIndicator(progress = { Crea.barra }, modifier = Modifier.padding(top = 10.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)), color = C.ac, trackColor = C.pan2)
    }
}

fun hue(s: String): Float { var h = 0; for (c in s) h = (h * 31 + c.code) % 360; return h.toFloat() }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Riga(s: Song, act: MainActivity) {
    Store.ver.intValue
    val ctx = LocalContext.current
    val sua = Lettore.cur == s.id
    val aperta = Crea.aperto == s.id
    Column(Modifier.padding(top = 10.dp)) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.pan).border(1.dp, if (sua) C.ac else C.line, RoundedCornerShape(16.dp))
            .clickable { if (sua) { if (Lettore.suona) Lettore.pausa() else Lettore.riprendi() } else Lettore.play(s) }.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            val h = hue(s.title)
            Box(Modifier.size(58.dp).clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(Color.hsl(h, .8f, .6f), Color.hsl((h + 70) % 360, .7f, .4f))))
                .clickable { if (sua) { if (Lettore.suona) Lettore.pausa() else Lettore.riprendi() } else Lettore.play(s) }.semantics { contentDescription = "Ascolta ${s.title}" }, contentAlignment = Alignment.Center) {
                Text(if (sua && Lettore.suona) "❚❚" else "▶", color = Color.White, fontSize = 20.sp)
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(s.title, fontWeight = FontWeight.SemiBold, color = C.tx, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${s.genre} · ${s.voice} · " + SimpleDateFormat("d/M/yyyy", Locale.ITALY).format(Date(s.t)), fontSize = 13.sp, color = C.mut, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Tasto("⬇️", "Scarica") { Ui.scarica = s }
            Tasto("⋮", "Altro") { Ui.menu = s }
        }
        if (aperta) Column(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.bg).padding(12.dp)) {
            Text(s.title, color = C.tx, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 6.dp))
            Text(if (s.lyrics.isNotBlank()) pretty(s.lyrics) else "(testo non disponibile)", color = C.mut, fontSize = 14.sp)
            Box(Modifier.padding(top = 10.dp)) { Piccolo("Chiudi il testo") { Crea.aperto = null } }
        }
    }
}

@Composable
fun Tasto(e: String, d: String, onClick: () -> Unit) {
    Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).semantics { contentDescription = d }, contentAlignment = Alignment.Center) { Text(e, fontSize = 17.sp) }
}

@Composable
fun Piccolo(t: String, onClick: () -> Unit) {
    Box(Modifier.padding(end = 8.dp, bottom = 8.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, C.mut, RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text(t, color = C.mut, fontSize = 14.sp)
    }
}

@Composable
fun Barra() {
    val s = Store.trova(Lettore.cur) ?: return
    Column(Modifier.fillMaxWidth().background(Color(0xF5120C1C)).border(1.dp, C.line).navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tasto("⏮", "Precedente") { Lettore.precedente() }
            Box(Modifier.size(46.dp).clip(CircleShape).background(C.tx).clickable { if (Lettore.suona) Lettore.pausa() else Lettore.riprendi() }
                .semantics { contentDescription = "Play o pausa" }, contentAlignment = Alignment.Center) { Text(if (Lettore.suona) "❚❚" else "▶", color = C.bg, fontSize = 18.sp) }
            Tasto("⏭", "Successiva") { Lettore.salta(1) }
            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(s.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = C.tx, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(fmt(Lettore.pos) + " / " + fmt(Lettore.durata), fontSize = 12.sp, color = C.mut)
            }
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(if (Store.rep) C.ac.copy(alpha = .25f) else Color.Transparent)
                .clickable { Store.rep = !Store.rep; Store.ver.intValue++; Ui.toast(if (Store.rep) "Ripeto questa canzone" else "Ripetizione spenta") }
                .semantics { contentDescription = "Ripeti" }, contentAlignment = Alignment.Center) { Text("🔁", fontSize = 17.sp) }
            Tasto("✕", "Chiudi lettore") { Lettore.chiudi() }
        }
        Slider(value = if (Lettore.durata > 0) Lettore.pos.toFloat() / Lettore.durata else 0f, onValueChange = { if (Lettore.durata > 0) Lettore.vai((it * Lettore.durata).toInt()) },
            modifier = Modifier.height(24.dp).semantics { contentDescription = "Posizione" }, colors = SliderDefaults.colors(thumbColor = C.ac, activeTrackColor = C.ac, inactiveTrackColor = C.pan2))
    }
}

@Composable
fun Foglio(titolo: String, chiudi: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    AlertDialog(onDismissRequest = chiudi, containerColor = C.pan, titleContentColor = C.tx, textContentColor = C.tx,
        title = { Text(titolo, fontWeight = FontWeight.ExtraBold) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), content = content) },
        confirmButton = { TextButton(onClick = chiudi) { Text("Chiudi", color = C.mut) } })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Generi() {
    var q by remember { mutableStateOf("") }
    Foglio("Tutti i generi", { Ui.generi = false }) {
        Campo(q, { q = it }, "🔎 Cerca: thailandese, tango, napoletana…")
        val t = q.trim().lowercase()
        val L = GEN.filter { t.isBlank() || (it.n + " " + it.grp + " " + it.tags).lowercase().contains(t) }
        if (L.isEmpty()) Text("Nessun genere trovato. Scrivilo in \"Stile in più\".", color = C.mut, modifier = Modifier.padding(16.dp))
        L.groupBy { it.grp }.forEach { (g, l) ->
            Etichetta(g)
            FlowRow { val gsel = Store.gn
            l.forEach { x -> Chip(x.n, x.n == gsel) { Store.scegliGenere(x.n); Ui.generi = false; Ui.toast("Genere: ${x.n}") } } }
        }
    }
}

@Composable
fun Lingue() {
    var q by remember { mutableStateOf("") }
    Foglio("Lingua del testo", { Ui.lingue = false }) {
        Campo(q, { q = it }, "🔎 Cerca una lingua")
        LANG.forEachIndexed { i, l ->
            if (q.isBlank() || l.n.lowercase().contains(q.trim().lowercase()))
                Text(l.n, color = if (i == Store.li) C.ac else C.tx, fontWeight = if (i == Store.li) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.fillMaxWidth().clickable { Store.li = i; Store.ver.intValue++; Ui.lingue = false }.padding(vertical = 11.dp, horizontal = 4.dp))
        }
    }
}

@Composable
fun Pro() {
    var code by remember { mutableStateOf(Store.pcode) }
    val sc = rememberCoroutineScope()
    Foglio("✦ Melodia Pro", { Ui.pro = false }) {
        Text("Canzoni con Google Lyria: voce più vera, musica più ricca, fino a circa 3 minuti. Paghi solo le canzoni che fai: nessun abbonamento.", color = C.mut, fontSize = 14.sp)
        Row(Modifier.padding(vertical = 10.dp)) { Text("Melodia Pro: da 1,99 €, senza abbonamento", color = C.ok, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
        Text("Suno Pro: 10 $ al mese, abbonamento", color = C.mut, fontSize = 13.sp)
        listOf("10 canzoni" to "1,99 €", "40 canzoni" to "4,99 €", "100 canzoni" to "9,99 €").forEach { (a, b) ->
            Row(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.pan2).border(1.dp, C.line, RoundedCornerShape(14.dp))
                .clickable { Ui.toast("I pagamenti si attivano a breve") }.padding(13.dp)) {
                Text(a, color = C.tx, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)); Text(b, color = C.ac, fontWeight = FontWeight.ExtraBold)
            }
        }
        Text("Hai già un codice Pro?", color = C.tx, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
        Campo(code, { code = it.uppercase() }, "Es. K7QM2XPA")
        Text("Se una canzone non riesce, il credito ti viene restituito.", color = C.mut, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Button(onClick = {
            val c = code.trim().uppercase(); if (c.isBlank()) return@Button
            sc.launch {
                val n = Rete.crediti(c)
                if (n == null) Ui.toast("Codice non valido o connessione assente")
                else { Store.pcode = c; Store.pcred = n; Store.eng = "pro"; Store.ver.intValue++; Ui.pro = false; Ui.toast("Pro attivo: $n canzoni") }
            }
        }, Modifier.padding(top = 10.dp).fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = C.ac, contentColor = C.scuro)) { Text("Usa il codice", fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun Impostazioni() {
    var t by remember { mutableStateOf(Store.tok) }
    val ctx = LocalContext.current
    Foglio("Impostazioni", { Ui.impostazioni = false }) {
        Text("La musica la crea ACE-Step su Hugging Face, gratis. Senza chiave puoi fare circa una canzone al giorno; con la tua chiave gratuita di Hugging Face ne fai di più.", color = C.mut, fontSize = 14.sp)
        Text("Chiave Hugging Face (facoltativa)", color = C.tx, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
        Campo(t, { t = it }, "hf_…", password = true)
        Text("La crei su huggingface.co/settings/tokens (tipo \"Read\"). Resta salvata solo su questo telefono.", color = C.ac, fontSize = 13.sp,
            modifier = Modifier.padding(top = 6.dp).clickable { try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://huggingface.co/settings/tokens"))) } catch (_: Exception) {} })
        PrendiChiave("Hugging Face")
        Spacer(Modifier.height(14.dp))
        ChiaviRiserva(C.mut)
        Button(onClick = { Store.tok = t.trim(); Ui.impostazioni = false; Ui.toast("Salvato") }, Modifier.padding(top = 12.dp).fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = C.ac, contentColor = C.scuro)) { Text("Salva", fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun Scarica(s: Song) {
    val ctx = LocalContext.current
    val sc = rememberCoroutineScope()
    var stato by remember { mutableStateOf(if (s.voc != null && s.bgm != null) "Voce e musica già separate: scaricano subito." else "La prima volta la separazione richiede 1–3 minuti.") }
    var occupato by remember { mutableStateOf(false) }
    val n = FileAudio.nome(s); val ext = Store.estensione(s.mime)
    fun chiudi() { Ui.scarica = null }
    fun audio() = FileAudio.scarica(ctx, Store.f(s.file), null, "$n.$ext", s.mime)
    fun testo() = FileAudio.scarica(ctx, null, FileAudio.testo(s).toByteArray(), "$n - testo.txt", "text/plain")
    fun parte(voce: Boolean) {
        occupato = true; stato = "⏳ Separo voce e musica…"
        sc.launch {
            try {
                Rete.separa(s) { m -> stato = "⏳ " + m.replaceFirstChar { it.uppercase() } }
                val ok = FileAudio.scarica(ctx, Store.f(if (voce) s.voc!! else s.bgm!!), null, n + if (voce) " - solo voce.wav" else " - solo musica.wav", "audio/wav")
                stato = if (ok) "✅ Pronte. Tocca l'altra per scaricare anche quella." else "⚠️ Non riesco a salvare il file."
                if (ok) Ui.toast(if (voce) "Voce salvata in Download/Melodia" else "Musica salvata in Download/Melodia")
            } catch (e: Exception) { stato = "⚠️ " + (e.message ?: "errore") } finally { occupato = false }
        }
    }
    Foglio("Scarica “${s.title}”", { chiudi() }) {
        @Composable fun Voce(t: String, on: Boolean = true, f: () -> Unit) {
            Text(t, color = if (on) C.tx else C.mut, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = .07f)).clickable(enabled = on, onClick = f).padding(14.dp))
        }
        Voce("🎵📝 Canzone e testo") { val a = audio(); if (s.lyrics.isNotBlank()) testo(); Ui.toast(if (a) "Canzone e testo salvati in Download/Melodia" else "Non riesco a salvare"); chiudi() }
        Voce("🎵 Solo audio (.$ext)") { Ui.toast(if (audio()) "Audio salvato in Download/Melodia" else "Non riesco a salvare"); chiudi() }
        Voce("📝 Solo testo (.txt)", s.lyrics.isNotBlank()) { Ui.toast(if (testo()) "Testo salvato in Download/Melodia" else "Non riesco a salvare"); chiudi() }
        Voce("🎤 Solo voce, senza musica", !occupato) { parte(true) }
        Voce("🎸 Solo musica, senza voce", !occupato) { parte(false) }
        Text(stato, fontSize = 13.sp, color = C.mut, modifier = Modifier.padding(top = 10.dp, start = 4.dp))
    }
}

@Composable
fun Rinomina(s: Song) {
    var t by remember { mutableStateOf(s.title) }
    AlertDialog(onDismissRequest = { Ui.rinomina = null }, containerColor = C.pan,
        title = { Text("Nuovo titolo", color = C.tx) }, text = { Campo(t, { t = it }, "Titolo") },
        confirmButton = { TextButton(onClick = { if (t.isNotBlank()) { s.title = t.trim().take(60); Store.salva(); Ui.toast("Rinominata") }; Ui.rinomina = null }) { Text("Salva", color = C.ac) } },
        dismissButton = { TextButton(onClick = { Ui.rinomina = null }) { Text("Annulla", color = C.mut) } })
}

@Composable
fun Menu(s: Song) {
    val ctx = LocalContext.current
    fun voce(t: String, f: () -> Unit) = Pair(t, f)
    val L = buildList {
        add(voce("📝 Leggi il testo") { Crea.aperto = s.id })
        add(voce("📤 Condividi") { FileAudio.condividi(ctx, s) })
        add(voce("✏️ Rinomina") { Ui.rinomina = s })
        if (s.lyrics.isNotBlank()) add(voce("📋 Copia il testo") { FileAudio.copia(ctx, s) })
        if (s.lyrics.isNotBlank() && s.genre != "Importata") {
            add(voce("🔁 Nuova versione (stesso testo, musica nuova)") { Crea.nuovaVersione(s) })
            add(voce("📝 Cambia il testo e rifalla") { Ui.cambiaTesto(s) })
        }
        add(voce("🗑️ Elimina") { Ui.elimina = s })
    }
    Foglio(s.title, { Ui.menu = null }) {
        L.forEach { (t, f) ->
            Text(t, color = if (t.startsWith("🗑")) Color(0xFFFF6B7A) else C.tx, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = .07f)).clickable { Ui.menu = null; f(); Store.ver.intValue++ }.padding(14.dp))
        }
    }
}
