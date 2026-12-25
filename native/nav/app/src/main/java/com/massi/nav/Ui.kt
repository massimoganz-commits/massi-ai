package com.massi.nav

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import kotlin.math.roundToInt

// 24/12: colore dell'app = arancione dei giubbotti da strada, per riconoscerla a colpo d'occhio
val Primo = Color(0xFFDB5209)
val Verde = Color(0xFF22C55E)
val Rosso = Color(0xFFEF4444)
val Ambra = Color(0xFFF59E0B)
// colori che cambiano col tema chiaro/scuro (letti dentro i composable: cambiando tema si ridisegna tutto)
val Fondo: Color get() = if (Vista.scuro) Color(0xFF0E1726) else Color(0xFFF1F5F9)
val Carta: Color get() = if (Vista.scuro) Color(0xFF17233A) else Color.White
val Carta2: Color get() = if (Vista.scuro) Color(0xFF22314F) else Color(0xFFE2E8F0)
val Testo: Color get() = if (Vista.scuro) Color(0xFFF1F5F9) else Color(0xFF0F172A)
val Grigio: Color get() = if (Vista.scuro) Color(0xFF94A3B8) else Color(0xFF64748B)

object Ui {
    var ctx: Context? = null
    fun toast(t: String) { ctx?.let { Toast.makeText(it, t, Toast.LENGTH_LONG).show() } }
}

object Vista {
    var tocco by mutableStateOf<GeoPoint?>(null)
    var toccoVia by mutableStateOf<String?>(null)
    var scelto by mutableStateOf<Luogo?>(null)
    var risultati by mutableStateOf<List<Luogo>>(emptyList())
    var pannello by mutableStateOf<String?>(null)
    var segui by mutableStateOf(true)
    var traccia by mutableStateOf<Traccia?>(null)
    var vaiA by mutableStateOf<GeoPoint?>(null)
    var inquadraPts by mutableStateOf<List<GeoPoint>?>(null)
    var cercando by mutableStateOf(false)
    var cercoTesto by mutableStateOf<String?>(null)   // "Cerco bar qui vicino…" al centro finché non arriva il primo posto
    var scuro by mutableStateOf(true)
    var segnala by mutableStateOf(false)
    var imposta by mutableStateOf<String?>(null)     // "Casa" o "Lavoro": il prossimo posto scelto diventa quello
    var daCercare by mutableStateOf<String?>(null)   // testo detto a voce o arrivato da un'altra app
    var tappa by mutableStateOf(false)               // il prossimo posto scelto è una tappa
    var misura by mutableStateOf<List<GeoPoint>?>(null)   // punti della misura, null = spenta
    var subito by mutableStateOf(false)              // "Avvia": appena il percorso è pronto si parte
    var mv: MapView? = null
}

@Composable
fun Tema(content: @Composable () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val v = Store.ver.intValue
    val sistema = androidx.compose.foundation.isSystemInDarkTheme()
    Vista.scuro = when (Store.d.tema) { "chiaro" -> false; "scuro" -> true; else -> sistema }
    val cs = if (Vista.scuro) darkColorScheme(
        primary = Primo, onPrimary = Color.White, background = Fondo, onBackground = Testo, surface = Fondo, onSurface = Testo,
        surfaceVariant = Carta, onSurfaceVariant = Grigio, surfaceContainer = Carta, surfaceContainerHigh = Carta2, surfaceContainerLow = Carta,
        surfaceContainerHighest = Carta2, secondaryContainer = Carta2, onSecondaryContainer = Testo, outline = Carta2, error = Rosso,
    ) else lightColorScheme(
        primary = Primo, onPrimary = Color.White, background = Fondo, onBackground = Testo, surface = Fondo, onSurface = Testo,
        surfaceVariant = Carta, onSurfaceVariant = Grigio, surfaceContainer = Carta, surfaceContainerHigh = Carta2, surfaceContainerLow = Carta,
        surfaceContainerHighest = Carta2, secondaryContainer = Color(0xFFFFE4D3), onSecondaryContainer = Testo, outline = Color(0xFFCBD5E1), error = Color(0xFFDC2626),
    )
    MaterialTheme(colorScheme = cs, content = content)
}

@Composable
fun Tasto(t: String, desc: String, mod: Modifier = Modifier, col: Color = Carta2, onClick: () -> Unit) {
    Box(mod.clip(RoundedCornerShape(20.dp)).background(col).clickable { onClick() }.semantics { contentDescription = desc }
        .padding(horizontal = 14.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        Text(t, color = if (col == Primo || col == Verde || col == Rosso) Color.White else Testo, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun App(act: MainActivity) {
    val v = Store.ver.intValue
    val pos = Store.pos
    val rotta = Store.rotta
    val segui = Vista.segui
    val risultati = Vista.risultati
    val scelto = Vista.scelto
    val tocco = Vista.tocco
    val traccia = Vista.traccia
    val vaiA = Vista.vaiA
    val inq = Vista.inquadraPts
    val perc = Guida.perc
    val ante = Guida.anteprima
    val attiva = Guida.attiva
    val cur = Store.d.cur
    val curN = cur?.pts?.size ?: 0
    val strato = Store.d.strato
    val pref = Store.d.preferiti.toList()
    val segn = Segnala.tutte
    val foto = Foto.tutte
    val altre = Guida.alternative
    val tappe = Guida.tappe
    val misura = Vista.misura
    val gira = Store.d.gira && attiva && rotta >= 0
    val icona = if (attiva) iconaGuida(Store.d.icona) else null
    val menu = rememberDrawerState(DrawerValue.Closed)
    val sc = rememberCoroutineScope()

    LaunchedEffect(Unit) { Segnala.avvia(); Rete.provaTopo(); Vista.mv?.let { mettiStrato(it, Store.d.strato) } }
    // l'icona di guida è animata: ridisegno la mappa ~25 volte al secondo solo mentre guidi
    LaunchedEffect(icona) { while (icona != null) { Vista.mv?.invalidate(); kotlinx.coroutines.delay(40) } }

    LaunchedEffect(attiva) { if (attiva) Limite.segui() else Limite.kmh = null }
    LaunchedEffect(ante, Guida.errore) {
        if (Vista.subito && ante != null) { Vista.subito = false; act.chiediPermessi { Vista.tocco = null; Vista.scelto = null; Vista.segui = true; Guida.avvia(); act.servizio() } }
        else if (Guida.errore != null) Vista.subito = false
    }
    // il tasto indietro del telefono chiude quello che è aperto, non l'app
    androidx.activity.compose.BackHandler(menu.isOpen || Vista.misura != null || Vista.pannello != null || (!attiva && (ante != null || Guida.errore != null || scelto != null || tocco != null || risultati.isNotEmpty()))) {
        when {
            menu.isOpen -> sc.launch { menu.close() }
            Vista.pannello != null -> Vista.pannello = null
            Vista.misura != null -> Vista.misura = null
            ante != null || Guida.errore != null -> { Guida.ferma(); act.servizio() }
            scelto != null -> Vista.scelto = null
            tocco != null -> Vista.tocco = null
            else -> Vista.risultati = emptyList()
        }
    }

    val den = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(den.density, den.fontScale.coerceAtMost(1.2f))) {
    ModalNavigationDrawer(drawerState = menu, gesturesEnabled = menu.isOpen, drawerContent = {
        Menu { sc.launch { menu.close() } }
    }) {
    // spazio libero tra la parte alta e quella bassa: i tasti a destra stanno sempre lì in mezzo
    var altoPx by remember { mutableIntStateOf(0) }; var bassoPx by remember { mutableIntStateOf(0) }
    BoxWithConstraints(Modifier.fillMaxSize().background(Fondo)) {
        val tuttoPx = constraints.maxHeight
        OsmMap(Modifier.fillMaxSize(),
            onReady = { Vista.mv = it },
            onTap = { p -> if (Vista.misura != null) Vista.misura = Vista.misura!! + p else if (!attiva) { Vista.scelto = null; Vista.tocco = p; Vista.toccoVia = null; Guida.scope.launch { Vista.toccoVia = Rete.via(p.latitude, p.longitude) } } },
            onLong = { p -> Vista.scelto = null; Vista.tocco = p; Vista.toccoVia = null; Guida.scope.launch { Vista.toccoVia = Rete.via(p.latitude, p.longitude) } },
            onDrag = { Vista.segui = false },
        ) { mv ->
            @Suppress("UNUSED_VARIABLE") val x = v + curN
            mettiStrato(mv, strato)
            val giro = if (gira) (360f - rotta) % 360f else 0f
            if (mv.mapOrientation != giro) mv.mapOrientation = giro
            if (perc == null) for (p in altre) if (p !== ante) mv.overlays.add(linea(mv, p.pts, 0xFF94A3B8, 7f))
            traccia?.let { t -> mv.overlays.add(linea(mv, t.pts.map { GeoPoint(it.lat, it.lon) }, 0xFFF97316, 5f)) }
            cur?.let { t -> if (t.pts.size >= 2) mv.overlays.add(linea(mv, t.pts.map { GeoPoint(it.lat, it.lon) }, 0xFFEF4444, 5f)) }
            (perc ?: ante)?.let { p ->
                mv.overlays.add(linea(mv, p.pts, 0xFF1E3A8A, 11f)); mv.overlays.add(linea(mv, p.pts, 0xFF60A5FA, 7f))
                p.passi.lastOrNull()?.let { a -> mv.overlays.add(pin(mv, a.lat, a.lon, "🏁", 0xFFFFFFFF, 36, 0xFF22C55E)) }
            }
            tappe.forEachIndexed { i, t -> mv.overlays.add(pin(mv, t.lat, t.lon, "${i + 1}", 0xFFFFFFFF, 34, 0xFFDB5209)) }
            misura?.let { m -> if (m.size >= 2) mv.overlays.add(linea(mv, m, 0xFFDB5209, 4f)); for (x in m) mv.overlays.add(pin(mv, x.latitude, x.longitude, "•", 0xFFFFFFFF, 22, 0xFFDB5209)) }
            for (f in pref) mv.overlays.add(pin(mv, f.lat, f.lon, f.e, 0xFFFFFFFF, 30, 0xFFF59E0B) { Vista.tocco = null; Vista.scelto = Luogo(f.nome, "Preferito", f.lat, f.lon, f.e) })
            for (l in risultati) mv.overlays.add(pin(mv, l.lat, l.lon, l.e, if (l == scelto) 0xFFFDE68A else 0xFFFFFFFF, if (l == scelto) 40 else 32) { Vista.tocco = null; Vista.scelto = l })
            if (scelto != null && scelto !in risultati) mv.overlays.add(pin(mv, scelto.lat, scelto.lon, scelto.e, 0xFFFDE68A, 40))
            tocco?.let { mv.overlays.add(pin(mv, it.latitude, it.longitude, "📌", 0xFFFFFFFF, 36, 0xFFEF4444)) }
            for (f in foto) mv.overlays.add(pin(mv, f.lat, f.lon, "📷", 0xFFFFFFFF, 32, 0xFFDB5209) { Foto.aperta = f })
            for (x in segn) mv.overlays.add(pin(mv, x.lat, x.lon, x.tipo.e, 0xFFFFFFFF, 34, 0xFFEF4444) {
                Ui.toast("${x.tipo.e} ${x.tipo.nome} · ${((System.currentTimeMillis() - x.t) / 60000).coerceAtLeast(0)} min fa")
            })
            pos?.let { mv.overlays.add(io(mv, it, if (gira) 0f else rotta, icona)) }
            if (vaiA != null) { mv.controller.setZoom(17.0); mv.controller.animateTo(vaiA); Vista.vaiA = null }
            else if (inq != null) { inquadra(mv, inq); Vista.inquadraPts = null }
            else if (segui && pos != null) {
                if (attiva && mv.zoomLevelDouble < 17) mv.controller.setZoom(minOf(17.5, mv.maxZoomLevel))
                mv.controller.animateTo(pos)
            }
        }

        // ---- in alto ----
        Column(Modifier.fillMaxWidth().onSizeChanged { altoPx = it.height }.statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (attiva && perc != null) BannerGuida(perc)
            else {
                Row(Modifier.fillMaxWidth().height(58.dp).shadow(8.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).background(Carta)
                    .clickable { Vista.pannello = "cerca" }.semantics { contentDescription = "Cerca un posto" }
                    .padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(56.dp).fillMaxHeight().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFFF97316), Primo))).clickable { sc.launch { menu.open() } }.semantics { contentDescription = "Menu" },
                        contentAlignment = Alignment.Center) { IconaMenu(Color.White) }
                    Spacer(Modifier.width(14.dp))
                    Text("Dove vuoi andare?", color = Grigio, fontSize = 16.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Box(Modifier.size(44.dp).clip(CircleShape).clickable { act.detta { Vista.daCercare = it; Vista.pannello = "cerca" } }.semantics { contentDescription = "Cerca a voce" }, contentAlignment = Alignment.Center) { Text("🎤", fontSize = 18.sp) }
                    Box(Modifier.clip(RoundedCornerShape(12.dp)).background(if (pos != null) Color(0x3322C55E) else Carta2).padding(horizontal = 8.dp, vertical = 4.dp)) {
                        Text(if (pos != null) "● GPS" else "○ GPS", color = if (pos != null) Verde else Grigio, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(8.dp))
                FilaCategorie()
                if (risultati.isNotEmpty() || traccia != null) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (risultati.isNotEmpty()) Chip("✖", if (risultati.size == 1) "Togli il risultato" else "Togli i ${risultati.size} risultati", Carta2) { ricerca?.cancel(); Vista.cercando = false; Vista.risultati = emptyList(); Vista.scelto = null }
                    if (traccia != null) Chip("✖", "Nascondi il percorso", Carta2) { Vista.traccia = null }
                }
                if (Vista.cercando) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(4.dp)), color = Primo)
            }
        }

        // ---- tasti a destra ----
        val libero = with(LocalDensity.current) { (tuttoPx - altoPx - bassoPx).toDp().value }
        val serve = if (attiva) 442f else 388f
        val z = (libero / serve).coerceIn(.68f, 1f)
        Column(Modifier.align(Alignment.TopEnd).padding(end = 12.dp).offset { IntOffset(0, altoPx + (((libero - serve * z) / 2).coerceAtLeast(2f) * density).toInt()) }, horizontalAlignment = Alignment.CenterHorizontally) {
            Tondo("🗺️", "Cambia mappa", (46 * z).toInt()) { Store.d.strato = (Store.d.strato + 1) % 4; Store.salva(); Ui.toast(STRATI[Store.d.strato]) }
            Spacer(Modifier.height((8 * z).dp))
            Tondo("+", "Ingrandisci", (46 * z).toInt()) { Vista.mv?.let { zoomPiu(it) } }
            Spacer(Modifier.height((8 * z).dp))
            Tondo("−", "Rimpicciolisci", (46 * z).toInt()) { Vista.mv?.let { zoomMeno(it) } }
            Spacer(Modifier.height((16 * z).dp))
            Tondo("➤", "La mia posizione", (56 * z).toInt(), if (segui) Primo else Carta, if (segui) Color.White else Primo) {
                Vista.segui = true; Store.pos?.let { Vista.vaiA = it } ?: Ui.toast("Aspetto il GPS…")
            }
            if (attiva) { Spacer(Modifier.height((8 * z).dp)); Tondo("🧭", "Mappa che gira con te", (46 * z).toInt(), if (Store.d.gira) Color(0xFFFFE4D3) else Carta) { Store.d.gira = !Store.d.gira; Store.salva(); Ui.toast(if (Store.d.gira) "La mappa gira con te" else "Nord in alto") } }
            Spacer(Modifier.height((16 * z).dp))
            Tondo("📷", "Scatta una foto", (56 * z).toInt()) { act.fotografa(null) }
            Spacer(Modifier.height((8 * z).dp))
            Tondo("⚠️", "Segnala", (56 * z).toInt(), Color(0xFFFFF1F2)) { Vista.segnala = true }
        }
        // tachimetro durante la guida
        if (attiva) Column(Modifier.align(Alignment.CenterStart).padding(start = 12.dp).size(74.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(Carta)
            .semantics { contentDescription = "Velocità" }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            val (n, u) = velo(Store.velo).split(" ").let { it[0] to it.getOrElse(1) { "" } }
            Text(n, color = Testo, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text(u, color = Grigio, fontSize = 11.sp)
        }
        if (attiva) Column(Modifier.align(Alignment.CenterStart).padding(start = 20.dp).offset(y = 80.dp)) { CartelloLimite() }

        Vista.cercoTesto?.let { Box(Modifier.align(Alignment.Center)) { CaricoCentro(it) } }

        // ---- in basso ----
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { bassoPx = it.height }.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp)) {
            if (Radio.stazione != null) BarraRadio()
            when {
                attiva && perc != null -> BarraGuida(act)
                ante != null || Guida.calcolo || Guida.errore != null -> SchedaPercorso(act)
                misura != null -> SchedaMisura(misura)
                scelto != null -> SchedaPosto(scelto)
                tocco != null -> SchedaPunto(tocco)
                else -> { if (Store.d.cur == null) FoglioCasa(); BarraPrincipale(act) }
            }
        }

        when (Vista.pannello) {
            "cerca" -> Cerca(act)
            "meteo" -> MeteoPannello()
            "svolte" -> Svolte()
            "preferiti" -> Preferiti()
            "percorsi" -> Percorsi(act)
            "strati" -> Strati()
            "impostazioni" -> Impostazioni()
            "segnalazioni" -> ListaSegnalazioni()
            "foto" -> FotoPannello(act)
            "radio" -> RadioPannello()
            "youtube" -> YouTubePannello()
        }
        if (Vista.segnala) SegnalaDialog(act)
        FotoDialog()
        NuovoPrefDialog()
    }
    }
    }
}

@Composable
fun Chip(e: String, t: String, col: Color = Carta, onClick: () -> Unit) {
    Row(Modifier.shadow(4.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).background(col).clickable { onClick() }
        .semantics { contentDescription = t }.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(e, fontSize = 14.sp); Spacer(Modifier.width(6.dp))
        Text(t, color = Testo, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
    }
}

private val TINTE = listOf(Color(0x5522C55E), Color(0x55F59E0B), Color(0x55A16207), Color(0x55EF4444), Color(0x5514B8A6), Color(0x55818CF8), Color(0x55EC4899))

/* emoji sopra e nome sotto: il nome ha tutta la larghezza del pulsante (sul telefono vero "Alimentari" veniva tagliato) */
@Composable
fun ChipCategoria(c: Categoria, mod: Modifier) {
    Column(mod.shadow(4.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(Carta).clickable { cercaVicino(c) }
        .semantics { contentDescription = c.t }.padding(horizontal = 4.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(TINTE[CATEGORIE.indexOf(c).coerceAtLeast(0) % TINTE.size]), contentAlignment = Alignment.Center) { Text(c.e, fontSize = 15.sp) }
        Text(c.t, color = Testo, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun Tondo(t: String, desc: String, dp: Int, fondo: Color = Carta, col: Color = Testo, onClick: () -> Unit) {
    Box(Modifier.size(dp.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(fondo).clickable { onClick() }
        .semantics { contentDescription = desc }, contentAlignment = Alignment.Center) {
        Text(t, color = col, fontSize = (dp / 2.3).sp, fontWeight = FontWeight.Bold)
    }
}

private var ricerca: kotlinx.coroutines.Job? = null
fun cercaVicino(c: Categoria) {
    val io = Store.pos ?: GeoPoint(Store.d.ultimaLat, Store.d.ultimaLon)
    ricerca?.cancel()
    Vista.cercando = true; Vista.cercoTesto = "Cerco ${c.t.lowercase()} qui vicino…"
    var primo = true
    fun mostra(r: List<Luogo>) {
        Vista.risultati = r; Vista.cercoTesto = null; Vista.scelto = null; Vista.tocco = null; Vista.pannello = null
        // inquadro solo la prima volta: dopo aggiungo i posti senza spostare la mappa sotto il dito
        if (primo) { primo = false; Vista.segui = false; Vista.inquadraPts = (r.take(15).map { GeoPoint(it.lat, it.lon) } + io) }
    }
    ricerca = Guida.scope.launch {
        try {
            val r = Rete.vicino(c, io.latitude, io.longitude) { mostra(it) }
            when {
                r == null -> Ui.toast("Il servizio dei posti non risponde, riprova tra poco")
                r.isEmpty() -> Ui.toast("Nessun posto «${c.t}» qui vicino (10 km)")
                else -> { mostra(r); Ui.toast("${c.e} ${r.size} ${c.t.lowercase()} qui vicino") }
            }
        } finally { if (ricerca === coroutineContext[kotlinx.coroutines.Job]) { Vista.cercando = false; Vista.cercoTesto = null } }   // una ricerca nuova non viene spenta da quella vecchia
    }
}

/* caricamento ben visibile al centro della mappa */
@Composable
fun CaricoCentro(t: String) {
    Column(Modifier.shadow(12.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(Carta)
        .semantics { contentDescription = t }.padding(horizontal = 26.dp, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = Primo, strokeWidth = 4.dp, modifier = Modifier.size(44.dp))
        Spacer(Modifier.height(12.dp))
        Text(t, color = Testo, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

/* categorie: 3 pulsanti interi per schermata, si scorre a scatti (mai un pulsante tagliato), freccia per le altre */
@Composable
fun FilaCategorie() {
    val st = androidx.compose.foundation.lazy.rememberLazyListState()
    val sc = rememberCoroutineScope()
    val snap = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(st)
    val lista = CATEGORIE   // 20/12: tutte, anche benzina, ricarica, parcheggi, ospedali, comune, polizia, carabinieri, vigili del fuoco
    Row(verticalAlignment = Alignment.CenterVertically) {
        BoxWithConstraints(Modifier.weight(1f)) {
            val w = (maxWidth - 16.dp) / 3
            androidx.compose.foundation.lazy.LazyRow(state = st, flingBehavior = snap, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(lista) { c -> ChipCategoria(c, Modifier.width(w)) }
            }
        }
        Spacer(Modifier.width(6.dp))
        val avanti = st.canScrollForward
        Tondo(if (avanti) "›" else "‹", if (avanti) "Altre categorie" else "Prime categorie", 34) {
            sc.launch { if (avanti) st.animateScrollToItem(minOf(st.firstVisibleItemIndex + 3, lista.size - 3)) else st.animateScrollToItem(0) }
        }
    }
}

@Composable
fun Scheda(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp)).background(Carta).padding(18.dp), content = content)
}

@Composable
fun VoceDock(e: String, t: String, desc: String, mod: Modifier, acceso: Boolean = false, onClick: () -> Unit) {
    Column(mod.clip(RoundedCornerShape(18.dp)).background(if (acceso) Color(0x33EF4444) else Color.Transparent).clickable { onClick() }
        .semantics { contentDescription = desc }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        var g by remember(t) { mutableFloatStateOf(11f) }   // si stringe da sola se non ci sta: le scritte si toccavano
        Text(e, fontSize = 22.sp)
        Spacer(Modifier.height(2.dp))
        Text(t, color = if (acceso) Rosso else Testo, fontSize = g.sp, letterSpacing = 0.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip,
            modifier = Modifier.padding(horizontal = 3.dp), onTextLayout = { if (it.hasVisualOverflow && g > 7f) g *= .93f })
    }
}

@Composable
fun BarraPrincipale(act: MainActivity) {
    val cur = Store.d.cur
    @Suppress("UNUSED_VARIABLE") val v = Store.ver.intValue
    if (cur != null) {
        val pausa = cur.inPausa
        // il tempo scorre anche senza nuovi punti GPS: ridisegno ogni 10 s
        var tic by remember { mutableIntStateOf(0) }
        LaunchedEffect(pausa) { while (!pausa) { kotlinx.coroutines.delay(10000); tic++ } }
        @Suppress("UNUSED_EXPRESSION") tic
        Scheda {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(if (pausa) Ambra else Rosso))
                Spacer(Modifier.width(8.dp))
                Text(if (pausa) "In pausa: non registro" else "Sto registrando il percorso", color = if (pausa) Ambra else Rosso, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.height(8.dp))
            Row {
                Dato(km(cur.km() * 1000), "distanza", Modifier.weight(1f))
                Dato(tempo(cur.durata()), "tempo", Modifier.weight(1f))
                Dato(if (pausa) "—" else velo(Store.velo), "velocità", Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (pausa) Tasto("▶️ Riprendi", "Riprendi la registrazione", Modifier.weight(1f), Verde) { Azioni.riprendi(); act.servizio(); Ui.toast("▶️ Riprendo a registrare") }
                else Tasto("⏸ Pausa", "Metti in pausa la registrazione", Modifier.weight(1f), Ambra) { Azioni.pausa(); act.servizio(); Ui.toast("⏸ In pausa: non registro punti, distanza e tempo") }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
    Row(Modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp)).background(Carta).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (cur == null) VoceDock("⏺", "Registra", "Registra il percorso", Modifier.weight(1f)) {
            act.chiediPermessi { Azioni.inizia(); act.servizio(); Ui.toast("⏺ Registro il percorso, anche a schermo spento") }
        } else VoceDock("⏹", "Ferma", "Ferma la registrazione", Modifier.weight(1f), true) { fermaRegistrazione(act) }
        VoceDock("⭐", "Preferiti", "Preferiti", Modifier.weight(1f)) { Vista.pannello = "preferiti" }
        VoceDock("〰️", "Percorsi", "Percorsi registrati", Modifier.weight(1f)) { Vista.pannello = "percorsi" }
        VoceDock("📻", "Radio", "Radio", Modifier.weight(1f), Radio.acceso) { Vista.pannello = "radio" }
        VoceDock("▶️", "YouTube", "YouTube", Modifier.weight(1f)) { Vista.pannello = "youtube" }
        VoceDock("🗺️", "Mappa", "Strati e impostazioni", Modifier.weight(1f)) { Vista.pannello = "strati" }
    }
}

fun fermaRegistrazione(act: MainActivity) {
    val t = Azioni.ferma(); act.servizio()
    if (t != null) { Vista.traccia = t; Vista.inquadraPts = t.pts.map { GeoPoint(it.lat, it.lon) }; Ui.toast("✅ Salvato: ${km(t.km() * 1000)} in ${tempo(t.durata())}") }
    else Ui.toast("Percorso troppo corto, non salvato")
}

@Composable
fun Dato(v: String, t: String, mod: Modifier) {
    Column(mod) {
        Text(v, color = Testo, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        Text(t, color = Grigio, fontSize = 11.sp)
    }
}

@Composable
fun SchedaPunto(p: GeoPoint) {
    val via = Vista.toccoVia
    val nome = via ?: "Punto sulla mappa"
    Scheda {
        Text("📌 $nome", color = Testo, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Store.pos?.let { Text("a ${km(metri(it.latitude, it.longitude, p.latitude, p.longitude))} da te", color = Grigio, fontSize = 13.sp) }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tasto("🧭 Portami qui", "Portami qui", Modifier.weight(1f), Primo) { Guida.calcola(Luogo(nome, "", p.latitude, p.longitude, "📌")) }
            Tasto("⭐ Salva", "Salva nei preferiti") { NuovoPref.punto = Luogo(nome, "", p.latitude, p.longitude, "⭐") }
            Tasto("✖", "Chiudi") { Vista.tocco = null }
        }
    }
}

@Composable
fun SchedaPosto(l: Luogo) {
    val ctx = LocalContext.current
    var auto by remember(l) { mutableStateOf<Percorso?>(null) }
    LaunchedEffect(l) { val da = Store.pos ?: return@LaunchedEffect; auto = Rete.percorso(da, GeoPoint(l.lat, l.lon), "auto") }
    Scheda {
        Row(verticalAlignment = Alignment.Top) {
            Text(l.e, fontSize = 28.sp); Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(l.nome, color = Testo, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (l.dett.isNotBlank()) Text(l.dett, color = Grigio, fontSize = 14.sp, maxLines = 2)
                Store.pos?.let { p -> Text("a ${km(metri(p.latitude, p.longitude, l.lat, l.lon))} da te" + (auto?.let { ", 🚗 ${tempo((it.durata * 1000).toLong().coerceAtLeast(60000))}" } ?: ""), color = Testo, fontSize = 14.sp) }
                l.orari?.let { Text("🕒 $it", color = Grigio, fontSize = 13.sp) }
            }
            Tasto("✖", "Chiudi") { Vista.scelto = null }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tasto("🧭 Portami qui", "Portami qui", Modifier.weight(1f), Primo) { Guida.calcola(l) }
            Tasto("▶ Parti", "Parti subito", Modifier.weight(1f), Verde) { Vista.subito = true; Guida.calcola(l) }
        }
        Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            l.tel?.let { t -> Tasto("📞 Chiama", "Chiama") { try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:$t"))) } catch (_: Exception) {} } }
            Tasto("⭐ Salva", "Salva nei preferiti") { NuovoPref.punto = l }
            Tasto("📤 Manda", "Manda il posto") { Azioni.condividiPosto(ctx, l.nome, l.lat, l.lon) }
            Tasto("👀 Guarda la strada", "Guarda la strada") { Azioni.strada(ctx, l.lat, l.lon) }
        }
    }
}

@Composable
fun SchedaPercorso(act: MainActivity) {
    Store.ver.intValue   // se cambiano i dati si ridisegna subito (25/12: restavano le scritte di prima)
    val ante = Guida.anteprima
    val meta = Guida.meta
    Scheda {
        Text("🏁 ${meta?.nome ?: "Destinazione"}", color = Testo, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((m, t) in listOf("piedi" to "🚶 A piedi", "bici" to "🚲 Bici", "auto" to "🚗 Auto")) {
                Tasto(t, t, Modifier.weight(1f), if (Store.d.modo == m) Primo else Carta2) {
                    Store.d.modo = m; Store.salva(); meta?.let { Guida.calcola(it, m) }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        when {
            Guida.calcolo -> Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 3.dp); Text("  Calcolo il percorso…", color = Grigio) }
            Guida.errore != null -> Text("⚠️ ${Guida.errore}", color = Rosso)
            ante != null -> {
                Text("${km(ante.dist)} · ${tempo((ante.durata * 1000).toLong())}", color = Testo, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("${ante.passi.size} indicazioni", color = Grigio, fontSize = 13.sp)
            }
        }
        if (!Guida.calcolo) StradeETappe()
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (ante != null) Tasto("▶ Avvia", "Avvia la navigazione", Modifier.weight(1f), Verde) {
                act.chiediPermessi { Vista.tocco = null; Vista.scelto = null; Vista.segui = true; Guida.avvia(); act.servizio() }
            }
            if (ante != null) Tasto("🎬 Demo", "Avvia una demo del percorso", Modifier.weight(1f), Primo) {
                Vista.tocco = null; Vista.scelto = null; Vista.segui = true; Guida.avviaDemo(); act.servizio()
            }
            Tasto("Annulla", "Annulla il percorso") { Guida.ferma(); act.servizio() }
        }
    }
}

@Composable
fun BannerGuida(p: Percorso) {
    val s = p.passi.getOrNull(Guida.idx)
    val dopo = p.passi.getOrNull(Guida.idx + 1)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xFF1D4ED8)).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s?.freccia ?: "⬆️", fontSize = 40.sp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(km(Guida.aPasso), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(s?.testo ?: "Prosegui", color = Color.White, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (dopo != null) Text("Poi: ${dopo.freccia} ${dopo.testo}", color = Color(0xFFBFDBFE), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
fun BarraGuida(act: MainActivity) {
    Store.ver.intValue   // se cambiano i dati si ridisegna subito (25/12: restavano le scritte di prima)
    val ctx = LocalContext.current
    val min = Guida.minutiRestanti()
    val arrivo = java.text.SimpleDateFormat("HH:mm", java.util.Locale.ITALIAN).format(java.util.Date(System.currentTimeMillis() + min * 60000))
    Scheda {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("$min min · ${km(Guida.resto)}", color = Testo, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(if (Guida.demo) "🎬 Demo · arrivo alle $arrivo" else "Arrivo alle $arrivo", color = Grigio, fontSize = 13.sp)
            }
            Tasto("✖ Fine", "Fine navigazione", col = Rosso) { Guida.ferma(); act.servizio() }
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tasto("📋 Svolte", "Tutte le svolte", Modifier.weight(1f)) { Vista.pannello = "svolte" }
            Tasto("📤 Arrivo", "Manda quando arrivo", Modifier.weight(1f)) { mandaArrivo(ctx) }
            Tasto(if (Store.d.voce) "🔊" else "🔇", "Voce") { Store.d.voce = !Store.d.voce; Store.salva(); if (!Store.d.voce) Voce.zitto() }
        }
    }
}

/* ---------- cerca ---------- */
@Composable
fun Pannello(titolo: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Fondo).statusBarsPadding().navigationBarsPadding().padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(Carta).clickable { Vista.pannello = null }
                .semantics { contentDescription = "Indietro" }, contentAlignment = Alignment.Center) { Text("←", color = Testo, fontSize = 22.sp) }
            Spacer(Modifier.width(12.dp))
            Text(titolo, color = Testo, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
fun Riga(e: String, t: String, s: String, onClick: () -> Unit, azione: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(Carta).clickable { onClick() }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(e, fontSize = 22.sp); Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(t, color = Testo, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (s.isNotBlank()) Text(s, color = Grigio, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        azione?.invoke()
    }
}

fun scegli(l: Luogo) {
    if (Vista.tappa) { Vista.tappa = false; Vista.pannello = null; Guida.aggiungiTappa(l); return }
    Vista.imposta?.let { n ->
        Store.d.preferiti.removeAll { it.nome.equals(n, true) }
        Store.d.preferiti.add(Preferito(System.currentTimeMillis(), n, if (n == "Casa") "🏠" else "💼", l.lat, l.lon)); Store.salva()
        Vista.imposta = null; Ui.toast("$n salvata: ${l.nome}".let { if (n == "Casa") it else it.replace("salvata", "salvato") })
    }
    Vista.pannello = null; Vista.tocco = null; Vista.scelto = l; Vista.segui = false; Vista.vaiA = GeoPoint(l.lat, l.lon)
}

/* ---------- preferiti ---------- */
object NuovoPref { var punto by mutableStateOf<Luogo?>(null) }

@Composable
fun NuovoPrefDialog() {
    val l = NuovoPref.punto ?: return
    var nome by remember(l) { mutableStateOf(l.nome) }
    var e by remember(l) { mutableStateOf(if (l.e == "📌" || l.e == "📍") "⭐" else l.e) }
    AlertDialog(onDismissRequest = { NuovoPref.punto = null },
        title = { Text("Salva nei preferiti") },
        text = {
            Column {
                OutlinedTextField(nome, { nome = it }, Modifier.semantics { contentDescription = "Nome del preferito" }, label = { Text("Nome") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (x in listOf("⭐", "🏠", "💼", "🚛", "🛒", "💊", "☕", "🍕", "❤️", "🐱", "🏥", "⛪")) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(if (x == e) Primo else Carta2).clickable { e = x }, contentAlignment = Alignment.Center) { Text(x, fontSize = 18.sp) }
                    }
                }
            }
        },
        confirmButton = { TextButton({
            Store.d.preferiti.add(Preferito(System.currentTimeMillis(), nome.ifBlank { "Preferito" }, e, l.lat, l.lon)); Store.salva()
            NuovoPref.punto = null; Vista.tocco = null; Ui.toast("⭐ Salvato nei preferiti")
        }) { Text("Salva") } },
        dismissButton = { TextButton({ NuovoPref.punto = null }) { Text("Annulla") } })
}

@Composable
fun Preferiti() {
    @Suppress("UNUSED_VARIABLE") val v = Store.ver.intValue
    val io = Store.pos ?: GeoPoint(Store.d.ultimaLat, Store.d.ultimaLon)
    var togli by remember { mutableStateOf<Preferito?>(null) }
    Pannello("⭐ Preferiti") {
        val l = Store.d.preferiti.toList()
        if (l.isEmpty()) Text("Ancora nessun preferito.\nTocca un punto sulla mappa (o un posto cercato) e premi ⭐ Salva.", color = Grigio)
        LazyColumn(Modifier.fillMaxSize()) {
            items(l) { f ->
                Riga(f.e, f.nome, km(metri(io.latitude, io.longitude, f.lat, f.lon)), { scegli(Luogo(f.nome, "Preferito", f.lat, f.lon, f.e)) }) {
                    Tasto("🧭", "Portami da ${f.nome}", col = Primo) { Vista.pannello = null; Guida.calcola(Luogo(f.nome, "", f.lat, f.lon, f.e)) }
                    Spacer(Modifier.width(6.dp))
                    Tasto("🗑", "Togli ${f.nome}", col = Carta2) { togli = f }
                }
            }
        }
    }
    togli?.let { f ->
        AlertDialog(onDismissRequest = { togli = null }, title = { Text("Togliere «${f.nome}»?") },
            confirmButton = { TextButton({ Store.d.preferiti.removeAll { it.id == f.id }; Store.salva(); togli = null }) { Text("Togli") } },
            dismissButton = { TextButton({ togli = null }) { Text("No") } })
    }
}

/* ---------- percorsi registrati ---------- */
@Composable
fun Percorsi(act: MainActivity) {
    @Suppress("UNUSED_VARIABLE") val v = Store.ver.intValue
    val ctx = LocalContext.current
    var aperto by remember { mutableStateOf<Traccia?>(null) }
    var togli by remember { mutableStateOf<Traccia?>(null) }
    Pannello("🗺️ Percorsi registrati") {
        val l = Store.d.tracce.toList()
        if (l.isNotEmpty()) {
            val tot = l.sumOf { it.km() }
            Text("${l.size} percorsi · ${km(tot * 1000)} in tutto", color = Grigio, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
        } else Text("Ancora nessun percorso.\nPremi ⏺ Registra sulla mappa: registro anche a schermo spento.\nPuoi anche aprire con Massi Nav un file .gpx (per esempio quelli di Giro).", color = Grigio)
        LazyColumn(Modifier.fillMaxSize()) {
            items(l) { t ->
                Riga("〰️", t.nome, "${km(t.km() * 1000)} · ${tempo(t.durata())} · ${Azioni.data(t.inizio)}", {
                    Vista.traccia = t; Vista.segui = false; Vista.inquadraPts = t.pts.map { GeoPoint(it.lat, it.lon) }; Vista.pannello = null
                }) {
                    Tasto("⋮", "Altro su ${t.nome}", col = Carta2) { aperto = t }
                }
            }
        }
    }
    aperto?.let { t ->
        var nome by remember(t) { mutableStateOf(t.nome) }
        AlertDialog(onDismissRequest = { aperto = null }, title = { Text("Percorso") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(nome, { nome = it }, label = { Text("Nome") }, singleLine = true)
                    Text("${km(t.km() * 1000)} · ${tempo(t.durata())} · ${t.pts.size} punti", color = Grigio)
                    Tasto("📤 Manda il file GPX", "Manda il file GPX", Modifier.fillMaxWidth()) { Azioni.condividi(ctx, t) }
                    Tasto("🧭 Portami all'inizio", "Portami all'inizio", Modifier.fillMaxWidth()) {
                        val p = t.pts.first(); aperto = null; Vista.pannello = null; Guida.calcola(Luogo("Inizio di «${t.nome}»", "", p.lat, p.lon, "〰️"))
                    }
                    Tasto("🗑 Elimina", "Elimina il percorso", Modifier.fillMaxWidth(), Carta2) { togli = t; aperto = null }
                }
            },
            confirmButton = { TextButton({ t.nome = nome.ifBlank { t.nome }; Store.salva(); aperto = null }) { Text("Salva") } },
            dismissButton = { TextButton({ aperto = null }) { Text("Chiudi") } })
    }
    togli?.let { t ->
        AlertDialog(onDismissRequest = { togli = null }, title = { Text("Eliminare «${t.nome}»?") }, text = { Text("Non si può recuperare.") },
            confirmButton = { TextButton({ Store.d.tracce.removeAll { it.id == t.id }; if (Vista.traccia?.id == t.id) Vista.traccia = null; Store.salva(); togli = null }) { Text("Elimina") } },
            dismissButton = { TextButton({ togli = null }) { Text("No") } })
    }
}

/* ---------- strati e impostazioni ---------- */
@Composable
fun Strati() {
    @Suppress("UNUSED_VARIABLE") val v = Store.ver.intValue
    Pannello("⚙️ Mappa e impostazioni") {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {   // scorre: l'ultima riga era tagliata
        Text("Tipo di mappa", color = Grigio, fontSize = 13.sp)
        STRATI.forEachIndexed { i, s ->
            Riga(if (Store.d.strato == i) "🔵" else "⚪", s, if (i == 1) "OpenTopoMap" else if (i == 2) "Esri" else "OpenStreetMap", { Store.d.strato = i; Store.salva(); Vista.pannello = null })
        }
        Spacer(Modifier.height(10.dp))
        Text("Navigazione", color = Grigio, fontSize = 13.sp)
        Riga(if (Store.d.voce) "🔊" else "🔇", "Voce delle indicazioni", if (Store.d.voce) "Accesa" else "Spenta", { Store.d.voce = !Store.d.voce; Store.salva() })
        Riga(when (Store.d.modo) { "bici" -> "🚲"; "auto" -> "🚗"; else -> "🚶" }, "Modo preferito", when (Store.d.modo) { "bici" -> "In bici"; "auto" -> "In auto"; else -> "A piedi" }, {
            Store.d.modo = when (Store.d.modo) { "piedi" -> "bici"; "bici" -> "auto"; else -> "piedi" }; Store.salva()
        })
        Riga("🔈", "Prova la voce", "Senti come ti parlo per strada", { Voce.di("Tra 100 metri, gira a destra in via Roma") })
        Spacer(Modifier.height(10.dp))
        Text("Le zone della mappa già viste restano salvate e si vedono anche senza internet.\nPercorsi: OpenStreetMap (routing.openstreetmap.de). Mappa © OpenStreetMap.", color = Grigio, fontSize = 12.sp)
        }
    }
}

/* ---------- menu laterale ---------- */
@Composable
fun IconaMenu(col: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { repeat(3) { i -> Box(Modifier.width(if (i == 1) 14.dp else 18.dp).height(2.5.dp).clip(RoundedCornerShape(2.dp)).background(col)) } }
}

@Composable
fun VoceMenu(e: String, t: String, s: String, fondo: Color, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onClick() }.semantics { contentDescription = t }.padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(fondo), contentAlignment = Alignment.Center) { Text(e, fontSize = 19.sp) }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(t, color = Testo, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (s.isNotBlank()) Text(s, color = Grigio, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun Menu(chiudi: () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val v = Store.ver.intValue
    val ctx = LocalContext.current
    val n = Segnala.tutte.size
    ModalDrawerSheet(drawerContainerColor = Fondo, drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)) {
        Column(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF1E2A55), Primo)))
            .statusBarsPadding().padding(20.dp)) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Color(0x33FFFFFF)), contentAlignment = Alignment.Center) { Text("🧭", fontSize = 28.sp) }
            Spacer(Modifier.height(10.dp))
            Text("Massi Nav", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(Store.gpsTxt, color = Color.White, fontSize = 13.sp)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(10.dp)) {
            VoceMenu("🔍", "Cerca", "Indirizzi, posti, ricerche recenti", Color(0x333B82F6)) { chiudi(); Vista.pannello = "cerca" }
            VoceMenu("⭐", "Preferiti", "${Store.d.preferiti.size} posti salvati", Color(0x33F59E0B)) { chiudi(); Vista.pannello = "preferiti" }
            VoceMenu("〰️", "Percorsi registrati", "${Store.d.tracce.size} percorsi", Color(0x3322C55E)) { chiudi(); Vista.pannello = "percorsi" }
            VoceMenu("⚠️", "Segnalazioni", if (n == 0) "Nessuna qui intorno" else "$n nelle ultime 2 ore", Color(0x33EF4444)) { chiudi(); Vista.pannello = "segnalazioni" }
            VoceMenu("📷", "Le mie foto", if (Foto.tutte.isEmpty()) "Scatta una foto dove sei" else "${Foto.tutte.size} sulla mappa", Color(0x33DB5209)) { chiudi(); Vista.pannello = "foto" }
            VoceMenu("📻", "Radio", Radio.stazione?.let { (if (Radio.acceso) "In onda: " else "In pausa: ") + it.nome } ?: "Radio italiane in diretta", Color(0x33EC4899)) { chiudi(); Vista.pannello = "radio" }
            VoceMenu("▶️", "YouTube", "Cerca un video e guardalo in NewPipe", Color(0x33EF4444)) { chiudi(); Vista.pannello = "youtube" }
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Carta2)
            VoceMenu("📍", "Salva la mia posizione", "Nei preferiti, con un nome", Color(0x33A855F7)) {
                chiudi(); Store.pos?.let { NuovoPref.punto = Luogo("La mia posizione", "", it.latitude, it.longitude, "⭐") } ?: Ui.toast("Aspetto il GPS…")
            }
            VoceMenu("🅿️", "Ricorda il parcheggio", "Poi ti riporto lì a piedi", Color(0x333B82F6)) { chiudi(); parcheggia() }
            VoceMenu("📏", "Misura una distanza", "Tocca i punti sulla mappa", Color(0x33DB5209)) { chiudi(); Vista.scelto = null; Vista.tocco = null; Vista.misura = emptyList() }
            VoceMenu("📤", "Manda la mia posizione", "WhatsApp, SMS e altre app", Color(0x3314B8A6)) {
                chiudi(); Store.pos?.let { Azioni.condividiPosizione(ctx, it.latitude, it.longitude) } ?: Ui.toast("Aspetto il GPS…")
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Carta2)
            VoceMenu("🗺️", "Tipo di mappa", STRATI[Store.d.strato.coerceIn(0, 3)].substringAfter(" "), Color(0x3364748B)) { chiudi(); Vista.pannello = "strati" }
            VoceMenu("⚙️", "Impostazioni", "Tema, voce, unità, icona di guida", Color(0x3364748B)) { chiudi(); Vista.pannello = "impostazioni" }
        }
    }
}

/* ---------- impostazioni ---------- */
@Composable
fun Gruppo(titolo: String, content: @Composable ColumnScope.() -> Unit) {
    Text(titolo.uppercase(), color = Grigio, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp, top = 14.dp, bottom = 6.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Carta).padding(12.dp), content = content)
}

@Composable
fun Scelte(opz: List<Pair<String, String>>, sel: String, onSel: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Carta2).padding(4.dp)) {
        for ((k, t) in opz) Box(Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).background(if (k == sel) Primo else Color.Transparent)
            .clickable { onSel(k) }.semantics { contentDescription = t }.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
            Text(t, color = if (k == sel) Color.White else Testo, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/* emoji che si muove come sulla mappa (stessa animazione di IoGuida) */
@Composable
fun AnteprimaIcona(ic: IconaGuida, scelta: Boolean, onClick: () -> Unit) {
    val t by produceState(0L) { while (true) { value = android.os.SystemClock.uptimeMillis(); kotlinx.coroutines.delay(40) } }
    val (su, incl, sq) = animaIcona(ic.anim, t)
    Column(Modifier.width(84.dp).clip(RoundedCornerShape(16.dp)).background(if (scelta) Color(0x333B82F6) else Carta2)
        .then(if (scelta) Modifier.border(2.dp, Primo, RoundedCornerShape(16.dp)) else Modifier)
        .clickable { onClick() }.semantics { contentDescription = ic.nome }.padding(vertical = 10.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(ic.e, fontSize = 32.sp, modifier = Modifier.graphicsLayer {
            translationY = -su * 40.dp.toPx(); rotationZ = incl; scaleY = sq; scaleX = if (ic.destra) 1f else -1f   // in anteprima guardano a destra
        })
        Text(ic.nome, color = Testo, fontSize = 11.sp, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 13.sp)
    }
}

@Composable
fun Impostazioni() {
    @Suppress("UNUSED_VARIABLE") val v = Store.ver.intValue
    val d = Store.d
    Pannello("⚙️ Impostazioni") {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Gruppo("Aspetto") {
                Text("Tema", color = Testo, fontSize = 14.sp, modifier = Modifier.padding(bottom = 6.dp))
                Scelte(listOf("auto" to "Automatico", "chiaro" to "Chiaro", "scuro" to "Scuro"), d.tema) { d.tema = it; Store.salva() }
            }
            Gruppo("Guida") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Voce della guida", color = Testo, fontSize = 14.sp)
                        Text("Indicazioni e avvisi delle segnalazioni", color = Grigio, fontSize = 12.sp)
                    }
                    Switch(d.voce, { d.voce = it; Store.salva(); if (!it) Voce.zitto() }, Modifier.semantics { contentDescription = "Voce della guida" })
                }
                Spacer(Modifier.height(8.dp))
                Tasto("🔈 Prova la voce", "Prova la voce", Modifier.fillMaxWidth()) { Voce.di("Tra 100 metri, gira a destra in via Roma") }
                Spacer(Modifier.height(12.dp))
                Text("Modo preferito", color = Testo, fontSize = 14.sp, modifier = Modifier.padding(bottom = 6.dp))
                Scelte(listOf("piedi" to "🚶 A piedi", "bici" to "🚲 Bici", "auto" to "🚗 Auto"), d.modo) { d.modo = it; Store.salva() }
                Spacer(Modifier.height(12.dp))
                Text("Unità", color = Testo, fontSize = 14.sp, modifier = Modifier.padding(bottom = 6.dp))
                Scelte(listOf("km" to "km · km/h", "mi" to "miglia · mph"), d.unita) { d.unita = it; Store.salva() }
            }
            Gruppo("Icona che si muove durante la guida") {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (d.icona == "freccia") Color(0x333B82F6) else Carta2)
                    .clickable { d.icona = "freccia"; Store.salva() }.semantics { contentDescription = "Freccia blu" }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(26.dp).clip(CircleShape).background(Primo)); Spacer(Modifier.width(12.dp))
                    Text("Freccia blu classica", color = Testo, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    if (d.icona == "freccia") Text("✓", color = Primo, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                for ((tit, l) in listOf("Mezzi" to MEZZI, "Animali" to ANIMALI)) {
                    Text(tit, color = Grigio, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (ic in l) AnteprimaIcona(ic, d.icona == ic.k) { d.icona = ic.k; Store.salva(); Ui.toast("${ic.e} ${ic.nome}: la vedrai sulla mappa durante la guida") }
                    }
                }
            }
            Gruppo("Mappa predefinita") {
                Text("Quella che vedi quando apri l'app", color = Grigio, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
                Scelte(listOf("0" to "Stradale", "1" to "Rilievi", "2" to "Satellite", "3" to "Notte"), d.mappaAvvio.toString()) { d.mappaAvvio = it.toInt(); d.strato = it.toInt(); Store.salva() }
            }
            Spacer(Modifier.height(14.dp))
            Text("Le zone della mappa già viste restano salvate e si vedono anche senza internet.\nPercorsi: routing.openstreetmap.de · Posti: Overpass, Nominatim e Photon · Indirizzi: anche il servizio di Android · Meteo: open-meteo.com · Segnalazioni: ntfy.sh (condivise con Scanner) · Mappe © OpenStreetMap, OpenTopoMap, Esri.",
                color = Grigio, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 6.dp))
            Spacer(Modifier.height(20.dp))
        }
    }
}

/* ---------- segnalazioni ---------- */
@Composable
fun SegnalaDialog(act: MainActivity) {
    var conFoto by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = { Vista.segnala = false },
        title = { Text("Cosa c'è qui?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Un tocco e lo vedono subito tutti quelli che usano l'app. Sparisce da solo dopo 1-2 ore.", color = Grigio, fontSize = 13.sp)
                for (r in TIPI_SEGN.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (t in r) Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(Carta2).clickable { Vista.segnala = false; Segnala.manda(t); if (conFoto) act.fotografa(t.k) }
                        .semantics { contentDescription = "Segnala ${t.nome}" }.padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(t.e, fontSize = 34.sp); Text(t.nome, color = Testo, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Carta2).clickable { conFoto = !conFoto }
                    .semantics(mergeDescendants = true) { contentDescription = "Scatta anche la foto" }.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("📷 Scatta anche la foto", color = Testo, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Switch(conFoto, { conFoto = it })
                }
                if (conFoto) Text("Adesso tocca cosa c'è. Gli altri vedono la segnalazione, la foto resta a te e la mandi a chi vuoi.", color = Grigio, fontSize = 13.sp)
            }
        },
        confirmButton = { TextButton({ Vista.segnala = false }) { Text("Annulla") } })
}

@Composable
fun ListaSegnalazioni() {
    val io = Store.pos ?: GeoPoint(Store.d.ultimaLat, Store.d.ultimaLon)
    val perc = Guida.perc ?: Guida.anteprima
    var lungo by remember { mutableStateOf(perc != null) }
    LaunchedEffect(Unit) { Segnala.leggi() }
    Pannello("⚠️ Segnalazioni") {
        if (perc != null) { Scelte(listOf("intorno" to "Intorno a me", "percorso" to "Lungo il percorso"), if (lungo) "percorso" else "intorno") { lungo = it == "percorso" }; Spacer(Modifier.height(8.dp)) }
        val tutte = Segnala.tutte.filter { Segnala.vive(it) }
        val l = if (lungo && perc != null) tutte.filter { Segnala.dalPercorso(it, perc) < 150 } else tutte.filter { metri(io.latitude, io.longitude, it.lat, it.lon) < 30000 }
        Tasto("⚠️ Segnala qualcosa qui", "Segnala qualcosa qui", Modifier.fillMaxWidth(), Rosso) { Vista.segnala = true }
        Spacer(Modifier.height(8.dp))
        if (l.isEmpty()) Text(if (lungo) "Nessuna segnalazione lungo il percorso. 👍" else "Nessuna segnalazione qui intorno nelle ultime 2 ore. 👍", color = Grigio, modifier = Modifier.padding(8.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            items(l.sortedBy { metri(io.latitude, io.longitude, it.lat, it.lon) }) { x ->
                val min = ((System.currentTimeMillis() - x.t) / 60000).coerceAtLeast(0)
                Riga(x.tipo.e, x.tipo.nome, "a ${km(metri(io.latitude, io.longitude, x.lat, x.lon))} · ${if (min < 1) "adesso" else "$min min fa"}", {
                    Vista.pannello = null; Vista.segui = false; Vista.vaiA = GeoPoint(x.lat, x.lon)
                }) { Foto.di(x)?.let { f -> Tasto("📷", "Vedi la foto della segnalazione", col = Carta2) { Foto.aperta = f } } }
            }
        }
    }
}

/* ---------- radio ---------- */
@Composable
fun BarraRadio() {
    val s = Radio.stazione ?: return
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(Carta).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { Vista.pannello = "radio" }.semantics { contentDescription = "Apri le radio" }
            .padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("📻", fontSize = 20.sp); Spacer(Modifier.width(8.dp))
            Column {
                Text(s.nome, color = Testo, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(when { Radio.carica -> "Mi collego…"; Radio.acceso -> "In onda"; else -> "In pausa" }, color = if (Radio.acceso && !Radio.carica) Verde else Grigio, fontSize = 11.sp)
            }
        }
        Tondo("⏮", "Radio precedente", 36) { Radio.prossima(ctx, -1) }
        Spacer(Modifier.width(4.dp))
        Tondo(if (Radio.acceso) "⏸" else "▶", if (Radio.acceso) "Pausa radio" else "Play radio", 44, Primo, Color.White) { if (Radio.acceso) Radio.pausa() else Radio.riprendi(ctx) }
        Spacer(Modifier.width(4.dp))
        Tondo("⏭", "Radio successiva", 36) { Radio.prossima(ctx, 1) }
        Spacer(Modifier.width(4.dp))
        Tondo("✖", "Chiudi la radio", 30, Carta2) { Radio.chiudi() }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
fun RigaRadio(s: Stazione, lista: List<Stazione>) {
    Store.ver.intValue   // se cambiano i dati si ridisegna subito (25/12: restavano le scritte di prima)
    val ctx = LocalContext.current
    val pref = Store.d.radioPref.any { it.id == s.id }
    Riga(if (Radio.stazione?.id == s.id && Radio.acceso) "🔊" else "📻", s.nome, listOf(s.tag, s.luogo).filter { it.isNotBlank() }.joinToString(" · "), { Radio.suona(ctx, s, lista) }) {
        Tasto(if (pref) "⭐" else "☆", if (pref) "Togli ${s.nome} dalle preferite" else "Aggiungi ${s.nome} alle preferite", col = Carta2) {
            if (pref) Store.d.radioPref.removeAll { it.id == s.id } else Store.d.radioPref.add(s)
            Store.salva()
        }
    }
}

@Composable
fun RadioPannello() {
    @Suppress("UNUSED_VARIABLE") val v = Store.ver.intValue
    var q by remember { mutableStateOf("") }
    var cercato by remember { mutableStateOf("") }
    var trovate by remember { mutableStateOf<List<Stazione>?>(null) }
    var carico by remember { mutableStateOf(false) }
    var errore by remember { mutableStateOf(false) }
    val sc = rememberCoroutineScope()
    fun cerca() {
        carico = true; errore = false; val t = q.trim()
        sc.launch { val r = Radio.cerca(t); carico = false; cercato = t; if (r == null) errore = true else trovate = r }
    }
    LaunchedEffect(Unit) { cerca() }
    Pannello("📻 Radio") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(q, { q = it }, Modifier.weight(1f).semantics { contentDescription = "Nome della radio" },
                placeholder = { Text("Nome della radio…") }, singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { cerca() }))
            Spacer(Modifier.width(8.dp))
            Tasto("Cerca", "Cerca la radio", col = Primo) { cerca() }
        }
        if (Radio.stazione != null) { Spacer(Modifier.height(10.dp)); BarraRadio() }
        if (carico) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 6.dp), color = Primo)
        if (errore) Text("Il servizio delle radio non risponde, riprova tra poco", color = Grigio, modifier = Modifier.padding(8.dp))
        val pref = Store.d.radioPref.toList()
        val l = trovate
        LazyColumn(Modifier.fillMaxSize()) {
            if (pref.isNotEmpty() && cercato.isEmpty()) {
                item { Text("⭐ Preferite", color = Grigio, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)) }
                items(pref) { s -> RigaRadio(s, pref) }
            }
            if (l != null) {
                item { Text(if (cercato.isEmpty()) "Le radio italiane più ascoltate" else "Radio con «$cercato»", color = Grigio, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)) }
                if (l.isEmpty()) item { Text("Nessuna radio italiana con questo nome", color = Grigio, modifier = Modifier.padding(8.dp)) }
                items(l) { s -> RigaRadio(s, l) }
            }
        }
    }
}

/* ---------- YouTube (in NewPipe, finestrella sopra la mappa) ---------- */
@Composable
fun YouTubePannello() {
    val ctx = LocalContext.current
    var q by remember { mutableStateOf("") }
    var trovati by remember { mutableStateOf<List<Video>?>(null) }
    var carico by remember { mutableStateOf(false) }
    var errore by remember { mutableStateOf(false) }
    var manca by remember { mutableStateOf(!YouTube.installato(ctx)) }
    val fr = remember { FocusRequester() }
    val sc = rememberCoroutineScope()
    fun cerca() {
        val t = q.trim(); if (t.isEmpty()) return
        carico = true; errore = false
        sc.launch { val r = YouTube.cerca(t); carico = false; if (r == null) errore = true else trovati = r }
    }
    LaunchedEffect(Unit) { try { fr.requestFocus() } catch (_: Exception) {} }
    Pannello("▶️ YouTube") {
        if (manca) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Carta).padding(14.dp)) {
                Text("Per guardare i video nella finestrella sopra la mappa serve NewPipe (gratis, senza pubblicità).", color = Testo, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                Text(YouTube.FDROID, color = Primo, fontSize = 13.sp, modifier = Modifier.clickable { YouTube.scarica(ctx) }.semantics { contentDescription = "Link di NewPipe su F-Droid" })
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tasto("📥 Scarica da F-Droid", "Scarica NewPipe da F-Droid", Modifier.weight(1f), Primo) { YouTube.scarica(ctx) }
                    Tasto("🔄", "Ho installato NewPipe", col = Carta2) { manca = !YouTube.installato(ctx); if (manca) Ui.toast("NewPipe non è ancora installato") }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(q, { q = it }, Modifier.weight(1f).focusRequester(fr).semantics { contentDescription = "Cosa vuoi guardare" },
                placeholder = { Text("Cerca un video…") }, singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { cerca() }))
            Spacer(Modifier.width(8.dp))
            Tasto("Cerca", "Cerca il video", col = Primo) { cerca() }
        }
        if (!manca) Text("La prima volta NewPipe chiede come aprire il video: scegli «Popup» e poi «Sempre».", color = Grigio, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        if (carico) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 6.dp), color = Primo)
        if (errore) Text("YouTube non risponde, riprova tra poco", color = Grigio, modifier = Modifier.padding(8.dp))
        val l = trovati
        LazyColumn(Modifier.fillMaxSize()) {
            if (l != null && l.isEmpty()) item { Text("Nessun video trovato", color = Grigio, modifier = Modifier.padding(8.dp)) }
            if (l != null) items(l) { v ->
                Riga("▶️", v.titolo, listOf(v.canale, v.durata).filter { it.isNotBlank() }.joinToString(" · "), {
                    if (YouTube.apri(ctx, v)) { Vista.pannello = null } else { manca = true; Ui.toast("Serve NewPipe: scaricalo da F-Droid") }
                })
            }
        }
    }
}
