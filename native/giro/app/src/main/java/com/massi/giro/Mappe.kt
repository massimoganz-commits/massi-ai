package com.massi.giro

import android.annotation.SuppressLint
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import androidx.compose.foundation.layout.*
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
    update: (MapView) -> Unit,
) {
    val tap = rememberUpdatedState(onTap)
    val drag = rememberUpdatedState(onDrag)
    AndroidView(
        modifier = mod,
        factory = { ctx ->
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT)
                controller.setZoom(14.0)
                controller.setCenter(GeoPoint(45.01, 9.12))
                overlays.add(MapEventsOverlay(object : MapEventsReceiver {
                    override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean { if (p != null) tap.value(p); return true }
                    override fun longPressHelper(p: GeoPoint?): Boolean = false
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
        else try { mv.zoomToBoundingBox(BoundingBox.fromGeoPoints(pts).increaseByScale(1.15f), false, 40) } catch (_: Exception) {}
        if (mv.zoomLevelDouble > 17.5) mv.controller.setZoom(17.0)
    }
    if (mv.width > 0 && mv.height > 0) fai() else mv.addOnFirstLayoutListener { _, _, _, _, _ -> fai() }
}

/* tocco su una via: nome, segnala qui, naviga */
@Composable
fun TapDialog(p: GeoPoint, onClose: () -> Unit) {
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
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (Store.d.cur != null) {
                    Text("Segnala qui:", fontWeight = FontWeight.SemiBold)
                    TIPI.chunked(4).forEach { row ->
                        Row(Modifier.fillMaxWidth()) {
                            row.forEach { t ->
                                TextButton(
                                    onClick = {
                                        onClose()
                                        Store.scheda = Scheda(t.k, via = v?.first, civ = v?.second, pos = Pos(p.latitude, p.longitude, 0), daMappa = true)
                                    },
                                    modifier = Modifier.weight(1f),
                                ) { Text(t.e, fontSize = 26.sp) }
                            }
                        }
                    }
                } else Text("Avvia un giro per segnalare qui.")
            }
        },
        confirmButton = { TextButton({ Azioni.apri(ctx, "geo:$ll?q=$ll") }) { Text("🧭 Naviga qui") } },
        dismissButton = { TextButton({ Azioni.apri(ctx, "https://maps.google.com/?q=$ll") }) { Text("Maps") } },
    )
}
