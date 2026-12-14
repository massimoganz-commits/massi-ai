package com.massi.differenziata

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.osmdroid.util.GeoPoint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GiriTab(act: MainActivity) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    Store.ver.intValue
    var nome by remember { mutableStateOf("") }
    var rinomina by remember { mutableStateOf<Giro?>(null) }
    val giri = Store.d.giri.toList()
    val cur = Store.d.cur

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("🛣️ I miei giri", color = cs.onSurface, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold) }
        item {
            if (cur == null) Scheda {
                Testo("Registra un nuovo percorso", bold = true)
                Campo("Nome del giro", nome, "Es. Porta a porta Casteggio centro") { nome = it.take(80) }
                Bottone("⏺ Inizia a registrare", Modifier.fillMaxWidth(), col = RossoGiro) { act.iniziaGiro(nome); nome = ""; Ui.tab = 0 }
                Testo("Il percorso si registra anche a schermo spento. Puoi aprirlo in OsmAnd o mandarlo come file GPX.", muto = true, size = 13)
            } else PannelloGiro(act)
        }
        if (giri.isNotEmpty()) item {
            val km = giri.sumOf { it.km }; val ms = giri.sumOf { it.durata() }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("${giri.size}" to "giri", kmTxt(km) to "km in tutto", durTxt(ms) to "tempo").forEach { (v, t) ->
                    Surface(Modifier.weight(1f), shape = RoundedCornerShape(16.dp), color = cs.surfaceContainer) {
                        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(v, color = cs.onSurface, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1); Text(t, color = cs.onSurfaceVariant, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        if (giri.isEmpty()) item { Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text("🚶", fontSize = 40.sp); Testo("Nessun giro salvato.", muto = true) } }
        items(giri, key = { it.id }) { g ->
            Scheda(pad = 12.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (g.pt.size > 1) Box(Modifier.size(96.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, cs.outline, RoundedCornerShape(12.dp))) {
                        OsmMap(Modifier.fillMaxSize(), zoom = 13.0) { m ->
                            val pts = g.pt.map { GeoPoint(it[0], it[1]) }
                            m.overlays.add(linea(m, pts, 0xFFEF4444, 3.5f)); inquadra(m, pts)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(g.nome, color = cs.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Testo(SimpleDateFormat("EEEE d MMMM yyyy, HH:mm", Locale.ITALIAN).format(Date(g.inizio)), muto = true, size = 13)
                        Text("${kmTxt(g.km)} km · ${durTxt(g.durata())} · ${g.pt.size} punti", color = cs.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Bottone("🗺️ Vedi", sec = true) { Store.mostraGiro = g; Ui.tab = 0 }
                    Bottone("🧭 OsmAnd", sec = true) { Azioni.apriInOsmand(ctx, g) }
                    Bottone("📤 GPX", sec = true) { Azioni.condividiGpx(ctx, g) }
                    Bottone("✏️", sec = true) { rinomina = g }
                    Bottone("🗑️", sec = true) { Ui.chiedi("Eliminare il giro «${g.nome}»?") { Store.d.giri.removeAll { it.id == g.id }; if (Store.mostraGiro?.id == g.id) Store.mostraGiro = null; Store.salva() } }
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
    rinomina?.let { g ->
        var t by remember(g) { mutableStateOf(g.nome) }
        AlertDialog({ rinomina = null }, title = { Text("✏️ Nome del giro", color = cs.onSurface) }, text = { Campo("Nome", t) { t = it.take(80) } },
            confirmButton = { TextButton({ g.nome = t.trim().ifBlank { g.nome }; Store.salva(); rinomina = null }) { Text("Salva", fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ rinomina = null }) { Text("Annulla") } })
    }
}
