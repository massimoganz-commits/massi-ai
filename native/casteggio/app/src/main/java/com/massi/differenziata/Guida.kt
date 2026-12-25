package com.massi.differenziata

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.Gson
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Calendar

private fun norm(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun GuidaTab(act: MainActivity) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    Store.ver.intValue
    val mat = remember { try { Gson().fromJson(ctx.assets.open("materiali.json").bufferedReader().readText(), Array<Materiale>::class.java).toList() } catch (_: Exception) { emptyList() } }
    var q by remember { mutableStateOf("") }
    var bid by remember { mutableStateOf("") }
    var fraz by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("📖 Guida rifiuti", Modifier.combinedClickable(onClick = {}, onLongClick = { pin = true }), color = cs.onSurface, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)

        // domani si raccoglie
        val dom = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }.get(Calendar.DAY_OF_WEEK)
        Surface(shape = RoundedCornerShape(18.dp), color = cs.primaryContainer) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Text("Stasera esponi (centro):", color = cs.onPrimaryContainer, fontSize = 14.sp)
                Text(RACCOLTA[dom] ?: "niente 🎉", color = cs.onPrimaryContainer, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text("Dalle 20 della sera prima alle 6 del mattino", color = cs.onPrimaryContainer, fontSize = 13.sp)
            }
        }

        Scheda {
            Titolo("🔎 Dove lo butto?")
            Campo("Cosa devi buttare?", q, "Es. accendino, abiti, cartone della pizza…") { q = it; bid = "" }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                BIDONI.forEach { (k, v) -> Pillola(v, bid == k) { bid = if (bid == k) "" else k; q = "" } }
            }
            val l = when {
                bid.isNotBlank() -> mat.filter { it.k == bid }
                norm(q.trim()).length >= 2 -> { val w = norm(q.trim()).split(Regex("\\s+")).map { it.replace(Regex("[iaeo]$"), "") }; mat.filter { m -> w.all { norm(m.n).contains(it) } } }
                else -> null
            }
            l?.let {
                if (it.isEmpty()) Testo("Non lo trovo. Nel dubbio chiedi ad ASM (0383 3351) o fai una segnalazione «Altro».", muto = true)
                it.take(40).forEach { m ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Row { Text(m.n.replaceFirstChar { c -> c.uppercase() }, color = cs.onSurface, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f)); Text(BIDONI[m.k] ?: "", color = cs.primary, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                        if (m.t.isNotBlank()) Testo(m.t, muto = true, size = 13)
                    }
                }
            } ?: Testo("${mat.size} materiali. Tocca un colore per vedere cosa ci va.", muto = true, size = 13)
        }

        Scheda {
            Titolo("📅 Porta a porta – centro")
            CALENDARIO.forEach { (g, c) -> Row { Text(g, Modifier.width(110.dp), color = cs.onSurfaceVariant, fontSize = 15.sp); Text(c, color = cs.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) } }
            Testo("Vetro/lattine e verde nei cassonetti stradali. Calendario indicativo: controlla sempre quello ufficiale di ASM Voghera.", muto = true, size = 13)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bottone("Calendario ufficiale", Modifier.weight(1f), sec = true) { Azioni.apri(ctx, "https://asmvoghera.trasparenzarifiuti.it/rt/comune-di-casteggio-2/") }
                Bottone(if (Store.d.promemoria) "🔕 Spegni promemoria" else "🔔 Promemoria la sera", Modifier.weight(1f), sec = Store.d.promemoria) { act.attivaPromemoria(!Store.d.promemoria) }
            }
        }

        Scheda {
            Titolo("🏘️ Periferia e frazioni")
            Testo("Qui niente porta a porta: cassonetti stradali per tutti i rifiuti. Indifferenziato e umido si aprono con la tessera elettronica (utenze TARI); carta, plastica, vetro/lattine e verde sono liberi.", size = 14)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FRAZIONI.forEach { f -> Pillola(f, fraz == f) { fraz = if (fraz == f) "" else f } }
            }
            if (fraz.isNotBlank()) {
                val k = norm(fraz)
                val rel = Store.items.filter { norm(it.luogo ?: "").contains(k) }
                Testo("📋 Segnalazioni a $fraz: ${rel.size}" + (rel.count { !it.risolta() }.takeIf { it > 0 }?.let { " ($it da risolvere)" } ?: ""), bold = true)
                rel.take(5).forEach { s -> Riga(s.cat().e, s.tit(), statoTxt(s.stato)) { Store.aperta = s.id } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bottone("🗺️ Sulla mappa", Modifier.weight(1f), sec = true) {
                        scope.launch {
                            val r = Rete.cercaLuoghi("$fraz Casteggio", CENTRO.latitude, CENTRO.longitude).firstOrNull()
                            if (r == null) Ui.toast("Zona non trovata") else { Store.vaiA = doubleArrayOf(r.lat, r.lon, 16.0); Mappa.cassonetti = true; Ui.tab = 0 }
                        }
                    }
                    Bottone("➕ Segnala qui", Modifier.weight(1f)) {
                        scope.launch { Rete.cercaLuoghi("$fraz Casteggio", CENTRO.latitude, CENTRO.longitude).firstOrNull()?.let { Bozza.punto(it.lat, it.lon, "$fraz, Casteggio") } }
                        Ui.tab = 2
                    }
                }
            }
            Testo("Tessera persa o cassonetto che non si apre? Chiama ASM 0383 3351 o segnala «Tessera / serratura».", muto = true, size = 13)
        }

        Scheda {
            Titolo("🏭 Centri di raccolta ASM")
            CENTRI.forEach { c ->
                val qq = java.net.URLEncoder.encode((if (c.via.isNotBlank()) c.via + ", " else "centro di raccolta rifiuti ") + c.nome.substringBefore(" –"), "UTF-8")
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(c.nome + if (c.via.isNotBlank()) " · ${c.via}" else "", color = cs.onSurface, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Testo("🕒 " + c.orari, muto = true, size = 13)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Bottone("🗺️ Mappa", sec = true) { Azioni.apri(ctx, "https://www.google.com/maps/search/?api=1&query=$qq") }
                        Bottone("🧭 Portami lì", sec = true) { Azioni.apri(ctx, "https://www.google.com/maps/dir/?api=1&destination=$qq") }
                    }
                }
                HorizontalDivider(color = cs.outline)
            }
            Testo("Comuni serviti da ASM (tocca per cercare il centro di raccolta):", muto = true, size = 13)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                COMUNI.forEach { c -> Pillola(c) { Azioni.apri(ctx, "https://www.google.com/maps/search/?api=1&query=" + java.net.URLEncoder.encode("centro di raccolta rifiuti $c", "UTF-8")) } }
            }
        }

        Scheda {
            Titolo("☎️ Contatti ASM Voghera")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Bottone("📞 Centralino", Modifier.weight(1f), sec = true) { Azioni.chiama(ctx, "03833351") }
                Bottone("🛋️ Ingombranti", Modifier.weight(1f), sec = true) { Azioni.chiama(ctx, "0383335208") }
            }
            Bottone("✉️ info@asmvoghera.it", Modifier.fillMaxWidth(), sec = true) { Azioni.email(ctx, "info@asmvoghera.it", "Casteggio – segnalazione", "") }
            Testo("Questa app è un archivio civico indipendente: per un reclamo formale scrivi anche ad ASM (da ogni segnalazione c'è «Email ad ASM»).", muto = true, size = 13)
        }

        // la gestione era nascosta (bisognava tenere premuto il titolo): adesso si vede (26/12, chiesto da Massi)
        Scheda {
            Titolo("🔐 Amministratore")
            if (Store.d.pin.isBlank()) {
                Testo("Chi gestisce entra col suo PIN e può mettere le segnalazioni in lavorazione, chiuderle o nasconderle. Gli altri segnalano e basta.", muto = true, size = 14)
                Bottone("🔐 Entra col PIN", Modifier.fillMaxWidth()) { pin = true }
            } else {
                Testo("Sei dentro: apri una segnalazione e trovi i tasti per chiuderla.", size = 14)
                val aperte = Store.items.filter { !it.bidone() && !it.risolta() }
                Testo("Da risolvere: ${aperte.size}, da confermare: ${aperte.count { it.daConfermare() }}", bold = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Bottone("📋 Vai all'archivio", Modifier.weight(1f)) { Ui.tab = 1 }
                    Bottone("Esci", sec = true) { Store.d.pin = ""; Store.salva(); Ui.toast("Uscito dalla gestione") }
                }
            }
        }

        Scheda {
            Titolo("📊 Numeri dell'archivio")
            val items = Store.items
            if (items.isEmpty()) Testo("Ancora nessuna segnalazione.", muto = true)
            items.groupingBy { it.categoria }.eachCount().entries.sortedByDescending { it.value }.forEach { (k, n) ->
                Row { Text("${cat(k).e} ${cat(k).t}", Modifier.weight(1f), color = cs.onSurface); Text("$n", color = cs.onSurface, fontWeight = FontWeight.Bold) }
            }
            val vie = items.mapNotNull { it.luogo?.substringBefore(",")?.trim()?.ifBlank { null } }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(5)
            if (vie.isNotEmpty()) {
                Testo("Zone più segnalate", bold = true)
                vie.forEach { (k, n) -> Row { Text("📍 $k", Modifier.weight(1f), color = cs.onSurface); Text("$n", color = cs.onSurface, fontWeight = FontWeight.Bold) } }
            }
        }
        Testo("Mappa © OpenStreetMap. Foto e testi sono pubblicati da chi li invia.", muto = true, size = 12, mod = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(20.dp))
    }

    if (pin) {
        var p by remember { mutableStateOf(Store.d.pin) }
        AlertDialog({ pin = false }, title = { Text("🔐 PIN di gestione", color = cs.onSurface) }, text = { OutlinedTextField(p, { p = it.filter { c -> c.isDigit() }.take(10) }, label = { Text("PIN") }, singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword)) },
            confirmButton = { TextButton({
                if (p.isBlank()) { Store.d.pin = ""; Store.salva(); pin = false; Ui.toast("Gestione spenta") }
                else scope.launch { Ui.toast("Controllo il PIN…"); val err = Rete.provaPin(p.trim()); if (err == null) { Store.d.pin = p.trim(); Store.salva(); pin = false; Ui.toast("🔐 Benvenuto, sei l'amministratore") } else Ui.toast(err) }
            }) { Text("Ok", fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ pin = false }) { Text("Annulla") } })
    }
}
