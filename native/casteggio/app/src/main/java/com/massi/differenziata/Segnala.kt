package com.massi.differenziata

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.util.GeoPoint

/* bozza della segnalazione: resta anche cambiando scheda */
object Bozza {
    var cat by mutableStateOf("")
    var titolo by mutableStateOf("")
    var testo by mutableStateOf("")
    var luogo by mutableStateOf("")
    var lat by mutableStateOf<Double?>(null)
    var lon by mutableStateOf<Double?>(null)
    var foto by mutableStateOf<List<Pair<String, Bitmap>>>(emptyList())
    var invio by mutableStateOf(false)

    fun punto(la: Double, lo: Double, via: String? = null) {
        lat = la; lon = lo
        if (!via.isNullOrBlank()) luogo = via
        else Ui.scope?.launch { Rete.via(la, lo)?.let { luogo = it } }
    }
    fun svuota() { cat = ""; titolo = ""; testo = ""; luogo = ""; lat = null; lon = null; foto = emptyList() }
}

@Composable
fun SegnalaTab(act: MainActivity) {
    Store.ver.intValue   // se cambiano i dati si ridisegna subito (25/12: restavano le scritte di prima)
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var nome by remember { mutableStateOf(Store.d.nome) }
    var cercaVia by remember { mutableStateOf(false) }

    fun aggiungi(l: List<android.net.Uri>) {
        if (l.isEmpty()) return
        scope.launch {
            val nuove = withContext(Dispatchers.IO) { l.mapNotNull { Azioni.fotoDataUrl(ctx, it) } }
            val tot = (Bozza.foto + nuove)
            if (tot.size > 4) Ui.toast("Massimo 4 foto")
            Bozza.foto = tot.take(4)
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("➕ Nuova segnalazione", color = cs.onSurface, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Testo("Sarà visibile a tutti nell'archivio pubblico di Casteggio Pulita.", muto = true, size = 14)

        Scheda {
            Testo("1. Di cosa si tratta?", bold = true)
            CATS.chunked(3).forEach { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    r.forEach { c ->
                        val on = Bozza.cat == c.k
                        Surface(modifier = Modifier.weight(1f).height(84.dp), shape = RoundedCornerShape(16.dp),
                            color = if (on) cs.primary else cs.surfaceContainerHigh, onClick = { Bozza.cat = c.k }) {
                            Column(Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Text(c.e, fontSize = 26.sp)
                                Text(c.t, color = if (on) cs.onPrimary else cs.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, lineHeight = 14.sp,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }
                }
            }
        }

        Scheda {
            Testo("2. Foto (fino a 4)", bold = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bottone("📷 Scatta", Modifier.weight(1f), sec = true) { act.foto(true, ::aggiungi) }
                Bottone("🖼️ Galleria", Modifier.weight(1f), sec = true) { act.foto(false, ::aggiungi) }
            }
            if (Bozza.foto.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bozza.foto.forEachIndexed { k, (_, b) ->
                    Box {
                        Image(b.asImageBitmap(), null, Modifier.size(86.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                        Box(Modifier.align(Alignment.TopEnd).padding(3.dp).size(26.dp).background(Color(0xAA000000), CircleShape)
                            .clickable { Bozza.foto = Bozza.foto.filterIndexed { i, _ -> i != k } }.semantics { contentDescription = "Togli foto" },
                            contentAlignment = Alignment.Center) { Text("✕", color = Color.White, fontSize = 13.sp) }
                    }
                }
            }
            Testo("Non fotografare volti o targhe leggibili.", muto = true, size = 13)
        }

        Scheda {
            Testo("3. Racconta", bold = true)
            Campo("Titolo breve", Bozza.titolo, "Es. Cassonetto vetro pieno da giorni") { Bozza.titolo = it.take(120) }
            Campo("Descrizione", Bozza.testo, "Cosa hai visto, da quando, cosa non funziona…", righe = 3) { Bozza.testo = it.take(2000) }
        }

        Scheda {
            Testo("4. Dove", bold = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bottone("📍 Sono qui", Modifier.weight(1f), sec = true) { act.dovesono { la, lo -> Bozza.punto(la, lo) } }
                Bottone("🔎 Cerca via", Modifier.weight(1f), sec = true) { cercaVia = true }
            }
            Testo("Oppure tocca la mappa (anche il segnaposto si sposta toccando).", muto = true, size = 13)
            val p = if (Bozza.lat != null) GeoPoint(Bozza.lat!!, Bozza.lon!!) else null
            var pm by remember { mutableStateOf<org.osmdroid.views.MapView?>(null) }
            LaunchedEffect(pm, Bozza.lat, Bozza.lon) { val m = pm ?: return@LaunchedEffect; if (p != null) { if (m.zoomLevelDouble < 16) m.controller.setZoom(17.0); m.controller.animateTo(p) } }
            Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, cs.outline, RoundedCornerShape(14.dp))) {
                OsmMap(Modifier.fillMaxSize(), centro = p ?: CENTRO, zoom = if (p != null) 17.0 else 14.0, onReady = { pm = it },
                    onTap = { g -> Bozza.punto(g.latitude, g.longitude) }) { m ->
                    p?.let { m.overlays.add(pin(m, it.latitude, it.longitude, cat(Bozza.cat.ifBlank { "altro" }).e, 0xFFEA580C, 38, onClick = null)) }
                }
            }
            Campo("Via / piazza / frazione", Bozza.luogo, "Es. Via Emilia 12, Casteggio") { Bozza.luogo = it.take(200) }
        }

        Scheda {
            Campo("Il tuo nome (facoltativo)", nome, "Anonimo") { nome = it.take(40) }
        }

        Bottone(if (Bozza.invio) "Invio in corso…" else "📤 Pubblica segnalazione", Modifier.fillMaxWidth().height(56.dp), enabled = !Bozza.invio) {
            if (Bozza.cat.isBlank()) { Ui.toast("Scegli di cosa si tratta (punto 1)"); return@Bottone }
            if (Bozza.testo.isBlank() && Bozza.foto.isEmpty()) { Ui.toast("Scrivi qualcosa o metti una foto"); return@Bottone }
            Store.d.nome = nome.trim(); Store.salva()
            Bozza.invio = true
            scope.launch {
                val b = JsonObject().apply {
                    addProperty("action", "add"); addProperty("categoria", Bozza.cat); addProperty("titolo", Bozza.titolo.trim())
                    addProperty("testo", Bozza.testo.trim()); addProperty("luogo", Bozza.luogo.trim()); addProperty("nome", nome.trim())
                    Bozza.lat?.let { addProperty("lat", it) }; Bozza.lon?.let { addProperty("lng", it) }
                    add("foto", JsonArray().apply { Bozza.foto.forEach { add(it.first) } })
                }
                val (it, err) = Rete.azione(b)
                Bozza.invio = false
                if (it != null) { Store.aggiorna(it); Store.mia(it); Bozza.svuota(); Ui.toast("✅ Pubblicata! Grazie 💚"); Ui.tab = 1; Store.aperta = it.id }
                else Ui.toast(err ?: "Invio non riuscito")
            }
        }
        if (Bozza.cat.isNotBlank() || Bozza.testo.isNotBlank() || Bozza.foto.isNotEmpty())
            TextButton({ Ui.chiedi("Cancellare la bozza?") { Bozza.svuota() } }, Modifier.align(Alignment.CenterHorizontally)) { Text("🗑️ Cancella bozza", color = cs.onSurfaceVariant) }
        Spacer(Modifier.height(20.dp))
    }

    if (cercaVia) CercaVia({ cercaVia = false }) { l -> Bozza.punto(l.lat, l.lon, listOf(l.nome, l.dett.substringBefore(",")).filter { it.isNotBlank() }.joinToString(", ")); cercaVia = false }
}

@Composable
fun CercaVia(onClose: () -> Unit, onScelta: (Luogo) -> Unit) {
    val cs = MaterialTheme.colorScheme
    var q by remember { mutableStateOf("") }
    var l by remember { mutableStateOf<List<Luogo>>(emptyList()) }
    LaunchedEffect(q) {
        if (q.trim().length < 3) { l = emptyList(); return@LaunchedEffect }
        kotlinx.coroutines.delay(450)
        val io = Mappa.io   // lontano da Casteggio si cerca intorno a dove sei (Massi era a Voghera)
        if (io != null && dist(doubleArrayOf(io.latitude, io.longitude), doubleArrayOf(CENTRO.latitude, CENTRO.longitude)) > 4) { l = Rete.cercaLuoghi(q.trim(), io.latitude, io.longitude); return@LaunchedEffect }
        l = Rete.cercaLuoghi(q.trim() + " Casteggio", CENTRO.latitude, CENTRO.longitude).ifEmpty { Rete.cercaLuoghi(q.trim(), CENTRO.latitude, CENTRO.longitude) }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("🔎 Cerca la via", color = cs.onSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Campo("Via o luogo", q, "Es. via Torino") { q = it }
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    l.forEach { x -> Riga(x.e, x.nome, x.dett) { onScelta(x) } }
                }
            }
        },
        confirmButton = { TextButton(onClose) { Text("Chiudi") } },
    )
}
