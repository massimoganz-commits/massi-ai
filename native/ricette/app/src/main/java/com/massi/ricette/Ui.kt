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
    val dens = androidx.compose.ui.platform.LocalDensity.current
    val grande = Store.s.testoGrande
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(dens.density, dens.fontScale * (if (grande) 1.18f else 1f))) {
    MaterialTheme(colorScheme = if (scuro) darkColorScheme(primary = Pomodoro, secondary = Basilico, background = Crema, surface = Bianco, onSurface = Inchiostro, onBackground = Inchiostro,
        surfaceVariant = Sabbia, onSurfaceVariant = Grigio, surfaceContainer = Bianco)
        else lightColorScheme(primary = Pomodoro, secondary = Basilico, background = Crema, surface = Bianco, onSurface = Inchiostro, onBackground = Inchiostro), content = content)
    }
}

/* scritta della barra in basso: sempre su una riga, anche col carattere grande del telefono (25/12: "Settimana" andava a capo) */
@Composable
fun VoceBarra(t: String) {
    val scala = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
    var g by remember(t, scala) { mutableStateOf(12f * minOf(scala, 1.15f) / scala) }
    Text(t, fontSize = g.sp, letterSpacing = 0.sp, maxLines = 1, softWrap = false, onTextLayout = { if (it.hasVisualOverflow && g * scala > 8f) g *= .94f })
}

@Composable
fun App(a: MainActivity) {
    Store.ver.intValue
    val id = a.aperta.value
    if (id != null) { Store.ricetta(id)?.let { if (a.cucina.value) Box(Modifier.fillMaxSize().systemBarsPadding()) { Cucina(a, it) } else Box(Modifier.fillMaxSize().navigationBarsPadding()) { Dettaglio(a, it) } } ?: run { a.aperta.value = null }; return }
    if (a.impostazioni.value) { Box(Modifier.fillMaxSize().systemBarsPadding()) { Impostazioni(a) }; return }
    Scaffold(containerColor = Crema, bottomBar = {
        NavigationBar(containerColor = Bianco) {
            listOf("🇮🇹" to "Italiana", "🌍" to "Estere", "🧊" to "Cosa ho", "📅" to "Settimana", "🛒" to "Spesa").forEachIndexed { i, (ic, t) ->
                NavigationBarItem(selected = a.scheda.intValue == i, onClick = { a.scheda.intValue = i }, icon = { Text(ic, fontSize = 20.sp) },
                    label = { VoceBarra(t) }, colors = NavigationBarItemDefaults.colors(indicatorColor = Sabbia))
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
    Store.ver.intValue
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp).shadow(2.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(Bianco)
        .clickable { a.aperta.value = r.id }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(84.dp).background(sfondo(r)), contentAlignment = Alignment.Center) { Text(Store.emoji(r), fontSize = 38.sp) }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(r.nome, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Inchiostro, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${r.cucina} · ⏱ ${r.min} min · ${euro(r.costo)}", color = Grigio, fontSize = 13.sp)
        }
        Text(if (Store.preferito(r.id)) "❤️" else "🤍", fontSize = 20.sp, modifier = Modifier.semantics { contentDescription = if (Store.preferito(r.id)) "Togli dai preferiti" else "Aggiungi ai preferiti" }.clickable { Store.cambiaPreferito(r.id) }.padding(14.dp))
    }
}

val CONT_EMOJI = mapOf("Europa" to "🏰", "Africa" to "🌍", "Asia" to "🏯", "Medio Oriente" to "🕌", "Americhe" to "🌎", "Oceania" to "🏝️")

/* ---------------- Elenco ---------------- */
@Composable
fun Elenco(a: MainActivity, estero: Boolean) {
    Store.ver.intValue
    var cerca by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf("Tutte") }
    var filtro by remember { mutableStateOf("") }
    var regione by remember { mutableStateOf("") }
    val tutte = Store.tutte().filter { it.estero == estero && Store.vaBene(it) }.let { l -> if (Store.s.economiche) l.sortedBy { Info.stima(it, it.porz).porzione } else l }
    val vis = tutte.filter { r ->
        (cat == "Tutte" || (if (estero) r.cont == cat else r.cat == cat)) && (regione.isBlank() || r.cucina == regione) &&
            (cerca.isBlank() || (r.nome + " " + r.ing.joinToString(" ") + " " + r.cucina + " " + r.cont).lowercase().contains(cerca.lowercase().trim())) &&
            when (filtro) { "veloci" -> r.min <= 20; "economiche" -> r.costo == 1; "preferiti" -> Store.preferito(r.id); "mie" -> r.mia; else -> true }
    }
    val cats = if (estero) listOf("Tutte") + Store.CONTINENTI else listOf("Tutte") + Store.CATEGORIE
    val regioni = if (estero) Store.PAESI.filter { p -> tutte.any { it.cucina == p && (cat == "Tutte" || it.cont == cat) } } else Store.REGIONI.filter { g -> tutte.any { it.cucina == g } }
    val scope = rememberCoroutineScope()
    var pensa by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(tinta(0xFFFFE3CC), Crema))).padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 8.dp)) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (estero) "Cucine dal mondo" else "Ricette di casa", Modifier.weight(1f), fontSize = 28.sp, fontWeight = FontWeight.Black, color = Inchiostro)
                    Text(if (Aspetto.scuro.value) "☀️" else "🌙", fontSize = 22.sp, modifier = Modifier.clip(CircleShape).background(Bianco).clickable { Aspetto.cambia(ctx) }
                        .semantics { contentDescription = "Tema chiaro o scuro" }.padding(10.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("⚙️", fontSize = 22.sp, modifier = Modifier.clip(CircleShape).background(Bianco).clickable { a.impostazioni.value = true }
                        .semantics { contentDescription = "Impostazioni" }.padding(10.dp))
                }
                Text(if (estero) "${Store.PAESI.size} paesi, ${tutte.size} ricette: la cucina di casa di tutto il mondo" else "Cucina italiana buona, semplice e che costa poco", color = Grigio, fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(cerca, { cerca = it }, Modifier.fillMaxWidth().semantics { contentDescription = "Cerca piatto o ingrediente" }, placeholder = { Text("Cerca piatto o ingrediente") }, singleLine = true,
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
        item { LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), modifier = Modifier.padding(vertical = 4.dp)) { items(cats) { c -> Chip(if (c == "Tutte") c else (if (estero) CONT_EMOJI[c] ?: "🌍" else Store.EMOJI[c] ?: "") + " " + c, cat == c) { cat = c; if (estero) regione = "" } } } }
        if (estero) item {
            val rg = regioni
            LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), modifier = Modifier.padding(bottom = 4.dp)) {
                items(rg) { p -> Chip(Store.bandiera(p) + " " + p, regione == p) { regione = if (regione == p) "" else p } }
            }
        }
        if (estero && regione.isNotBlank()) item {
            val p = regione
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp).clip(RoundedCornerShape(18.dp)).background(Bianco).padding(14.dp)) {
                Text("${Store.bandiera(p)}  Cucina: $p", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Inchiostro)
                Text("Piatti tipici e tradizioni. Su YouTube scegli tu il video che ti piace.", color = Grigio, fontSize = 13.sp)
                Row(Modifier.padding(top = 8.dp)) {
                    OutlinedButton(onClick = { a.videoRicerca("cucina tipica $p ricette tradizionali") }, shape = RoundedCornerShape(12.dp)) { Text("▶ Video su YouTube") }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = {
                        if (pensa.isBlank()) { pensa = "Il cuoco ci sta pensando…"
                            scope.launch {
                                try {
                                    val gia = Store.tutte().filter { it.cucina == p }.joinToString { it.nome }
                                    val r = Cervello.ricetta("Un altro piatto tipico e tradizionale della cucina di $p (paese: $p), diverso da: $gia. Metti \"cucina\":\"$p\" e \"estero\":true. Se un ingrediente è difficile da trovare in Italia, indica il sostituto.")
                                    if (r == null) pensa = Cervello.messaggio() else {
                                        r.cucina = p; r.estero = true; r.cont = Store.base.firstOrNull { it.cucina == p }?.cont ?: ""
                                        Store.s.mie.add(r); Store.salva(); pensa = ""; a.aperta.value = r.id
                                    }
                                } finally { if (pensa == "Il cuoco ci sta pensando…") pensa = "" }
                            }
                        }
                    }, shape = RoundedCornerShape(12.dp)) { Text("✨ Un'altra ricetta") }
                }
                if (pensa.isNotBlank()) Text(pensa, color = Grigio, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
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
    var porz by remember(r.id) { mutableIntStateOf(if (Store.s.persone > 0) Store.s.persone else r.porz) }
    val f = porz.toDouble() / r.porz
    val ingr = r.ing.map { Store.scala(it, f) }
    var spunta by remember(r.id) { mutableStateOf(setOf<Int>()) }
    Column(Modifier.fillMaxSize().background(Crema).verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().height(220.dp).background(sfondo(r))) {
            Text(Store.emoji(r), fontSize = 110.sp, modifier = Modifier.align(Alignment.Center))
            Text("←", fontSize = 26.sp, color = Color.White, modifier = Modifier.statusBarsPadding().semantics { contentDescription = "Indietro" }.padding(10.dp).clip(CircleShape).background(Color(0x33000000)).clickable { a.aperta.value = null }.padding(horizontal = 14.dp, vertical = 4.dp))
            Text(if (Store.preferito(r.id)) "❤️" else "🤍", fontSize = 24.sp, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(10.dp).clip(CircleShape).background(Color(0x33FFFFFF)).clickable { Store.cambiaPreferito(r.id) }.padding(10.dp))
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
            Button(onClick = { a.schermoAcceso(true) }, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp), shape = RoundedCornerShape(16.dp)) { Text("👨‍🍳  Cuciniamo passo per passo", fontSize = 16.sp, color = Color.White, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ingredienti", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Inchiostro, modifier = Modifier.weight(1f))
                Text("−", fontSize = 24.sp, color = Inchiostro, modifier = Modifier.clip(CircleShape).background(Sabbia).clickable { if (porz > 1) porz-- }.padding(horizontal = 14.dp))
                Text("  $porz ${if (porz == 1) "persona" else "persone"}  ", fontWeight = FontWeight.Bold, color = Inchiostro)
                Text("+", fontSize = 24.sp, color = Inchiostro, modifier = Modifier.clip(CircleShape).background(Sabbia).clickable { if (porz < 12) porz++ }.padding(horizontal = 12.dp))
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
                OutlinedButton(onClick = { a.videoRicerca(r.nome + " ricetta" + if (r.estero) " " + r.cucina else "") }, shape = RoundedCornerShape(12.dp)) { Text("▶ Video") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { a.condividi("🍽️ ${r.nome} (per $porz)\n\nIngredienti:\n" + ingr.joinToString("\n") { "• $it" } + "\n\nPreparazione:\n" + r.passi.mapIndexed { i, p -> "${i + 1}. $p" }.joinToString("\n")) }, shape = RoundedCornerShape(12.dp)) { Text("↗") }
            }
            Text("Spunta quello che hai già: in spesa va solo il resto.", color = Grigio, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(18.dp))
            SchedaInfo(r, porz)
            Spacer(Modifier.height(18.dp))
            Text("Preparazione", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Inchiostro)
            r.passi.forEachIndexed { i, p ->
                Row(Modifier.padding(top = 12.dp)) {
                    Box(Modifier.size(30.dp).clip(CircleShape).background(Pomodoro), contentAlignment = Alignment.Center) { Text("${i + 1}", color = Color.White, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.width(12.dp))
                    Text(p, fontSize = 16.sp, color = Inchiostro, lineHeight = 22.sp, modifier = Modifier.weight(1f))
                }
            }
            val vv = r.varianti.orEmpty()
            if (vv.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Text("Varianti", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Inchiostro)
                vv.forEach { v -> Text("🔁  $v", fontSize = 16.sp, color = Inchiostro, lineHeight = 22.sp, modifier = Modifier.padding(top = 8.dp)) }
            }
            Spacer(Modifier.height(18.dp))
            ScopriDiPiu(r)
            if (r.mia) TextButton(onClick = { Store.s.mie.removeAll { it.id == r.id }; Store.salva(); a.aperta.value = null }, modifier = Modifier.padding(top = 16.dp)) { Text("🗑 Elimina questa ricetta", color = Pomodoro) }
            Spacer(Modifier.height(30.dp))
        }
    }
}

/* ---------------- Modalità cucina ---------------- */
@Composable
fun Cucina(a: MainActivity, r: Ricetta) {
    Store.ver.intValue   // se cambiano i dati si ridisegna subito (25/12: restavano le scritte di prima)
    var i by remember(r.id) { mutableIntStateOf(0) }
    var secondi by remember { mutableIntStateOf(0) }
    var timer by remember { mutableStateOf(false) }
    val p = r.passi[i.coerceIn(0, r.passi.lastIndex)]
    val minuti = Regex("(\\d+)\\s*(minuti|minuto|min)").find(p)?.groupValues?.get(1)?.toIntOrNull()
    LaunchedEffect(i) { if (Store.s.voceCucina) Voce.di("Passo ${i + 1}. $p") }
    LaunchedEffect(timer) { while (timer && secondi > 0) { kotlinx.coroutines.delay(1000); secondi--; if (secondi == 0) { timer = false; Voce.di("Tempo scaduto!") } } }
    Column(Modifier.fillMaxSize().background(Color(0xFF2B211C)).padding(20.dp)) {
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
                Text(if (timer) "⏱ ${secondi / 60}:${"%02d".format(secondi % 60)}  (ferma)" else "⏱ Timer $minuti minuti", color = Color(0xFF2B211C), fontSize = 18.sp)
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
            if (r == null) stato = Cervello.messaggio()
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


/* ---------------- Informazioni: costo, calorie, diete ---------------- */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SchedaInfo(r: Ricetta, porz: Int) {
    val st = remember(r.id, porz) { Info.stima(r, porz) }
    var dettaglio by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Bianco).padding(16.dp)) {
        Text("Quanto costa e cosa contiene", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Inchiostro)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Numero("💶", Info.euro(st.porzione), "a porzione")
            Numero("🧾", Info.euro(st.totale), "per $porz")
            Numero("🔥", "${st.kcal}", "kcal a porz.")
        }
        Spacer(Modifier.height(10.dp))
        FlowRow {
            val tag = mutableListOf("📊 ${Info.difficolta(r)}")
            if (Info.vegano(r)) tag.add("🌱 Vegano") else if (Info.vegetariano(r)) tag.add("🥕 Vegetariano")
            if (Info.senzaGlutine(r)) tag.add("🌾 Senza glutine")
            if (Info.senzaLattosio(r)) tag.add("🥛 Senza lattosio")
            tag.forEach { Box(Modifier.padding(end = 6.dp, bottom = 6.dp).clip(RoundedCornerShape(50)).background(Sabbia).padding(horizontal = 10.dp, vertical = 5.dp)) { Text(it, fontSize = 13.sp, color = Inchiostro) } }
        }
        Text("🧊 " + Info.conservazione(r), fontSize = 14.sp, color = Inchiostro, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp))
        TextButton(onClick = { dettaglio = !dettaglio }, contentPadding = PaddingValues(0.dp)) { Text(if (dettaglio) "Nascondi i costi" else "Vedi quanto costa ogni ingrediente", color = Pomodoro) }
        if (dettaglio) st.voci.forEach { (t, c) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                Text(Store.scala(t, porz.toDouble() / r.porz), Modifier.weight(1f), fontSize = 13.sp, color = Grigio)
                Text(Info.euro(c), fontSize = 13.sp, color = Inchiostro, fontWeight = FontWeight.SemiBold)
            }
        }
        Text("Prezzi medi da supermercato, indicativi. Calorie stimate dagli ingredienti.", fontSize = 11.sp, color = Grigio, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
fun Numero(e: String, v: String, t: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(e, fontSize = 20.sp)
        Text(v, fontSize = 18.sp, fontWeight = FontWeight.Black, color = Pomodoro)
        Text(t, fontSize = 11.sp, color = Grigio)
    }
}

/* ---------------- Scopri di più (Gemini, salvato sul telefono) ---------------- */
@Composable
fun ScopriDiPiu(r: Ricetta) {
    Store.ver.intValue   // se cambiano i dati si ridisegna subito (25/12: restavano le scritte di prima)
    val scope = rememberCoroutineScope()
    var j by remember(r.id) { mutableStateOf(Store.s.extra[r.id.toString()]?.let { try { org.json.JSONObject(it) } catch (_: Exception) { null } }) }
    var carica by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(tinta(0xFFFFF1D6)).padding(16.dp)) {
        Text("📖 Scopri di più", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Inchiostro)
        val x = j
        if (x == null) {
            Text("Storia del piatto, segreti dello chef, errori da evitare, varianti, vino giusto e come risparmiare.", fontSize = 14.sp, color = Grigio, modifier = Modifier.padding(vertical = 6.dp))
            Button(onClick = { carica = true; scope.launch { j = Approfondisci.di(r); carica = false } }, enabled = !carica, shape = RoundedCornerShape(12.dp)) {
                Text(if (carica) "Sto scrivendo…" else "✨ Raccontamelo")
            }
            if (!carica && Cervello.errore.isNotBlank()) Text(Cervello.messaggio(), fontSize = 12.sp, color = Grigio)
        } else {
            fun lista(k: String) = x.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
            @Composable fun blocco(t: String, v: String) { if (v.isNotBlank()) { Text(t, fontWeight = FontWeight.Bold, color = Pomodoro, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp)); Text(v, fontSize = 15.sp, color = Inchiostro, lineHeight = 21.sp) } }
            blocco("Il piatto", x.optString("descrizione"))
            blocco("📜 La storia", x.optString("storia"))
            blocco("👨‍🍳 I segreti dello chef", lista("segreti").joinToString("\n") { "• $it" })
            blocco("⚠️ Errori da evitare", lista("errori").joinToString("\n") { "• $it" })
            blocco("🔄 Varianti", lista("varianti").joinToString("\n") { "• $it" })
            blocco("🍷 Da bere", x.optString("abbinamento"))
            blocco("📅 Stagione", x.optString("stagione"))
            blocco("💡 Per spendere meno", x.optString("risparmio"))
            blocco("🤓 Curiosità", x.optString("curiosita"))
        }
    }
}

/* ---------------- Impostazioni ---------------- */
@Composable
fun Impostazioni(a: MainActivity) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Store.ver.intValue
    val s = Store.s
    var k by remember { mutableStateOf(s.chiave) }
    Column(Modifier.fillMaxSize().background(Crema).verticalScroll(rememberScrollState()).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("←", fontSize = 26.sp, color = Inchiostro, modifier = Modifier.clip(CircleShape).clickable { a.impostazioni.value = false }.padding(horizontal = 12.dp, vertical = 4.dp))
            Text("Impostazioni", fontSize = 26.sp, fontWeight = FontWeight.Black, color = Inchiostro)
        }
        Spacer(Modifier.height(14.dp))
        Riquadro("🎨 Aspetto") {
            Riga("Tema scuro", Aspetto.scuro.value) { Aspetto.cambia(ctx) }
            Riga("Caratteri più grandi", s.testoGrande) { s.testoGrande = it; Store.salva() }
        }
        Riquadro("👥 Quante persone siete") {
            Text(if (s.persone == 0) "Come scritto nella ricetta" else "Dosi calcolate per ${s.persone} ${if (s.persone == 1) "persona" else "persone"}", color = Grigio, fontSize = 14.sp)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Text("−", fontSize = 26.sp, modifier = Modifier.clip(CircleShape).background(Sabbia).clickable { if (s.persone > 0) { s.persone--; Store.salva() } }.padding(horizontal = 16.dp))
                Text("  ${if (s.persone == 0) "ricetta" else s.persone}  ", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Inchiostro)
                Text("+", fontSize = 26.sp, modifier = Modifier.clip(CircleShape).background(Sabbia).clickable { if (s.persone < 12) { s.persone++; Store.salva() } }.padding(horizontal = 14.dp))
            }
        }
        Riquadro("🥗 Cosa mangi") {
            listOf("tutto" to "Mangio di tutto", "vegetariano" to "Vegetariano", "vegano" to "Vegano", "senzaglutine" to "Senza glutine", "senzalattosio" to "Senza lattosio").forEach { (v, t) ->
                Row(Modifier.fillMaxWidth().clickable { s.dieta = v; Store.salva() }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = s.dieta == v, onClick = { s.dieta = v; Store.salva() }); Text(t, color = Inchiostro, fontSize = 16.sp)
                }
            }
            Text("Le ricette che non vanno bene vengono nascoste.", color = Grigio, fontSize = 12.sp)
        }
        Riquadro("💶 Spesa") {
            Riga("Mostra prima le ricette più economiche", s.economiche) { s.economiche = it; Store.salva() }
        }
        Riquadro("👨‍🍳 Modalità cucina") {
            Riga("Leggi i passaggi a voce", s.voceCucina) { s.voceCucina = it; Store.salva() }
            Riga("Tieni lo schermo acceso", s.schermoAcceso) { s.schermoAcceso = it; Store.salva() }
        }
        Riquadro("✨ Intelligenza artificiale") {
            Text("Chiave Gemini gratuita (facoltativa): senza chiave usa il server comune.", color = Grigio, fontSize = 13.sp)
            OutlinedTextField(k, { k = it.trim() }, Modifier.fillMaxWidth().padding(top = 6.dp), singleLine = true, placeholder = { Text("Incolla qui la chiave") }, visualTransformation = Nascosta)
            PrendiChiave("Gemini")
            TextButton(onClick = { s.chiave = k; Store.salva() }) { Text("Salva chiave", color = Pomodoro) }
            ChiaviRiserva(Grigio)
            TextButton(onClick = { s.extra.clear(); Store.salva() }) { Text("Cancella gli approfondimenti salvati", color = Grigio) }
        }
        Text("${Store.tutte().size} ricette · ${Store.tutte().count { it.cat == "Dolci" }} dolci", color = Grigio, fontSize = 12.sp)
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
fun Riquadro(t: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(18.dp)).background(Bianco).padding(16.dp)) {
        Text(t, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Inchiostro, modifier = Modifier.padding(bottom = 6.dp))
        content()
    }
}

@Composable
fun Riga(t: String, v: Boolean, on: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { on(!v) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(t, Modifier.weight(1f), color = Inchiostro, fontSize = 15.sp)
        Switch(checked = v, onCheckedChange = on, colors = SwitchDefaults.colors(checkedTrackColor = Pomodoro))
    }
}
