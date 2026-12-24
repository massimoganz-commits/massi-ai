@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.massi.stati

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val VIOLA = Color(0xFF6C5CE7); private val ROSA = Color(0xFFFF5C9A); private val AMBRA = Color(0xFFFFB547); private val VERDE = Color(0xFF2FCB8A)
/** l'anello delle storie: è il segno di tutta l'app */
private val ANELLO = Brush.linearGradient(listOf(VIOLA, ROSA, AMBRA))
private val TASTO = Brush.horizontalGradient(listOf(VIOLA, Color(0xFFB04CD8)))

class MainActivity : ComponentActivity() {
    private var chiesta = Fonte.WA
    private val prendi = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val u = r.data?.data ?: return@registerForActivityResult
        if (try { Dati.scelta(this, chiesta, u) } catch (_: Exception) { false }) aggiorna() else dico("Non è la cartella di ${chiesta.nome}. Riprova e tocca subito il tasto in basso, senza cambiare cartella.")
    }
    fun dico(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()
    override fun onCreate(b: Bundle?) { super.onCreate(b); b?.getString("chiesta")?.let { chiesta = Fonte.valueOf(it) }; enableEdgeToEdge(); setContent { Tema { Tutto(this) } } }
    // chiaro o scuro cambiato con l'app aperta: anche l'ora e la batteria in alto devono restare leggibili
    override fun onConfigurationChanged(n: android.content.res.Configuration) { super.onConfigurationChanged(n); enableEdgeToEdge() }
    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); o.putString("chiesta", chiesta.name) }
    override fun onResume() { super.onResume(); aggiorna() }   // appena torni da WhatsApp gli stati nuovi sono già qui
    fun aggiorna() { lifecycleScope.launch { val n = Dati.aggiorna(this@MainActivity); if (n > 0) dico(if (n == 1) "Salvato 1 stato nuovo" else "Salvati $n stati nuovi") } }
    fun chiedi(f: Fonte) {
        chiesta = f
        val u = DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", f.daAprire)
        try { prendi.launch(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(DocumentsContract.EXTRA_INITIAL_URI, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)) }
        catch (_: Exception) { dico("Su questo telefono non riesco ad aprire la scelta della cartella.") }
    }
    fun apri(f: Fonte) { val i = packageManager.getLaunchIntentForPackage(f.pacchetto); if (i == null) dico("${f.nome} non è installato") else startActivity(i) }
    fun salva(l: List<Pezzo>) { lifecycleScope.launch { val (si, no) = Dati.salva(this@MainActivity, l)
        dico(if (no > 0) "Salvati $si, non riusciti $no" else if (si == 0) "Già salvato" else if (si == 1) "Salvato in galleria" else "Salvati $si in galleria") } }
    fun elimina(l: List<Pezzo>) { lifecycleScope.launch { val n = Dati.elimina(this@MainActivity, l); dico(if (n == 1) "Eliminato" else "Eliminati $n") } }
    fun condividi(l: List<Pezzo>) {
        if (l.isEmpty()) return
        val tipo = if (l.all { it.video }) "video/*" else if (l.none { it.video }) "image/*" else "*/*"
        val i = if (l.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, l[0].uri) else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList<Uri>(l.map { it.uri }))
        val clip = ClipData.newRawUri("Stati", l[0].uri); l.drop(1).forEach { clip.addItem(ClipData.Item(it.uri)) }
        i.setType(if (l.size == 1) l[0].mime else tipo).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).clipData = clip
        try { startActivity(Intent.createChooser(i, "Condividi")) } catch (_: Exception) { dico("Non riesco a condividerlo: salvalo e riprova dalla galleria.") }
    }
}

@Composable
fun Tema(c: @Composable () -> Unit) {
    val s = isSystemInDarkTheme()
    MaterialTheme(if (s) darkColorScheme(primary = Color(0xFFA99BFF), background = Color(0xFF10131C), surface = Color(0xFF1A1E2B), onBackground = Color.White, onSurface = Color.White, onSurfaceVariant = Color(0xFFA9B0C3))
        else lightColorScheme(primary = VIOLA, background = Color(0xFFF4F6FB), surface = Color.White, onBackground = Color(0xFF171A26), onSurface = Color(0xFF171A26), onSurfaceVariant = Color(0xFF5B6275)), content = c)
}

@Composable
fun Tutto(a: MainActivity) {
    val k = MaterialTheme.colorScheme
    var pagina by remember { mutableIntStateOf(0) }
    var video by remember { mutableStateOf(false) }
    var scelti by remember { mutableStateOf(setOf<Uri>()) }
    var aperto by remember { mutableStateOf<Uri?>(null) }
    var menu by remember { mutableStateOf(false) }
    var guida by remember { mutableStateOf(false) }
    var daEliminare by remember { mutableStateOf<List<Pezzo>?>(null) }
    var daSolo by remember { mutableStateOf(Dati.daSolo(a)) }
    val stati = Dati.stati.value; val salvati = Dati.salvati.value; val nomi = Dati.nomiSalvati.value; val pronto = Dati.pronto.value
    val fonte = if (pagina == 1) Fonte.WB else Fonte.WA
    val tutti: List<Pezzo>? = if (pagina == 2) salvati else stati[fonte]
    val lista = tutti.orEmpty().filter { it.video == video }
    val presi = tutti.orEmpty().filter { it.uri in scelti }
    fun vai(p: Int) { pagina = p; scelti = emptySet() }
    BackHandler(scelti.isNotEmpty()) { scelti = emptySet() }
    val buio = isSystemInDarkTheme()
    Box(Modifier.fillMaxSize().background(k.background).drawBehind {
        // due luci morbide dietro, viola in alto e rosa in basso
        drawCircle(Brush.radialGradient(listOf(VIOLA.copy(alpha = if (buio) .38f else .20f), Color.Transparent), Offset(0f, 0f), size.width), size.width, Offset(0f, 0f))
        drawCircle(Brush.radialGradient(listOf(ROSA.copy(alpha = if (buio) .20f else .13f), Color.Transparent), Offset(size.width, size.height * .8f), size.width * .9f), size.width * .9f, Offset(size.width, size.height * .8f))
    }) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 18.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (presi.isNotEmpty()) {
                    Text("${presi.size} scelti", color = k.onBackground, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (pagina != 2) TextButton({ a.salva(presi); scelti = emptySet() }) { Text("Salva") }
                    IconButton({ a.condividi(presi) }) { Icon(Icons.Rounded.Share, "Condividi scelti", tint = k.onBackground) }
                    if (pagina == 2) IconButton({ daEliminare = presi }) { Icon(Icons.Rounded.Delete, "Elimina scelti", tint = k.onBackground) }
                    IconButton({ scelti = emptySet() }) { Icon(Icons.Rounded.Close, "Annulla scelta", tint = k.onBackground) }
                } else {
                    Box(Modifier.size(38.dp).border(3.dp, ANELLO, CircleShape), contentAlignment = Alignment.Center) { Icon(painterResource(R.drawable.ic_salva), null, tint = k.onBackground, modifier = Modifier.size(20.dp)) }
                    Text("Stati", color = k.onBackground, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 12.dp).weight(1f))
                    val daFare = if (pagina == 2) emptyList() else lista.filter { Cartelle.nomeSalvato(it.nome) !in nomi }
                    if (daFare.isNotEmpty()) TextButton({ a.salva(daFare) }) { Text("Salva tutti") }
                    IconButton({ a.aggiorna() }) { Icon(Icons.Rounded.Refresh, "Aggiorna", tint = k.onBackground) }
                    Box {
                        IconButton({ menu = true }) { Icon(Icons.Rounded.MoreVert, "Menu", tint = k.onBackground) }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem({ Text((if (daSolo) "✓ " else "") + "Salva da solo quando apro l'app") }, { daSolo = !daSolo; Dati.daSolo(a, daSolo); menu = false; if (daSolo) a.aggiorna() })
                            DropdownMenuItem({ Text("Apri WhatsApp") }, { menu = false; a.apri(Fonte.WA) })
                            DropdownMenuItem({ Text("Apri WhatsApp Business") }, { menu = false; a.apri(Fonte.WB) })
                            DropdownMenuItem({ Text("Scegli di nuovo la cartella") }, { menu = false; a.chiedi(fonte) })
                            DropdownMenuItem({ Text("Come funziona") }, { menu = false; guida = true })
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(50)).background(k.surface).padding(4.dp)) {
                listOf("Foto" to false, "Video" to true).forEach { (t, v) -> Scelta(t, video == v, Modifier.weight(1f)) { video = v; scelti = emptySet() } }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (!pronto) CircularProgressIndicator(Modifier.align(Alignment.Center))
                else if (tutti == null) Vuoto("Fammi vedere gli stati di ${fonte.nome}", "Si apre la cartella già giusta: tocca il tasto in basso \"Usa questa cartella\" e poi \"Consenti\". Si fa una volta sola.", "Dai il permesso") { a.chiedi(fonte) }
                else if (lista.isEmpty() && pagina == 2) Vuoto(if (video) "Nessun video salvato" else "Nessuna foto salvata", "Quelli che salvi li trovi qui e nella galleria, e restano anche dopo le 24 ore.", null) {}
                else if (lista.isEmpty() && tutti.isNotEmpty()) Vuoto(if (video) "Nessun video" else "Nessuna foto", if (video) "Ci sono però delle foto." else "Ci sono però dei video.", if (video) "Vedi le foto" else "Vedi i video") { video = !video }
                else if (lista.isEmpty()) Vuoto(if (video) "Nessun video" else "Nessuna foto", "Apri ${fonte.nome}, guarda gli stati che ti interessano e torna qui: compaiono solo quelli che hai già visto.", "Apri ${fonte.nome}") { a.apri(fonte) }
                else LazyVerticalGrid(GridCells.Adaptive(160.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(lista, key = { _, p -> p.uri.toString() }) { i, p ->
                        Quadro(a, p, i + 1, pagina != 2 && Cartelle.nomeSalvato(p.nome) in nomi, p.uri in scelti, pagina != 2,
                            { if (scelti.isEmpty()) aperto = p.uri else scelti = if (p.uri in scelti) scelti - p.uri else scelti + p.uri }, { scelti = scelti + p.uri }) { a.salva(listOf(p)) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).shadow(12.dp, RoundedCornerShape(28.dp)).clip(RoundedCornerShape(28.dp)).background(k.surface).padding(6.dp)) {
                listOf("WhatsApp", "Business", "Salvati").forEachIndexed { i, t -> Scelta(t, pagina == i, Modifier.weight(1f), when (i) { 0 -> stati[Fonte.WA]?.size; 1 -> stati[Fonte.WB]?.size; else -> salvati.size } ?: 0) { vai(i) } }
            }
        }
        if (aperto != null) { val i = lista.indexOfFirst { it.uri == aperto }
            if (i < 0) LaunchedEffect(aperto) { aperto = null } else Grande(a, lista, i, nomi, pagina == 2, { daEliminare = listOf(it) }) { aperto = null } }
    }
    daEliminare?.let { l -> AlertDialog({ daEliminare = null }, confirmButton = { TextButton({ a.elimina(l); scelti = emptySet(); aperto = null; daEliminare = null }) { Text("Elimina") } }, dismissButton = { TextButton({ daEliminare = null }) { Text("No") } },
        title = { Text(if (l.size == 1) "Eliminarlo?" else "Eliminarne ${l.size}?") }, text = { Text("Sparisce anche dalla galleria e non si recupera.") }) }
    if (guida) AlertDialog({ guida = false }, confirmButton = { TextButton({ guida = false }) { Text("Ho capito") } }, title = { Text("Come funziona") }, text = { Text(
        "1. Guarda uno stato in WhatsApp.\n2. Torna qui: lo trovi in Foto o in Video.\n3. Tocca la freccia per salvarlo in galleria.\n\nTieni premuto per sceglierne più di uno. Gli stati non salvati spariscono dopo 24 ore.\n\nL'app non usa internet: resta tutto sul telefono. Prima di ripubblicare la foto o il video di un altro, chiedigli se va bene.\n\nNon è un'app di WhatsApp.") })
}

/** Pillola che si accende: usata per Foto e Video e per la barra in basso (lì con quanti ce ne sono). */
@Composable
private fun Scelta(t: String, accesa: Boolean, m: Modifier, quanti: Int? = null, fai: () -> Unit) {
    val c by animateColorAsState(if (accesa) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, label = "colore")
    val luce by animateFloatAsState(if (accesa) 1f else 0f, label = "luce")
    Column(m.clip(RoundedCornerShape(24.dp)).background(TASTO, alpha = luce).selectable(accesa, role = Role.Tab, onClick = fai).heightIn(min = 48.dp).padding(vertical = 6.dp).semantics { contentDescription = t }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        if (quanti != null) Text("$quanti", color = c, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
        Text(t, color = c, fontSize = if (quanti == null) 16.sp else 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun Vuoto(t: String, s: String, tasto: String?, fai: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(30.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.padding(bottom = 24.dp).size(120.dp).border(7.dp, ANELLO, CircleShape), contentAlignment = Alignment.Center) { Icon(painterResource(R.drawable.ic_salva), null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(56.dp)) }
        Text(t, color = MaterialTheme.colorScheme.onBackground, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(s, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp, bottom = 20.dp))
        if (tasto != null) Box(Modifier.clip(RoundedCornerShape(50)).background(TASTO).clickable(role = Role.Button, onClick = fai).padding(horizontal = 30.dp, vertical = 16.dp)) { Text(tasto, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun piccola(p: Pezzo): android.graphics.Bitmap? { val c = LocalContext.current
    return produceState(Dati.piccolaPronta(p), p.uri) { value = Dati.piccola(c, p) }.value }

@Composable
private fun Quadro(a: MainActivity, p: Pezzo, n: Int, salvato: Boolean, scelto: Boolean, conTasto: Boolean, tocca: () -> Unit, tieni: () -> Unit, salva: () -> Unit) {
    val b = piccola(p); val cosa = if (p.video) "Video" else "Foto"
    // da salvare: anello acceso come le storie nuove; già salvato: verde; nei Salvati: niente anello
    val giro = if (scelto) SolidColor(MaterialTheme.colorScheme.primary) else if (salvato) SolidColor(VERDE) else if (conTasto) ANELLO else SolidColor(Color.Transparent)
    val grande by animateFloatAsState(if (scelto) .93f else 1f, label = "scelto")
    Box(Modifier.aspectRatio(.8f).graphicsLayer { scaleX = grande; scaleY = grande }.border(if (scelto) 5.dp else 3.dp, giro, RoundedCornerShape(24.dp)).padding(6.dp).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface)
        .combinedClickable(onClick = tocca, onLongClick = tieni).semantics { contentDescription = "$cosa $n" }) {
        if (b != null) Image(b.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (p.video) Box(Modifier.align(Alignment.Center).size(54.dp).clip(CircleShape).background(TASTO, alpha = .9f), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(32.dp)) }
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .7f)))).padding(start = 12.dp, end = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(SimpleDateFormat(if (conTasto) "HH:mm" else "d MMM, HH:mm", Locale.ITALIAN).format(Date(p.t)), color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
            if (scelto || salvato) Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Check, if (scelto) "Scelto" else "$cosa $n già in galleria", tint = Color(0xFF7CF0B4)) }
            else if (conTasto) IconButton(salva, Modifier.clip(CircleShape).background(TASTO)) { Icon(painterResource(R.drawable.ic_salva), "Salva ${cosa.lowercase()} $n", tint = Color.White, modifier = Modifier.size(28.dp)) } else Spacer(Modifier.height(40.dp))
        }
    }
}

/** A tutto schermo: si scorre col dito da uno all'altro. */
@Composable
private fun Grande(a: MainActivity, l: List<Pezzo>, da: Int, nomi: Set<String>, salvati: Boolean, elimina: (Pezzo) -> Unit, chiudi: () -> Unit) {
    val st = rememberPagerState(da) { l.size }
    val p = l.getOrNull(st.currentPage) ?: return
    BackHandler { chiudi() }
    Box(Modifier.fillMaxSize().background(Color.Black).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {}) {
        HorizontalPager(st, Modifier.fillMaxSize(), key = { l[it].uri.toString() }) { i -> val q = l[i]
            if (!q.video) { val g by produceState(Dati.piccolaPronta(q), q.uri) { withContext(Dispatchers.IO) { Dati.grande(a, q, 2400) }?.let { value = it } }
                g?.let { Image(it.asImageBitmap(), "Foto a tutto schermo", Modifier.fillMaxSize(), contentScale = ContentScale.Fit) } }
            else if (st.settledPage == i) Filmato(q) else piccola(q)?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
        }
        IconButton(chiudi, Modifier.statusBarsPadding().padding(8.dp).clip(CircleShape).background(Color.Black.copy(alpha = .5f))) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Indietro", tint = Color.White) }
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = .5f)).navigationBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
            if (salvati) Button({ elimina(p) }) { Text("Elimina") } else if (Cartelle.nomeSalvato(p.nome) in nomi) FilledTonalButton({ a.dico("È già nella galleria") }) { Text("✓ Salvato") } else Button({ a.salva(listOf(p)) }) { Text("Salva") }
            FilledTonalButton({ a.condividi(listOf(p)) }) { Text("Condividi") }
        }
    }
}

@Composable
private fun Filmato(p: Pezzo) {
    var fermo by remember(p.uri) { mutableStateOf(false) }
    var quanto by remember(p.uri) { mutableFloatStateOf(0f) }
    var errore by remember(p.uri) { mutableStateOf(false) }
    var v by remember(p.uri) { mutableStateOf<VideoView?>(null) }
    LaunchedEffect(v) { while (true) { v?.let { try { if (it.duration > 0) quanto = it.currentPosition / it.duration.toFloat() } catch (_: Exception) {} }; delay(200) } }
    Box(Modifier.fillMaxSize().clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) { v?.let { if (it.isPlaying) { it.pause(); fermo = true } else { it.start(); fermo = false } } }.semantics { contentDescription = if (fermo) "Fai ripartire il video" else "Ferma il video" }, contentAlignment = Alignment.Center) {
        // dentro una cornice grande come lo schermo: da solo VideoView resta piccolo quanto il video
        AndroidView({ c -> val w = VideoView(c).apply { setOnPreparedListener { it.isLooping = true; start() }; setOnErrorListener { _, _, _ -> errore = true; true }; setVideoURI(p.uri) }; v = w
            android.widget.FrameLayout(c).apply { addView(w, android.widget.FrameLayout.LayoutParams(-1, -1, android.view.Gravity.CENTER)) } }, Modifier.fillMaxSize(), onRelease = { v?.stopPlayback(); v = null })
        if (fermo) Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(80.dp).clip(CircleShape).background(Color.Black.copy(alpha = .5f)))
        if (errore) Text("Questo video non si apre qui. Salvalo e guardalo in galleria.", color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(30.dp))
        LinearProgressIndicator({ quanto.coerceIn(0f, 1f) }, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 84.dp).fillMaxWidth().padding(horizontal = 16.dp))
    }
}
