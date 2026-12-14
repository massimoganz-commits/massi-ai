@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.massi.ricette

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/* tema chiaro o scuro (scelta salvata sul telefono) */
object Aspetto {
    val scuro = androidx.compose.runtime.mutableStateOf(false)
    private fun pref(c: android.content.Context) = c.getSharedPreferences("aspetto", android.content.Context.MODE_PRIVATE)
    fun init(c: android.content.Context) { scuro.value = pref(c).getBoolean("scuro", false) }
    fun cambia(c: android.content.Context) { scuro.value = !scuro.value; pref(c).edit().putBoolean("scuro", scuro.value).apply() }
}
private fun sc() = Aspetto.scuro.value
val Crema: Color get() = if (sc()) Color(0xFF17120F) else Color(0xFFFFF8F0)
val Bianco: Color get() = if (sc()) Color(0xFF241C18) else Color.White
val Pomodoro = Color(0xFFD64B2A); val Basilico = Color(0xFF2F8F46)
val Inchiostro: Color get() = if (sc()) Color(0xFFF5EDE6) else Color(0xFF2B211C)
val Grigio: Color get() = if (sc()) Color(0xFFB3A398) else Color(0xFF8A7B70)
val Sabbia: Color get() = if (sc()) Color(0xFF3A2E28) else Color(0xFFF3E6D8)
val Oro = Color(0xFFE9A23B)
/* colori chiari delle intestazioni: nel tema scuro diventano tinte scure */
fun tinta(c: Long): Color = if (sc()) androidx.compose.ui.graphics.lerp(Color(c), Color(0xFF17120F), 0.82f) else Color(c)

val COLORI = mapOf("Primi" to listOf(0xFFF6C177, 0xFFE8833A), "Zuppe" to listOf(0xFFF2D49B, 0xFFC98A3D), "Secondi" to listOf(0xFFE98B6D, 0xFFC0452B),
    "Uova" to listOf(0xFFFFE08A, 0xFFF2B33D), "Contorni" to listOf(0xFFA8D8A0, 0xFF4E9F5B), "Pizze e pane" to listOf(0xFFF4A28C, 0xFFD64B2A),
    "Dolci" to listOf(0xFFF7B7C9, 0xFFD9668C), "Esteri" to listOf(0xFF9FD3E8, 0xFF3C8DBC))
fun sfondo(r: Ricetta) = Brush.linearGradient((COLORI[if (r.estero) "Esteri" else r.cat] ?: listOf(0xFFF6C177, 0xFFE8833A)).map { Color(it) })

@Composable
fun Tema(content: @Composable () -> Unit) {
    val v = androidx.compose.ui.platform.LocalView.current
    val scuro = Aspetto.scuro.value
    SideEffect {
        (v.context as? android.app.Activity)?.window?.let { w ->
            w.statusBarColor = Crema.toArgb(); w.navigationBarColor = Bianco.toArgb()
            androidx.core.view.WindowCompat.getInsetsController(w, v).apply { isAppearanceLightStatusBars = !scuro; isAppearanceLightNavigationBars = !scuro }
        }
    }
    MaterialTheme(colorScheme = if (scuro) darkColorScheme(primary = Pomodoro, secondary = Basilico, background = Crema, surface = Bianco, onSurface = Inchiostro, onBackground = Inchiostro,
        surfaceVariant = Sabbia, onSurfaceVariant = Grigio, surfaceContainer = Bianco)
        else lightColorScheme(primary = Pomodoro, secondary = Basilico, background = Crema, surface = Bianco, onSurface = Inchiostro, onBackground = Inchiostro), content = content)
}

@Composable
fun App(a: MainActivity) {
    Store.ver.intValue
    val id = a.aperta.value
    if (id != null) { Store.ricetta(id)?.let { if (a.cucina.value) Cucina(a, it) else Dettaglio(a, it) } ?: run { a.aperta.value = null }; return }
    Scaffold(containerColor = Crema, bottomBar = {
        NavigationBar(containerColor = Bianco) {
            listOf("🇮🇹" to "Italiana", "🌍" to "Estere", "🧊" to "Cosa ho", "📅" to "Settimana", "🛒" to "Spesa").forEachIndexed { i, (ic, t) ->
                NavigationBarItem(selected = a.scheda.intValue == i, onClick = { a.scheda.intValue = i }, icon = { Text(ic, fontSize = 20.sp) },
                    label = { Text(t, fontSize = 11.sp) }, colors = NavigationBarItemDefaults.colors(indicatorColor = Sabbia))
            }
        }
    }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (a.scheda.intValue) { 0 -> Elenco(a, false); 1 -> Elenco(a, true); 2 -> Frigo(a); 3 -> Settimana(a); else -> SpesaUi(a) }
        }
    }
}

@Composable
fun Chip(t: String, sel: Boolean, onClick: () -> Unit) {
    Box(Modifier.padding(end = 8.dp).clip(RoundedCornerShape(50)).background(if (sel) Pomodoro else Bianco).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp)) {
        Text(t, color = if (sel) Color.White else Inchiostro, fontSize = 14.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium)
    }
}

fun euro(c: Int) = "€".repeat(c.coerceIn(1, 3))

@Composable
fun Scheda(a: MainActivity, r: Ricetta) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp).shadow(2.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(Bianco)
        .clickable { a.aperta.value = r.id }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(84.dp).background(sfondo(r)), contentAlignment = Alignment.Center) { Text(Store.emoji(r), fontSize = 38.sp) }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(r.nome, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Inchiostro, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${r.cucina} · ⏱ ${r.min} min · ${euro(r.costo)}", color = Grigio, fontSize = 13.sp)
        }
        Text(if (Store.preferito(r.id)) "❤️" else "🤍", fontSize = 20.sp, modifier = Modifier.clickable { Store.cambiaPreferito(r.id) }.padding(14.dp))
    }
}

/* ---------------- Elenco ---------------- */
@Composable
fun Elenco(a: MainActivity, estero: Boolean) {
    Store.ver.intValue
    var cerca by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("Tutte") }
    var filtro by remember { mutableStateOf("") }
    var regione by remember { mutableStateOf("") }
    val tutte = Store.tutte().filter { it.estero == estero }
    val vis = tutte.filter { r ->
        (cat == "Tutte" || (if (estero) r.cucina == cat else r.cat == cat)) && (regione.isBlank() || r.cucina == regione) &&
            (cerca.isBlank() || (r.nome + " " + r.ing.joinToString(" ") + " " + r.cucina).lowercase().contains(cerca.lowercase().trim())) &&
            when (filtro) { "veloci" -> r.min <= 20; "economiche" -> r.costo == 1; "preferiti" -> Store.preferito(r.id); "mie" -> r.mia; else -> true }
    }
    val cats = if (estero) listOf("Tutte") + Store.PAESI.filter { p -> tutte.any { it.cucina == p } } else listOf("Tutte") + Store.CATEGORIE
    val regioni = Store.REGIONI.filter { g -> tutte.any { it.cucina == g } }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(tinta(0xFFFFE3CC), Crema))).padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 8.dp)) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (estero) "Cucine dal mondo" else "Ricette di casa", Modifier.weight(1f), fontSize = 28.sp, fontWeight = FontWeight.Black, color = Inchiostro)
                    Text(if (Aspetto.scuro.value) "☀️" else "🌙", fontSize = 22.sp, modifier = Modifier.clip(CircleShape).background(Bianco).clickable { Aspetto.cambia(ctx) }
                        .semantics { contentDescription = "Tema chiaro o scuro" }.padding(10.dp))
                }
                Text(if (estero) "Piatti semplici da tutto il mondo, con ingredienti che trovi qui" else "Cucina italiana buona, semplice e che costa poco", color = Grigio, fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(cerca, { cerca = it }, Modifier.fillMaxWidth(), placeholder = { Text("Cerca piatto o ingrediente") }, singleLine = true,
                    leadingIcon = { Text("🔍") }, shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Bianco, unfocusedContainerColor = Bianco, unfocusedBorderColor = Sabbia))
            }
        }
        if (!estero && cerca.isBlank() && cat == "Tutte" && filtro.isBlank()) item {
            val g = Store.delGiorno()
            Column(Modifier.fillMaxWidth().padding(14.dp).clip(RoundedCornerShape(22.dp)).background(sfondo(g)).clickable { a.aperta.value = g.id }.padding(18.dp)) {
                Text("⭐ RICETTA DEL GIORNO", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(g.nome, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                        Text("⏱ ${g.min} min · ${euro(g.costo)} · ${g.cucina}", color = Color.White.copy(alpha = .9f))
                    }
                    Text(Store.emoji(g), fontSize = 56.sp)
                }
            }
        }
        item { LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), modifier = Modifier.padding(vertical = 4.dp)) { items(cats) { c -> Chip(if (c == "Tutte") c else (if (estero) Store.bandiera(c) else Store.EMOJI[c] ?: "") + " " + c, cat == c) { cat = c } } } }
        if (!estero) item {
            LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), modifier = Modifier.padding(bottom = 4.dp)) {
                items(regioni) { g -> Chip(if (g == "Italiana") "Classici italiani" else "Cucina $g".replace("Cucina Napoletana", "🍕 Napoletana").replace("Cucina Romana", "🏛️ Romana").replace("Cucina Siciliana", "🍋 Siciliana"), regione == g) { regione = if (regione == g) "" else g } }
            }
        }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                items(listOf("veloci" to "⚡ Veloci", "economiche" to "💶 Economiche", "preferiti" to "❤️ Preferiti", "mie" to "✨ Le mie")) { (k, t) -> Chip(t, filtro == k) { filtro = if (filtro == k) "" else k } }
            }
        }
        if (vis.isEmpty()) item { Text("Nessuna ricetta trovata. Prova in \"Cosa ho\": l'intelligenza artificiale te ne inventa una.", color = Grigio, modifier = Modifier.padding(20.dp)) }
        items(vis, key = { it.id }) { Scheda(a, it) }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

/* ---------------- Dettaglio ---------------- */
@Composable
fun Dettaglio(a: MainActivity, r: Ricetta) {
    Store.ver.intValue
    var porz by remember(r.id) { mutableIntStateOf(r.porz) }
    val f = porz.toDouble() / r.porz
    val ingr = r.ing.map { Store.scala(it, f) }
    var spunta by remember(r.id) { mutableStateOf(setOf<Int>()) }
    Column(Modifier.fillMaxSize().background(Crema).verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().height(220.dp).background(sfondo(r))) {
            Text(Store.emoji(r), fontSize = 110.sp, modifier = Modifier.align(Alignment.Center))
            Text("←", fontSize = 26.sp, color = Color.White, modifier = Modifier.padding(10.dp).clip(CircleShape).background(Color(0x33000000)).clickable { a.aperta.value = null }.padding(horizontal = 14.dp, vertical = 4.dp))
            Text(if (Store.preferito(r.id)) "❤️" else "🤍", fontSize = 24.sp, modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).clip(CircleShape).background(Color(0x33FFFFFF)).clickable { Store.cambiaPreferito(r.id) }.padding(10.dp))
        }
        Column(Modifier.padding(18.dp)) {
            Text(r.nome, fontSize = 26.sp, fontWeight = FontWeight.Black, color = Inchiostro)
            Spacer(Modifier.height(6.dp))
            FlowRow {
                listOf("⏱ ${r.min} min", "💶 ${euro(r.costo)}", "${Store.emoji(r)} ${r.cucina}", r.cat).forEach {
                    Box(Modifier.padding(end = 6.dp, bottom = 6.dp).clip(RoundedCornerShape(50)).background(Sabbia).padding(horizontal = 12.dp, vertical = 6.dp)) { Text(it, fontSize = 13.sp, color = Inchiostro) }
                }
            }
            Spacer(Modifier.height(10.dp))
            Button(onClick = { a.schermoAcceso(true) }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) { Text("👨‍🍳  Cuciniamo! (passo per passo)", fontSize = 16.sp) }
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ingredienti", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Inchiostro, modifier = Modifier.weight(1f))
                Text("−", fontSize = 24.sp, modifier = Modifier.clip(CircleShape).background(Sabbia).clickable { if (porz > 1) porz-- }.padding(horizontal = 14.dp))
                Text("  $porz ${if (porz == 1) "persona" else "persone"}  ", fontWeight = FontWeight.Bold)
                Text("+", fontSize = 24.sp, modifier = Modifier.clip(CircleShape).background(Sabbia).clickable { if (porz < 12) porz++ }.padding(horizontal = 12.dp))
            }
            Spacer(Modifier.height(8.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Bianco).padding(8.dp)) {
                ingr.forEachIndexed { i, t ->
                    Row(Modifier.fillMaxWidth().clickable { spunta = if (i in spunta) spunta - i else spunta + i }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (i in spunta) "✅" else "⬜", fontSize = 18.sp); Spacer(Modifier.width(10.dp))
                        Text(t, fontSize = 16.sp, color = if (i in spunta) Grigio else Inchiostro, textDecoration = if (i in spunta) TextDecoration.LineThrough else null)
                    }
                }
            }
            Row(Modifier.padding(top = 8.dp)) {
                OutlinedButton(onClick = { Store.aggiungiSpesa(ingr.filterIndexed { i, _ -> i !in spunta }) ; a.scheda.intValue = 4; a.aperta.value = null }, shape = RoundedCornerShape(12.dp)) { Text("🛒 Spesa") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { a.video(r.nome) }, shape = RoundedCornerShape(12.dp)) { Text("▶ Video") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { a.condividi("🍽️ ${r.nome} (per $porz)\n\nIngredienti:\n" + ingr.joinToString("\n") { "• $it" } + "\n\nPreparazione:\n" + r.passi.mapIndexed { i, p -> "${i + 1}. $p" }.joinToString("\n")) }, shape = RoundedCornerShape(12.dp)) { Text("↗") }
            }
            Text("Spunta quello che hai già: in spesa va solo il resto.", color = Grigio, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(18.dp))
            Text("Preparazione", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Inchiostro)
            r.passi.forEachIndexed { i, p ->
                Row(Modifier.padding(top = 12.dp)) {
                    Box(Modifier.size(30.dp).clip(CircleShape).background(Pomodoro), contentAlignment = Alignment.Center) { Text("${i + 1}", color = Color.White, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.width(12.dp))
                    Text(p, fontSize = 16.sp, color = Inchiostro, lineHeight = 22.sp, modifier = Modifier.weight(1f))
                }
            }
            if (r.mia) TextButton(onClick = { Store.s.mie.removeAll { it.id == r.id }; Store.salva(); a.aperta.value = null }, modifier = Modifier.padding(top = 16.dp)) { Text("🗑 Elimina questa ricetta", color = Pomodoro) }
            Spacer(Modifier.height(30.dp))
        }
    }
}

/* ---------------- Modalità cucina ---------------- */
@Composable
fun Cucina(a: MainActivity, r: Ricetta) {
    var i by remember(r.id) { mutableIntStateOf(0) }
    var secondi by remember { mutableIntStateOf(0) }
    var timer by remember { mutableStateOf(false) }
    val p = r.passi[i.coerceIn(0, r.passi.lastIndex)]
    val minuti = Regex("(\\d+)\\s*(minuti|minuto|min)").find(p)?.groupValues?.get(1)?.toIntOrNull()
    LaunchedEffect(i) { Voce.di("Passo ${i + 1}. $p") }
    LaunchedEffect(timer) { while (timer && secondi > 0) { kotlinx.coroutines.delay(1000); secondi--; if (secondi == 0) { timer = false; Voce.di("Tempo scaduto!") } } }
    Column(Modifier.fillMaxSize().background(Inchiostro).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("✕", color = Color.White, fontSize = 24.sp, modifier = Modifier.clickable { a.schermoAcceso(false) }.padding(8.dp))
            Text(r.nome, color = Color.White.copy(alpha = .8f), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${i + 1}/${r.passi.size}", color = Oro, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(progress = { (i + 1f) / r.passi.size }, Modifier.fillMaxWidth().padding(vertical = 12.dp), color = Oro, trackColor = Color(0xFF4A3D35))
        Spacer(Modifier.weight(1f))
        Text(p, color = Color.White, fontSize = 28.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(20.dp))
        if (minuti != null) {
            Button(onClick = { if (timer) timer = false else { secondi = minuti * 60; timer = true } }, colors = ButtonDefaults.buttonColors(containerColor = Oro), shape = RoundedCornerShape(16.dp)) {
                Text(if (timer) "⏱ ${secondi / 60}:${"%02d".format(secondi % 60)}  (ferma)" else "⏱ Timer $minuti minuti", color = Inchiostro, fontSize = 18.sp)
            }
        }
        Spacer(Modifier.weight(1f))
        Row {
            OutlinedButton(onClick = { if (i > 0) i-- }, enabled = i > 0, modifier = Modifier.weight(1f).height(60.dp), shape = RoundedCornerShape(16.dp)) { Text("← Indietro", color = Color.White, fontSize = 16.sp) }
            Spacer(Modifier.width(10.dp))
            OutlinedButton(onClick = { Voce.di(p) }, modifier = Modifier.height(60.dp), shape = RoundedCornerShape(16.dp)) { Text("🔊", fontSize = 20.sp) }
            Spacer(Modifier.width(10.dp))
            Button(onClick = { if (i < r.passi.lastIndex) i++ else { Voce.di("Buon appetito!"); a.schermoAcceso(false) } }, modifier = Modifier.weight(1f).height(60.dp), shape = RoundedCornerShape(16.dp)) {
                Text(if (i < r.passi.lastIndex) "Avanti →" else "Finito! 🍽️", fontSize = 16.sp)
            }
        }
    }
}

/* ---------------- Cosa ho in casa ---------------- */
@Composable
fun Frigo(a: MainActivity) {
    Store.ver.intValue
    var ho by remember { mutableStateOf("") }
    var trovate by remember { mutableStateOf<List<Pair<Ricetta, Int>>?>(null) }
    var stato by remember { mutableStateOf("") }
    var occupato by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun cerca() { trovate = Store.conQuelloCheHo(ho) }
    fun inventa(rich: String) {
        if (occupato) return
        occupato = true; stato = "Il cuoco ci sta pensando…"
        scope.launch {
            val r = Cervello.ricetta(rich)
            occupato = false
            if (r == null) stato = "Non riesco a collegarmi (${Cervello.errore}). Riprova tra poco."
            else { Store.s.mie.add(r); Store.salva(); stato = ""; a.aperta.value = r.id }
        }
    }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(tinta(0xFFDDF1E0), Crema))).padding(18.dp)) {
                Text("Cosa ho in casa?", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Inchiostro)
                Text("Scrivi o di' quello che hai in frigo e in dispensa", color = Grigio)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(ho, { ho = it }, Modifier.weight(1f), placeholder = { Text("es. uova, patate, cipolla") }, shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { cerca() }),
                        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Bianco, unfocusedContainerColor = Bianco))
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.size(56.dp).clip(CircleShape).background(Basilico).clickable { a.parla { t -> ho = t; cerca() } }, contentAlignment = Alignment.Center) { Text("🎙️", fontSize = 24.sp) }
                }
                Spacer(Modifier.height(10.dp))
                Row {
                    Button(onClick = { cerca() }, enabled = ho.isNotBlank(), shape = RoundedCornerShape(14.dp)) { Text("🔍 Cerca tra le ricette") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { inventa("Ho in casa: $ho. Proponi un piatto buono che usa soprattutto questi ingredienti (puoi aggiungere sale, olio, spezie e cose comuni).") },
                        enabled = ho.isNotBlank() && !occupato, colors = ButtonDefaults.buttonColors(containerColor = Basilico), shape = RoundedCornerShape(14.dp)) { Text("✨ Inventa") }
                }
                if (stato.isNotBlank()) Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (occupato) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)); Text(stato, color = Inchiostro)
                }
            }
        }
        trovate?.let { l ->
            item { Text(if (l.isEmpty()) "Nessuna ricetta con questi ingredienti: tocca ✨ Inventa." else "Puoi fare:", fontWeight = FontWeight.Bold, color = Inchiostro, modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) }
            items(l.take(25), key = { it.first.id }) { Scheda(a, it.first) }
        }
        if (trovate == null) item {
            var vuoi by remember { mutableStateOf("") }
            Column(Modifier.padding(14.dp).clip(RoundedCornerShape(18.dp)).background(Bianco).padding(16.dp)) {
                Text("✨ Chiedi una ricetta qualsiasi", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Inchiostro)
                Text("Un piatto che ti ricordi, una cucina straniera, una cena veloce…", color = Grigio, fontSize = 13.sp)
                OutlinedTextField(vuoi, { vuoi = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp), placeholder = { Text("es. sushi fatto in casa, cena con 5 euro") }, shape = RoundedCornerShape(14.dp))
                Button(onClick = { inventa(vuoi) }, enabled = vuoi.isNotBlank() && !occupato, shape = RoundedCornerShape(14.dp)) { Text("Chiedi al cuoco") }
                Spacer(Modifier.height(10.dp))
                FlowRow {
                    listOf("Cena con 5 euro", "Primo veloce in 15 minuti", "Ricetta della nonna con gli avanzi", "Piatto giapponese facile", "Dolce senza forno").forEach { e ->
                        Box(Modifier.padding(end = 6.dp, bottom = 6.dp).clip(RoundedCornerShape(50)).background(Sabbia).clickable { inventa(e) }.padding(horizontal = 12.dp, vertical = 7.dp)) { Text(e, fontSize = 13.sp) }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

/* ---------------- Settimana ---------------- */
@Composable
fun Settimana(a: MainActivity) {
    Store.ver.intValue
    val giorni = listOf("Lunedì", "Martedì", "Mercoledì", "Giovedì", "Venerdì", "Sabato", "Domenica")
    val w = Store.s.settimana
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(tinta(0xFFFFE9B8), Crema))).padding(18.dp)) {
                Text("Menu della settimana", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Inchiostro)
                Text("Pranzo e cena, vario ed economico", color = Grigio)
                Row(Modifier.padding(top = 10.dp)) {
                    Button(onClick = { Store.nuovaSettimana() }, shape = RoundedCornerShape(14.dp)) { Text("🎲 Cambia menu") }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { Store.aggiungiSpesa(w.mapNotNull { Store.ricetta(it) }.flatMap { it.ing }.filter { !it.startsWith("olio") && !it.contains("sale") }); a.scheda.intValue = 4 }, shape = RoundedCornerShape(14.dp)) { Text("🛒 Tutto in spesa") }
                }
            }
        }
        items(giorni.indices.toList()) { g ->
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp).clip(RoundedCornerShape(18.dp)).background(Bianco).padding(12.dp)) {
                Text(giorni[g], fontWeight = FontWeight.Black, color = Pomodoro, fontSize = 16.sp)
                listOf("Pranzo" to w.getOrNull(g * 2), "Cena" to w.getOrNull(g * 2 + 1)).forEach { (q, id) ->
                    val r = id?.let { Store.ricetta(it) } ?: return@forEach
                    Row(Modifier.fillMaxWidth().clickable { a.aperta.value = r.id }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(q, color = Grigio, fontSize = 13.sp, modifier = Modifier.width(56.dp))
                        Text(Store.emoji(r), fontSize = 22.sp); Spacer(Modifier.width(8.dp))
                        Text(r.nome, color = Inchiostro, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        Text("${r.min}′", color = Grigio, fontSize = 12.sp)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

/* ---------------- Spesa ---------------- */
@Composable
fun SpesaUi(a: MainActivity) {
    Store.ver.intValue
    var nuovo by remember { mutableStateOf("") }
    val l = Store.s.spesa
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(tinta(0xFFDDEBFA), Crema))).padding(18.dp)) {
                Text("Lista della spesa", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Inchiostro)
                Text("${l.count { !it.fatto }} da prendere", color = Grigio)
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(nuovo, { nuovo = it }, Modifier.weight(1f), placeholder = { Text("Aggiungi…") }, singleLine = true, shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { Store.aggiungiSpesa(listOf(nuovo)); nuovo = "" }),
                        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Bianco, unfocusedContainerColor = Bianco))
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { Store.aggiungiSpesa(listOf(nuovo)); nuovo = "" }, shape = RoundedCornerShape(14.dp)) { Text("+") }
                }
                if (l.isNotEmpty()) Row(Modifier.padding(top = 8.dp)) {
                    TextButton(onClick = { a.condividi("🛒 Spesa\n" + l.filter { !it.fatto }.joinToString("\n") { "• ${it.t}" }) }) { Text("↗ Condividi") }
                    TextButton(onClick = { l.removeAll { it.fatto }; Store.salva() }) { Text("Togli presi") }
                    TextButton(onClick = { l.clear(); Store.salva() }) { Text("Svuota", color = Pomodoro) }
                }
            }
        }
        if (l.isEmpty()) item { Text("La lista è vuota. Dalle ricette tocca \"🛒 🛒 Spesa\" in una ricetta.", color = Grigio, modifier = Modifier.padding(20.dp), textAlign = TextAlign.Start) }
        items(l.sortedBy { it.fatto }) { v ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 3.dp).clip(RoundedCornerShape(14.dp)).background(Bianco).clickable { v.fatto = !v.fatto; Store.salva() }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(if (v.fatto) "✅" else "⬜", fontSize = 20.sp); Spacer(Modifier.width(12.dp))
                Text(v.t, fontSize = 16.sp, color = if (v.fatto) Grigio else Inchiostro, textDecoration = if (v.fatto) TextDecoration.LineThrough else null, modifier = Modifier.weight(1f))
                Text("✕", color = Grigio, modifier = Modifier.clickable { l.remove(v); Store.salva() }.padding(6.dp))
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
