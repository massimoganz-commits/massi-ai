package com.massi.giro

import android.annotation.SuppressLint
import android.location.LocationManager
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.osmdroid.util.GeoPoint

val PERIODI_MAPPA = listOf("1" to "Giro di oggi", "30" to "Ultimi 30 giorni", "365" to "Ultimo anno", "0" to "Tutto")

fun nelPeriodo(g: Giro, gg: Int, com: String): Boolean {
    if (com.isNotEmpty() && g.com != com) return false
    return when (gg) {
        0 -> true
        1 -> if (Store.d.cur != null) g === Store.d.cur else g === Store.d.giri.lastOrNull()
        else -> g.inizio > System.currentTimeMillis() - gg * 86_400_000L
    }
}

@Composable
fun opzioniComuni(): List<Pair<String, String>> =
    listOf("" to "Tutti") + Store.tutti().map { it.com }.distinct().map { it to it }

@SuppressLint("MissingPermission")
@Composable
fun MappaTab(act: MainActivity) {
    val ctx = LocalContext.current
    val v = Store.ver.intValue
    var com by rememberSaveable { mutableStateOf(Store.d.cur?.com ?: "") }
    var per by rememberSaveable { mutableStateOf("30") }
    var sel by remember { mutableStateOf<Ev?>(null) }
    var tap by remember { mutableStateOf<GeoPoint?>(null) }
    var slSel by remember { mutableStateOf<Segnalibro?>(null) }
    var lista by remember { mutableStateOf(false) }
    var portami by remember { mutableStateOf(false) }
    val mio = remember {
        Store.pos ?: try {
            val lm = ctx.getSystemService(LocationManager::class.java)
            (lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER))
                ?.let { Pos(it.latitude, it.longitude, it.accuracy.toInt()) }
        } catch (_: Exception) { null }
    }
    // dove sono adesso: si aggiorna finché la scheda è aperta
    var io by remember { mutableStateOf(mio) }
    var mappa by remember { mutableStateOf<org.osmdroid.views.MapView?>(null) }
    DisposableEffect(Unit) { act.seguiPosizione { io = it }; onDispose { act.fermaPosizione() } }
    val giri = remember(v, com, per) { Store.tutti().filter { nelPeriodo(it, per.toInt(), com) } }
    val evs = giri.flatMap { it.ev }.filter { it.lat != null && it.lon != null }
    val risolti = evs.count { it.risolto != null }
    val fitKey = remember { arrayOf<String?>(null) }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Scelta("Comune", com, opzioniComuni(), Modifier.weight(1f)) { com = it }
            Scelta("Periodo", per, PERIODI_MAPPA, Modifier.weight(1f)) { per = it }
        }
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(18.dp))) {
        OsmMap(
            Modifier.fillMaxSize(),
            tastiSuoi = false,
            onTap = { tap = it },
            onLong = { Store.nuovoSegnalibro = it to "" },
        ) { mv ->
            if (mappa !== mv) mv.post { mappa = mv }
            val tuttiPunti = mutableListOf<GeoPoint>()
            segnalibriSullaMappa(mv) { slSel = it }
            for (g in giri) {
                val p = g.path
                if (p != null && p.size > 1) {
                    val pts = p.map { GeoPoint(it[0], it[1]) }
                    mv.overlays.add(linea(mv, pts, if (g === Store.d.cur) 0xE67ED957.toInt() else 0x597ED957, 3.5f))
                    tuttiPunti.addAll(pts)
                }
            }
            for (e in evs) {
                val col = if (e.risolto != null) 0x998A948E.toInt() else tipo(e.k).col
                mv.overlays.add(punto(mv, e.lat!!, e.lon!!, col, 8) { sel = e })
                tuttiPunti.add(GeoPoint(e.lat!!, e.lon!!))
            }
            val me = io ?: Store.pos
            if (me != null) { mv.overlays.add(punto(mv, me.lat, me.lon, 0x332563EB, 20, 0x552563EB)); mv.overlays.add(punto(mv, me.lat, me.lon, 0xFF2563EB.toInt(), 10)) }
            val key = "$com|$per"
            if (fitKey[0] == null && me != null) { fitKey[0] = key; mv.controller.setZoom(16.0); mv.controller.setCenter(GeoPoint(me.lat, me.lon)) }   // si apre su dove sei
            else if (fitKey[0] != key && (fitKey[0] != null || tuttiPunti.isNotEmpty())) {
                fitKey[0] = key
                if (tuttiPunti.isNotEmpty()) inquadra(mv, tuttiPunti)
                else if (me != null) inquadra(mv, listOf(GeoPoint(me.lat, me.lon)))
            }
        }
            Column(Modifier.align(Alignment.CenterEnd).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TondoMappa("+", "Ingrandisci") { mappa?.controller?.zoomIn() }
                TondoMappa("−", "Rimpicciolisci") { mappa?.controller?.zoomOut() }
                TondoMappa("➤", "Dove sono", Color(0xFF2563EB), Color.White) {
                    val p = io ?: Store.pos
                    if (p != null) { mappa?.controller?.setZoom(17.0); mappa?.controller?.animateTo(GeoPoint(p.lat, p.lon)) }
                    else { Ui.toast("Cerco la tua posizione: controlla che il GPS sia acceso"); act.seguiPosizione { io = it } }
                }
            }
            if (io == null && Store.pos == null) Surface(Modifier.align(Alignment.TopCenter).padding(10.dp), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Text("📡 Cerco dove sei…", Modifier.padding(horizontal = 12.dp, vertical = 8.dp), fontSize = 14.sp)
            }
        }
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TIPI.forEach { t ->
                Row(verticalAlignment = Alignment.CenterVertically) { Pallino(Color(t.col)); Spacer(Modifier.width(4.dp)); Text(t.t, fontSize = 11.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) { Pallino(Color(0xFF8A948E)); Spacer(Modifier.width(4.dp)); Text("Risolto", fontSize = 11.sp, lineHeight = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Piccolo(
            if (evs.isNotEmpty()) "${evs.size} segnalazioni sulla mappa" + (if (risolti > 0) " ($risolti risolte, in grigio)" else "") +
                ". Tocca un pallino per i dettagli, una via per segnalare o navigare."
            else "Ancora nessuna segnalazione qui. Tocca una via per sapere il nome o farti portare; tieni premuto per salvare un punto.",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TastoFoto(Modifier.weight(1f), "📷 Foto")
            Bottone("🧭 Portami", Modifier.weight(1f), col = MaterialTheme.colorScheme.primary) { portami = true }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button({ (io ?: Store.pos)?.let { tap = GeoPoint(it.lat, it.lon) } ?: Ui.toast("Aspetto la posizione, oppure tocca il punto sulla mappa") },
                Modifier.weight(1f).heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(8.dp)) { Text("⚠️ Segnala qui", fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1) }
            Bottone("⭐ Segnalibri (${Store.segnalibri().size})", Modifier.weight(1f)) { lista = true }
        }
    }
    if (portami) PortamiDialog { portami = false }
    if (lista) AlertDialog(
        onDismissRequest = { lista = false },
        title = { Text("⭐ Segnalibri") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                if (Store.segnalibri().isEmpty()) Text("Nessun segnalibro. Tieni premuto un punto della mappa per salvarlo (cassonetti, sosta camion, bar, isola ecologica…).")
                Store.segnalibri().sortedBy { it.nome.lowercase() }.forEach { sl ->
                    TextButton({ lista = false; slSel = sl }, Modifier.fillMaxWidth()) {
                        Text("${sl.cat}  ${sl.nome}", Modifier.fillMaxWidth(), fontSize = 16.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton({ lista = false }) { Text("Chiudi") } },
    )
    slSel?.let { SegnalibroDettaglio(it) { slSel = null } }
    sel?.let { e -> DettaglioEv(e) { sel = null } }
    tap?.let { TapDialog(it) { tap = null } }
}

@Composable
fun TondoMappa(t: String, desc: String, fondo: Color = MaterialTheme.colorScheme.surfaceVariant, col: Color = MaterialTheme.colorScheme.onSurface, fn: () -> Unit) {
    Surface(fn, Modifier.size(48.dp).semantics { contentDescription = desc }, shape = androidx.compose.foundation.shape.CircleShape, color = fondo, shadowElevation = 5.dp) {
        Box(contentAlignment = Alignment.Center) { Text(t, color = col, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun DettaglioEv(e: Ev, onClose: () -> Unit) {
    Store.ver.intValue   // se cambiano i dati si ridisegna subito (25/12: restavano le scritte di prima)
    val ctx = LocalContext.current
    val t = tipo(e.k)
    val g = Store.giroDi(e)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("${t.e} ${t.t}" + if (e.q() > 1) " ×${e.q()}" else "", fontSize = 19.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${giorno(e.ts)} ore ${ora(e.ts)}" + (g?.let { " · ${it.com}, giro ${it.mat}" } ?: ""))
                e.ind?.let { Text("📍 $it", fontWeight = FontWeight.SemiBold) }
                e.nota?.let { Text("📝 $it") }
                if (e.f().isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { e.f().forEach { Foto(it, 80.dp) } }
                e.risolto?.let { Text("✔ Risolto il ${giorno(it)}", color = Verde) }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton({ Azioni.inviaUna(ctx, e) }) { Text("📤 Invia") }
                    TextButton({ if (e.lat != null) Azioni.portami(ctx, "${e.lat},${e.lon}") else Ui.toast("Questa segnalazione non ha la posizione") }) { Text("🧭 Portami") }
                }
            }
        },
        confirmButton = {
            if (e.risolto == null) TextButton({ e.risolto = System.currentTimeMillis(); Store.noti = Store.puntiNoti(Store.d.cur?.com); Store.save(); onClose(); Ui.toast("✔ Segnato come risolto") }) {
                Text("✔ Segna risolto", fontWeight = FontWeight.Bold)
            } else TextButton(onClose) { Text("Chiudi") }
        },
        dismissButton = { if (e.risolto == null) TextButton(onClose) { Text("Chiudi") } },
    )
}
