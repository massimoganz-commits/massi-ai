@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.massi.nav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint

fun preferito(nome: String) = Store.d.preferiti.firstOrNull { it.nome.equals(nome, true) }

/* foglio in basso: dove sei, che tempo fa, Casa, Lavoro e ultime mete */
@Composable
fun FoglioCasa() {
    @Suppress("UNUSED_VARIABLE") val v = Store.ver.intValue
    val pos = Store.pos
    var via by remember { mutableStateOf<String?>(null) }
    var viaDi by remember { mutableStateOf<GeoPoint?>(null) }
    var aperto by remember { mutableStateOf(true) }
    // la via si richiede solo se ti sei spostato di 150 metri
    val vicino = pos != null && viaDi != null && metri(pos.latitude, pos.longitude, viaDi!!.latitude, viaDi!!.longitude) < 150
    LaunchedEffect(pos != null, vicino) {
        while (pos != null && !vicino) { delay(1500); val v0 = Rete.via(pos.latitude, pos.longitude); if (v0 != null) { via = v0; viaDi = pos; break }; delay(30000) }
    }
    LaunchedEffect(pos != null) { while (true) { val p = Store.pos ?: GeoPoint(Store.d.ultimaLat, Store.d.ultimaLon); Meteo.carica(p.latitude, p.longitude); delay(5 * 60000) } }
    val m = Meteo.ora
    Column(Modifier.fillMaxWidth().shadow(10.dp, RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp)).background(Carta).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { aperto = !aperto }.semantics { contentDescription = if (aperto) "Riduci il foglio" else "Apri il foglio" }.padding(vertical = 4.dp)) {
                Text(if (pos == null) "Ti sto cercando" else "Sei qui", color = Grigio, fontSize = 12.sp)
                Text(if (pos == null) Store.gpsTxt else via ?: "Cerco la via…", color = Testo, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(10.dp))
            Row(Modifier.clip(RoundedCornerShape(16.dp)).background(Carta2).clickable { Vista.pannello = "meteo" }.semantics { contentDescription = "Che tempo fa" }.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(m?.e ?: "🌡️", fontSize = 20.sp); Spacer(Modifier.width(8.dp))
                Text(m?.let { "${it.gradi}°" } ?: "–", color = Testo, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                m?.aria?.let { Spacer(Modifier.width(8.dp)); Box(Modifier.size(10.dp).clip(CircleShape).background(Color(Meteo.aria(it).second))) }
            }
        }
        AnimatedVisibility(aperto) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Scorciatoia("🏠", "Casa"); Scorciatoia("💼", "Lavoro")
                preferito("Parcheggio")?.let { p -> Meta("🅿️", "Parcheggio", km(metri(pos?.latitude ?: Store.d.ultimaLat, pos?.longitude ?: Store.d.ultimaLon, p.lat, p.lon)), "Torna al parcheggio",
                    { Store.d.preferiti.removeAll { it.nome == "Parcheggio" }; Store.salva(); Ui.toast("Parcheggio tolto") }) { Guida.calcola(Luogo("Parcheggio", "", p.lat, p.lon, "🅿️"), "piedi") } }
                for (r in Store.d.recenti.take(5)) Meta("🕒", r.nome, km(metri(pos?.latitude ?: Store.d.ultimaLat, pos?.longitude ?: Store.d.ultimaLon, r.lat, r.lon)), "Ultima meta ${r.nome}", {}) {
                    Guida.calcola(Luogo(r.nome, "", r.lat, r.lon, r.e))
                }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun Scorciatoia(e: String, nome: String) {
    val p = preferito(nome)
    fun imposta() { Vista.imposta = nome; Vista.pannello = "cerca" }
    val io = Store.pos ?: GeoPoint(Store.d.ultimaLat, Store.d.ultimaLon)
    Meta(e, nome, if (p == null) "Tocca e scegli dov'è" else km(metri(io.latitude, io.longitude, p.lat, p.lon)), if (p == null) "Imposta $nome" else "Portami a $nome", { imposta() }) {
        if (p == null) imposta() else Guida.calcola(Luogo(p.nome, "Preferito", p.lat, p.lon, p.e))
    }
}

@Composable
private fun Meta(e: String, t: String, s: String, desc: String, lungo: () -> Unit, onClick: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(16.dp)).background(Carta2).combinedClickable(onLongClick = lungo, onClick = onClick).semantics { contentDescription = desc }.padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(e, fontSize = 18.sp); Spacer(Modifier.width(8.dp))
        Column(Modifier.widthIn(max = 170.dp)) {
            Text(t, color = Testo, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(s, color = Grigio, fontSize = 12.sp, maxLines = 1)
        }
    }
}

@Composable
fun MeteoPannello() {
    val m = Meteo.ora
    val io = Store.pos ?: GeoPoint(Store.d.ultimaLat, Store.d.ultimaLon)
    LaunchedEffect(Unit) { Meteo.carica(io.latitude, io.longitude, m == null) }
    Pannello("Che tempo fa") {
        if (m == null) { Text(if (Meteo.errore) "Il meteo non risponde. Controlla internet e riprova." else "Guardo il cielo…", color = Grigio, fontSize = 16.sp); return@Pannello }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Color(0xFF1E2A55), Color(0xFFC2410C)))).padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(m.e, fontSize = 52.sp); Spacer(Modifier.width(14.dp))
                Column { Text("${m.gradi}°", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold); Text(m.t, color = Color.White, fontSize = 16.sp) }
            }
            Text("Vento ${m.vento} km/h" + (m.aria?.let { ", ${Meteo.aria(it).first.lowercase()} ($it)" } ?: ""), color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(top = 10.dp))
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(Modifier.weight(1f)) {
            items(m.ore) { o ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(Carta).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(o.h, color = Grigio, fontSize = 15.sp, modifier = Modifier.width(58.dp)); Text(o.e, fontSize = 22.sp); Spacer(Modifier.width(12.dp))
                    Text(o.t, color = Testo, fontSize = 15.sp, modifier = Modifier.weight(1f), maxLines = 1)
                    if (o.pioggia > 0) Text("💧 ${o.pioggia}%", color = Grigio, fontSize = 14.sp)
                    Text("${o.gradi}°", color = Testo, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 14.dp))
                }
            }
        }
        Text("Dati: open-meteo.com", color = Grigio, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

/* ---------- cerca: suggerimenti mentre scrivi, civici, voce ---------- */
@Composable
fun Cerca(act: MainActivity) {
    @Suppress("UNUSED_VARIABLE") val v = Store.ver.intValue
    var q by remember { mutableStateOf("") }
    var trovati by remember { mutableStateOf<List<Luogo>?>(null) }
    var finita by remember { mutableStateOf(false) }          // ricerca completa conclusa (non solo suggerimenti)
    var senzaRete by remember { mutableStateOf(false) }
    var cercato by remember { mutableStateOf("") }            // ultimo testo cercato col tasto: niente suggerimenti sopra
    val lavoro = remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val fr = remember { FocusRequester() }
    val tastiera = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val io = Store.pos ?: GeoPoint(Store.d.ultimaLat, Store.d.ultimaLon)
    fun miei(t: String) = Store.d.preferiti.filter { it.nome.contains(t, true) }.map { Luogo(it.nome, "Preferito", it.lat, it.lon, it.e) }
    fun vai() {
        val t = q.trim(); if (t.isEmpty()) return
        tastiera?.hide(); cercato = t
        lavoro.value?.cancel(); Vista.cercando = true; trovati = null; finita = false; senzaRete = false; Store.cercato(t)
        lavoro.value = Guida.scope.launch {
            val e = Indirizzi.cerca(t, io.latitude, io.longitude) { trovati = miei(t) + it }
            trovati = miei(t) + e.lista; senzaRete = e.errore; finita = true; Vista.cercando = false
        }
    }
    LaunchedEffect(Unit) { if (Vista.daCercare == null) try { fr.requestFocus() } catch (_: Exception) {} }
    val da = Vista.daCercare
    LaunchedEffect(da) { if (da != null) { q = da; Vista.daCercare = null; vai() } }
    LaunchedEffect(q) {
        val t = q.trim()
        if (t == cercato) return@LaunchedEffect
        lavoro.value?.cancel(); Vista.cercando = false; finita = false
        if (t.length < 3) { trovati = null; return@LaunchedEffect }
        delay(450)
        Indirizzi.suggerisci(t, io.latitude, io.longitude) { trovati = miei(t) + it }
    }
    DisposableEffect(Unit) { onDispose { Vista.imposta = null; Vista.tappa = false; lavoro.value?.cancel(); Vista.cercando = false } }
    Pannello(if (Vista.tappa) "Dove ti fermi?" else when (Vista.imposta) { null -> "Cerca"; "Casa" -> "Dov'è casa?"; else -> "Dove lavori?" }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(q, { q = it }, Modifier.weight(1f).focusRequester(fr).semantics { contentDescription = "Indirizzo o nome del posto" },
                placeholder = { Text("Via e numero, posto, paese") }, singleLine = true, shape = RoundedCornerShape(18.dp),
                trailingIcon = {
                    if (q.isEmpty()) Box(Modifier.size(44.dp).clip(CircleShape).clickable { act.detta { Vista.daCercare = it } }.semantics { contentDescription = "Cerca a voce" }, contentAlignment = Alignment.Center) { Text("🎤", fontSize = 18.sp) }
                    else Box(Modifier.size(44.dp).clip(CircleShape).clickable { q = ""; cercato = ""; trovati = null; finita = false }.semantics { contentDescription = "Cancella il testo" }, contentAlignment = Alignment.Center) { Text("✕", color = Grigio, fontSize = 18.sp) }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { vai() }))
            Spacer(Modifier.width(8.dp))
            Tasto("Cerca", "Avvia la ricerca", col = Primo) { vai() }
        }
        val lista = trovati
        if (lista == null && Vista.imposta == null && !Vista.tappa) {
            Spacer(Modifier.height(10.dp))
            Text("Qui vicino", color = Grigio, fontSize = 13.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (c in CATEGORIE) Tasto("${c.e} ${c.t}", c.t, col = Carta2) { cercaVicino(c) }
            }
        }
        if (Vista.cercando) LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp), color = Primo) else Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            if (lista != null) {
                val manca = if (finita) Indirizzi.mancaCivico(q, lista) else null
                if (manca != null) item { Text("Il numero $manca non è segnato su nessuna mappa che conosco: ecco la via.", color = Testo, fontSize = 14.sp,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(14.dp)).background(Ambra.copy(alpha = 0.2f)).padding(12.dp)) }
                if (lista.isEmpty() && finita) item {
                    Column(Modifier.padding(8.dp)) {
                        Text(if (senzaRete) "Non riesco a collegarmi ai servizi delle mappe. Controlla internet e riprova." else "Nessun posto con questo nome. Controlla come è scritto, o aggiungi il paese.", color = Testo, fontSize = 16.sp)
                        if (senzaRete) { Spacer(Modifier.height(10.dp)); Tasto("Riprova", "Riprova la ricerca", col = Primo) { vai() } }
                    }
                }
                items(lista) { l -> Riga(l.e, l.nome, listOf(km(metri(io.latitude, io.longitude, l.lat, l.lon)), l.dett).filter { it.isNotBlank() }.joinToString(" · "), { tastiera?.hide(); Vista.risultati = if (Vista.imposta == null && !Vista.tappa) lista else emptyList(); scegli(l) }) }
            } else {
                if (!Vista.tappa) item { Riga("👆", "Scegli sulla mappa", "Tocca il punto dove vuoi andare", { tastiera?.hide(); Vista.pannello = null; Ui.toast("Tocca un punto sulla mappa") }) }
                val rec = Store.d.recenti.toList()
                if (rec.isNotEmpty()) item { Text("Ultime mete", color = Grigio, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp)) }
                items(rec) { r -> Riga("🕒", r.nome, km(metri(io.latitude, io.longitude, r.lat, r.lon)), { tastiera?.hide(); scegli(Luogo(r.nome, "", r.lat, r.lon, r.e)) }) }
                val cro = Store.d.cronologia.toList()
                if (cro.isNotEmpty()) item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                        Text("Ricerche recenti", color = Grigio, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text("Cancella", color = Primo, fontSize = 13.sp, modifier = Modifier.clickable { Store.d.cronologia.clear(); Store.salva() }.semantics { contentDescription = "Cancella la cronologia" }.padding(6.dp))
                    }
                }
                items(cro) { c -> Riga("🔎", c, "", { q = c; vai() }) }
            }
        }
    }
}
