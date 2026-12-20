package com.massi.nav

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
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

val Blu = Color(0xFF3B82F6)
val Fondo = Color(0xFF0E1726)
val Carta = Color(0xFF17233A)
val Carta2 = Color(0xFF22314F)
val Testo = Color(0xFFF1F5F9)
val Grigio = Color(0xFF94A3B8)
val Verde = Color(0xFF22C55E)
val Rosso = Color(0xFFEF4444)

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
    var mv: MapView? = null
}

@Composable
fun Tema(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(
        primary = Blu, onPrimary = Color.White, background = Fondo, onBackground = Testo, surface = Fondo, onSurface = Testo,
        surfaceVariant = Carta, onSurfaceVariant = Grigio, surfaceContainer = Carta, surfaceContainerHigh = Carta2,
        surfaceContainerHighest = Carta2, secondaryContainer = Carta2, onSecondaryContainer = Testo, outline = Carta2, error = Rosso,
    ), content = content)
}

@Composable
fun Tasto(t: String, desc: String, mod: Modifier = Modifier, col: Color = Carta2, onClick: () -> Unit) {
    Box(mod.clip(RoundedCornerShape(20.dp)).background(col).clickable { onClick() }.semantics { contentDescription = desc }
        .padding(horizontal = 14.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        Text(t, color = Testo, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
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

    val den = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(den.density, den.fontScale.coerceAtMost(1.2f))) {
    Box(Modifier.fillMaxSize().background(Fondo)) {
        OsmMap(Modifier.fillMaxSize(),
            onReady = { Vista.mv = it },
            onTap = { p -> if (!attiva) { Vista.scelto = null; Vista.tocco = p; Vista.toccoVia = null; Guida.scope.launch { Vista.toccoVia = Rete.via(p.latitude, p.longitude) } } },
            onLong = { p -> Vista.scelto = null; Vista.tocco = p; Vista.toccoVia = null; Guida.scope.launch { Vista.toccoVia = Rete.via(p.latitude, p.longitude) } },
            onDrag = { Vista.segui = false },
        ) { mv ->
            @Suppress("UNUSED_VARIABLE") val x = v + curN
            if (mv.tileProvider.tileSource.name() != strato(strato).name()) mv.setTileSource(strato(strato))
            traccia?.let { t -> mv.overlays.add(linea(mv, t.pts.map { GeoPoint(it.lat, it.lon) }, 0xFFF97316, 5f)) }
            cur?.let { t -> if (t.pts.size >= 2) mv.overlays.add(linea(mv, t.pts.map { GeoPoint(it.lat, it.lon) }, 0xFFEF4444, 5f)) }
            (perc ?: ante)?.let { p ->
                mv.overlays.add(linea(mv, p.pts, 0xFF1E3A8A, 11f)); mv.overlays.add(linea(mv, p.pts, 0xFF60A5FA, 7f))
                p.passi.lastOrNull()?.let { a -> mv.overlays.add(pin(mv, a.lat, a.lon, "🏁", 0xFFFFFFFF, 36, 0xFF22C55E)) }
            }
            for (f in pref) mv.overlays.add(pin(mv, f.lat, f.lon, f.e, 0xFFFFFFFF, 30, 0xFFF59E0B) { Vista.tocco = null; Vista.scelto = Luogo(f.nome, "Preferito", f.lat, f.lon, f.e) })
            for (l in risultati) mv.overlays.add(pin(mv, l.lat, l.lon, l.e, if (l == scelto) 0xFFFDE68A else 0xFFFFFFFF, if (l == scelto) 40 else 32) { Vista.tocco = null; Vista.scelto = l })
            if (scelto != null && scelto !in risultati) mv.overlays.add(pin(mv, scelto.lat, scelto.lon, scelto.e, 0xFFFDE68A, 40))
            tocco?.let { mv.overlays.add(pin(mv, it.latitude, it.longitude, "📌", 0xFFFFFFFF, 36, 0xFFEF4444)) }
            pos?.let { mv.overlays.add(io(mv, it, rotta)) }
            if (vaiA != null) { mv.controller.setZoom(17.0); mv.controller.animateTo(vaiA); Vista.vaiA = null }
            else if (inq != null) { inquadra(mv, inq); Vista.inquadraPts = null }
            else if (segui && pos != null) {
                if (attiva && mv.zoomLevelDouble < 17) mv.controller.setZoom(17.5)
                mv.controller.animateTo(pos)
            }
        }

        // ---- in alto ----
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (attiva && perc != null) BannerGuida(perc)
            else {
                Row(Modifier.fillMaxWidth().shadow(8.dp, RoundedCornerShape(28.dp)).clip(RoundedCornerShape(28.dp)).background(Carta)
                    .clickable { Vista.pannello = "cerca" }.semantics { contentDescription = "Cerca un posto" }
                    .padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("🔍", fontSize = 18.sp)
                    Spacer(Modifier.width(12.dp))
                    Text("Dove vuoi andare?", color = Grigio, fontSize = 16.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Box(Modifier.clip(RoundedCornerShape(12.dp)).background(if (pos != null) Color(0x3322C55E) else Carta2).padding(horizontal = 8.dp, vertical = 4.dp)) {
                        Text(if (pos != null) "● GPS" else "○ GPS", color = if (pos != null) Verde else Grigio, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (risultati.isNotEmpty()) Chip("✖", if (risultati.size == 1) "Togli il risultato" else "Togli i ${risultati.size} risultati", Carta2) { Vista.risultati = emptyList(); Vista.scelto = null }
                    if (traccia != null) Chip("✖", "Nascondi il percorso", Carta2) { Vista.traccia = null }
                    for (c in CATEGORIE.take(8)) Chip(c.e, c.t) { cercaVicino(c) }
                }
                if (Vista.cercando) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(4.dp)), color = Blu)
            }
        }

        // ---- tasti a destra ----
        Column(Modifier.align(Alignment.CenterEnd).padding(end = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Tondo("+", "Ingrandisci", 46) { Vista.mv?.controller?.zoomIn() }
            Spacer(Modifier.height(8.dp))
            Tondo("−", "Rimpicciolisci", 46) { Vista.mv?.controller?.zoomOut() }
            Spacer(Modifier.height(16.dp))
            Tondo("➤", "La mia posizione", 56, if (segui) Blu else Carta, if (segui) Color.White else Blu) {
                Vista.segui = true; Store.pos?.let { Vista.vaiA = it } ?: Ui.toast("Aspetto il GPS…")
            }
        }

        // ---- in basso ----
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp)) {
            when {
                attiva && perc != null -> BarraGuida(act)
                ante != null || Guida.calcolo || Guida.errore != null -> SchedaPercorso(act)
                scelto != null -> SchedaPosto(scelto)
                tocco != null -> SchedaPunto(tocco)
                else -> BarraPrincipale(act)
            }
        }

        when (Vista.pannello) {
            "cerca" -> Cerca()
            "preferiti" -> Preferiti()
            "percorsi" -> Percorsi(act)
            "strati" -> Strati()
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

@Composable
fun Tondo(t: String, desc: String, dp: Int, fondo: Color = Carta, col: Color = Testo, onClick: () -> Unit) {
    Box(Modifier.size(dp.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(fondo).clickable { onClick() }
        .semantics { contentDescription = desc }, contentAlignment = Alignment.Center) {
        Text(t, color = col, fontSize = (dp / 2.3).sp, fontWeight = FontWeight.Bold)
    }
}

fun cercaVicino(c: Categoria) {
    val io = Store.pos ?: GeoPoint(Store.d.ultimaLat, Store.d.ultimaLon)
    Vista.cercando = true
    Guida.scope.launch {
        val r = Rete.vicino(c, io.latitude, io.longitude)
        Vista.cercando = false
        when {
            r == null -> Ui.toast("Il servizio dei posti non risponde, riprova tra poco")
            r.isEmpty() -> Ui.toast("Nessun posto «${c.t}» qui vicino (3 km)")
            else -> {
                Vista.risultati = r; Vista.scelto = null; Vista.tocco = null; Vista.pannello = null; Vista.segui = false
                Vista.inquadraPts = (r.take(15).map { GeoPoint(it.lat, it.lon) } + io)
                Ui.toast("${c.e} ${r.size} ${c.t.lowercase()} qui vicino")
            }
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
        Text(e, fontSize = 22.sp)
        Spacer(Modifier.height(2.dp))
        Text(t, color = if (acceso) Rosso else Testo, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip)
    }
}

@Composable
fun BarraPrincipale(act: MainActivity) {
    val cur = Store.d.cur
    @Suppress("UNUSED_VARIABLE") val v = Store.ver.intValue
    if (cur != null) {
        Scheda {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(Rosso))
                Spacer(Modifier.width(8.dp))
                Text("Sto registrando il percorso", color = Rosso, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.height(8.dp))
            Row {
                Dato(km(cur.km() * 1000), "distanza", Modifier.weight(1f))
                Dato(tempo(cur.durata()), "tempo", Modifier.weight(1f))
                Dato("${(Store.velo * 3.6f).roundToInt()} km/h", "velocità", Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(10.dp))
    }
    Row(Modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp)).background(Carta).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (cur == null) VoceDock("⏺", "Registra", "Registra il percorso", Modifier.weight(1f)) {
            act.chiediPermessi { Azioni.inizia(); act.servizio(); Ui.toast("⏺ Registro il percorso, anche a schermo spento") }
        } else VoceDock("⏹", "Ferma", "Ferma la registrazione", Modifier.weight(1f), true) {
            val t = Azioni.ferma(); act.servizio()
            if (t != null) { Vista.traccia = t; Vista.inquadraPts = t.pts.map { GeoPoint(it.lat, it.lon) }; Ui.toast("✅ Salvato: ${km(t.km() * 1000)} in ${tempo(t.durata())}") }
            else Ui.toast("Percorso troppo corto, non salvato")
        }
        VoceDock("⭐", "Preferiti", "Preferiti", Modifier.weight(1f)) { Vista.pannello = "preferiti" }
        VoceDock("〰️", "Percorsi", "Percorsi registrati", Modifier.weight(1f)) { Vista.pannello = "percorsi" }
        VoceDock("🗺️", "Mappa", "Strati e impostazioni", Modifier.weight(1f)) { Vista.pannello = "strati" }
    }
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
            Tasto("🧭 Portami qui", "Portami qui", Modifier.weight(1f), Blu) { Guida.calcola(Luogo(nome, "", p.latitude, p.longitude, "📌")) }
            Tasto("⭐ Salva", "Salva nei preferiti") { NuovoPref.punto = Luogo(nome, "", p.latitude, p.longitude, "⭐") }
            Tasto("✖", "Chiudi") { Vista.tocco = null }
        }
    }
    NuovoPrefDialog()
}

@Composable
fun SchedaPosto(l: Luogo) {
    val ctx = LocalContext.current
    Scheda {
        Text("${l.e} ${l.nome}", color = Testo, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (l.dett.isNotBlank()) Text(l.dett, color = Grigio, fontSize = 13.sp, maxLines = 2)
        Store.pos?.let { Text("a ${km(metri(it.latitude, it.longitude, l.lat, l.lon))} da te", color = Grigio, fontSize = 13.sp) }
        l.orari?.let { Text("🕒 $it", color = Grigio, fontSize = 13.sp) }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tasto("🧭 Portami qui", "Portami qui", Modifier.weight(1f), Blu) { Guida.calcola(l) }
            Tasto("⭐", "Salva nei preferiti") { NuovoPref.punto = l }
            Tasto("📤", "Manda il posto") { Azioni.condividiPosto(ctx, l.nome, l.lat, l.lon) }
            l.tel?.let { t -> Tasto("📞", "Chiama") { try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:$t"))) } catch (_: Exception) {} } }
            Tasto("✖", "Chiudi") { Vista.scelto = null }
        }
    }
    NuovoPrefDialog()
}

@Composable
fun SchedaPercorso(act: MainActivity) {
    val ante = Guida.anteprima
    val meta = Guida.meta
    Scheda {
        Text("🏁 ${meta?.nome ?: "Destinazione"}", color = Testo, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((m, t) in listOf("piedi" to "🚶 A piedi", "bici" to "🚲 Bici", "auto" to "🚗 Auto")) {
                Tasto(t, t, Modifier.weight(1f), if (Store.d.modo == m) Blu else Carta2) {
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
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (ante != null) Tasto("▶ Avvia", "Avvia la navigazione", Modifier.weight(1f), Verde) {
                act.chiediPermessi { Vista.tocco = null; Vista.scelto = null; Vista.segui = true; Guida.avvia(); act.servizio() }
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
    val min = Guida.minutiRestanti()
    val arrivo = java.text.SimpleDateFormat("HH:mm", java.util.Locale.ITALIAN).format(java.util.Date(System.currentTimeMillis() + min * 60000))
    Scheda {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("$min min · ${km(Guida.resto)}", color = Testo, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Arrivo alle $arrivo · ${(Store.velo * 3.6f).roundToInt()} km/h", color = Grigio, fontSize = 13.sp)
            }
            Tasto(if (Store.d.voce) "🔊" else "🔇", "Voce") { Store.d.voce = !Store.d.voce; Store.salva(); if (!Store.d.voce) Voce.zitto() }
            Spacer(Modifier.width(8.dp))
            Tasto("✖ Fine", "Fine navigazione", col = Rosso) { Guida.ferma(); act.servizio() }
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

fun scegli(l: Luogo) { Vista.pannello = null; Vista.tocco = null; Vista.scelto = l; Vista.segui = false; Vista.vaiA = GeoPoint(l.lat, l.lon) }

@Composable
fun Cerca() {
    var q by remember { mutableStateOf("") }
    var trovati by remember { mutableStateOf<List<Luogo>?>(null) }
    val fr = remember { FocusRequester() }
    val io = Store.pos ?: GeoPoint(Store.d.ultimaLat, Store.d.ultimaLon)
    fun vai() {
        val t = q.trim(); if (t.isEmpty()) return
        Vista.cercando = true; trovati = null
        Guida.scope.launch {
            val pf = Store.d.preferiti.filter { it.nome.contains(t, true) }.map { Luogo(it.nome, "Preferito", it.lat, it.lon, it.e) }
            trovati = pf + Rete.cerca(t, io.latitude, io.longitude); Vista.cercando = false
        }
    }
    fun categoria(c: Categoria) = cercaVicino(c)
    LaunchedEffect(Unit) { try { fr.requestFocus() } catch (_: Exception) {} }
    Pannello("Cerca") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(q, { q = it }, Modifier.weight(1f).focusRequester(fr).semantics { contentDescription = "Indirizzo o nome del posto" },
                placeholder = { Text("Indirizzo, posto, paese…") }, singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { vai() }))
            Spacer(Modifier.width(8.dp))
            Tasto("Cerca", "Avvia la ricerca", col = Blu) { vai() }
        }
        Spacer(Modifier.height(10.dp))
        Text("Qui vicino", color = Grigio, fontSize = 13.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (c in CATEGORIE) Tasto("${c.e} ${c.t}", c.t, col = Carta2) { categoria(c) }
        }
        if (Vista.cercando) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 6.dp))
        val lista = trovati
        LazyColumn(Modifier.fillMaxSize()) {
            if (lista != null) {
                if (lista.isEmpty()) item { Text("Non ho trovato niente. Prova a scrivere anche il paese.", color = Grigio, modifier = Modifier.padding(8.dp)) }
                items(lista) { l -> Riga(l.e, l.nome, listOf(l.dett, km(metri(io.latitude, io.longitude, l.lat, l.lon))).filter { it.isNotBlank() }.joinToString(" · "), { Vista.risultati = lista; scegli(l) }) }
            } else {
                val rec = Store.d.recenti.toList()
                if (rec.isNotEmpty()) item { Text("Ultime mete", color = Grigio, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp)) }
                items(rec) { r -> Riga("🕒", r.nome, km(metri(io.latitude, io.longitude, r.lat, r.lon)), { scegli(Luogo(r.nome, "", r.lat, r.lon, r.e)) }) }
            }
        }
    }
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
                        Box(Modifier.size(40.dp).clip(CircleShape).background(if (x == e) Blu else Carta2).clickable { e = x }, contentAlignment = Alignment.Center) { Text(x, fontSize = 18.sp) }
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
                    Tasto("🧭", "Portami da ${f.nome}", col = Blu) { Vista.pannello = null; Guida.calcola(Luogo(f.nome, "", f.lat, f.lon, f.e)) }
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
