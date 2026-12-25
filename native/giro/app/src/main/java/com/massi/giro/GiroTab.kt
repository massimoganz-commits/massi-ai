package com.massi.giro

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint

@Composable
fun GiroTab(act: MainActivity) {
    val ctx = LocalContext.current
    Store.ver.intValue
    val cur = Store.d.cur
    val ult = Store.ultimo
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        pending?.invoke(); pending = null
    }
    fun conPermessi(fn: () -> Unit) {
        val need = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION); add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }.filter { ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED }
        if (need.isEmpty()) fn() else { pending = fn; perm.launch(need.toTypedArray()) }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp, 12.dp, 14.dp, 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text(buildString { append("Giro") }, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                Piccolo("Il diario del giro porta a porta: un tocco per segnare, il resoconto pronto a fine turno. E ti avvisa quando passi dove ci sono stati problemi.")
            }
        }
        item { DiarioAlbum() }
        when {
            cur != null -> item { SezioneGiro(act, cur) }
            ult != null -> item { SezioneFine(ult) }
            else -> item {
                SezioneInizio { com, mat, mez, con ->
                    conPermessi { Store.inizia(com, mat, mez, con); act.avviaServizio() }
                }
            }
        }
        if (cur == null) item { PosizionePronta(act); Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { TastiMemoria() } }
        item { Storico() }
        item {
            Piccolo(
                "Tutto resta sul telefono. Le foto servono per il materiale e i contenitori: non fotografare persone né targhe. Gli indirizzi vengono da OpenStreetMap.",
                Modifier.padding(top = 12.dp),
            )
        }
    }
}

@Composable
fun SezioneInizio(onParti: (String, String, String, String) -> Unit) {
    val v = Store.ver.intValue
    val u = Store.d.ultimi ?: Ultimi()
    val tutti = remember(v) { COMUNI + (Store.d.comExtra ?: emptyList()).filter { it !in COMUNI } }
    var com by rememberSaveable { mutableStateOf(u.com?.takeIf { it in tutti } ?: COMUNI[0]) }
    var altro by rememberSaveable { mutableStateOf("") }
    var mat by rememberSaveable { mutableStateOf(u.mat ?: MATERIALI[0]) }
    var mez by rememberSaveable { mutableStateOf(u.mez ?: "") }
    var con by rememberSaveable { mutableStateOf(u.con ?: "") }
    val scelto = if (com == "__altro") altro.trim() else com
    val noti = remember(scelto, v) { if (scelto.isBlank()) 0 else Store.puntiNoti(scelto).size }
    Riquadro {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Scelta("Comune", com, tutti.map { it to it } + ("__altro" to "Altro comune…"), Modifier.weight(1f)) { com = it }
            Scelta("Raccolta", mat, MATERIALI.map { it to it }, Modifier.weight(1f)) { mat = it }
        }
        if (com == "__altro") Campo("Nome del comune", altro, "es. Codevilla") { altro = it.take(40) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Campo("Mezzo", mez, "es. Porter 12", Modifier.weight(1f)) { mez = it.take(30) }
            Campo("Con chi", con, "es. Luca", Modifier.weight(1f)) { con = it.take(40) }
        }
        Grande("▶  Inizia il giro") {
            if (scelto.isBlank()) Ui.toast("Scrivi il nome del comune") else onParti(scelto, mat, mez.trim(), con.trim())
        }
        if (noti > 0) Piccolo("📍 Per $scelto conosco ${if (noti == 1) "1 punto" else "$noti punti"} con problemi: ti avviso quando ci passi.")
    }
}

@Composable
fun SezioneGiro(act: MainActivity, g: Giro) {
    val ctx = LocalContext.current
    Store.ver.intValue
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(g.id) { while (true) { delay(10000); tick++ } }
    var segui by remember { mutableStateOf(true) }
    var tap by remember { mutableStateOf<GeoPoint?>(null) }
    var slSel by remember { mutableStateOf<Segnalibro?>(null) }
    val voce = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val t = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (t.isNullOrBlank()) Ui.toast("Non ho sentito, riprova") else Store.scheda = capisci(t)
    }
    tick.let { }
    val pausa = g.inPausa != null
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${g.mat} · ${g.com}", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Piccolo("Dalle ${ora(g.inizio)} · ${hm(g.durMin())} di lavoro · ${f1(g.km())} km" + (if (!g.mez.isNullOrBlank()) " · ${g.mez}" else ""))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pallino(when (Store.gpsOk) { true -> Verde; false -> Rosso; else -> MaterialTheme.colorScheme.onSurfaceVariant })
                Piccolo(Store.gpsTxt)
            }
        }
        Box {
            OsmMap(
                Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(18.dp)),
                onTap = { segui = false; tap = it },
                onDrag = { segui = false },
                onLong = { Store.nuovoSegnalibro = it to "" },
            ) { mv ->
                Store.ver.intValue
                val cur = Store.d.cur ?: return@OsmMap
                segnalibriSullaMappa(mv) { slSel = it }
                val pts = (cur.path ?: emptyList<DoubleArray>()).map { GeoPoint(it[0], it[1]) }
                if (pts.size > 1) mv.overlays.add(linea(mv, pts, 0xFF7ED957.toInt(), 5f))
                for (c in Store.noti) mv.overlays.add(punto(mv, c.lat, c.lon, 0, 7, 0xFFF59E0B.toInt(), pieno = false))
                cur.soste?.forEach { s -> mv.overlays.add(punto(mv, s.lat, s.lon, 0xFF8A5CF6.toInt(), 6) { Ui.toast("⏱️ Fermo dalle ${ora(s.da)} alle ${ora(s.a)}") }) }
                cur.mem?.forEach { m -> if (m.lat != null && m.lon != null) mv.overlays.add(punto(mv, m.lat!!, m.lon!!, 0xFF2EC5E6.toInt(), 6) { Ui.toast("${MEM[m.t]?.first} ${MEM[m.t]?.second} delle ${ora(m.ts)}" + (m.testo?.let { ": $it" } ?: "")) }) }
                for (e in cur.ev) if (e.lat != null && e.lon != null)
                    mv.overlays.add(punto(mv, e.lat!!, e.lon!!, tipo(e.k).col, 8) { Store.scheda = Scheda(e.k, edit = e) })
                val p = Store.pos
                if (p != null) {
                    mv.overlays.add(punto(mv, p.lat, p.lon, 0xFF2563EB.toInt(), 9))
                    if (segui) {
                        if (mv.zoomLevelDouble < 16) mv.controller.setZoom(17.0)
                        mv.controller.setCenter(GeoPoint(p.lat, p.lon))
                    }
                } else if (segui && pts.isNotEmpty()) mv.controller.setCenter(pts.last())
            }
            if (!segui) SmallFloatingActionButton(
                { segui = true }, Modifier.align(Alignment.BottomEnd).padding(10.dp),
                containerColor = Color.White, contentColor = Color(0xFF17251D),
            ) { Text("📍", fontSize = 20.sp) }
        }
        Piccolo("Tocca una via per il nome, segnalare lì o navigare · tieni premuto per salvare un segnalibro ⭐", Modifier.padding(top = 0.dp))

        if (pausa) Surface(
            Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
            color = Verde.copy(alpha = .14f), border = BorderStroke(1.5.dp, Verde),
        ) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("⏸ In pausa dalle ${ora(g.inPausa!!)} (${hm(((System.currentTimeMillis() - g.inPausa!!) / 60000).toInt())})", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Button({ Store.pausa() }, shape = RoundedCornerShape(12.dp)) { Text("▶ Riprendi", fontWeight = FontWeight.ExtraBold) }
            }
        }

        Store.vicino?.let { c ->
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = Giallo.copy(alpha = .16f), border = BorderStroke(1.5.dp, Giallo)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val tipi = c.tipi.entries.sortedByDescending { it.value }.joinToString(", ") { tipo(it.key).t + if (it.value > 1) " ×${it.value}" else "" }
                    Text("⚠️ Qui " + (if (c.n == 1) "c'è stato un problema" else "ci sono stati ${c.n} problemi") + (c.ind?.let { " ($it)" } ?: "") + ": $tipi", fontWeight = FontWeight.SemiBold)
                    Piccolo("Ultima volta ${giorno(c.ult)}" + (c.nota?.let { " · «$it»" } ?: ""))
                    Bottone("✔ Risolto, non avvisarmi più", col = Giallo) { Store.risolviZona(c); Ui.toast("✔ Segnato come risolto") }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Bottone(if (pausa) "▶ Riprendi" else "⏸ Pausa", Modifier.weight(1f)) { Store.pausa() }
            Bottone("🎙️ Dimmi cosa hai trovato", Modifier.weight(1.5f), col = MaterialTheme.colorScheme.primary) {
                try {
                    voce.launch(
                        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT")
                            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Es. «sacco non conforme in via Roma 12»"),
                    )
                } catch (_: Exception) { Ui.toast("Riconoscimento vocale non disponibile") }
            }
        }

        TIPI.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { TastoTipo(it, Modifier.weight(1f)) } }
        }
        Piccolo("Tocca = apri la scheda · Tieni premuto = segna al volo", Modifier.fillMaxWidth(), MaterialTheme.colorScheme.onSurfaceVariant)

        TastiMemoria()

        Titolo2("Segnati oggi")
        if (g.ev.isEmpty()) Piccolo("Tocca un tasto qui sopra quando trovi qualcosa: si apre la scheda con la via già scritta. Se vai di fretta, tienilo premuto e viene segnato al volo.")
        g.ev.asReversed().forEach { e -> RigaEv(e) }

        Bottone("🧭 Vedi il percorso nel navigatore", Modifier.fillMaxWidth(), col = MaterialTheme.colorScheme.primary) { Store.navGiro = g }
        Grande("■  Fine giro", col = Rosso) {
            Ui.chiedi("Chiudere il giro?") {
                Store.chiudi()
                act.fermaServizio()
            }
        }
    }
    tap?.let { TapDialog(it) { tap = null } }
    slSel?.let { SegnalibroDettaglio(it) { slSel = null } }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TastoTipo(t: Tipo, mod: Modifier) {
    Surface(
        mod.heightIn(min = 96.dp).clip(RoundedCornerShape(18.dp)).combinedClickable(
            onClick = { Store.scheda = Scheda(t.k) },
            onLongClick = {
                val e = Store.segna(t.k, Store.pos)
                if (e != null) Ui.toast("⚡ ${t.t} segnato al volo", "Annulla") { Store.elimina(e); Ui.toast("Segnalazione tolta") }
            },
        ),
        shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(t.e, fontSize = 30.sp)
            Text(t.t, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
fun RigaEv(e: Ev) {
    val ctx = LocalContext.current
    val t = tipo(e.k)
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(t.e, fontSize = 24.sp, modifier = Modifier.width(34.dp), textAlign = TextAlign.Center)
        Column(Modifier.weight(1f).clickable { Store.scheda = Scheda(e.k, edit = e) }) {
            Text(t.t + if (e.q() > 1) " ×${e.q()}" else "", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Piccolo(
                ora(e.ts) + (e.ind?.let { " · $it" } ?: if (e.lat != null) " · cerco la via…" else " · senza GPS") +
                    (e.nota?.let { " · $it" } ?: "") + (if (e.f().isNotEmpty()) " · 📷 ${e.f().size}" else "") + " · ✏️ tocca per modificare",
            )
        }
        if (e.f().isNotEmpty()) Foto(e.f()[0], 44.dp)
        Button({ Azioni.inviaUna(ctx, e) }, shape = RoundedCornerShape(10.dp), contentPadding = PaddingValues(10.dp, 6.dp)) { Text("📤 Invia", fontWeight = FontWeight.Bold) }
        TextButton({ Ui.chiedi("Eliminare questa segnalazione?") { Store.elimina(e); Ui.toast("Segnalazione eliminata") } }, contentPadding = PaddingValues(4.dp)) { Text("🗑️", fontSize = 20.sp) }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
}

@Composable
fun SezioneFine(g: Giro) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val testo = remember(g, Store.ver.intValue) { Azioni.testo(g) }
    var mail by remember(g) { mutableStateOf<String?>(null) }
    var scrive by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Titolo2("Resoconto del giro")
        Riquadro {
            Text(testo, fontFamily = FontFamily.Monospace, fontSize = 13.5.sp, lineHeight = 20.sp)
        }
        Grande("📤  Invia (WhatsApp, mail…)") { Azioni.inviaGiro(ctx, g) }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Bottone("Copia testo") { Azioni.copia(ctx, testo) }
            Bottone(if (scrive) "Sto scrivendo…" else "✉️ Email per l'ufficio (AI)", enabled = !scrive) {
                scrive = true
                scope.launch {
                    val r = Geo.emailAI(testo)
                    scrive = false
                    if (r == null) Ui.toast("Email non scritta: serve internet, riprova") else mail = r
                }
            }
            Bottone("🧭 Percorso nel navigatore") { Store.navGiro = g }
        }
        mail?.let { m ->
            Riquadro { Text(m, fontSize = 14.5.sp) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bottone("Invia email") { Azioni.email(ctx, m) }
                Bottone("Copia") { Azioni.copia(ctx, m) }
            }
        }
        Bottone("▶ Nuovo giro", Modifier.fillMaxWidth(), col = MaterialTheme.colorScheme.primary) { Store.ultimo = null }
    }
}

@Composable
fun Storico() {
    Store.ver.intValue
    val l = Store.d.giri.asReversed().take(20)
    if (l.isEmpty()) return
    Column {
        Titolo2("Giri passati")
        l.forEach { g ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (g.ev.isEmpty()) "✅" else "⚠️", fontSize = 22.sp, modifier = Modifier.width(34.dp), textAlign = TextAlign.Center)
                Column(Modifier.weight(1f).clickable {
                    if (Store.d.cur != null) Ui.toast("Prima chiudi il giro in corso") else Store.ultimo = g
                }) {
                    Text("${g.mat} · ${g.com}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Piccolo("${giorno(g.inizio)} · ${hm(g.durMin())} · ${g.ev.size} segnalazioni" + if (g.km() > 0.05) " · ${f1(g.km())} km" else "")
                }
                TextButton({ Store.navGiro = g }, contentPadding = PaddingValues(4.dp)) { Text("🧭", fontSize = 18.sp) }
                TextButton({ Ui.chiedi("Eliminare il giro ${g.mat} di ${giorno(g.inizio)}?") { Store.eliminaGiro(g); Ui.toast("Giro eliminato") } }) {
                    Text("✕", fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
fun NavigatoreDialog(g: Giro) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = { Store.navGiro = null },
        title = { Text("🧭 Percorso nel navigatore") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Piccolo("${g.mat} · ${g.com} · ${f1(g.km())} km, ${(g.path?.size ?: 0)} punti registrati")
                Grande("🗺️ OsmAnd / altro navigatore") { Store.navGiro = null; Azioni.apriNelNavigatore(ctx, g) }
                Piccolo("Apre la traccia intera (file GPX) in OsmAnd, Organic Maps, Locus…, con le segnalazioni come punti.")
                Grande("📍 Google Maps", col = Color(0xFF1A73E8)) { Store.navGiro = null; Azioni.apriInGoogleMaps(ctx, g) }
                Piccolo("Google Maps non legge le tracce: apre il percorso con 8 tappe prese dal giro registrato.")
                Bottone("📤 Condividi il giro (WhatsApp, mail…)", Modifier.fillMaxWidth(), col = MaterialTheme.colorScheme.primary) { Store.navGiro = null; Azioni.condividiGiro(ctx, g) }
                Piccolo("Manda il file del percorso e il link di Google Maps: chi ha Giro e Turni lo apre e lo vede sulla mappa, gli altri con OsmAnd o Maps.")
            }
        },
        confirmButton = { TextButton({ Store.navGiro = null }) { Text("Chiudi") } },
    )
}
