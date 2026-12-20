package com.massi.nav

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.ITileSource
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

private val SATELLITE = object : OnlineTileSourceBase("EsriSat", 1, 19, 256, ".jpg",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/")) {
    override fun getTileURLString(i: Long) = baseUrl + MapTileIndex.getZoom(i) + "/" + MapTileIndex.getY(i) + "/" + MapTileIndex.getX(i)
}

val STRATI = listOf("🗺️ Stradale", "⛰️ Sentieri e rilievi", "🛰️ Satellite")
fun strato(i: Int): ITileSource = when (i) { 1 -> TileSourceFactory.OpenTopo; 2 -> SATELLITE; else -> TileSourceFactory.MAPNIK }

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

fun pin(mv: MapView, lat: Double, lon: Double, e: String, fondo: Long = 0xFFFFFFFF, dp: Int = 34, bordo: Long = 0xFF2563EB, onClick: (() -> Unit)? = null): Marker =
    Marker(mv).apply {
        position = GeoPoint(lat, lon)
        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        icon = Pin(e, (dp * mv.resources.displayMetrics.density).toInt(), fondo.toInt(), bordo.toInt())
        setInfoWindow(null)
        setOnMarkerClickListener { _, _ -> onClick?.invoke(); onClick != null }
    }

fun io(mv: MapView, p: GeoPoint, rotta: Float): Marker = Marker(mv).apply {
    position = p; setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
    icon = Io((44 * mv.resources.displayMetrics.density).toInt(), rotta)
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
        else try { mv.zoomToBoundingBox(BoundingBox.fromGeoPoints(pts).increaseByScale(1.25f), false, 80) } catch (_: Exception) {}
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
                setTileSource(strato(Store.d.strato))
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
