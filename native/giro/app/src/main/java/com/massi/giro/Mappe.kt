package com.massi.giro

import android.annotation.SuppressLint
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

/* Mappa OpenStreetMap: le zone già viste restano salvate e si vedono anche senza internet. */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun OsmMap(
    mod: Modifier,
    onTap: (GeoPoint) -> Unit,
    onDrag: () -> Unit = {},
    onLong: (GeoPoint) -> Unit = {},
    tastiSuoi: Boolean = true,
    update: (MapView) -> Unit,
) {
    val tap = rememberUpdatedState(onTap)
    val lungo = rememberUpdatedState(onLong)
    val drag = rememberUpdatedState(onDrag)
    AndroidView(
        modifier = mod,
        factory = { ctx ->
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                zoomController.setVisibility(if (tastiSuoi) CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT else CustomZoomButtonsController.Visibility.NEVER)
                controller.setZoom(14.0)
                controller.setCenter(GeoPoint(45.01, 9.12))
                overlays.add(MapEventsOverlay(object : MapEventsReceiver {
                    override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean { if (p != null) tap.value(p); return true }
                    override fun longPressHelper(p: GeoPoint?): Boolean { if (p != null) lungo.value(p); return p != null }
                }))
                setOnTouchListener { v, e ->
                    if (e.action == MotionEvent.ACTION_DOWN) v.parent?.requestDisallowInterceptTouchEvent(true)
                    if (e.action == MotionEvent.ACTION_MOVE) drag.value()
                    false
                }
            }
        },
        update = { mv ->
            mv.overlays.removeAll { it !is MapEventsOverlay }
            update(mv)
            mv.invalidate()
        },
        onRelease = { it.onDetach() },
    )
}

fun dot(mv: MapView, col: Int, r: Int, bordo: Int = 0xFFFFFFFF.toInt(), pieno: Boolean = true): GradientDrawable {
    val dp = mv.resources.displayMetrics.density
    return GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(if (pieno) col else 0)
        setStroke((2.5f * dp).toInt(), bordo)
        setSize((r * 2 * dp).toInt(), (r * 2 * dp).toInt())
    }
}

fun punto(mv: MapView, lat: Double, lon: Double, col: Int, r: Int = 8, bordo: Int = 0xFFFFFFFF.toInt(), pieno: Boolean = true, onClick: (() -> Unit)? = null): Marker =
    Marker(mv).apply {
        position = GeoPoint(lat, lon)
        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        icon = dot(mv, col, r, bordo, pieno)
        setInfoWindow(null)
        if (onClick != null) setOnMarkerClickListener { _, _ -> onClick(); true }
        else setOnMarkerClickListener { _, _ -> false }
    }

/* icona tonda con un'emoji dentro, per i segnalibri */
class EmojiDrawable(private val e: String, private val px: Int) : android.graphics.drawable.Drawable() {
    private val fondo = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    private val bordo = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF59E0B.toInt(); style = android.graphics.Paint.Style.STROKE; strokeWidth = px / 12f
    }
    private val testo = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { textSize = px * 0.55f; textAlign = android.graphics.Paint.Align.CENTER }
    override fun draw(c: android.graphics.Canvas) {
        // disegna DENTRO i bordi dati dalla mappa (prima finiva sempre nell'angolo in alto a sinistra)
        val b = bounds; val r = px / 2f
        val x = if (b.width() > 0) b.exactCenterX() else r; val y = if (b.height() > 0) b.exactCenterY() else r
        c.drawCircle(x, y, r - bordo.strokeWidth, fondo)
        c.drawCircle(x, y, r - bordo.strokeWidth, bordo)
        c.drawText(e, x, y - (testo.descent() + testo.ascent()) / 2, testo)
    }
    override fun getIntrinsicWidth() = px
    override fun getIntrinsicHeight() = px
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: android.graphics.ColorFilter?) {}
    @Deprecated("richiesto da Drawable")
    override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
}

fun segnalibriSullaMappa(mv: MapView, onClick: (Segnalibro) -> Unit) {
    val px = (34 * mv.resources.displayMetrics.density).toInt()
    for (sl in Store.segnalibri()) mv.overlays.add(Marker(mv).apply {
        position = GeoPoint(sl.lat, sl.lon)
        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        icon = EmojiDrawable(sl.cat, px)
        setInfoWindow(null)
        setOnMarkerClickListener { _, _ -> onClick(sl); true }
    })
}

fun linea(mv: MapView, pts: List<GeoPoint>, col: Int, w: Float): Polyline =
    Polyline(mv).apply {
        setPoints(pts)
        outlinePaint.color = col
        outlinePaint.strokeWidth = w * mv.resources.displayMetrics.density
        setInfoWindow(null)
        setOnClickListener { _, _, _ -> false }
    }

fun inquadra(mv: MapView, pts: List<GeoPoint>) {
    if (pts.isEmpty()) return
    val fai = {
        if (pts.size == 1) { mv.controller.setZoom(17.0); mv.controller.setCenter(pts[0]) }
        else {
            // mappa schiacciata (tastiera aperta) o punti tutti uguali: osmdroid cerca lo zoom all'infinito e l'app si congela (25/12)
            val q = BoundingBox.fromGeoPoints(pts); val lato = minOf(mv.width, mv.height)
            if (lato < 120 || (q.latitudeSpan < 0.00002 && q.longitudeSpanWithDateLine < 0.00002)) { mv.controller.setZoom(16.0); mv.controller.setCenter(q.centerWithDateLine) }
            else try { mv.zoomToBoundingBox(q.increaseByScale(1.15f), false, minOf(40, lato / 4)) } catch (_: Exception) {}
        }
        if (mv.zoomLevelDouble > 17.5) mv.controller.setZoom(17.0)
    }
    if (mv.width > 0 && mv.height > 0) fai() else mv.addOnFirstLayoutListener { _, _, _, _, _ -> fai() }
}

/* tocco su una via: nome, segnala qui, naviga */
@Composable
fun TapDialog(p: GeoPoint, onClose: () -> Unit) {
    Store.ver.intValue   // se cambiano i dati si ridisegna subito (25/12: restavano le scritte di prima)
    val ctx = LocalContext.current
    var nome by remember { mutableStateOf("📍 Cerco la via…") }
    var v by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(p) {
        val r = Geo.via(p.latitude, p.longitude)
        v = r
        nome = if (r != null) "📍 " + listOf(r.first, r.second).filter { it.isNotBlank() }.joinToString(" ") else "📍 Via non trovata"
    }
    val ll = "${p.latitude},${p.longitude}"
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(nome, fontSize = 19.sp) },
        text = {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                run {
                    Text("Segnala qui:", fontWeight = FontWeight.SemiBold)
                    TIPI.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth()) {
                            row.forEach { t ->
                                TextButton(
                                    onClick = {
                                        onClose()
                                        Store.scheda = Scheda(t.k, via = v?.first, civ = v?.second, pos = Pos(p.latitude, p.longitude, 0), daMappa = true)
                                    },
                                    modifier = Modifier.weight(1f),
                                , contentPadding = PaddingValues(4.dp, 6.dp),
                                ) { Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) { Text(t.e, fontSize = 26.sp); Text(t.t, fontSize = 13.sp, lineHeight = 16.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center) } }
                            }
                        }
                    }
                }
                OutlinedButton({ onClose(); Store.nuovoSegnalibro = p to (v?.let { listOf(it.first, it.second).filter { x -> x.isNotBlank() }.joinToString(" ") } ?: "") }, Modifier.fillMaxWidth()) {
                    Text("⭐ Salva come segnalibro")
                }
            }
        },
        confirmButton = { TextButton({ Azioni.portami(ctx, ll) }) { Text("🧭 Portami qui", fontWeight = FontWeight.Bold) } },
        dismissButton = { Row { TextButton({ Azioni.inMaps(ctx, ll) }) { Text("Maps") }; TextButton({ Azioni.apri(ctx, "geo:$ll?q=$ll") }) { Text("Altro navigatore") } } },
    )
}

/* Portami: scrivi o detta dove vuoi andare, oppure tocca un tipo di posto o un segnalibro */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PortamiDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var dove by remember { mutableStateOf("") }
    val voce = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { dove = it }
    }
    fun vai(d: String) { if (d.isBlank()) Ui.toast("Scrivi dove vuoi andare") else { onClose(); Azioni.portami(ctx, d.trim()) } }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("🧭 Portami a…") },
        text = {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Campo("Via, negozio, paese", dove, "es. via Roma 12 Voghera") { dove = it.take(120) }
                Bottone("🎙️ Dillo a voce", Modifier.fillMaxWidth()) {
                    try { voce.launch(android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "it-IT")) }
                    catch (_: Exception) { Ui.toast("Microfono non disponibile") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    listOf("⛽" to "Distributore", "☕" to "Bar", "💊" to "Farmacia", "♻️" to "Centro di raccolta rifiuti", "🅿️" to "Parcheggio").forEach { (e, n) -> AssistChip({ vai("$n vicino a me") }, { Text("$e $n") }) }
                    Store.segnalibri().sortedByDescending { it.ts }.take(12).forEach { s -> AssistChip({ vai("${s.lat},${s.lon}") }, { Text("${s.cat} ${s.nome}", maxLines = 1) }) }
                }
            }
        },
        confirmButton = { TextButton({ vai(dove) }) { Text("Portami", fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClose) { Text("Chiudi") } },
    )
}

/* nuovo segnalibro (tieni premuto sulla mappa, o dal tocco su una via) */
@Composable
fun SegnalibroNuovo(p: GeoPoint, nome0: String) {
    var nome by remember { mutableStateOf(nome0) }
    var cat by remember { mutableStateOf("📍") }
    var nota by remember { mutableStateOf("") }
    LaunchedEffect(p) { if (nome.isBlank()) Geo.via(p.latitude, p.longitude)?.let { if (nome.isBlank()) nome = listOf(it.first, it.second).filter { x -> x.isNotBlank() }.joinToString(" ") } }
    AlertDialog(
        onDismissRequest = { Store.nuovoSegnalibro = null },
        title = { Text("⭐ Nuovo segnalibro") },
        text = {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Campo("Nome", nome, "es. Cassonetti piazza") { nome = it.take(60) }
                Text("Icona: " + (CAT_SEGNALIBRI.find { it.first == cat }?.second ?: ""), fontWeight = FontWeight.SemiBold)
                CAT_SEGNALIBRI.chunked(6).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { (e, _) ->
                            Box(
                                Modifier.weight(1f).aspectRatio(1f).padding(2.dp)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                                    .background(if (e == cat) MaterialTheme.colorScheme.primary.copy(alpha = .35f) else MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable { cat = e },
                                contentAlignment = androidx.compose.ui.Alignment.Center,
                            ) { Text(e, fontSize = 22.sp) }
                        }
                    }
                }
                Campo("Nota", nota, "facoltativa") { nota = it.take(200) }
            }
        },
        confirmButton = {
            TextButton({ Store.aggiungiSegnalibro(nome.trim(), cat, p.latitude, p.longitude, nota.trim().ifBlank { null }); Store.nuovoSegnalibro = null }) {
                Text("Salva", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton({ Store.nuovoSegnalibro = null }) { Text("Annulla") } },
    )
}

@Composable
fun SegnalibroDettaglio(sl: Segnalibro, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val ll = "${sl.lat},${sl.lon}"
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("${sl.cat} ${sl.nome}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(CAT_SEGNALIBRI.find { it.first == sl.cat }?.second ?: "Segnalibro", fontWeight = FontWeight.SemiBold)
                sl.nota?.let { Text("📝 $it") }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton({ Azioni.inMaps(ctx, ll) }) { Text("Maps") }
                    TextButton({ Azioni.condividi(ctx, "${sl.cat} ${sl.nome}" + (sl.nota?.let { "\n$it" } ?: "") + "\nhttps://maps.google.com/?q=$ll") }) { Text("📤 Invia") }
                    TextButton({ Ui.chiedi("Eliminare il segnalibro «${sl.nome}»?") { Store.eliminaSegnalibro(sl); onClose() } }) { Text("🗑️", fontSize = 18.sp) }
                }
            }
        },
        confirmButton = { TextButton({ Azioni.apri(ctx, "geo:$ll?q=$ll") }) { Text("🧭 Naviga qui", fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClose) { Text("Chiudi") } },
    )
}
