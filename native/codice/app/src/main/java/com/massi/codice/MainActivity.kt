package com.massi.codice

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.massi.codice.ponte.Ponte
import com.massi.codice.ponte.PonteChrome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------- colori ----------
val SFONDO = Color(0xFF0E1117)
val SUPERF = Color(0xFF161B22)
val SUPERF2 = Color(0xFF1F2632)
val BORDO = Color(0xFF30363D)
val TESTO = Color(0xFFE6EDF3)
val TENUE = Color(0xFF9AA7B4)
val BLU = Color(0xFF7C9CFF)
val VERDE = Color(0xFF4ADE80)
val ROSSO = Color(0xFFFF6B6B)

private val schema = darkColorScheme(
    primary = BLU, onPrimary = SFONDO, primaryContainer = Color(0xFF2A3A6B), onPrimaryContainer = TESTO,
    secondary = VERDE, onSecondary = SFONDO, background = SFONDO, onBackground = TESTO,
    surface = SUPERF, onSurface = TESTO, surfaceVariant = SUPERF2, onSurfaceVariant = TENUE,
    surfaceContainer = SUPERF, surfaceContainerHigh = SUPERF2, surfaceContainerHighest = SUPERF2, surfaceContainerLow = SUPERF,
    outline = BORDO, outlineVariant = BORDO, error = ROSSO, secondaryContainer = Color(0xFF243049), onSecondaryContainer = TESTO,
)
// tastiera per codice e comandi: base Uri senza correzioni; il resto lo fa SenzaSuggerimenti (Tastiera.kt). Mai Password: su Vivo blocca gli screenshot
val CODICE_KB = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Uri)
private val MONO = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 19.sp, color = TESTO)

/** Stato dell'editor (un file aperto alla volta). */
object Ed {
    val testo = mutableStateOf(TextFieldValue(""))
    val modificato = mutableStateOf(false)
    private val indietro = ArrayDeque<TextFieldValue>()
    val puoAnnullare = mutableStateOf(false)

    fun apri(f: File) {
        salvaSeServe()
        S.aperto.value = f
        testo.value = TextFieldValue(try { f.readText() } catch (_: Exception) { "" })
        modificato.value = false; indietro.clear(); puoAnnullare.value = false
    }
    fun cambia(v: TextFieldValue) {
        if (v.text != testo.value.text) {
            indietro.addLast(testo.value); if (indietro.size > 200) indietro.removeFirst()
            modificato.value = true; puoAnnullare.value = true
        }
        testo.value = v
    }
    fun annulla() { indietro.removeLastOrNull()?.let { testo.value = it; modificato.value = true }; puoAnnullare.value = indietro.isNotEmpty() }
    fun inserisci(s: String) {
        val v = testo.value; val a = minOf(v.selection.start, v.selection.end); val b = maxOf(v.selection.start, v.selection.end)
        cambia(TextFieldValue(v.text.substring(0, a) + s + v.text.substring(b), TextRange(a + s.length)))
    }
    fun salva() { S.aperto.value?.let { if (it.exists() || it.parentFile?.exists() == true) S.scrivi(it, testo.value.text) }; modificato.value = false }
    fun salvaSeServe() { if (modificato.value) salva() }
    /** Dopo che l'agente ha cambiato i file: ricarico quello aperto. */
    fun ricarica() { S.aperto.value?.let { f -> if (!f.exists()) S.aperto.value = null else if (f.readText() != testo.value.text) { testo.value = TextFieldValue(f.readText()); modificato.value = false; indietro.clear(); puoAnnullare.value = false } } }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        // Codice è sempre scuro: l'orologio e la batteria devono restare chiari, anche col telefono in tema chiaro
        val barre = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(barre, barre)
        S.avvia(this)
        setContent {
            MaterialTheme(colorScheme = schema) {
                // apertura stile pioggia di codice, una volta sola per avvio (non a ogni rotazione)
                var intro by rememberSaveable { mutableStateOf(true) }
                if (intro) Apertura { intro = false } else App()
            }
        }
    }
    override fun onPause() { super.onPause(); Ed.salvaSeServe() }
    // risposte per l'anteprima (Ponte): permessi, foto e file scelti
    @Deprecated("Deprecated in Java")
    override fun onRequestPermissionsResult(n: Int, p: Array<String>, g: IntArray) { if (!Ponte.suPermessi(n)) @Suppress("DEPRECATION") super.onRequestPermissionsResult(n, p, g) }
    @Deprecated("Deprecated in Java")
    override fun onActivityResult(n: Int, esito: Int, dati: android.content.Intent?) { if (!Ponte.suRisultato(n, esito, dati)) @Suppress("DEPRECATION") super.onActivityResult(n, esito, dati) }
    override fun onDestroy() { Ponte.dimentica(this); super.onDestroy() }
}

fun avviso(c: Context, t: String) = Toast.makeText(c, t, Toast.LENGTH_SHORT).show()

/** Manda un messaggio all'agente e applica i file che scrive. */
/** Il lavoro dell'agente in corso: il tasto "Ferma" lo interrompe. */
var lavoro: kotlinx.coroutines.Job? = null
fun ferma() { lavoro?.cancel(); Modelli.ferma() }

/** L'agente vive con l'app, non con la scheda: prima, passando ad Anteprima mentre scriveva, si fermava a metà. */
private val ambito = CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Main.immediate)

fun manda(t: String) {
    if (t.isBlank() || S.pensa.value) return
    Ed.salvaSeServe()
    val p0 = S.progetto.value
    S.chat.add(Msg("user", t.trim())); S.pensa.value = true
    lavoro = ambito.launch {
        try {
            // scrive i file, prova l'app da solo, la fa ricontrollare e corregge (Agente.lavora)
            val e = Agente.lavora(S.app, S.chat.toList(), S.aperto.value) ?: return@launch
            if (S.progetto.value != p0) return@launch
            S.chat.add(Msg("model", e.testo, e.file, e.prima))
            Ed.ricarica()
        } catch (e: kotlinx.coroutines.CancellationException) {
            if (S.progetto.value == p0) S.chat.add(Msg("model", "Fermato. Le modifiche già fatte restano: scrivimi quando vuoi riprovare."))
        } catch (e: Exception) {
            Log.w("Codice", "agente: $e")
            S.chat.add(Msg("model", "Non riesco a collegarmi all'agente (${e.javaClass.simpleName}). Controlla internet e riprova."))
        } finally { S.pensa.value = false; S.salvaChat() }
    }
}

private val SCHEDE = listOf("agente" to "Agente", "file" to "File", "editor" to "Editor", "terminale" to "Terminale", "anteprima" to "Anteprima")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App() {
    var scheda by rememberSaveable { mutableStateOf("agente") }
    var apk by rememberSaveable { mutableStateOf(false) }
    var apkNome by rememberSaveable { mutableStateOf<String?>(null) }   // nome proposto dal tasto "Salva APK" in chat
    var impostazioni by rememberSaveable { mutableStateOf(false) }
    val p = S.progetto.value
    val v = S.ver.intValue
    if (scheda == "progetti") BackHandler { scheda = "agente" }
    // mentre l'agente lavora lo schermo resta acceso: spento, il telefono lo addormenta a metà
    val finestra = (LocalContext.current as? android.app.Activity)?.window; val lavora = S.pensa.value
    LaunchedEffect(lavora) { val f = android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON; if (lavora) finestra?.addFlags(f) else finestra?.clearFlags(f) }
    Scaffold(
        containerColor = SFONDO,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SFONDO, titleContentColor = TESTO),
                title = {
                    Row(Modifier.clip(RoundedCornerShape(12.dp)).clickable { scheda = "progetti" }.padding(horizontal = 6.dp, vertical = 4.dp).semantics { contentDescription = "Cambia progetto" }, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF2A3A6B)), contentAlignment = Alignment.Center) {
                            Text("</>", color = BLU, fontWeight = FontWeight.Bold, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(p?.name ?: "Codice", fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = TESTO, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (scheda == "progetti") "I tuoi progetti" else "Progetto · tocca per cambiare", fontSize = 11.sp, color = TENUE)
                        }
                        Icon(Icons.Default.ArrowDropDown, null, tint = TENUE)
                    }
                },
                actions = {
                    IconButton(onClick = { impostazioni = true }, modifier = Modifier.semantics { contentDescription = "Impostazioni" }) {
                        Icon(Icons.Default.Settings, null, tint = TENUE)
                    }
                    FilledTonalButton(onClick = { Ed.salvaSeServe(); apkNome = null; apk = true }, modifier = Modifier.padding(end = 8.dp).semantics { contentDescription = "Crea APK" }) {
                        Icon(Icons.Default.Build, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("APK")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(containerColor = SUPERF, tonalElevation = 0.dp) {
                SCHEDE.forEach { (k, n) ->
                    NavigationBarItem(
                        selected = scheda == k, onClick = { if (k != "editor") Ed.salvaSeServe(); scheda = k },
                        icon = {
                            when (k) {
                                "agente" -> Icon(Icons.Default.Face, null)
                                "file" -> Icon(Icons.AutoMirrored.Filled.List, null)
                                "editor" -> Icon(Icons.Default.Edit, null)
                                "terminale" -> Text(">_", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                else -> Icon(Icons.Default.PlayArrow, null)
                            }
                        },
                        label = { Text(n, fontSize = 10.sp, maxLines = 1, softWrap = false, letterSpacing = 0.sp) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = Color(0xFF2A3A6B), selectedIconColor = BLU, selectedTextColor = BLU, unselectedIconColor = TENUE, unselectedTextColor = TENUE)
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad).consumeWindowInsets(pad).imePadding()) {
            Crossfade(scheda, label = "schede") { s ->
                when (s) {
                    "progetti" -> Progetti { scheda = "agente" }
                    "agente" -> SchermoAgente(apriFile = { f -> Ed.apri(f); scheda = "editor" }, salvaApk = { n -> Ed.salvaSeServe(); apkNome = n; apk = true })
                    "file" -> SchermoFile { f -> Ed.apri(f); scheda = "editor" }
                    "editor" -> SchermoEditor { scheda = "file" }
                    "terminale" -> SchermoTerminale()
                    else -> SchermoAnteprima { scheda = "agente" }
                }
            }
        }
    }
    if (apk && p != null) DialogoApk(p, apkNome) { apk = false; apkNome = null }
    if (impostazioni) DialogoImpostazioni { impostazioni = false }
}

// ---------- pezzi comuni ----------
@Composable
fun Vuoto(titolo: String, sotto: String, azione: String? = null, onAzione: () -> Unit = {}) {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(titolo, color = TESTO, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(sotto, color = TENUE, fontSize = 14.sp)
        if (azione != null) { Spacer(Modifier.height(20.dp)); Button(onClick = onAzione) { Text(azione) } }
    }
}

@Composable
fun DialogoNome(titolo: String, iniziale: String = "", etichetta: String = "Nome", extra: (@Composable () -> Unit)? = null, onChiudi: () -> Unit, onOk: (String) -> Unit) {
    var t by remember { mutableStateOf(TextFieldValue(iniziale, TextRange(0, iniziale.substringBeforeLast('.').ifBlank { iniziale }.length))) }
    AlertDialog(
        onDismissRequest = onChiudi, containerColor = SUPERF,
        title = { Text(titolo, color = TESTO) },
        text = {
            Column {
                SenzaSuggerimenti { OutlinedTextField(t, { t = it }, label = { Text(etichetta) }, singleLine = true, keyboardOptions = CODICE_KB, modifier = Modifier.fillMaxWidth().semantics { contentDescription = etichetta }) }
                extra?.invoke()
            }
        },
        confirmButton = { Button(onClick = { if (t.text.isNotBlank()) onOk(t.text.trim()) }, enabled = t.text.isNotBlank()) { Text("OK") } },
        dismissButton = { TextButton(onClick = onChiudi) { Text("Annulla") } }
    )
}

@Composable
fun Conferma(titolo: String, testo: String, si: String = "Elimina", onChiudi: () -> Unit, onSi: () -> Unit) {
    AlertDialog(
        onDismissRequest = onChiudi, containerColor = SUPERF,
        title = { Text(titolo, color = TESTO) }, text = { Text(testo, color = TENUE) },
        confirmButton = { Button(onClick = { onSi(); onChiudi() }, colors = ButtonDefaults.buttonColors(containerColor = ROSSO)) { Text(si) } },
        dismissButton = { TextButton(onClick = onChiudi) { Text("Annulla") } }
    )
}

private fun peso(n: Long) = when { n < 1024 -> "$n B"; n < 1024 * 1024 -> "${n / 1024} KB"; else -> "%.1f MB".format(n / 1048576.0) }

// ---------- progetti ----------
@Composable
fun Progetti(onAperto: () -> Unit) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    val v = S.ver.intValue
    var nuovo by remember { mutableStateOf(false) }
    var rinomina by remember { mutableStateOf<File?>(null) }
    var elimina by remember { mutableStateOf<File?>(null) }
    val data = remember { SimpleDateFormat("d MMM, HH:mm", Locale.ITALIAN) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Button(onClick = { nuovo = true }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Nuovo progetto", fontSize = 16.sp)
        }
        if (S.pensa.value) Text("L'agente sta lavorando: aspetta che finisca prima di cambiare progetto.", color = TENUE, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
            items(S.progetti(), key = { it.path + v }) { p ->
                val vv = S.ver.intValue
                val attuale = p == S.progetto.value
                val n = remember(vv) { p.walkTopDown().count { it.isFile && !it.name.startsWith(".") } }
                var menu by remember { mutableStateOf(false) }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (attuale) Color(0xFF1B2540) else SUPERF)
                        .border(1.dp, if (attuale) BLU.copy(alpha = .5f) else BORDO, RoundedCornerShape(16.dp))
                        .clickable(enabled = !S.pensa.value) { Ed.salvaSeServe(); S.apri(c, p); onAperto() }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(SUPERF2), contentAlignment = Alignment.Center) {
                        Text(p.name.take(1).uppercase(), color = BLU, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name, color = TESTO, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("$n file · ${data.format(Date(p.lastModified()))}" + if (attuale) " · aperto" else "", color = TENUE, fontSize = 12.sp)
                    }
                    Box {
                        IconButton(onClick = { menu = true }, modifier = Modifier.semantics { contentDescription = "Menu ${p.name}" }) { Icon(Icons.Default.MoreVert, null, tint = TENUE) }
                        DropdownMenu(menu, { menu = false }, containerColor = SUPERF2) {
                            DropdownMenuItem({ Text("Rinomina") }, { menu = false; rinomina = p }, leadingIcon = { Icon(Icons.Default.Edit, null) })
                            DropdownMenuItem({ Text("Condividi ZIP") }, {
                                menu = false
                                scope.launch { val z = withContext(Dispatchers.IO) { S.zip(c, p) }; Apk.condividi(c, z, "application/zip") }
                            }, leadingIcon = { Icon(Icons.Default.Share, null) })
                            DropdownMenuItem({ Text("Elimina", color = ROSSO) }, { menu = false; elimina = p }, leadingIcon = { Icon(Icons.Default.Delete, null, tint = ROSSO) }, enabled = !S.pensa.value)
                        }
                    }
                }
            }
        }
    }
    if (nuovo) {
        var tipo by remember { mutableStateOf("web") }
        DialogoNome("Nuovo progetto", etichetta = "Nome del progetto", extra = {
            Spacer(Modifier.height(12.dp))
            listOf("web" to "Pagina web (index.html, style.css, script.js)", "strumenti" to "Strumenti del telefono già pronti (foto, registratore, posizione, file)", "vuoto" to "Vuoto").forEach { (w, t) ->
                Row(Modifier.fillMaxWidth().clickable { tipo = w }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(tipo == w, { tipo = w }); Text(t, color = TESTO, fontSize = 14.sp)
                }
            }
        }, onChiudi = { nuovo = false }) { n ->
            val d = if (tipo == "strumenti") S.nuovoStrumenti(n) else S.nuovo(n, tipo == "web")
            if (d == null) avviso(c, "Nome non valido o già usato") else { nuovo = false; Ed.salvaSeServe(); S.apri(c, d); onAperto() }
        }
    }
    rinomina?.let { f ->
        DialogoNome("Rinomina progetto", f.name, onChiudi = { rinomina = null }) { n -> if (S.rinomina(f, n)) rinomina = null else avviso(c, "Nome non valido o già usato") }
    }
    elimina?.let { f ->
        Conferma("Eliminare \"${f.name}\"?", "Tutti i file del progetto verranno cancellati. Non si può annullare.", onChiudi = { elimina = null }) {
            val eraAperto = f == S.progetto.value
            S.elimina(f)
            if (eraAperto) { if (S.progetti().isEmpty()) S.nuovo("Benvenuto", true); S.apri(c, S.progetti().first()) }
        }
    }
}

// ---------- agente ----------
private val IDEE = listOf("Crea una calcolatrice", "Fammi il gioco del tris", "Spiegami cosa fa script.js", "Aggiungi una modalità scura", "Fai una lista della spesa che si salva",
    "Crea un'app per scattare foto e salvarle", "Crea un registratore vocale", "Mostrami dove sono e apri la mappa")

@Composable
fun SchermoAgente(apriFile: (File) -> Unit, salvaApk: (String) -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val v = S.ver.intValue
    var testo by rememberSaveable { mutableStateOf("") }
    var svuota by remember { mutableStateOf(false) }
    val lista = rememberLazyListState()
    val msgs = S.chat.toList()
    LaunchedEffect(msgs.size, S.pensa.value) { if (msgs.isNotEmpty()) lista.animateScrollToItem(msgs.size + if (S.pensa.value) 1 else 0) }
    Column(Modifier.fillMaxSize()) {
        if (msgs.isEmpty() && !S.pensa.value) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.Center) {
                Text("Ciao! Sono il tuo agente.", color = TESTO, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("Dimmi cosa vuoi costruire: scrivo e modifico io i file del progetto \"${S.progetto.value?.name}\". Poi lo provi in Anteprima e lo trasformi in un'app con il tasto APK.", color = TENUE, fontSize = 15.sp, lineHeight = 22.sp)
                Spacer(Modifier.height(20.dp))
                IDEE.forEach { i ->
                    Text(i, color = TESTO, fontSize = 15.sp, modifier = Modifier.padding(vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SUPERF)
                        .border(1.dp, BORDO, RoundedCornerShape(14.dp)).clickable { manda(i) }.padding(14.dp))
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = lista, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { svuota = true }, enabled = !S.pensa.value) { Icon(Icons.Default.Refresh, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Nuova chat", fontSize = 13.sp) }
                    }
                }
                // il tasto "Salva APK" sta sull'ultima risposta che ha scritto file
                val ultima = msgs.indexOfLast { it.r == "model" && it.file.isNotEmpty() && !it.annullato }.takeIf { it == msgs.lastIndex }
                itemsIndexed(msgs) { i, m -> S.ver.intValue; Fumetto(m, apriFile, if (i == ultima && !S.pensa.value) salvaApk else null) }
                if (S.pensa.value) item { Pensa() }
            }
        }
        Row(Modifier.fillMaxWidth().background(SFONDO).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.Bottom) {
            OutlinedTextField(
                testo, { testo = it }, Modifier.weight(1f).semantics { contentDescription = "Scrivi all'agente" },
                placeholder = { Text("Scrivi all'agente…", color = TENUE) }, maxLines = 5, shape = RoundedCornerShape(22.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = SUPERF, focusedContainerColor = SUPERF, unfocusedBorderColor = BORDO)
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(onClick = { manda(testo); testo = "" }, enabled = testo.isNotBlank() && !S.pensa.value, modifier = Modifier.size(54.dp).semantics { contentDescription = "Invia" }) {
                Icon(Icons.AutoMirrored.Filled.Send, null)
            }
        }
    }
    if (svuota) Conferma("Nuova chat?", "La conversazione con l'agente viene cancellata. I file restano come sono.", si = "Svuota", onChiudi = { svuota = false }) { S.chat.clear(); S.salvaChat() }
}

@Composable
fun Pensa() {
    Row(Modifier.clip(RoundedCornerShape(18.dp)).background(SUPERF).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = BLU)
        Spacer(Modifier.width(10.dp)); Text(Agente.fase.value.ifBlank { "L'agente sta scrivendo il codice…" }, color = TENUE, fontSize = 14.sp, modifier = Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(8.dp))
        TextButton(onClick = { ferma() }, modifier = Modifier.semantics { contentDescription = "Ferma l'agente" }) { Text("Ferma", color = ROSSO) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Fumetto(m: Msg, apriFile: (File) -> Unit, salvaApk: ((String) -> Unit)? = null) {
    S.ver.intValue
    val io = m.r == "user"
    val w = (LocalConfiguration.current.screenWidthDp * 0.85f).dp
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (io) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.widthIn(max = w).clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = if (io) 18.dp else 4.dp, bottomEnd = if (io) 4.dp else 18.dp))
                .background(if (io) Color(0xFF2A3A6B) else SUPERF).padding(14.dp).animateContentSize()
        ) {
            Text(m.t, color = TESTO, fontSize = 15.sp, lineHeight = 21.sp)
            if (m.file.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    m.file.forEach { r ->
                        val f = S.dentro(r)
                        val c = if (m.annullato) TENUE else VERDE
                        Text("✎ $r", color = c, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(SUPERF2)
                            .clickable(enabled = f?.isFile == true) { f?.let(apriFile) }.padding(horizontal = 8.dp, vertical = 5.dp))
                    }
                }
                if (m.annulla.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    if (m.annullato) Text("Modifiche annullate", color = TENUE, fontSize = 12.sp)
                    else TextButton(onClick = { Agente.annulla(m); Ed.ricarica() }, contentPadding = PaddingValues(0.dp)) { Text("↶ Annulla queste modifiche", fontSize = 13.sp) }
                }
                if (salvaApk != null && !m.annullato) {
                    val nome = remember(S.ver.intValue) { S.nomeApp() }
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { salvaApk(nome) }, colors = ButtonDefaults.buttonColors(containerColor = VERDE, contentColor = SFONDO), shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Salva APK $nome" }) {
                        Icon(Icons.Default.Build, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Salva APK «$nome»", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

// ---------- file ----------
@Composable
fun SchermoFile(apriFile: (File) -> Unit) {
    val c = LocalContext.current
    val p = S.progetto.value ?: return
    val v = S.ver.intValue
    var cartella by remember(p) { mutableStateOf(p) }
    var nuovo by remember { mutableStateOf<Boolean?>(null) }   // true = file, false = cartella
    var rinomina by remember { mutableStateOf<File?>(null) }
    var elimina by remember { mutableStateOf<File?>(null) }
    if (!cartella.exists()) cartella = p
    if (cartella != p) BackHandler { cartella = cartella.parentFile ?: p }
    val voci = remember(cartella, v) { cartella.listFiles()?.filter { !it.name.startsWith(".") }?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() })) ?: emptyList() }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (cartella != p) IconButton(onClick = { cartella = cartella.parentFile ?: p }, modifier = Modifier.semantics { contentDescription = "Cartella superiore" }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = TESTO) }
            Text(if (cartella == p) "${p.name}/" else "${p.name}/${cartella.relativeTo(p).path}/", color = TENUE, fontFamily = FontFamily.Monospace, fontSize = 13.sp, modifier = Modifier.weight(1f).padding(start = 4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { nuovo = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Icon(Icons.Default.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Nuovo file") }
            OutlinedButton(onClick = { nuovo = false }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Icon(Icons.Default.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Cartella") }
        }
        Spacer(Modifier.height(10.dp))
        if (voci.isEmpty()) Vuoto("Cartella vuota", "Crea un file, oppure chiedi all'agente di scriverlo per te.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
            items(voci, key = { it.path }) { f ->
                S.ver.intValue
                var menu by remember { mutableStateOf(false) }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(SUPERF).clickable {
                        if (f.isDirectory) cartella = f else if (S.eTesto(f)) apriFile(f) else avviso(c, "Non è un file di testo: non si può aprire nell'editor")
                    }.padding(start = 14.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (f.isDirectory) "📁" else icona(f.extension), fontSize = 20.sp, modifier = Modifier.width(32.dp))
                    Column(Modifier.weight(1f)) {
                        Text(f.name, color = TESTO, fontSize = 15.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (f.isDirectory) "${f.listFiles()?.size ?: 0} elementi" else peso(f.length()), color = TENUE, fontSize = 11.sp)
                    }
                    Box {
                        IconButton(onClick = { menu = true }, modifier = Modifier.semantics { contentDescription = "Menu ${f.name}" }) { Icon(Icons.Default.MoreVert, null, tint = TENUE) }
                        DropdownMenu(menu, { menu = false }, containerColor = SUPERF2) {
                            DropdownMenuItem({ Text("Rinomina") }, { menu = false; rinomina = f }, leadingIcon = { Icon(Icons.Default.Edit, null) })
                            DropdownMenuItem({ Text("Elimina", color = ROSSO) }, { menu = false; elimina = f }, leadingIcon = { Icon(Icons.Default.Delete, null, tint = ROSSO) })
                        }
                    }
                }
            }
        }
    }
    nuovo?.let { file ->
        DialogoNome(if (file) "Nuovo file" else "Nuova cartella", "", etichetta = if (file) "Nome del file (es. pagina.html)" else "Nome della cartella", onChiudi = { nuovo = null }) { n ->
            val nome = S.nomeSicuro(n); val f = File(cartella, nome)
            when {
                nome.isBlank() -> avviso(c, "Nome non valido")
                f.exists() -> avviso(c, "Esiste già")
                file -> { S.scrivi(f, ""); nuovo = null; apriFile(f) }
                else -> { f.mkdirs(); S.ver.intValue++; nuovo = null; cartella = f }
            }
        }
    }
    rinomina?.let { f -> DialogoNome("Rinomina", f.name, onChiudi = { rinomina = null }) { n -> if (S.rinomina(f, n)) rinomina = null else avviso(c, "Nome non valido o già usato") } }
    elimina?.let { f -> Conferma("Eliminare \"${f.name}\"?", if (f.isDirectory) "La cartella e tutto quello che contiene verranno cancellati." else "Il file verrà cancellato.", onChiudi = { elimina = null }) { S.elimina(f) } }
}

private fun icona(e: String) = when (e.lowercase()) {
    "html", "htm" -> "🌐"; "css" -> "🎨"; "js", "ts", "mjs" -> "⚡"; "json" -> "🧾"; "md", "txt" -> "📝"
    "png", "jpg", "jpeg", "gif", "webp", "svg" -> "🖼"; "py" -> "🐍"; "kt", "java" -> "☕"; "sh" -> "⚙"; else -> "📄"
}

// ---------- editor ----------
private val SIMBOLI = listOf("⇥" to "  ", "{" to "{", "}" to "}", "(" to "(", ")" to ")", "[" to "[", "]" to "]", "<" to "<", ">" to ">", "/" to "/", "=" to "=", ";" to ";", ":" to ":", "\"" to "\"", "'" to "'", "." to ".", "," to ",", "+" to "+", "-" to "-", "*" to "*", "!" to "!", "&" to "&", "|" to "|", "#" to "#", "$" to "$")

@Composable
fun SchermoEditor(vaiAiFile: () -> Unit) {
    val f = S.aperto.value
    val v = S.ver.intValue
    if (f == null || !f.exists()) {
        val idx = S.dentro("index.html")?.takeIf { it.exists() }
        if (idx != null) Vuoto("Nessun file aperto", "Apri un file dalla scheda File.", "Apri index.html") { Ed.apri(idx) }
        else Vuoto("Nessun file aperto", "Apri un file dalla scheda File.", "Vai ai file", vaiAiFile)
        return
    }
    // il file può essere cambiato dal terminale o dall'agente: se qui non ci sono modifiche in sospeso, rileggo dal disco
    LaunchedEffect(f, v) { if (!Ed.modificato.value) Ed.ricarica() }
    val vista = remember(f) { Evidenzia(f.extension) }
    val t = Ed.testo.value
    val righe = remember(t.text) { t.text.count { it == '\n' } + 1 }
    val larg = LocalConfiguration.current.screenWidthDp.dp
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(icona(f.extension), fontSize = 16.sp)
            Spacer(Modifier.width(6.dp))
            Text(S.rel(f), color = TESTO, fontFamily = FontFamily.Monospace, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (Ed.modificato.value) Box(Modifier.padding(end = 6.dp).size(8.dp).clip(CircleShape).background(BLU).semantics { contentDescription = "Non salvato" })
            IconButton(onClick = { Ed.annulla() }, enabled = Ed.puoAnnullare.value, modifier = Modifier.semantics { contentDescription = "Annulla modifica" }) { Text("↶", fontSize = 22.sp, color = if (Ed.puoAnnullare.value) TESTO else BORDO) }
            Button(onClick = { Ed.salva() }, enabled = Ed.modificato.value, contentPadding = PaddingValues(horizontal = 16.dp), modifier = Modifier.semantics { contentDescription = "Salva" }) {
                Icon(Icons.Default.Check, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text(if (Ed.modificato.value) "Salva" else "Salvato")
            }
        }
        Row(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF0B0E14)).verticalScroll(rememberScrollState())) {
            Text((1..righe).joinToString("\n"), style = MONO.copy(color = Color(0xFF4B5563)), modifier = Modifier.background(SFONDO).padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 200.dp))
            Box(Modifier.horizontalScroll(rememberScrollState())) {
                SenzaSuggerimenti { BasicTextField(
                    t, Ed::cambia, textStyle = MONO, cursorBrush = SolidColor(BLU), visualTransformation = vista,
                    keyboardOptions = CODICE_KB,
                    modifier = Modifier.widthIn(min = larg).padding(start = 8.dp, end = 24.dp, top = 8.dp, bottom = 200.dp).semantics { contentDescription = "Codice" }
                ) }
            }
        }
        Row(Modifier.fillMaxWidth().background(SUPERF).horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp, vertical = 4.dp)) {
            SIMBOLI.forEach { (n, s) ->
                Text(n, color = TESTO, fontFamily = FontFamily.Monospace, fontSize = 17.sp, modifier = Modifier.padding(2.dp).clip(RoundedCornerShape(8.dp)).background(SUPERF2)
                    .clickable { Ed.inserisci(s) }.padding(horizontal = 12.dp, vertical = 8.dp).semantics { contentDescription = "Inserisci $n" })
            }
        }
    }
}

// ---------- terminale ----------
private val VELOCI = listOf("ls -la", "pwd", "cat index.html", "du -sh *", "find . -type f", "date", "clear")

@Composable
fun SchermoTerminale() {
    val scope = rememberCoroutineScope()
    var cmd by rememberSaveable { mutableStateOf("") }
    var occupato by remember { mutableStateOf(false) }
    val lista = rememberLazyListState()
    val righe = S.terminale.toList()
    LaunchedEffect(righe.size) { if (righe.isNotEmpty()) lista.scrollToItem(righe.size - 1) }
    fun vai(c: String) {
        if (c.isBlank() || occupato) return
        occupato = true
        scope.launch { try { S.esegui(c) } finally { occupato = false } }
    }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth().background(Color(0xFF0B0E14)), state = lista, contentPadding = PaddingValues(12.dp)) {
            if (righe.isEmpty()) item {
                Text("Terminale del telefono (shell Android).\nSei nella cartella del progetto: prova ls, cat, mkdir, cp, mv, grep, echo…\n", style = MONO.copy(color = TENUE))
            }
            items(righe) { r -> Text(r.t, style = MONO.copy(color = if (r.comando) VERDE else TESTO, fontWeight = if (r.comando) FontWeight.Bold else null)) }
            if (occupato) item { Text("…", style = MONO.copy(color = TENUE)) }
        }
        Row(Modifier.fillMaxWidth().background(SUPERF).horizontalScroll(rememberScrollState()).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            VELOCI.forEach { c -> AssistChip(onClick = { vai(c) }, label = { Text(c, fontFamily = FontFamily.Monospace, fontSize = 12.sp) }, enabled = !occupato) }
        }
        Row(Modifier.fillMaxWidth().background(SUPERF).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text((S.cartellaTerm.value?.name ?: "") + " $", style = MONO.copy(color = VERDE))
            Spacer(Modifier.width(8.dp))
            SenzaSuggerimenti { BasicTextField(cmd, { cmd = it }, textStyle = MONO.copy(fontSize = 15.sp), singleLine = true, cursorBrush = SolidColor(VERDE),
                keyboardOptions = CODICE_KB.copy(imeAction = androidx.compose.ui.text.input.ImeAction.Go),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onAny = { vai(cmd); cmd = "" }),
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(SUPERF2).padding(12.dp).semantics { contentDescription = "Comando" }) }
            Spacer(Modifier.width(8.dp))
            if (occupato) Button(onClick = { S.ferma() }, colors = ButtonDefaults.buttonColors(containerColor = ROSSO)) { Text("Ferma") }
            else Button(onClick = { vai(cmd); cmd = "" }, enabled = cmd.isNotBlank()) { Text("Esegui") }
        }
    }
}

// ---------- anteprima ----------
private fun attivita(c: Context): android.app.Activity { var x = c; while (x !is android.app.Activity) x = (x as android.content.ContextWrapper).baseContext; return x }

@SuppressLint("SetJavaScriptEnabled")
@Suppress("DEPRECATION")
@Composable
fun SchermoAnteprima(vaiAgente: () -> Unit) {
    val scope = rememberCoroutineScope()
    val idx = S.dentro("index.html")
    val v = S.ver.intValue
    if (idx == null || !idx.exists()) {
        Vuoto("Manca index.html", "L'anteprima parte dal file index.html del progetto.", "Crea index.html") { S.scrivi(idx!!, "<!DOCTYPE html>\n<html lang=\"it\">\n<head>\n  <meta charset=\"UTF-8\">\n  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n</head>\n<body>\n  <h1>Ciao!</h1>\n</body>\n</html>\n") }
        return
    }
    val console = remember { mutableStateListOf<String>() }
    var mostra by remember { mutableStateOf(false) }
    var web by remember { mutableStateOf<WebView?>(null) }
    var ponte by remember { mutableStateOf<Ponte?>(null) }
    fun ricarica() { console.clear(); web?.clearCache(true); web?.loadUrl("file://" + idx.path) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilledTonalButton(onClick = { ricarica() }, modifier = Modifier.semantics { contentDescription = "Ricarica" }) { Icon(Icons.Default.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp)); Text("Ricarica") }
            val err = console.count { it.startsWith("⛔") }
            OutlinedButton(onClick = { mostra = !mostra }) { Text("Console (${console.size})", color = if (err > 0) ROSSO else TESTO) }
            if (err > 0) TextButton(onClick = {
                manda("Nell'anteprima ci sono questi errori. Correggili:\n" + console.filter { it.startsWith("⛔") }.take(10).joinToString("\n")); vaiAgente()
            }) { Text("Fai correggere") }
        }
        AndroidView(
            factory = { c ->
                WebView(c).apply {
                    // senza misure piene la pagina crede di essere alta zero (100vh) e l'app si vede tagliata in alto
                    layoutParams = android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
                    val po = Ponte(attivita(c), this); ponte = po
                    settings.javaScriptEnabled = true; settings.domStorageEnabled = true
                    settings.allowFileAccess = true; settings.allowFileAccessFromFileURLs = true
                    settings.cacheMode = WebSettings.LOAD_NO_CACHE
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(v: WebView, u: String?, f: android.graphics.Bitmap?) = po.pagina(u)
                        override fun onPageFinished(v: WebView, u: String?) = po.pagina(u)
                        override fun shouldOverrideUrlLoading(v: WebView, r: android.webkit.WebResourceRequest) = po.link(r.url)
                        // il motore web si è chiuso: lo segnalo nella console invece di far chiudere Codice
                        override fun onRenderProcessGone(v: WebView, d: android.webkit.RenderProcessGoneDetail): Boolean {
                            console.add("⛔ il motore dell'anteprima si è chiuso: tocca Ricarica"); return true
                        }
                    }
                    webChromeClient = object : PonteChrome(po) {
                        override fun onConsoleMessage(m: ConsoleMessage): Boolean {
                            val e = m.messageLevel() == ConsoleMessage.MessageLevel.ERROR
                            console.add((if (e) "⛔ " else "• ") + "${m.sourceId().substringAfterLast('/')}:${m.lineNumber()} ${m.message()}")
                            return true
                        }
                    }
                    setBackgroundColor(android.graphics.Color.WHITE)
                    web = this; loadUrl("file://" + idx.path)
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth().padding(8.dp).clip(RoundedCornerShape(14.dp)).semantics { contentDescription = "Anteprima" },
            onRelease = { ponte?.chiudi(); it.destroy() }   // uscendo dall'anteprima fotocamera e microfono si spengono
        )
        if (mostra) {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 180.dp).background(Color(0xFF0B0E14)).padding(8.dp)) {
                if (console.isEmpty()) item { Text("Nessun messaggio. Usa console.log() nel tuo codice.", style = MONO.copy(color = TENUE)) }
                items(console.toList()) { Text(it, style = MONO.copy(color = if (it.startsWith("⛔")) ROSSO else TESTO, fontSize = 12.sp)) }
            }
        }
    }
    // se l'agente o l'editor cambiano i file, l'anteprima si aggiorna da sola
    LaunchedEffect(v) { if (web != null) ricarica() }
}

// ---------- crea APK ----------
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DialogoApk(p: File, nomeProposto: String? = null, onChiudi: () -> Unit) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var nome by rememberSaveable { mutableStateOf(nomeProposto ?: p.name) }
    // salvati: tornando dalle impostazioni ("Installa app sconosciute") Android può ricreare la schermata
    var stato by rememberSaveable { mutableStateOf("") }      // "", "lavoro", "fatto", "errore"
    var percorso by rememberSaveable { mutableStateOf("") }
    val apk = percorso.takeIf { it.isNotBlank() }?.let(::File)
    LaunchedEffect(Unit) { if (stato == "lavoro") stato = "" }   // lavoro interrotto da una schermata ricreata
    var errore by remember { mutableStateOf("") }
    val idx = File(p, "index.html").exists()
    // icona dell'app: simbolo e colore (o una foto), salvati nel progetto
    var giroIcona by remember { mutableIntStateOf(0) }
    val scelta = remember(nome, giroIcona) { Icona.leggi(p, nome) }
    val vista = remember(scelta, giroIcona) { Icona.anteprima(p, scelta).asImageBitmap() }
    fun cambia(s: Icona.Scelta) { Icona.salva(p, s); giroIcona++ }
    var giroUsa by remember { mutableIntStateOf(0) }
    val usa = remember(giroUsa) { Permessi.leggi(p) }
    val prendiFoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { Icona.salvaFoto(c, p, u) }.getOrDefault(false) }
            if (ok) cambia(scelta.copy(foto = true)) else avviso(c, "Non riesco ad aprire questa foto")
        }
    }
    AlertDialog(
        onDismissRequest = { if (stato != "lavoro") onChiudi() }, containerColor = SUPERF,
        title = { Text("Crea APK", color = TESTO) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                when (stato) {
                    "lavoro" -> Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(22.dp), color = BLU); Spacer(Modifier.width(12.dp)); Text("Sto costruendo e firmando l'app…", color = TESTO) }
                    "fatto" -> {
                        Text("✅ App pronta: ${apk?.name} (${peso(apk?.length() ?: 0)})", color = VERDE)
                        Spacer(Modifier.height(8.dp))
                        Text("Installala sul telefono o mandala a chi vuoi. Sotto l'icona si chiamerà \"${nome.trim()}\" (pacchetto ${Apk.pacchetto(nome)}): le app con nomi diversi restano tutte; se ricrei questa, si aggiorna.", color = TENUE, fontSize = 13.sp)
                    }
                    "errore" -> Text("Non è riuscito: $errore", color = ROSSO)
                    else -> {
                        Text(if (idx) "Il progetto diventa un'app Android vera, costruita qui sul telefono: parte da index.html." else "⚠ Manca index.html: l'app partirebbe da una pagina vuota. Crealo prima (o chiedilo all'agente).", color = if (idx) TENUE else ROSSO, fontSize = 14.sp)
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(nome, { nome = it }, label = { Text("Nome dell'app") }, singleLine = true, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Nome dell'app" })
                        Spacer(Modifier.height(8.dp))
                        Text("Ti propongo questo nome: cambialo se vuoi. Sarà il nome sotto l'icona.", color = TENUE, fontSize = 13.sp)
                        Text("Pacchetto: ${Apk.pacchetto(nome)}", color = BLU, fontSize = 13.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(top = 4.dp))
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(vista, "Icona dell'app", Modifier.size(72.dp).clip(RoundedCornerShape(20.dp)))
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("Icona dell'app", color = TESTO, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                TextButton(onClick = { prendiFoto.launch("image/*") }, contentPadding = PaddingValues(0.dp)) { Text("Usa una foto") }
                            }
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp)) {
                            Icona.SIMBOLI.forEach { s ->
                                Text(s, fontSize = 26.sp, modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (!scelta.foto && s == scelta.simbolo) BORDO else Color.Transparent)
                                    .clickable { cambia(scelta.copy(simbolo = s, foto = false)) }.padding(6.dp).semantics { contentDescription = "Simbolo $s" })
                            }
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icona.COLORI.forEachIndexed { i, (su, _) ->
                                Box(Modifier.size(34.dp).clip(CircleShape).background(Color(su)).border(if (i == scelta.colore) 3.dp else 0.dp, if (i == scelta.colore) Color.White else Color.Transparent, CircleShape)
                                    .clickable { cambia(scelta.copy(colore = i, foto = false)) }.semantics { contentDescription = "Colore ${i + 1}" })
                            }
                        }
                        // cosa può usare l'app: trovato da solo nel codice, si cambia con un tocco
                        Spacer(Modifier.height(14.dp))
                        Text("Cosa può usare l'app", color = TESTO, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("L'ho letto nel codice. Il telefono chiede il permesso solo quando serve; scegliere e salvare i file va sempre.", color = TENUE, fontSize = 12.sp)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Permessi.Cosa.entries.forEach { k ->
                                FilterChip(selected = k in usa, onClick = { Permessi.imposta(p, k, k !in usa); giroUsa++ }, label = { Text("${k.simbolo} ${k.nome}") },
                                    modifier = Modifier.semantics { contentDescription = "${k.nome}: ${if (k in usa) "sì" else "no"}" })
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (stato) {
                "fatto" -> Button(onClick = { apk?.let { if (!Apk.installa(c, it)) avviso(c, "Consenti \"Installa app sconosciute\", poi torna qui e premi di nuovo Installa") } }) { Text("Installa") }
                "lavoro" -> {}
                else -> Button(onClick = {
                    stato = "lavoro"
                    scope.launch {
                        try { percorso = withContext(Dispatchers.IO) { Apk.crea(c, p, nome.ifBlank { p.name }) }.path; stato = "fatto" }
                        catch (e: Exception) { Log.w("Codice", "apk: $e"); errore = e.message ?: e.javaClass.simpleName; stato = "errore" }
                    }
                }, enabled = nome.isNotBlank()) { Text(if (stato == "errore") "Riprova" else "Crea APK") }
            }
        },
        dismissButton = {
            if (stato != "lavoro") Row {
                if (stato == "fatto") TextButton(onClick = { apk?.let { Apk.condividi(c, it, "application/vnd.android.package-archive") } }) { Text("Condividi") }
                TextButton(onClick = onChiudi) { Text("Chiudi") }
            }
        }
    )
}


/** Impostazioni: modello AI preferito, chiavi gratuite (restano sul telefono), indirizzo di Ollama sul PC. */
@Composable
fun DialogoImpostazioni(onChiudi: () -> Unit) {
    var pref by remember { mutableStateOf(Modelli.leggi("preferito", "auto")) }
    var or by remember { mutableStateOf(Modelli.leggi("openrouter")) }
    var nv by remember { mutableStateOf(Modelli.leggi("nvidia")) }
    var ol by remember { mutableStateOf(Modelli.leggi("ollama")) }
    var olm by remember { mutableStateOf(Modelli.leggi("ollama_modello")) }
    var mk by remember { mutableStateOf(Modelli.leggi("mio_chiave")) }
    var mu by remember { mutableStateOf(Modelli.leggi("mio_url", Modelli.MIO_URL)) }
    var mm by remember { mutableStateOf(Modelli.leggi("mio_modello", Modelli.MIO_MODELLO)) }
    fun salvaTutto() {
        Modelli.salva("preferito", pref); Modelli.salva("openrouter", or); Modelli.salva("nvidia", nv)
        Modelli.salva("ollama", ol); Modelli.salva("ollama_modello", olm)
        Modelli.salva("mio_chiave", mk); Modelli.salva("mio_url", mu); Modelli.salva("mio_modello", mm)
    }
    AlertDialog(
        onDismissRequest = { salvaTutto(); onChiudi() },
        containerColor = SUPERF,
        title = { Text("Impostazioni", color = TESTO) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Modello AI preferito", color = TESTO, fontWeight = FontWeight.SemiBold)
                Text("Se non risponde, l'agente passa da solo al successivo.", color = TENUE, fontSize = 12.sp)
                (listOf(Modelli.Modello("auto", "Automatico", "la tua chiave (se c'è), poi Gemini e gli altri in ordine")) + Modelli.TUTTI).forEach { m ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { pref = m.id }.padding(vertical = 2.dp)
                        .semantics { contentDescription = "Modello ${m.nome}" }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = pref == m.id, onClick = { pref = m.id })
                        Column { Text(m.nome, color = TESTO, fontSize = 15.sp); Text(m.nota, color = TENUE, fontSize = 11.sp) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("La tua chiave (la usa per prima, se c'è)", color = TESTO, fontWeight = FontWeight.SemiBold)
                Text("Gemini: crea la chiave su aistudio.google.com/apikey (comincia con AIza). Va bene anche OpenAI, OpenRouter o altri: cambia indirizzo e modello.", color = TENUE, fontSize = 12.sp)
                OutlinedTextField(mk, { mk = it }, label = { Text("Chiave") }, singleLine = true, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "La tua chiave" })
                OutlinedTextField(mu, { mu = it }, label = { Text("Indirizzo base") }, singleLine = true, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Indirizzo base" })
                OutlinedTextField(mm, { mm = it }, label = { Text("Modello") }, singleLine = true, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Modello della tua chiave" })
                Spacer(Modifier.height(10.dp))
                Text("Chiavi gratuite (restano solo su questo telefono)", color = TESTO, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(or, { or = it }, label = { Text("Chiave OpenRouter (Qwen, DeepSeek)") }, singleLine = true, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Chiave OpenRouter" })
                OutlinedTextField(nv, { nv = it }, label = { Text("Chiave NVIDIA build.nvidia.com (Kimi)") }, singleLine = true, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Chiave NVIDIA" })
                Spacer(Modifier.height(10.dp))
                Text("Ollama sul PC", color = TESTO, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(ol, { ol = it }, label = { Text("Indirizzo, es. http://192.168.1.10:11434") }, singleLine = true, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Indirizzo Ollama" })
                OutlinedTextField(olm, { olm = it }, label = { Text("Modello (vuoto = il più grande installato)") }, singleLine = true, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Modello Ollama" })
                if (Modelli.ultimo.value.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text("Ultima risposta da: ${Modelli.ultimo.value}", color = TENUE, fontSize = 12.sp) }
            }
        },
        confirmButton = { TextButton(onClick = { salvaTutto(); onChiudi() }) { Text("Salva") } },
        dismissButton = { TextButton(onClick = onChiudi) { Text("Annulla") } }
    )
}
