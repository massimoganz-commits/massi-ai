package com.massi.nav

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.view.MotionEvent
import kotlin.math.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

private val SATELLITE = object : OnlineTileSourceBase("EsriSat", 1, 19, 256, ".jpg",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/")) {
    override fun getTileURLString(i: Long) = baseUrl + MapTileIndex.getZoom(i) + "/" + MapTileIndex.getY(i) + "/" + MapTileIndex.getX(i)
}

/* 20/12: OpenTopoMap ha tessere solo fino allo zoom 17: a 17,5-18 (guida, percorso inquadrato) osmdroid non scaricava niente
   e la mappa restava una griglia vuota. Ora lo zoom si ferma a 17 (in Ui) e, se il server non risponde, si usa Esri Topo. */
private val OPENTOPO = XYTileSource("OpenTopoMap", 0, 17, 256, ".png",
    arrayOf("https://a.tile.opentopomap.org/", "https://b.tile.opentopomap.org/", "https://c.tile.opentopomap.org/"), "© OpenStreetMap, SRTM | © OpenTopoMap (CC-BY-SA)")
private val ESRI_TOPO = object : OnlineTileSourceBase("EsriTopo", 1, 19, 256, ".jpg",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/")) {
    override fun getTileURLString(i: Long) = baseUrl + MapTileIndex.getZoom(i) + "/" + MapTileIndex.getY(i) + "/" + MapTileIndex.getX(i)
}
@Volatile var topoOk = true   // lo decide Rete.provaTopo() all'avvio

val STRATI = listOf("🗺️ Stradale", "⛰️ Sentieri e rilievi", "🛰️ Satellite", "🌙 Stradale di notte")
fun strato(i: Int): ITileSource = when (i) { 1 -> if (topoOk) OPENTOPO else ESRI_TOPO; 2 -> SATELLITE; else -> TileSourceFactory.MAPNIK }

/* mappa di notte: gli stessi disegni con chiaro e scuro scambiati, i colori restano quelli (24/12) */
private val NOTTE = android.graphics.ColorMatrixColorFilter(floatArrayOf(
    0.574f, -1.430f, -0.144f, 0f, 255f, -0.426f, -0.430f, -0.144f, 0f, 255f, -0.426f, -1.430f, 0.856f, 0f, 255f, 0f, 0f, 0f, 1f, 0f))

/* cambia mappa e tiene lo zoom dentro i livelli che il server ha davvero */
fun mettiStrato(mv: MapView, i: Int) {
    val s = strato(i)
    mv.overlayManager.tilesOverlay.setColorFilter(if (i == 3) NOTTE else null)
    if (mv.tileProvider.tileSource.name() != s.name()) mv.setTileSource(s)
    mv.maxZoomLevel = s.maximumZoomLevel.toDouble()
    if (mv.zoomLevelDouble > s.maximumZoomLevel) mv.controller.setZoom(s.maximumZoomLevel.toDouble())
}

/* 20/12: zoom extra oltre il massimo del server (Massi: "la mappa si deve ingrandire molto di più").
   Quando la mappa è già al massimo, "+" ingrandisce le tessere stesse (×2, ×4, ×8): 3 livelli in più. "−" toglie prima l'extra. */
fun zoomPiu(mv: MapView) {
    if (mv.zoomLevelDouble < mv.maxZoomLevel - 0.01) { mv.controller.zoomIn(); return }
    if (mv.tilesScaleFactor >= 8f) { com.massi.nav.Ui.toast("Zoom massimo"); return }
    val c = mv.mapCenter.let { GeoPoint(it.latitude, it.longitude) }
    mv.tilesScaleFactor = mv.tilesScaleFactor * 2f
    mv.controller.setCenter(c); mv.invalidate()
    android.util.Log.w("Nav", "zoom extra x${mv.tilesScaleFactor.toInt()}")
}
fun zoomMeno(mv: MapView) {
    if (mv.tilesScaleFactor > 1.01f) {
        val c = mv.mapCenter.let { GeoPoint(it.latitude, it.longitude) }
        mv.tilesScaleFactor = maxOf(1f, mv.tilesScaleFactor / 2f)
        mv.controller.setCenter(c); mv.invalidate()
        android.util.Log.w("Nav", "zoom extra x${mv.tilesScaleFactor.toInt()}")
        return
    }
    mv.controller.zoomOut()
}

/* segnaposto tondo con emoji: disegnato DENTRO i bordi dati dalla mappa (altrimenti finisce nell'angolo in alto) */
class Pin(private val e: String, private val px: Int, fondo: Int, bordo: Int) : Drawable() {
    private val pf = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fondo }
    private val pb = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bordo; style = Paint.Style.STROKE; strokeWidth = px / 10f }
    private val ps = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x55000000 }
    private val pt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = px * 0.5f; textAlign = Paint.Align.CENTER }
    override fun draw(c: Canvas) {
        val b = bounds; val r = px / 2f
        val x = if (b.width() > 0) b.exactCenterX() else r; val y = if (b.height() > 0) b.exactCenterY() else r
        c.drawCircle(x, y + px / 20f, r - pb.strokeWidth / 2, ps)
        c.drawCircle(x, y, r - pb.strokeWidth, pf); c.drawCircle(x, y, r - pb.strokeWidth, pb)
        c.drawText(e, x, y - (pt.descent() + pt.ascent()) / 2, pt)
    }
    override fun getIntrinsicWidth() = px
    override fun getIntrinsicHeight() = px
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: android.graphics.ColorFilter?) {}
    @Deprecated("richiesto da Drawable") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/* punto blu "sei qui", con la freccia della direzione quando ti muovi */
class Io(private val px: Int, private val rotta: Float) : Drawable() {
    private val blu = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2563EB.toInt() }
    private val alone = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x332563EB }
    private val bianco = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1; style = Paint.Style.STROKE; strokeWidth = px / 9f }
    override fun draw(c: Canvas) {
        val b = bounds; val r = px / 2f
        val x = if (b.width() > 0) b.exactCenterX() else r; val y = if (b.height() > 0) b.exactCenterY() else r
        c.drawCircle(x, y, r, alone)
        if (rotta >= 0) {
            c.save(); c.rotate(rotta, x, y)
            val p = Path().apply { moveTo(x, y - r); lineTo(x + r * 0.42f, y - r * 0.25f); lineTo(x - r * 0.42f, y - r * 0.25f); close() }
            c.drawPath(p, blu); c.restore()
        }
        c.drawCircle(x, y, r * 0.42f, blu); c.drawCircle(x, y, r * 0.42f, bianco)
    }
    override fun getIntrinsicWidth() = px
    override fun getIntrinsicHeight() = px
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: android.graphics.ColorFilter?) {}
    @Deprecated("richiesto da Drawable") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/* icone della guida: emoji Noto (tutte guardano a sinistra, il pedone a destra) */
data class IconaGuida(val k: String, val e: String, val nome: String, val anim: String, val destra: Boolean = false)
val MEZZI = listOf(
    IconaGuida("auto", "🚗", "Automobile", "motore"), IconaGuida("moto", "🏍️", "Moto", "motore"), IconaGuida("scooter", "🛵", "Scooter", "motore"),
    IconaGuida("bici", "🚲", "Bicicletta", "pedala"), IconaGuida("pedone", "🚶", "Pedone", "passo", true), IconaGuida("camion", "🚚", "Camion", "motore"),
    IconaGuida("bus", "🚌", "Autobus", "motore"))
val ANIMALI = listOf(
    IconaGuida("gatto", "🐈", "Gatto", "corsa"), IconaGuida("topo", "🐁", "Topolino che corre", "zampette"), IconaGuida("cane", "🐕", "Cane", "corsa"),
    IconaGuida("cavallo", "🐎", "Cavallo", "galoppo"), IconaGuida("coniglio", "🐇", "Coniglio", "salto"), IconaGuida("tartaruga", "🐢", "Tartaruga", "lenta"),
    IconaGuida("ghepardo", "🐆", "Ghepardo", "zampette"), IconaGuida("drago", "🐉", "Drago", "volo"))
fun iconaGuida(k: String) = (MEZZI + ANIMALI).firstOrNull { it.k == k }

/* movimento dell'icona: (salto verso l'alto in frazioni di px, inclinazione in gradi, schiacciamento verticale) a un istante t in ms */
fun animaIcona(anim: String, t: Long): Triple<Float, Float, Float> {
    fun onda(periodo: Double) = sin(t * 2 * PI / periodo).toFloat()
    return when (anim) {
        "corsa" -> Triple(abs(onda(420.0)) * 0.10f, onda(420.0) * 6f, 1f - abs(onda(420.0)) * 0.06f)
        "zampette" -> Triple(abs(onda(220.0)) * 0.07f, onda(220.0) * 4f, 1f)
        "galoppo" -> Triple(abs(onda(520.0)) * 0.13f, onda(520.0) * 9f, 1f)
        "salto" -> { val h = max(0f, onda(700.0)); Triple(h * 0.20f, -h * 8f, 1f - (1f - h) * 0.08f) }
        "lenta" -> Triple(0f, onda(1600.0) * 3f, 1f + onda(1600.0) * 0.02f)
        "volo" -> Triple(0.06f + onda(900.0) * 0.06f, onda(900.0) * 5f, 1f + onda(300.0) * 0.08f)
        "pedala", "passo" -> Triple(abs(onda(500.0)) * 0.05f, onda(500.0) * 3f, 1f)
        else -> Triple(abs(onda(140.0)) * 0.015f, onda(140.0) * 1.2f, 1f)   // motore: vibra appena
    }
}

/* icona animata girata nella direzione di marcia: specchiata se vai verso est, poi inclinata verso la rotta (mai a testa in giù) */
class IoGuida(private val ic: IconaGuida, private val px: Int, private val rotta: Float) : Drawable() {
    private val alone = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x332563EB }
    private val ombra = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44000000 }
    private val cono = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2563EB.toInt() }
    private val pt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = px * 0.56f; textAlign = Paint.Align.CENTER }
    override fun draw(c: Canvas) {
        val b = bounds; val r = px / 2f
        val x = if (b.width() > 0) b.exactCenterX() else r; val y = if (b.height() > 0) b.exactCenterY() else r
        val (su, incl, sq) = animaIcona(ic.anim, android.os.SystemClock.uptimeMillis())
        c.drawCircle(x, y, r, alone)
        if (rotta >= 0) { c.save(); c.rotate(rotta, x, y)
            c.drawPath(Path().apply { moveTo(x, y - r); lineTo(x + r * 0.22f, y - r * 0.72f); lineTo(x - r * 0.22f, y - r * 0.72f); close() }, cono); c.restore() }
        c.drawOval(x - r * 0.42f * (1 - su), y + r * 0.42f, x + r * 0.42f * (1 - su), y + r * 0.56f, ombra)
        val ro0 = if (rotta >= 0) rotta % 360f else 270f
        val est = ro0 > 0f && ro0 < 180f
        val ro = if (ro0 == 0f) 360f else ro0
        val giro = if (est) ro - 90f else ro - 270f          // scarto dall'orizzontale, tra -90 e +90 (orario = positivo)
        val specchia = if (ic.destra) !est else est           // l'emoji deve guardare verso est?
        c.save()
        c.translate(x, y - su * px)
        c.scale(if (specchia) -1f else 1f, sq)
        c.rotate((if (specchia) -giro else giro) + incl)      // dopo lo specchio la rotazione si inverte
        c.drawText(ic.e, 0f, -(pt.descent() + pt.ascent()) / 2, pt)
        c.restore()
    }
    override fun getIntrinsicWidth() = px
    override fun getIntrinsicHeight() = px
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: android.graphics.ColorFilter?) {}
    @Deprecated("richiesto da Drawable") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

fun pin(mv: MapView, lat: Double, lon: Double, e: String, fondo: Long = 0xFFFFFFFF, dp: Int = 34, bordo: Long = 0xFF2563EB, onClick: (() -> Unit)? = null): Marker =
    Marker(mv).apply {
        position = GeoPoint(lat, lon)
        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        icon = Pin(e, (dp * mv.resources.displayMetrics.density).toInt(), fondo.toInt(), bordo.toInt())
        setInfoWindow(null)
        setOnMarkerClickListener { _, _ -> onClick?.invoke(); onClick != null }
    }

fun io(mv: MapView, p: GeoPoint, rotta: Float, guida: IconaGuida? = null): Marker = Marker(mv).apply {
    position = p; setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
    val d = mv.resources.displayMetrics.density
    icon = if (guida != null) IoGuida(guida, (64 * d).toInt(), rotta) else Io((44 * d).toInt(), rotta)
    setInfoWindow(null); setOnMarkerClickListener { _, _ -> false }
}

fun linea(mv: MapView, pts: List<GeoPoint>, col: Long, w: Float): Polyline = Polyline(mv).apply {
    setPoints(pts); outlinePaint.color = col.toInt(); outlinePaint.strokeWidth = w * mv.resources.displayMetrics.density
    outlinePaint.strokeCap = Paint.Cap.ROUND; outlinePaint.strokeJoin = Paint.Join.ROUND
    setInfoWindow(null); setOnClickListener { _, _, _ -> false }
}

fun inquadra(mv: MapView, pts: List<GeoPoint>) {
    if (pts.isEmpty()) return
    val fai = {
        if (pts.size == 1) { mv.controller.setZoom(17.0); mv.controller.setCenter(pts[0]) }
        else {
            // mappa schiacciata (tastiera aperta) o punti tutti uguali: osmdroid cerca lo zoom all'infinito e l'app si congela (25/12)
            val q = BoundingBox.fromGeoPoints(pts); val lato = minOf(mv.width, mv.height)
            if (lato < 120 || (q.latitudeSpan < 0.00002 && q.longitudeSpanWithDateLine < 0.00002)) { mv.controller.setZoom(16.0); mv.controller.setCenter(q.centerWithDateLine) }
            else try { mv.zoomToBoundingBox(q.increaseByScale(1.25f), false, minOf(80, lato / 4)) } catch (_: Exception) {}
        }
        if (mv.zoomLevelDouble > 18) mv.controller.setZoom(18.0)
    }
    if (mv.width > 0 && mv.height > 0) fai() else mv.addOnFirstLayoutListener { _, _, _, _, _ -> fai() }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
fun OsmMap(mod: Modifier, onReady: (MapView) -> Unit, onTap: (GeoPoint) -> Unit, onLong: (GeoPoint) -> Unit, onDrag: () -> Unit, update: (MapView) -> Unit) {
    val tap = rememberUpdatedState(onTap); val lungo = rememberUpdatedState(onLong); val drag = rememberUpdatedState(onDrag)
    AndroidView(
        modifier = mod,
        factory = { ctx ->
            MapView(ctx).apply {
                mettiStrato(this, Store.d.strato)
                setMultiTouchControls(true)
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                isTilesScaledToDpi = true
                controller.setZoom(16.0); controller.setCenter(GeoPoint(Store.d.ultimaLat, Store.d.ultimaLon))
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
