package com.massi.differenziata

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.view.MotionEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

val CENTRO = GeoPoint(45.0128, 9.1253)

private val SATELLITE = object : OnlineTileSourceBase("EsriSat", 1, 19, 256, ".jpg",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/")) {
    override fun getTileURLString(i: Long) = baseUrl + MapTileIndex.getZoom(i) + "/" + MapTileIndex.getY(i) + "/" + MapTileIndex.getX(i)
}

/* segnaposto tondo con emoji dentro */
class Pin(private val e: String, private val px: Int, fondo: Int, bordo: Int) : Drawable() {
    private val pf = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fondo }
    private val pb = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bordo; style = Paint.Style.STROKE; strokeWidth = px / 10f }
    private val ps = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000; }
    private val pt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = px * 0.5f; textAlign = Paint.Align.CENTER }
    override fun draw(c: Canvas) {
        // disegna DENTRO i bordi dati dalla mappa (prima finiva sempre nell'angolo in alto a sinistra)
        val b = bounds; val r = px / 2f
        val x = if (b.width() > 0) b.exactCenterX() else r; val y = if (b.height() > 0) b.exactCenterY() else r
        c.drawCircle(x, y + px / 20f, r - pb.strokeWidth / 2, ps)
        c.drawCircle(x, y, r - pb.strokeWidth, pf)
        c.drawCircle(x, y, r - pb.strokeWidth, pb)
        c.drawText(e, x, y - (pt.descent() + pt.ascent()) / 2, pt)
    }
    override fun getIntrinsicWidth() = px
    override fun getIntrinsicHeight() = px
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: android.graphics.ColorFilter?) {}
    @Deprecated("richiesto da Drawable") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

fun pin(mv: MapView, lat: Double, lon: Double, e: String, fondo: Long, dp: Int = 34, bordo: Long = 0xFFFFFFFF, onClick: (() -> Unit)?): Marker =
    Marker(mv).apply {
        position = GeoPoint(lat, lon)
        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        icon = Pin(e, (dp * mv.resources.displayMetrics.density).toInt(), fondo.toInt(), bordo.toInt())
        setInfoWindow(null)
        setOnMarkerClickListener { _, _ -> onClick?.invoke(); onClick != null }
    }

fun linea(mv: MapView, pts: List<GeoPoint>, col: Long, w: Float): Polyline = Polyline(mv).apply {
    setPoints(pts); outlinePaint.color = col.toInt(); outlinePaint.strokeWidth = w * mv.resources.displayMetrics.density
    outlinePaint.strokeCap = Paint.Cap.ROUND; setInfoWindow(null); setOnClickListener { _, _, _ -> false }
}

fun inquadra(mv: MapView, pts: List<GeoPoint>) {
    if (pts.isEmpty()) return
    val fai = {
        if (pts.size == 1) { mv.controller.setZoom(17.0); mv.controller.setCenter(pts[0]) }
        else {
            // mappa schiacciata (tastiera aperta) o punti tutti uguali: osmdroid cerca lo zoom all'infinito e l'app si congela (25/12)
            val q = BoundingBox.fromGeoPoints(pts); val lato = minOf(mv.width, mv.height)
            if (lato < 120 || (q.latitudeSpan < 0.00002 && q.longitudeSpanWithDateLine < 0.00002)) { mv.controller.setZoom(16.0); mv.controller.setCenter(q.centerWithDateLine) }
            else try { mv.zoomToBoundingBox(q.increaseByScale(1.2f), false, minOf(60, lato / 4)) } catch (_: Exception) {}
        }
        if (mv.zoomLevelDouble > 18) mv.controller.setZoom(18.0)
    }
    if (mv.width > 0 && mv.height > 0) fai() else mv.addOnFirstLayoutListener { _, _, _, _, _ -> fai() }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
fun OsmMap(mod: Modifier, centro: GeoPoint = CENTRO, zoom: Double = 14.0, onReady: (MapView) -> Unit = {}, onTap: (GeoPoint) -> Unit = {}, onLong: (GeoPoint) -> Unit = {}, onDrag: () -> Unit = {}, update: (MapView) -> Unit) {
    val tap = rememberUpdatedState(onTap); val lungo = rememberUpdatedState(onLong); val drag = rememberUpdatedState(onDrag)
    AndroidView(
        modifier = mod,
        factory = { ctx ->
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                isTilesScaledToDpi = true
                controller.setZoom(zoom); controller.setCenter(centro)
                overlays.add(MapEventsOverlay(object : MapEventsReceiver {
                    override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean { if (p != null) tap.value(p); return true }
                    override fun longPressHelper(p: GeoPoint?): Boolean { if (p != null) lungo.value(p); return p != null }
                }))
                setOnTouchListener { v, e ->
                    if (e.action == MotionEvent.ACTION_DOWN) v.parent?.requestDisallowInterceptTouchEvent(true)
                    if (e.action == MotionEvent.ACTION_MOVE) drag.value()
                    false
                }
                onReady(this)
            }
        },
        update = { mv -> mv.overlays.removeAll { it !is MapEventsOverlay }; update(mv); mv.invalidate() },
        onRelease = { it.onDetach() },
    )
}

/* ================= schermata Mappa (stile OsmAnd) ================= */
object Mappa {
    var satellite by mutableStateOf(false)
    var cassonetti by mutableStateOf(false)
    var bins by mutableStateOf<List<Luogo>>(emptyList())
    var risultati by mutableStateOf<List<Luogo>>(emptyList())
    var tipoAttivo by mutableStateOf<Tipo?>(null)
    var scelto by mutableStateOf<Luogo?>(null)
    var tocco by mutableStateOf<GeoPoint?>(null)
    var segui by mutableStateOf(true)
    var cerca by mutableStateOf(false)
    var io by mutableStateOf<GeoPoint?>(null)
    var mvRef: MapView? = null
}

@Composable
fun MappaTab(act: MainActivity) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var mv by remember { mutableStateOf<MapView?>(null) }
    Store.ver.intValue
    val cur = Store.d.cur
    val items = Store.items

    // centra dove richiesto da altre schede
    LaunchedEffect(mv, Store.vaiA) { val m = mv ?: return@LaunchedEffect; Store.vaiA?.let { m.controller.setZoom(it.getOrElse(2) { 17.0 }); m.controller.animateTo(GeoPoint(it[0], it[1])); Store.vaiA = null } }
    LaunchedEffect(mv, Store.mostraGiro) { val m = mv ?: return@LaunchedEffect; Store.mostraGiro?.let { inquadra(m, it.pt.map { p -> GeoPoint(p[0], p[1]) }) } }
    LaunchedEffect(mv, Mappa.risultati) { val m = mv ?: return@LaunchedEffect; if (Mappa.risultati.size > 1) inquadra(m, Mappa.risultati.take(40).map { GeoPoint(it.lat, it.lon) }) }
    // punto blu sempre visibile: all'apertura centra su di me, poi lo aggiorna da solo
    DisposableEffect(mv) {
        val m = mv
        var primo = Mappa.io == null
        if (m != null) {
            act.dovesono { la, lo -> val p = GeoPoint(la, lo); Mappa.io = p; if (primo && Store.vaiA == null && Store.mostraGiro == null) { primo = false; m.controller.setZoom(17.0); m.controller.animateTo(p) } }
            act.seguiPosizione { la, lo -> Mappa.io = GeoPoint(la, lo) }
        }
        onDispose { act.fermaPosizione() }
    }
    // durante il giro la mappa segue la posizione
    LaunchedEffect(mv, cur?.pt?.size, Mappa.segui) {
        val m = mv ?: return@LaunchedEffect
        val p = cur?.pt?.lastOrNull() ?: return@LaunchedEffect
        if (Mappa.segui) { if (m.zoomLevelDouble < 16) m.controller.setZoom(17.0); m.controller.animateTo(GeoPoint(p[0], p[1])) }
    }
    LaunchedEffect(Mappa.cassonetti) {
        if (!Mappa.cassonetti) Mappa.bins = emptyList()   // riaccendendolo cerca dove sta la mappa adesso
        if (Mappa.cassonetti && Mappa.bins.isEmpty()) {
            Ui.toast("Carico i cassonetti… (può volerci mezzo minuto)")
            val c = mv?.mapCenter ?: CENTRO
            val l = Rete.cassonetti(c.latitude, c.longitude)
            if (l == null) { Ui.toast("Cassonetti non disponibili ora"); Mappa.cassonetti = false }
            else { Mappa.bins = l; Ui.toast("${l.size} cassonetti sulla mappa. Ne manca uno? Toccalo sulla mappa") }
        }
    }

    Box(Modifier.fillMaxSize()) {
        OsmMap(
            Modifier.fillMaxSize(),
            onReady = { mv = it; Mappa.mvRef = it },
            onTap = { p -> Mappa.scelto = null; Mappa.tocco = p },
            onLong = { p -> Mappa.tocco = p },
            onDrag = { if (cur != null) Mappa.segui = false },
        ) { m ->
            m.setTileSource(if (Mappa.satellite) SATELLITE else TileSourceFactory.MAPNIK)
            // giro mostrato dall'elenco
            Store.mostraGiro?.let { g ->
                val pts = g.pt.map { GeoPoint(it[0], it[1]) }
                if (pts.size > 1) {
                    m.overlays.add(linea(m, pts, 0xAA1E3A8A, 9f)); m.overlays.add(linea(m, pts, 0xFF60A5FA, 5f))
                    m.overlays.add(pin(m, pts.first().latitude, pts.first().longitude, "🏁", 0xFF16A34A, 30, onClick = null))
                    m.overlays.add(pin(m, pts.last().latitude, pts.last().longitude, "🔴", 0xFFFFFFFF, 26, onClick = null))
                }
            }
            // giro in corso
            cur?.let { g ->
                val pts = g.pt.map { GeoPoint(it[0], it[1]) }
                if (pts.size > 1) { m.overlays.add(linea(m, pts, 0x88000000, 9f)); m.overlays.add(linea(m, pts, 0xFFEF4444, 5.5f)) }
                pts.lastOrNull()?.let { m.overlays.add(pin(m, it.latitude, it.longitude, "🚶", 0xFFFFFFFF, 34, 0xFFEF4444, null)) }
            }
            if (Mappa.cassonetti) Mappa.bins.forEach { b -> m.overlays.add(pin(m, b.lat, b.lon, b.e, 0xFFECFDF5, 26, 0xFF10B981) { Mappa.scelto = b }) }
            if (Mappa.cassonetti || Mappa.tipoAttivo == TIPI[0]) items.filter { it.categoria == "cassonetto" && it.lat != null }.forEach { s ->
                m.overlays.add(pin(m, s.lat!!, s.lng!!, "🟩", 0xFFECFDF5, 26, 0xFF10B981) { Store.aperta = s.id })
            }
            Store.d.preferiti.forEach { p -> m.overlays.add(pin(m, p.lat, p.lon, p.e, 0xFFFFFBEB, 30, 0xFFF59E0B) { Mappa.scelto = Luogo(p.nome, "⭐ Tuo segnalibro", p.lat, p.lon, p.e) }) }
            Mappa.risultati.forEach { r -> m.overlays.add(pin(m, r.lat, r.lon, r.e, 0xFFEFF6FF, 32, 0xFF3B82F6) { Mappa.scelto = r }) }
            items.filter { it.lat != null && it.lng != null && it.categoria != "cassonetto" }.forEach { s ->
                m.overlays.add(pin(m, s.lat!!, s.lng!!, s.cat().e, statoCol(s.stato), 34, onClick = { Store.aperta = s.id }))
            }
            Mappa.io?.let { m.overlays.add(pin(m, it.latitude, it.longitude, "", 0xFF2563EB, 24, 0xFFFFFFFF, onClick = null)) }
            Mappa.scelto?.let { m.overlays.add(pin(m, it.lat, it.lon, it.e, 0xFFFFFFFF, 44, 0xFF3B82F6, null)) }
        }

        // ---- barra di ricerca in alto
        Column(Modifier.fillMaxWidth().padding(12.dp).statusBarsPadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(modifier = Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(28.dp)).semantics { contentDescription = "Cerca" },
                shape = RoundedCornerShape(28.dp), color = cs.surfaceContainer, onClick = { Mappa.cerca = true }) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("🔎", fontSize = 19.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(Mappa.tipoAttivo?.let { "${it.e} ${it.t} vicino" } ?: "Cerca vie, negozi, cose online…", Modifier.weight(1f),
                        color = if (Mappa.tipoAttivo != null) cs.onSurface else cs.onSurfaceVariant, fontSize = 16.sp, maxLines = 1)
                    if (Mappa.tipoAttivo != null || Mappa.risultati.isNotEmpty())
                        Text("✕", Modifier.clickable { Mappa.risultati = emptyList(); Mappa.tipoAttivo = null; Mappa.scelto = null }.padding(4.dp)
                            .semantics { contentDescription = "Togli risultati" }, fontSize = 18.sp, color = cs.onSurfaceVariant)
                    else Text("♻️", fontSize = 19.sp)
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val prob = items.filter { !it.bidone() }; val tot = prob.size; val ok = prob.count { it.risolta() }
                Pillola("📋 $tot segnalazioni") { Ui.tab = 1 }
                Pillola("🔥 ${tot - ok} da risolvere") { Ui.tab = 1 }
                TIPI.take(6).forEach { t -> Pillola("${t.e} ${t.t}", Mappa.tipoAttivo == t) { cercaTipo(t, mv) } }
            }
            if (Store.offline) Surface(shape = RoundedCornerShape(10.dp), color = cs.tertiary) {
                Text("Senza internet: vedi l'ultimo archivio salvato", Modifier.padding(8.dp), color = Color.Black, fontSize = 13.sp)
            }
        }

        // ---- tasti tondi a destra
        Column(Modifier.align(Alignment.CenterEnd).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TastoTondo(if (Mappa.satellite) "🗺️" else "🛰️", "Satellite", Mappa.satellite) { Mappa.satellite = !Mappa.satellite }
            TastoTondo("♻️", "Cassonetti", Mappa.cassonetti) { Mappa.cassonetti = !Mappa.cassonetti }
            TastoTondo("➕", "Ingrandisci") { mv?.controller?.zoomIn() }
            TastoTondo("➖", "Rimpicciolisci") { mv?.controller?.zoomOut() }
            TastoTondo("📍", "Dove sono", cur != null && Mappa.segui) {
                Mappa.segui = true
                act.dovesono { la, lo -> val p = GeoPoint(la, lo); Mappa.io = p; mv?.controller?.setZoom(17.0); mv?.controller?.animateTo(p) }
            }
        }

        // ---- pannello in basso: luogo scelto oppure registrazione
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Mappa.scelto?.let { SchedaLuogo(it, act) }
            if (Store.mostraGiro != null && cur == null) Surface(shape = RoundedCornerShape(16.dp), color = cs.surfaceContainer, modifier = Modifier.shadow(6.dp, RoundedCornerShape(16.dp))) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val g = Store.mostraGiro!!
                    Text("🛣️ ${g.nome} · ${kmTxt(g.km)} km", Modifier.weight(1f), color = cs.onSurface, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton({ Store.mostraGiro = null }) { Text("Chiudi") }
                }
            }
            PannelloGiro(act)
        }
    }

    Mappa.tocco?.let { p -> ToccoDialog(p, act) { Mappa.tocco = null } }
    if (Mappa.cerca) CercaSchermo(act) { Mappa.cerca = false }
}

private fun cercaTipo(t: Tipo, mv: MapView?) {
    if (Mappa.tipoAttivo == t) { Mappa.tipoAttivo = null; Mappa.risultati = emptyList(); return }
    Mappa.tipoAttivo = t; Mappa.scelto = null
    val c = (mv ?: Mappa.mvRef)?.mapCenter ?: CENTRO
    Ui.scope?.launch {
        Ui.toast("Cerco ${t.t.lowercase()}…")
        var l = Rete.luoghi(t, c.latitude, c.longitude)
        if (l.isNullOrEmpty()) {
            // riserva: se il server delle mappe non risponde, cerco per nome intorno alla mappa
            val parola = mapOf("Cassonetti" to "isola ecologica", "Centri raccolta" to "centro di raccolta", "Farmacie" to "farmacia", "Supermercati" to "supermercato",
                "Bar" to "bar", "Ristoranti" to "ristorante", "Benzinai" to "distributore", "Bagni" to "bagni pubblici", "Bancomat" to "bancomat",
                "Stazioni" to "stazione", "Ospedali" to "ospedale", "Parcheggi" to "parcheggio")[t.t] ?: t.t
            val qui = doubleArrayOf(c.latitude, c.longitude)
            val r = Rete.cercaLuoghi(parola, c.latitude, c.longitude).filter { dist(qui, doubleArrayOf(it.lat, it.lon)) < 8 }.map { it.copy(e = t.e) }
            if (r.isNotEmpty()) l = r
        }
        when {
            l == null -> { Ui.toast("Ricerca non riuscita, riprova"); Mappa.tipoAttivo = null }
            l.isEmpty() -> { Ui.toast("Nessun risultato qui vicino: sposta la mappa e riprova"); Mappa.tipoAttivo = null }
            else -> { Mappa.risultati = l; Ui.toast("${l.size} ${t.t.lowercase()} trovati") }
        }
    }
}

@Composable
fun PannelloGiro(act: MainActivity) {
    Store.ver.intValue   // se cambiano i dati si ridisegna subito (25/12: restavano le scritte di prima)
    val cs = MaterialTheme.colorScheme
    val g = Store.d.cur
    var ora by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(g != null) { while (g != null) { ora = System.currentTimeMillis(); delay(1000) } }
    if (g == null) {
        Surface(Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(18.dp)), shape = RoundedCornerShape(18.dp), color = cs.surfaceContainer) {
            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text("🛣️ Registra il percorso", color = cs.onSurface, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    Text("${Store.d.giri.size} giri salvati", color = cs.onSurfaceVariant, fontSize = 13.sp)
                }
                Bottone("⏺ Registra", col = RossoGiro) { act.iniziaGiro("") }
            }
        }
    } else {
        Surface(Modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(18.dp)), shape = RoundedCornerShape(18.dp), color = cs.surfaceContainer, border = BorderStroke(2.dp, RossoGiro)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("● REC", color = RossoGiro, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.width(8.dp))
                    Text(Store.gpsTxt, Modifier.weight(1f), color = cs.onSurfaceVariant, fontSize = 13.sp, maxLines = 1)
                    if (!Mappa.segui) TextButton({ Mappa.segui = true }) { Text("🎯 Seguimi") }
                }
                Row(Modifier.fillMaxWidth()) {
                    listOf(kmTxt(g.km) to "km", durTxt(ora - g.inizio) to "tempo", "${g.pt.size}" to "punti GPS").forEach { (v, l) ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(v, color = cs.onSurface, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
                            Text(l, color = cs.onSurfaceVariant, fontSize = 12.sp)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bottone("➕ Segnala qui", Modifier.weight(1f), sec = true) {
                        val p = g.pt.lastOrNull() ?: Store.ultimaPos
                        if (p != null) Bozza.punto(p[0], p[1]) else Ui.toast("Aspetto il GPS…")
                        Ui.tab = 2
                    }
                    Bottone("■ Ferma e salva", Modifier.weight(1f), col = RossoGiro) { act.fermaGiro() }
                }
            }
        }
    }
}

@Composable
fun SchedaLuogo(l: Luogo, act: MainActivity) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val mia = Mappa.io ?: Store.ultimaPos?.let { GeoPoint(it[0], it[1]) }
    Surface(Modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(18.dp)), shape = RoundedCornerShape(18.dp), color = cs.surfaceContainer) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(l.e, fontSize = 30.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(l.nome, color = cs.onSurface, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                    if (l.dett.isNotBlank()) Text(l.dett, color = cs.onSurfaceVariant, fontSize = 13.sp)
                    mia?.let { Text("📏 " + String.format(java.util.Locale.ITALIAN, "%.1f km da te", dist(doubleArrayOf(it.latitude, it.longitude), doubleArrayOf(l.lat, l.lon))), color = cs.onSurfaceVariant, fontSize = 13.sp) }
                }
                Text("✕", Modifier.clickable { Mappa.scelto = null }.padding(6.dp).semantics { contentDescription = "Chiudi" }, color = cs.onSurfaceVariant, fontSize = 18.sp)
            }
            l.orari?.let { Text("🕒 $it", color = cs.onSurface, fontSize = 14.sp) }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Bottone("🧭 Naviga") { Azioni.naviga(ctx, l.lat, l.lon, l.nome) }
                l.tel?.let { t -> Bottone("📞 Chiama", sec = true) { Azioni.chiama(ctx, t) } }
                l.sito?.let { s -> Bottone("🌐 Sito", sec = true) { Azioni.apri(ctx, s) } }
                Bottone("➕ Segnala qui", sec = true) { Bozza.punto(l.lat, l.lon, if (l.dett.isNotBlank() && l.e != "♻️") l.dett else null); Ui.tab = 2 }
                Bottone("Maps", sec = true) { Azioni.apri(ctx, "https://www.google.com/maps/search/?api=1&query=${l.lat},${l.lon}") }
                Bottone("📤", sec = true) { Azioni.condividi(ctx, "${l.e} ${l.nome}\n${l.dett}\nhttps://maps.google.com/?q=${l.lat},${l.lon}") }
            }
        }
    }
}

/* tocco sulla mappa: nome della via e cosa fare lì */
@Composable
fun ToccoDialog(p: GeoPoint, act: MainActivity, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var via by remember { mutableStateOf<String?>(null) }
    var cercato by remember { mutableStateOf(false) }
    var salva by remember { mutableStateOf(false) }
    var bidone by remember { mutableStateOf(false) }
    LaunchedEffect(p) { via = Rete.via(p.latitude, p.longitude); cercato = true }
    if (bidone) { NuovoCassonetto(p, via ?: "") { bidone = false; onClose() }; return }
    if (salva) { NuovoPreferito(p, via ?: "") { salva = false; onClose() }; return }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (!cercato) "📍 Cerco la via…" else "📍 " + (via ?: "Punto sulla mappa"), color = cs.onSurface, fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Bottone("➕ Segnala un problema qui", Modifier.fillMaxWidth()) { Bozza.punto(p.latitude, p.longitude, via); onClose(); Ui.tab = 2 }
                Bottone("🟩 Qui c'è un cassonetto", Modifier.fillMaxWidth(), sec = true) { bidone = true }
                Bottone("⭐ Salva come segnalibro", Modifier.fillMaxWidth(), sec = true) { salva = true }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bottone("🧭 Naviga", Modifier.weight(1f), sec = true) { Azioni.naviga(ctx, p.latitude, p.longitude, via ?: "") }
                    Bottone("👀 Street View", Modifier.weight(1f), sec = true) { Azioni.apri(ctx, "https://www.google.com/maps/@?api=1&map_action=pano&viewpoint=${p.latitude},${p.longitude}") }
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text("Chiudi") } },
    )
}

/* un cassonetto con due tocchi: che cosa ci si butta, e via sulla mappa di tutti */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NuovoCassonetto(p: GeoPoint, via: String, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var tipi by remember { mutableStateOf<List<String>>(emptyList()) }
    var invio by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("🟩 Che cassonetto è?", color = cs.onSurface) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (via.isNotBlank()) Testo("📍 $via", bold = true)
                Testo("Tocca quello che ci si butta, anche più di uno.", muto = true, size = 14)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Umido", "Vetro e lattine", "Carta", "Plastica", "Secco", "Verde", "Vestiti", "Pile", "Farmaci", "Olio").forEach { t -> Pillola(t, t in tipi) { tipi = if (t in tipi) tipi - t else tipi + t } }
                }
            }
        },
        confirmButton = {
            TextButton({
                if (tipi.isEmpty()) { Ui.toast("Tocca almeno un tipo"); return@TextButton }
                invio = true
                Ui.scope?.launch {
                    val (s, err) = Rete.azione(com.google.gson.JsonObject().apply {
                        addProperty("action", "add"); addProperty("categoria", "cassonetto"); addProperty("titolo", "Cassonetto: " + tipi.joinToString(", ").lowercase())
                        addProperty("testo", tipi.joinToString(", ")); addProperty("luogo", via); addProperty("nome", Store.d.nome); addProperty("lat", p.latitude); addProperty("lng", p.longitude)
                    })
                    invio = false
                    if (s != null) { Store.aggiorna(s); Mappa.cassonetti = true; Ui.toast("🟩 Cassonetto segnato, grazie"); onClose() } else Ui.toast(err ?: "Invio non riuscito")
                }
            }, enabled = !invio) { Text(if (invio) "…" else "Segna", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClose) { Text("Annulla") } },
    )
}

private val ICONE_PREF = listOf("📍", "🏠", "🏢", "♻️", "🗑️", "🚛", "⚠️", "🅿️", "☕", "🛒", "💊", "⭐")

@Composable
fun NuovoPreferito(p: GeoPoint, nome0: String, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var nome by remember { mutableStateOf(nome0) }
    var e by remember { mutableStateOf("📍") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("⭐ Nuovo segnalibro", color = cs.onSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Campo("Nome", nome, "es. Cassonetti piazza") { nome = it.take(60) }
                ICONE_PREF.chunked(6).forEach { r ->
                    Row(Modifier.fillMaxWidth()) {
                        r.forEach { x ->
                            Box(Modifier.weight(1f).aspectRatio(1f).padding(3.dp).background(if (x == e) cs.primary.copy(alpha = .35f) else cs.surfaceContainerHigh, RoundedCornerShape(10.dp))
                                .clickable { e = x }, contentAlignment = Alignment.Center) { Text(x, fontSize = 22.sp) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton({
            Store.d.preferiti.add(Preferito(nome = nome.trim().ifBlank { "Segnalibro" }, e = e, lat = p.latitude, lon = p.longitude)); Store.salva()
            Ui.toast("⭐ Segnalibro salvato"); onClose()
        }) { Text("Salva", fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClose) { Text("Annulla") } },
    )
}

/* ================= ricerca a tutto schermo ================= */
@Composable
fun CercaSchermo(act: MainActivity, onClose: () -> Unit) {
    Store.ver.intValue   // se cambiano i dati si ridisegna subito (25/12: restavano le scritte di prima)
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val fm = LocalFocusManager.current
    val fr = remember { FocusRequester() }
    var q by remember { mutableStateOf("") }
    var luoghi by remember { mutableStateOf<List<Luogo>>(emptyList()) }
    var web by remember { mutableStateOf<Pair<List<Risultato>, List<Risultato>>?>(null) }
    var attesa by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { delay(150); try { fr.requestFocus() } catch (_: Exception) {} }
    LaunchedEffect(q) {
        web = null
        if (q.trim().length < 3) { luoghi = emptyList(); return@LaunchedEffect }
        delay(450)
        val c = Mappa.mvRef?.mapCenter ?: Mappa.io ?: CENTRO
        luoghi = Rete.cercaLuoghi(q.trim(), c.latitude, c.longitude)
    }
    fun online() {
        val t = q.trim(); if (t.isBlank()) return
        fm.clearFocus()
        Store.d.cercate.remove(t); Store.d.cercate.add(0, t); while (Store.d.cercate.size > 8) Store.d.cercate.removeAt(8); Store.salva()
        attesa = "🌐 Cerco su internet…"
        scope.launch { val r = Rete.cercaOnline(t); attesa = ""; if (r == null) Ui.toast("Ricerca online non riuscita, riprova") else web = r }
    }
    fun scegli(l: Luogo) { Mappa.risultati = listOf(l); Mappa.scelto = l; Mappa.tipoAttivo = null; Store.vaiA = doubleArrayOf(l.lat, l.lon, 17.0); onClose() }

    androidx.compose.ui.window.Dialog(onClose, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = cs.background) {
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("←", Modifier.clickable(onClick = onClose).padding(8.dp).semantics { contentDescription = "Indietro" }, fontSize = 24.sp, color = cs.onSurface)
                    OutlinedTextField(q, { q = it }, Modifier.weight(1f).focusRequester(fr), placeholder = { Text("Via, negozio, frazione, domanda…") },
                        singleLine = true, shape = RoundedCornerShape(24.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = {
                            val tp = tipoDaParola(q)
                            if (tp != null) { onClose(); Mappa.tipoAttivo = null; cercaTipo(tp, null) } else if (luoghi.isNotEmpty()) scegli(luoghi[0]) else online()
                        }),
                        trailingIcon = { if (q.isNotEmpty()) Text("✕", Modifier.clickable { q = "" }.padding(8.dp), color = cs.onSurfaceVariant) })
                }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (q.isBlank()) {
                        item { Testo("Cerca vicino a te", bold = true, muto = true) }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                TIPI.chunked(3).forEach { r ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        r.forEach { t ->
                                            Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp), color = cs.surfaceContainer, border = BorderStroke(1.dp, cs.outline),
                                                onClick = { onClose(); Mappa.tipoAttivo = null; cercaTipo(t, null) }) {
                                                Column(Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text(t.e, fontSize = 26.sp); Text(t.t, color = cs.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (Store.d.preferiti.isNotEmpty()) {
                            item { Testo("⭐ I tuoi segnalibri", bold = true, muto = true) }
                            items(Store.d.preferiti.toList(), key = { "p" + it.id }) { p ->
                                Riga(p.e, p.nome, "Tieni premuto per eliminare", onLong = { Ui.chiedi("Eliminare «${p.nome}»?") { Store.d.preferiti.removeAll { it.id == p.id }; Store.salva() } }) {
                                    scegli(Luogo(p.nome, "⭐ Tuo segnalibro", p.lat, p.lon, p.e))
                                }
                            }
                        }
                        if (Store.d.cercate.isNotEmpty()) {
                            item { Testo("🕘 Cercate di recente", bold = true, muto = true) }
                            items(Store.d.cercate.toList(), key = { "c$it" }) { c -> Riga("🕘", c, "") { q = c } }
                        }
                    } else {
                        tipoDaParola(q)?.let { tp ->
                            item {
                                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = cs.primaryContainer, onClick = { onClose(); Mappa.tipoAttivo = null; cercaTipo(tp, null) }) {
                                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(tp.e, fontSize = 22.sp); Spacer(Modifier.width(10.dp))
                                        Text("${tp.t} qui vicino, sulla mappa", color = cs.onPrimaryContainer, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    }
                                }
                            }
                        }
                        item {
                            Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = cs.surfaceContainer, onClick = { online() }) {
                                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("🌐", fontSize = 22.sp); Spacer(Modifier.width(10.dp))
                                    Text("Cerca su internet: «${q.trim()}»", color = cs.onSurface, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                }
                            }
                        }
                        if (attesa.isNotBlank()) item { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp); Spacer(Modifier.width(10.dp)); Testo(attesa, muto = true) } }
                        web?.let { (w, n) ->
                            if (n.isNotEmpty()) { item { Testo("📰 Notizie", bold = true, muto = true) }; items(n) { r -> Riga("📰", r.t, r.s) { Azioni.apri(ctx, r.u) } } }
                            if (w.isNotEmpty()) { item { Testo("🌐 Dal web", bold = true, muto = true) }; items(w) { r -> Riga("🌐", r.t, r.s) { Azioni.apri(ctx, r.u) } } }
                            if (w.isEmpty() && n.isEmpty()) item { Testo("Niente trovato su internet.", muto = true) }
                        }
                        if (luoghi.isNotEmpty()) {
                            item { Testo("📍 Sulla mappa", bold = true, muto = true) }
                            items(luoghi) { l -> Riga(l.e, l.nome, l.dett) { scegli(l) } }
                        }
                        val trovate = Store.items.filter { s -> listOf(s.titolo, s.testo, s.luogo).any { (it ?: "").contains(q.trim(), true) } }.take(5)
                        if (trovate.isNotEmpty()) {
                            item { Testo("📋 Nelle segnalazioni", bold = true, muto = true) }
                            items(trovate, key = { "s" + it.id }) { s -> Riga(s.cat().e, s.tit(), s.luogo ?: "") { onClose(); Store.aperta = s.id } }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun Riga(e: String, t: String, s: String, onLong: (() -> Unit)? = null, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth().combinedClickableSafe(onClick, onLong), shape = RoundedCornerShape(14.dp), color = cs.surfaceContainer) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(cs.surfaceContainerHigh, CircleShape), contentAlignment = Alignment.Center) { Text(e, fontSize = 20.sp) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t, color = cs.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (s.isNotBlank()) Text(s, color = cs.onSurfaceVariant, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun Modifier.combinedClickableSafe(onClick: () -> Unit, onLong: (() -> Unit)?): Modifier =
    this.combinedClickable(onClick = onClick, onLongClick = onLong)
