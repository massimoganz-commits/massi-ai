package com.massi.nav

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.osmdroid.util.GeoPoint
import java.util.Locale
import kotlin.math.roundToInt

/* 24/12: funzioni in più (Massi: "tutte le funzioni possibili"). Solo aggiunte: la registrazione del percorso non passa di qui. */

/* ---------- limite di velocità della strada (OpenStreetMap), solo mentre guidi in auto ---------- */
object Limite {
    var kmh by mutableStateOf<Int?>(null)
    private var dove: GeoPoint? = null
    private var avvisato = 0

    private fun leggi(s: String): Int? = s.trim().toIntOrNull() ?: when (s.substringAfter(":").lowercase(Locale.ROOT)) { "urban" -> 50; "rural" -> 90; "trunk" -> 110; "motorway" -> 130; else -> null }

    suspend fun segui() {
        kmh = null; dove = null; avvisato = 0
        while (true) {
            val p = Store.pos
            if (p != null && Guida.perc?.modo == "auto" && (dove == null || metri(dove!!.latitude, dove!!.longitude, p.latitude, p.longitude) > 250)) {
                dove = p
                val j = withContext(Dispatchers.IO) { Rete.chiediOverpass("[out:json][timeout:6];way(around:20,${p.latitude},${p.longitude})[highway][maxspeed];out tags 4;") }
                if (j != null) kmh = j.getAsJsonArray("elements")?.mapNotNull { it.asJsonObject.getAsJsonObject("tags")?.get("maxspeed")?.asString?.let { s -> leggi(s) } }?.firstOrNull()
                Log.w("Nav", "limite: $kmh")
            }
            val l = kmh; val v = (Store.velo * 3.6f).roundToInt()
            if (l != null && v > l + 5 && avvisato != l && !Guida.demo) { avvisato = l; Voce.di("Attento, qui il limite è $l") }
            if (l != null && v <= l) avvisato = 0
            delay(3000)
        }
    }
}

@Composable
fun CartelloLimite() {
    val l = Limite.kmh ?: return
    val oltre = (Store.velo * 3.6f).roundToInt() > l
    Box(Modifier.size(58.dp).shadow(6.dp, CircleShape).clip(CircleShape).background(if (oltre) Color(0xFFFFE4E6) else Color.White).border(6.dp, Color(0xFFDC2626), CircleShape)
        .semantics { contentDescription = "Limite di velocità $l" }, contentAlignment = Alignment.Center) { Text("$l", color = Color.Black, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
}

/* ---------- strade alternative, tappe, elenco delle svolte ---------- */
@Composable
fun StradeETappe() {
    val alt = Guida.alternative; val ante = Guida.anteprima; val tappe = Guida.tappe
    if (alt.size > 1) Row(Modifier.fillMaxWidth().padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        alt.forEachIndexed { i, p ->
            val scelta = p === ante
            Column(Modifier.clip(RoundedCornerShape(16.dp)).background(if (scelta) Primo.copy(alpha = 0.18f) else Carta2).clickable { Guida.scegliStrada(p) }
                .semantics { contentDescription = "Strada ${i + 1}" }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text(if (i == 0) "Consigliata" else "Strada ${i + 1}", color = if (scelta) Primo else Grigio, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("${tempo((p.durata * 1000).toLong())}, ${km(p.dist)}", color = Testo, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
    if (tappe.isNotEmpty()) Column(Modifier.padding(top = 8.dp)) {
        tappe.forEachIndexed { i, t ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("🚩 ${i + 1}. ${t.nome}", color = Testo, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Box(Modifier.size(40.dp).clip(CircleShape).clickable { Guida.togliTappa(i) }.semantics { contentDescription = "Togli la tappa ${t.nome}" }, contentAlignment = Alignment.Center) { Text("✕", color = Grigio, fontSize = 16.sp) }
            }
        }
    }
    if (ante != null) Row(Modifier.fillMaxWidth().padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (tappe.size < 8) Tasto("🚩 Aggiungi tappa", "Aggiungi una tappa") { Vista.tappa = true; Vista.pannello = "cerca" }
        Tasto("📋 Tutte le svolte", "Tutte le svolte") { Vista.pannello = "svolte" }
        if (Store.d.modo == "auto") Tasto(if (Store.d.noAutostrada) "🛣️ Senza autostrada ✓" else "🛣️ Evita l'autostrada", "Evita l'autostrada") {
            Store.d.noAutostrada = !Store.d.noAutostrada; Store.salva(); Guida.meta?.let { Guida.calcola(it) }
        }
    }
}

@Composable
fun Svolte() {
    val p = Guida.perc ?: Guida.anteprima
    Pannello("Tutte le svolte") {
        if (p == null) { Text("Nessun percorso", color = Grigio); return@Pannello }
        Text("${km(p.dist)}, ${tempo((p.durata * 1000).toLong())}", color = Testo, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            itemsIndexed(p.passi) { i, s ->
                Riga(s.freccia, s.testo, if (s.dist > 0) "poi avanti per ${km(s.dist)}" else "", { Vista.pannello = null; Vista.segui = false; Vista.vaiA = GeoPoint(s.lat, s.lon) }) {
                    if (Guida.attiva && i == Guida.idx) Text("adesso", color = Primo, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

fun mandaArrivo(ctx: Context) {
    val p = Store.pos ?: return
    val ora = java.text.SimpleDateFormat("HH:mm", Locale.ITALIAN).format(java.util.Date(System.currentTimeMillis() + Guida.minutiRestanti() * 60000))
    val t = "Arrivo verso le $ora a ${Guida.meta?.nome ?: "destinazione"} (mancano ${km(Guida.resto)}).\nAdesso sono qui: https://maps.google.com/?q=${String.format(Locale.US, "%.6f,%.6f", p.latitude, p.longitude)}"
    try { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Manda quando arrivo").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
}

/* ---------- parcheggio ---------- */
fun parcheggia() {
    val p = Store.pos ?: run { Ui.toast("Aspetto il GPS…"); return }
    Store.d.preferiti.removeAll { it.nome == "Parcheggio" }
    Store.d.preferiti.add(Preferito(System.currentTimeMillis(), "Parcheggio", "🅿️", p.latitude, p.longitude)); Store.salva()
    Ui.toast("🅿️ Me lo ricordo: lo trovi in basso, accanto a Casa")
}

/* ---------- misura una distanza ---------- */
@Composable
fun SchedaMisura(l: List<GeoPoint>) {
    val tot = (1 until l.size).sumOf { metri(l[it - 1].latitude, l[it - 1].longitude, l[it].latitude, l[it].longitude) }
    Scheda {
        Text(if (l.size < 2) "📏 Tocca ${if (l.isEmpty()) "il primo punto" else "il punto dopo"}" else "📏 ${km(tot)}", color = Testo, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("In linea d'aria, tra i punti che tocchi", color = Grigio, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tasto("Togli l'ultimo", "Togli l'ultimo punto", Modifier.weight(1f)) { if (l.isNotEmpty()) Vista.misura = l.dropLast(1) }
            Tasto("Fine", "Fine misura", Modifier.weight(1f), Primo) { Vista.misura = null }
        }
    }
}
