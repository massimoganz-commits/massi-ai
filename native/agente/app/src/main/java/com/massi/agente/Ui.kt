@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.massi.agente

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val Fondo = Color(0xFF0E1020); val Carta = Color(0xFF1A1D33); val Carta2 = Color(0xFF242845)
/* ogni app ha il suo colore: Agente Massi viola, Massi AI azzurro-verde, The Francy oro */
val Viola = when (BuildConfig.PROFILO) { "massiai" -> Color(0xFF14B8A6); "francy" -> Color(0xFFE0A33A); else -> Color(0xFF7C5CFF) }; val Azzurro = Color(0xFF2EC5E6); val Verde = Color(0xFF34D399)
val Giallo = Color(0xFFFBBF24); val Rosso = Color(0xFFF87171); val Grigio = Color(0xFF9CA3C7)
val Grad = Brush.linearGradient(listOf(Viola, Azzurro))

@Composable
fun Tema(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Viola, secondary = Azzurro, background = Fondo, surface = Carta,
        onPrimary = Color.White, onBackground = Color.White, onSurface = Color.White, surfaceVariant = Carta2, onSurfaceVariant = Grigio), content = content)
}

@Composable
fun App(a: MainActivity) {
    Scaffold(containerColor = Fondo, bottomBar = {
        NavigationBar(containerColor = Carta) {
            listOf(Icons.Rounded.Home to "Agente", Icons.AutoMirrored.Rounded.List to "Registro", Icons.Rounded.Face to "Persone", Icons.Rounded.Person to "Profili", Icons.Rounded.Settings to "Impostazioni").forEachIndexed { i, (ic, t) ->
                NavigationBarItem(selected = a.scheda.intValue == i, onClick = { a.scheda.intValue = i },
                    icon = { Icon(ic, null) }, colors = NavigationBarItemDefaults.colors(selectedIconColor = Color.White, indicatorColor = Viola, selectedTextColor = Color.White, unselectedIconColor = Grigio, unselectedTextColor = Grigio), label = { Text(t, fontSize = (9.5f / androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)).sp /* anche coi caratteri grandi la scritta ci sta intera */, maxLines = 1, softWrap = false, letterSpacing = 0.sp) })
            }
        }
    }) { pad ->
        Box(Modifier.padding(pad).consumeWindowInsets(pad).imePadding().fillMaxSize().background(Fondo)) {
            when (a.scheda.intValue) {
                0 -> Home(a); 1 -> Registro(a); 2 -> Persone(); 3 -> Profili(); else -> Impostazioni(a)
            }
        }
    }
}

@Composable
fun Titolo(t: String, sub: String = "") {
    Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 8.dp)) {
        Text(t, fontSize = 26.sp, fontWeight = FontWeight.Black, color = Color.White)
        if (sub.isNotBlank()) Text(sub, fontSize = 13.sp, color = Grigio)
    }
}

@Composable
fun Riquadro(mod: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(mod.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF171A30).copy(alpha = .90f)).border(1.dp, Color.White.copy(alpha = .08f), RoundedCornerShape(22.dp)).padding(16.dp), content = content)
}

@Composable
fun Pillola(t: String, sel: Boolean, colore: Color = Viola, onClick: () -> Unit) {
    Box(Modifier.padding(end = 8.dp, bottom = 8.dp).clip(RoundedCornerShape(50)).background(if (sel) colore else Carta2).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp)) {
        Text(t, color = Color.White, fontSize = 14.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
fun Preparazione(a: MainActivity) {
    Store.ver.intValue
    val voci = listOf(
        Triple("Lettura messaggi", a.leggeNotifiche(), "notifiche"),
        Triple("Permessi (microfono, rubrica, SMS, calendario)", a.permessiOk(), "permessi"),
        Triple("Sempre acceso (batteria)", a.batteriaLibera(), "batteria"),
        Triple(if (Guida.attiva) "Usa le app al posto tuo (tocca e scrive)" else "Preme Invia su WhatsApp (facoltativo)", a.maniAttive(), "mani")) + (if (Guida.attiva && a.mancaVivo()) listOf(Triple("Aprire le altre app: accendi la voce che parla di finestre o avvio in background", false, "vivo")) else emptyList())
    if (voci.all { it.second }) return
    Riquadro {
        Text("Da sistemare una volta sola", fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(Modifier.height(6.dp))
        voci.forEach { (t, ok, az) ->
            Row(Modifier.fillMaxWidth().clickable(enabled = !ok) { if (az == "permessi") a.permessi() else a.apri(az) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (ok) "✅" else "⚠️", fontSize = 18.sp); Spacer(Modifier.width(10.dp))
                Text(t, color = if (ok) Grigio else Color.White, modifier = Modifier.weight(1f))
                if (!ok) Text("Attiva", color = Azzurro, fontWeight = FontWeight.Bold)
            }
        }
        Text("Se Android dice \"impostazione con restrizioni\": Info app → ⋮ in alto → Consenti impostazioni con restrizioni, poi riprova.",
            color = Grigio, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp).clickable { a.apri("app") })
    }
}

/* ---------------- Registro ---------------- */
fun colore(s: String) = when (s) { "inviato" -> Verde; "proposta" -> Giallo; "passato" -> Rosso; "errore" -> Rosso; "penso" -> Azzurro; else -> Grigio }
fun etichetta(s: String) = when (s) {
    "inviato" -> "Risposto"; "proposta" -> "Da approvare"; "passato" -> "Passato a te"; "ignorato" -> "Ignorato"; "penso" -> "Ci penso…"
    "errore" -> "Errore"; "invio" -> "Invio in corso"; "letto" -> "Letto"; "escluso" -> "Escluso"; "silenzio" -> "Orario di silenzio"; "pausa" -> "In pausa"; "lasciato" -> "Lasciato"; else -> s
}

@Composable
fun Registro(a: MainActivity) {
    Store.ver.intValue
    val l = Store.d.registro.reversed()
    var filtro by remember { mutableStateOf("tutti") }
    var svuotaArmato by remember { mutableStateOf(false) }
    val vis = when (filtro) { "da fare" -> l.filter { it.stato == "proposta" || it.stato == "passato" }; "risposti" -> l.filter { it.stato == "inviato" }; else -> l }
    Column(Modifier.fillMaxSize()) {
        Titolo("Registro", "Tutti i messaggi letti dall'agente e cosa ha fatto")
        FlowRow(Modifier.padding(horizontal = 14.dp)) {
            listOf("tutti", "da fare", "risposti").forEach { f -> Pillola(f.replaceFirstChar { it.uppercase() }, filtro == f) { filtro = f } }
            if (l.isNotEmpty()) Pillola(if (svuotaArmato) "🗑 Sicuro? Tocca ancora" else "🗑 Svuota", svuotaArmato, Rosso) {
                if (!svuotaArmato) svuotaArmato = true else {
                    Store.d.registro.forEach { Ascolto.risposte.remove(it.id); Avvisi.togli(a, it.id) }
                    Store.d.registro.clear(); Store.salva(); svuotaArmato = false
                }
            }
        }
        if (vis.isEmpty()) Text(if (a.leggeNotifiche()) "Ancora niente. Quando arriva un messaggio lo trovi qui." else "Attiva \"Lettura messaggi\" nella scheda Agente.",
            color = Grigio, modifier = Modifier.padding(20.dp))
        LazyColumn { items(vis, key = { it.id }) { Elemento(a, it) } }
    }
}

@Composable
fun Elemento(a: MainActivity, v: Voce) {
    Store.ver.intValue
    var modifica by remember { mutableStateOf(false) }
    var testo by remember(v.id, v.risposta) { mutableStateOf(v.risposta) }
    val ora = SimpleDateFormat("dd/MM HH:mm", Locale.ITALIAN).format(Date(v.t))
    Riquadro {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(v.chi + (Store.TIPI[v.tipo]?.let { "  ·  $it" } ?: ""), fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
            Text("${v.app} · $ora", color = Grigio, fontSize = 12.sp)
        }
        Text(v.testo, color = Color(0xFFE2E4F7), fontSize = 15.sp, modifier = Modifier.padding(vertical = 4.dp))
        if (v.risposta.isNotBlank() && !modifica)
            Text("↪ ${v.risposta}", color = Color(0xFFBFB3FF), fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp, bottom = 4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(RoundedCornerShape(50)).background(colore(v.stato).copy(alpha = .2f)).padding(horizontal = 10.dp, vertical = 3.dp)) {
                Text(etichetta(v.stato), color = colore(v.stato), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            if (v.motivo.isNotBlank()) Text("  ${v.motivo}", color = Grigio, fontSize = 12.sp, maxLines = 2)
        }
        if (modifica) {
            OutlinedTextField(testo, { testo = it }, Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(12.dp))
        }
        if (v.stato == "proposta" || v.stato == "passato") {
            val puo = Ascolto.risposte.containsKey(v.id) || v.pkg == "tel"
            Row(Modifier.padding(top = 8.dp)) {
                if (puo && (if (modifica) testo else v.risposta).isNotBlank()) Button(onClick = { if (Ascolto.manda(a, v, if (modifica) testo else v.risposta)) Avvisi.togli(a, v.id) },
                    colors = ButtonDefaults.buttonColors(containerColor = Verde), shape = RoundedCornerShape(12.dp)) { Text("✅ Invia", color = Color.Black) }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { modifica = !modifica }, shape = RoundedCornerShape(12.dp)) { Text(if (modifica) "Annulla" else "✏️ Modifica") }
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = { v.stato = "lasciato"; Ascolto.risposte.remove(v.id); Store.salva(); Avvisi.togli(a, v.id) }) { Text("Lascia", color = Grigio) }
            }
            if (!puo) Text("La notifica non c'è più: rispondi dalla chat.", color = Grigio, fontSize = 12.sp)
        }
    }
}

/* ---------------- Profili ---------------- */
@Composable
fun Profili() {
    Store.ver.intValue
    val d = Store.d
    var sel by remember { mutableStateOf(d.attivo) }
    val p = d.profili.firstOrNull { it.id == sel } ?: d.profili.first()
    var chi by remember(sel) { mutableStateOf(p.chi) }
    var regole by remember(sel) { mutableStateOf(p.regole) }
    var passa by remember(sel) { mutableStateOf(p.passa) }
    var firma by remember(sel) { mutableStateOf(p.firma) }
    var nome by remember(sel) { mutableStateOf(p.nome) }
    var prova by remember { mutableStateOf("") }
    var esito by remember { mutableStateOf("") }
    var occupato by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun salva() { p.nome = nome; p.chi = chi; p.regole = regole; p.passa = passa; p.firma = firma; Store.salva() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Titolo("Profili", "Chi è, come risponde, quando ti passa la persona")
        FlowRow(Modifier.padding(horizontal = 14.dp)) {
            d.profili.forEach { x -> Pillola(x.nome, sel == x.id) { salva(); sel = x.id } }
            Pillola("＋ Nuovo", false, Azzurro) {
                salva(); val n = Profilo("p${System.currentTimeMillis()}", "Nuovo profilo", "Sei l'assistente di …", "Rispondi breve e gentile.", "Quando serve una decisione.", "")
                d.profili.add(n); Store.salva(); sel = n.id
            }
        }
        Riquadro {
            Campo("Nome", nome) { nome = it }
            Campo("Chi sei / di cosa ti occupi", chi, 4) { chi = it }
            Campo("Regole: come rispondere, cosa dire e non dire", regole, 6) { regole = it }
            Campo("Passa a me la persona quando…", passa, 3) { passa = it }
            Campo("Firma (solo al primo messaggio)", firma) { firma = it }
            Row {
                Button(onClick = { salva() }, shape = RoundedCornerShape(12.dp)) { Text("💾 Salva") }
                Spacer(Modifier.width(8.dp))
                if (d.attivo != p.id) OutlinedButton(onClick = { salva(); d.attivo = p.id; Store.salva() }, shape = RoundedCornerShape(12.dp)) { Text("Usa questo") }
                Spacer(Modifier.weight(1f))
                if (d.profili.size > 1 && p.id !in listOf("massi", "francy", "massiai"))
                    TextButton(onClick = { d.profili.remove(p); if (d.attivo == p.id) d.attivo = d.profili.first().id; Store.salva(); sel = d.attivo }) { Text("Elimina", color = Rosso) }
            }
        }
        Riquadro {
            Text("🧪 Prova il profilo", fontWeight = FontWeight.Bold, color = Color.White)
            Text("Scrivi come se fossi un cliente o un amico: vedi cosa risponderebbe.", color = Grigio, fontSize = 12.sp)
            OutlinedTextField(prova, { prova = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp), placeholder = { Text("Messaggio di prova") }, shape = RoundedCornerShape(12.dp))
            Button(enabled = !occupato && prova.isNotBlank(), onClick = {
                salva(); occupato = true; esito = "Ci penso…"
                scope.launch {
                    val r = Cervello.prova(p, prova)
                    esito = if (r == null) "Errore: ${Cervello.ultimoErrore}" else when (r.azione) {
                        "passa" -> "📞 Ti passerebbe la persona (${r.motivo}).\nLe scriverebbe: ${r.testo}"
                        "ignora" -> "🙈 Non risponderebbe (${r.motivo})"
                        else -> "↪ ${r.testo}"
                    }
                    occupato = false
                }
            }, shape = RoundedCornerShape(12.dp)) { Text("Prova") }
            if (esito.isNotBlank()) Text(esito, color = Color(0xFFBFB3FF), fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
fun Campo(t: String, v: String, righe: Int = 1, on: (String) -> Unit) {
    OutlinedTextField(v, on, Modifier.fillMaxWidth().padding(bottom = 10.dp), label = { Text(t) }, minLines = righe, maxLines = righe + 6, shape = RoundedCornerShape(12.dp))
}

/* ---------------- Impostazioni ---------------- */
@Composable
fun Impostazioni(a: MainActivity) {
    Store.ver.intValue
    val d = Store.d
    var chiave by remember { mutableStateOf(d.chiave) }
    var chiaveGroq by remember { mutableStateOf(d.chiaveGroq) }
    var esclusi by remember { mutableStateOf(d.esclusi) }
    var da by remember { mutableStateOf(if (d.silenzioDa >= 0) d.silenzioDa.toString() else "") }
    var aOra by remember { mutableStateOf(if (d.silenzioA >= 0) d.silenzioA.toString() else "") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Titolo("Impostazioni")
        Riquadro {
            Text("App da seguire", fontWeight = FontWeight.Bold, color = Color.White)
            Text("Per ogni app scegli se l'agente risponde e con quale profilo.", color = Grigio, fontSize = 12.sp)
            Store.APPS.forEach { (pkg, nome) ->
                Column(Modifier.padding(top = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(nome, color = Color.White, modifier = Modifier.weight(1f))
                        Switch(d.appOn[pkg] == true, { d.appOn[pkg] = it; Store.salva() })
                    }
                    if (d.appOn[pkg] == true) FlowRow {
                        Pillola("Profilo attivo", (d.appProfilo[pkg] ?: "").isBlank(), Viola) { d.appProfilo.remove(pkg); Store.salva() }
                        d.profili.forEach { p -> Pillola(p.nome, d.appProfilo[pkg] == p.id, Azzurro) { d.appProfilo[pkg] = p.id; Store.salva() } }
                    }
                }
            }
        }
        Riquadro {
            Riga("Rispondi anche nei gruppi", d.gruppi) { d.gruppi = it; Store.salva() }
            Riga("Chiamate perse: manda un SMS di risposta", d.perse) { d.perse = it; Store.salva() }
            Text("Con \"Da solo\" l'SMS parte subito, con \"Chiedi a me\" te lo propone.", color = Grigio, fontSize = 12.sp)
        }
        Riquadro {
            Text("Orario di silenzio (non risponde)", fontWeight = FontWeight.Bold, color = Color.White)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(da, { da = it.filter(Char::isDigit).take(2) }, Modifier.width(90.dp), label = { Text("dalle") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                Spacer(Modifier.width(10.dp))
                OutlinedTextField(aOra, { aOra = it.filter(Char::isDigit).take(2) }, Modifier.width(90.dp), label = { Text("alle") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                Spacer(Modifier.width(10.dp))
                Button(onClick = { d.silenzioDa = da.toIntOrNull()?.coerceIn(0, 23) ?: -1; d.silenzioA = aOra.toIntOrNull()?.coerceIn(0, 23) ?: -1; Store.salva() }) { Text("OK") }
            }
        }
        Riquadro {
            Campo("Persone a cui non rispondere mai (nomi separati da virgola)", esclusi, 2) { esclusi = it }
            Button(onClick = { d.esclusi = esclusi; Store.salva() }) { Text("Salva") }
        }
        if (Guida.attiva) Riquadro {
            var vietate by remember { mutableStateOf(d.vietate) }
            Text("🖐 Usa il telefono", fontWeight = FontWeight.Bold, color = Color.White)
            Text("Banche, pagamenti e password sono già esclusi. Qui aggiungi altre app in cui non deve mai entrare.", color = Grigio, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
            Campo("App vietate (nomi separati da virgola)", vietate, 1) { vietate = it }
            Button(onClick = { d.vietate = vietate; Store.salva() }) { Text("Salva app vietate") }
        }
        Riquadro {
            Text("Intelligenza artificiale", fontWeight = FontWeight.Bold, color = Color.White)
            Text("Senza chiave usa il server gratuito di Massi AI. Con la tua chiave Gemini (gratis su aistudio.google.com) è più veloce e senza limiti di coda.", color = Grigio, fontSize = 12.sp)
            OutlinedTextField(chiave, { chiave = it.trim() }, Modifier.fillMaxWidth().padding(vertical = 8.dp), label = { Text("Chiave Gemini (facoltativa)") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
            Row {
                Button(onClick = { d.chiave = chiave; Store.salva() }) { Text("Salva chiave") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { a.apri("https://aistudio.google.com/apikey") }) { Text("Prendi la chiave") }
            }
            Text("Riserva gratuita: se Gemini non risponde (per esempio quota di oggi finita), l'agente prova Groq con questa chiave. Senza chiave Groq non viene mai contattato. La chiave è gratis e senza carta su console.groq.com.", color = Grigio, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp))
            OutlinedTextField(chiaveGroq, { chiaveGroq = it.trim() }, Modifier.fillMaxWidth().padding(vertical = 8.dp), label = { Text("Chiave Groq di riserva (facoltativa)") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
            Row {
                Button(onClick = { d.chiaveGroq = chiaveGroq; Store.salva() }) { Text("Salva chiave Groq") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { a.apri("https://console.groq.com/keys") }) { Text("Prendi la chiave Groq") }
            }
        }
        Riquadro {
            Text("📞 Telefonate con voce AI", fontWeight = FontWeight.Bold, color = Color.White)
            Text("Android non lascia a nessuna app l'audio delle chiamate. Per far rispondere l'agente a voce serve un numero virtuale (es. Twilio) su cui inoltrare le chiamate: si collega in un secondo momento. Intanto l'agente risponde con un SMS alle chiamate perse.",
                color = Grigio, fontSize = 12.sp)
        }
        Riquadro {
            Text("Accesso rapido", fontWeight = FontWeight.Bold, color = Color.White)
            Text("Abbassa la tendina delle impostazioni rapide → matita → trascina \"Agente\": un tocco e parli. Puoi anche sceglierlo come app assistente (tenendo premuto Home).", color = Grigio, fontSize = 12.sp)
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
fun Riga(t: String, v: Boolean, on: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(t, color = Color.White, modifier = Modifier.weight(1f)); Switch(v, on)
    }
}


/* ---------------- Persone: chi è e se l'agente può rispondere da solo ---------------- */
@Composable
fun Persone() {
    Store.ver.intValue
    var cerca by remember { mutableStateOf("") }
    val tutte = Store.d.persone.values.filter { cerca.isBlank() || it.nome.contains(cerca, true) }
        .sortedWith(compareByDescending<Persona> { it.deciso }.thenBy { it.nome.lowercase() })
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Titolo("Persone", "L'agente capisce da solo chi ti scrive. Qui puoi correggerlo e decidere a chi risponde da solo e per chi chiede prima a te (con un suono).")
            OutlinedTextField(cerca, { cerca = it }, Modifier.fillMaxWidth().semantics { contentDescription = "Cerca persona" }, placeholder = { Text("Cerca o aggiungi un nome") },
                singleLine = true, shape = RoundedCornerShape(12.dp))
            if (cerca.isNotBlank() && Store.d.persone[cerca.trim().lowercase()] == null)
                TextButton({ Store.persona(cerca).deciso = true; Store.salva() }) { Text("+ Aggiungi \"${cerca.trim()}\"", color = Viola) }
        }
        if (tutte.isEmpty()) item { Text("Ancora nessuno: le persone compaiono qui appena ti scrivono.", color = Grigio) }
        items(tutte.toList(), key = { it.nome.lowercase() }) { p -> SchedaPersona(p) }
    }
}

@Composable
fun SchedaPersona(p: Persona) {
    Store.ver.intValue
    var nota by remember(p.nome) { mutableStateOf(p.nota) }
    Riquadro {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.nome, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Text(if (p.deciso) "deciso da te" else if (p.tipo.isNotBlank()) "capito dall'agente" else "", color = Grigio, fontSize = 11.sp)
        }
        Text("Chi è", color = Grigio, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Store.TIPI.forEach { (k, t) -> Pillola(t, p.tipo == k) { p.tipo = k; p.deciso = true; Store.salva() } }
        }
        Text("Risposte", color = Grigio, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Store.INVII.forEach { (k, t) -> Pillola(t, p.invio == k, if (k == "mai") Rosso else if (k == "auto") Verde else Viola) { p.invio = k; p.deciso = true; Store.salva() } }
        }
        OutlinedTextField(nota, { nota = it; p.nota = it }, Modifier.fillMaxWidth().padding(top = 6.dp), placeholder = { Text("Note per l'agente (es. mia sorella, cliente del bar…)", fontSize = 13.sp) },
            shape = RoundedCornerShape(12.dp), textStyle = LocalTextStyle.current.copy(fontSize = 14.sp))
        if (nota != p.nota || nota.isNotBlank()) TextButton({ p.nota = nota; p.deciso = true; Store.salva() }) { Text("Salva nota", color = Viola) }
    }
}
