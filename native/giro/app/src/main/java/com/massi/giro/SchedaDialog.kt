package com.massi.giro

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import java.io.File

/* Scheda di una segnalazione: tipo, via e civico già scritti dal GPS, quanti, foto, nota. */
@Composable
fun SchedaDialog(s: Scheda) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val e = s.edit
    val iniz = remember { dividiInd(e?.ind) }
    var k by remember { mutableStateOf(e?.k ?: s.k) }
    var via by remember { mutableStateOf(if (e != null) iniz.first else s.via ?: "") }
    var civ by remember { mutableStateOf(if (e != null) iniz.second else s.civ ?: "") }
    var nota by remember { mutableStateOf(e?.nota ?: s.nota ?: "") }
    var n by remember { mutableIntStateOf(e?.q() ?: 1) }
    val fotos = remember { mutableStateListOf<String>().apply { addAll(e?.f() ?: emptyList()) } }
    val nuove = remember { mutableListOf<String>() }
    val tolte = remember { mutableListOf<String>() }
    val dPos = remember {
        if (e != null) (if (e.lat != null && e.lon != null) Pos(e.lat!!, e.lon!!, e.acc ?: 0) else null)
        else s.pos ?: Store.pos
    }
    var gps by remember {
        mutableStateOf(
            when {
                e != null -> if (e.lat != null) "📍 Posizione di quando l'hai segnata" else "Senza GPS"
                s.daMappa -> "📍 Punto scelto sulla mappa"
                dPos == null -> "⚠️ GPS non ancora pronto: scrivi tu la via"
                else -> "📍 GPS ±${dPos.acc} m"
            },
        )
    }
    var cerca by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (e == null && dPos != null && via.isBlank()) {
            cerca = true
            val r = Geo.via(dPos.lat, dPos.lon)
            cerca = false
            if (r != null) {
                if (via.isBlank()) via = r.first
                if (civ.isBlank()) civ = r.second
            } else gps += " · via non trovata, scrivila tu"
        }
    }

    val camFile = remember { File(ctx.cacheDir, "scatto.jpg") }
    fun aggiungi(u: android.net.Uri) {
        scope.launch {
            val id = Azioni.importaFoto(ctx, u)
            if (id == null) Ui.toast("Foto non letta, riprova") else { fotos.add(id); nuove.add(id) }
        }
    }
    val cam = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) aggiungi(Azioni.uri(ctx, camFile))
    }
    val gal = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u -> if (u != null) aggiungi(u) }
    val detta = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val t = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!t.isNullOrBlank()) nota = (if (nota.isBlank()) "" else "$nota ") + t
    }

    fun annulla() {
        nuove.forEach { Store.fotoFile(it).delete() }
        Store.scheda = null
    }

    fun salva(): Ev? {
        tolte.forEach { Store.fotoFile(it).delete() }
        val ind = if (via.isNotBlank()) listOf(via.trim(), civ.trim()).filter { it.isNotEmpty() }.joinToString(" ") else null
        val nt = nota.trim().ifBlank { null }
        val fl = if (fotos.isEmpty()) null else fotos.toMutableList()
        Store.scheda = null
        if (e != null) {
            e.k = k; e.nota = nt; e.n = if (n > 1) n else null; e.fotos = fl
            if (ind != null) e.ind = ind
            Store.save()
            Ui.toast("✅ Modifica salvata")
            return e
        }
        val ne = Store.segna(k, dPos, ind, nt, if (n > 1) n else null, fl)
        if (ne == null) { Ui.toast("Nessun giro in corso: avvialo prima"); fl?.forEach { Store.fotoFile(it).delete() }; return null }
        Ui.toast("✅ ${tipo(k).t} segnato" + (ind?.let { " in $it" } ?: ""))
        return ne
    }

    Dialog(onDismissRequest = { annulla() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(0.94f).imePadding(), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface) {
            Column(Modifier.heightIn(max = altezzaFinestra()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // la parte lunga scorre, i tasti in fondo restano sempre in vista (25/12: sul Vivo finivano sotto il bordo)
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (e != null) "✏️ Modifica segnalazione" else "${tipo(k).e} ${tipo(k).t}", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Scelta("Problema", k, TIPI.map { it.k to "${it.e} ${it.t}" }) { k = it }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Campo("Via", via, if (cerca) "cerco la via…" else "scrivi la via", Modifier.weight(1.8f)) { via = it }
                    Campo("Civico", civ, "es. 12", Modifier.weight(1f)) { civ = it.take(8) }
                }
                Piccolo(gps + if (cerca) " · cerco la via…" else "")
                Piccolo("Quanti (sacchi, contenitori…)")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton({ n = maxOf(1, n - 1) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.size(52.dp), contentPadding = PaddingValues(0.dp)) { Text("−", fontSize = 24.sp) }
                    Text("$n", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.widthIn(min = 34.dp))
                    OutlinedButton({ n = minOf(99, n + 1) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.size(52.dp), contentPadding = PaddingValues(0.dp)) { Text("+", fontSize = 24.sp) }
                }
                if (fotos.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    fotos.toList().forEach { id ->
                        Box {
                            Foto(id, 92.dp)
                            SmallFloatingActionButton(
                                {
                                    fotos.remove(id)
                                    if (nuove.remove(id)) Store.fotoFile(id).delete() else tolte.add(id)
                                },
                                Modifier.align(Alignment.TopEnd).padding(3.dp).size(30.dp),
                                containerColor = Color(0xCC000000), contentColor = Color.White,
                            ) { Text("✕", fontSize = 14.sp) }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bottone(if (fotos.size >= 3) "📷 Max 3" else "📷 Foto", Modifier.weight(1f), enabled = fotos.size < 3) {
                        try { cam.launch(Azioni.uri(ctx, camFile)) } catch (_: Exception) { Ui.toast("Fotocamera non disponibile") }
                    }
                    Bottone("🖼️ Galleria", Modifier.weight(1f), enabled = fotos.size < 3) { gal.launch("image/*") }
                    Bottone("🎙️ Detta", Modifier.weight(1f)) {
                        try {
                            detta.launch(
                                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT"),
                            )
                        } catch (_: Exception) { Ui.toast("Microfono non disponibile") }
                    }
                }
                Campo("Nota", nota, "es. sacco con vetro dentro", righe = 2) { nota = it.take(300) }
            }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (e != null) Bottone("🗑️ Elimina", Modifier.weight(1f), col = Rosso) {
                        Ui.chiedi("Eliminare questa segnalazione?") { Store.scheda = null; Store.elimina(e); Ui.toast("Segnalazione eliminata") }
                    }
                    Bottone("Annulla", Modifier.weight(1f)) { annulla() }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bottone("📤 Salva e invia", Modifier.weight(1f), col = MaterialTheme.colorScheme.primary) {
                        val x = salva()
                        if (x != null) Azioni.inviaUna(ctx, x)
                    }
                    Button({ salva() }, Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(14.dp)) {
                        Text("Salva", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                    }
                }
            }
        }
    }
}
