@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.massi.agente

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private fun icona(nome: String, d: String) = ImageVector.Builder(nome, 24.dp, 24.dp, 24f, 24f).addPath(addPathNodes(d), fill = SolidColor(Color.White)).build()
val Microfono by lazy { icona("mic", "M12,14c1.66,0 3,-1.34 3,-3V5c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5v6c0,1.66 1.34,3 3,3zM17.3,11c0,3 -2.54,5.1 -5.3,5.1S6.7,14 6.7,11H5c0,3.41 2.72,6.23 6,6.72V21h2v-3.28c3.28,-0.48 6,-3.3 6,-6.72h-1.7z") }
private val Fotocamera by lazy { icona("foto", "M9,2L7.17,4H4c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2h-3.17L15,2H9zM12,17c-2.76,0 -5,-2.24 -5,-5s2.24,-5 5,-5s5,2.24 5,5s-2.24,5 -5,5zM12,9a3,3 0 1,0 0,6a3,3 0 1,0 0,-6z") }
private val Vetro = Color(0xFF171A30)
private val Bordo = Color.White.copy(alpha = .08f)
private val Chiaro = Color(0xFFD9DCF7)

/** Un riquadro della schermata Agente: vetro scuro con un filo di bordo. */
@Composable private fun Vetrina(m: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val f = RoundedCornerShape(22.dp)
    Column(m.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(f).background(Vetro.copy(alpha = .90f)).border(1.dp, Bordo, f).padding(16.dp), content = content)
}
@Composable private fun Sopra(t: String) { Text(t, color = Grigio, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp)) }

/* ---------------- Agente ---------------- */
@Composable
fun Home(a: MainActivity) {
    Store.ver.intValue
    val fa = { Vivo.ora(a.pensa.value) }
    var cmd by remember { mutableStateOf(TextFieldValue("")) }
    val casella = remember { FocusRequester() }
    val fuoco = androidx.compose.ui.platform.LocalFocusManager.current; val scorre = rememberScrollState(); val giro = rememberCoroutineScope()
    /** Chiude la tastiera e torna su, dove si vede la risposta. */
    fun mostra() { fuoco.clearFocus(); giro.launch { scorre.animateScrollTo(0) } }
    /** Mette l'inizio della frase nella casella, col cursore in fondo: Massi finisce di scrivere e manda. */
    fun comincia(t: String) { cmd = TextFieldValue(t, TextRange(t.length)); try { casella.requestFocus() } catch (_: Exception) {} }
    fun manda() { val t = cmd.text.trim(); if (t.isNotBlank()) { mostra(); a.comando(t); cmd = TextFieldValue("")
        // la tastiera del vivo a volte rimette la frase appena mandata mentre si chiude: la tolgo di nuovo
        giro.launch { repeat(4) { kotlinx.coroutines.delay(150); if (cmd.text.trim() == t) cmd = TextFieldValue("") } } } }
    Box(Modifier.fillMaxSize()) {
        LuciCheScorrono(Modifier.fillMaxSize(), fa)
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scorre)) {
                Testata()
                Personaggio(a, fa)
                Risposta(a)
                if (Registratore.attivo.value || Registratore.ultimo.value.isNotBlank()) Vetrina {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (Registratore.attivo.value) { Box(Modifier.size(10.dp).clip(CircleShape).background(Rosso)); Spacer(Modifier.width(10.dp)) }
                        Text(if (Registratore.attivo.value) "Sto registrando" else Registratore.ultimo.value, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    }
                    if (Registratore.attivo.value) Button(onClick = { a.risposta.value = Registratore.ferma(a) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.padding(top = 10.dp)) { Text("Ferma e salva") }
                }
                if (Guida.attiva) ServeAccessibilita(a)
                Rapidi(a, ::comincia, ::mostra)
                Recenti(a, ::mostra)
                if (Guida.attiva) ComeLavoro(a)
                Preparazione(a)
                Spacer(Modifier.height(16.dp))
            }
            // la casella resta sempre qui sotto, a portata di pollice
            Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Fondo.copy(alpha = .95f)))).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                val ascolta = Vivo.ascolta.value
                Box(Modifier.size(54.dp).clip(CircleShape).background(if (ascolta) SolidColor(Rosso) else Grad).clickable { a.ascolta() }, contentAlignment = Alignment.Center) {
                    Icon(if (ascolta) Icons.Rounded.Close else Microfono, if (ascolta) "Smetti di ascoltare" else "Microfono", tint = Color.White, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(10.dp))
                OutlinedTextField(cmd, { cmd = it }, Modifier.weight(1f).focusRequester(casella), placeholder = { Text("Scrivi un comando", maxLines = 1, overflow = TextOverflow.Ellipsis) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { manda() }), shape = RoundedCornerShape(27.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Vetro, unfocusedContainerColor = Vetro, unfocusedBorderColor = Bordo, focusedBorderColor = Viola, unfocusedPlaceholderColor = Grigio, focusedPlaceholderColor = Grigio),
                    trailingIcon = { IconButton({ manda() }) { Icon(Icons.AutoMirrored.Rounded.Send, "Vai", tint = if (cmd.text.isBlank()) Grigio else Azzurro) } })
            }
        }
    }
}

/** Nome, profilo e i tre modi di rispondere ai messaggi in una riga sola. */
@Composable private fun Testata() {
    val d = Store.d
    Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Viola.copy(alpha = .38f), Color.Transparent))).padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp)) {
        Text(Store.profilo().nome, fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color.White)
        Text("Il tuo assistente", color = Color(0xFFD6D0FF), fontSize = 14.sp)
        if (d.profili.size > 1) FlowRow(Modifier.padding(top = 10.dp)) { d.profili.forEach { p -> Pillola(p.nome, d.attivo == p.id) { d.attivo = p.id; Store.salva() } } }
        Text("Ai messaggi rispondo così", color = Grigio, fontSize = 13.sp, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
        val f = RoundedCornerShape(18.dp)
        Row(Modifier.fillMaxWidth().clip(f).background(Vetro.copy(alpha = .92f)).border(1.dp, Bordo, f).padding(4.dp)) {
            listOf(Triple("auto", "Da solo", Verde), Triple("chiedi", "Chiedo a te", Giallo), Triple("spento", "Spento", Rosso)).forEach { (id, nome, c) ->
                val si = d.modo == id
                Box(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (si) c else Color.Transparent).clickable { d.modo = id; Store.salva() }.semantics { selected = si }.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                    Text(nome, color = if (si) Color(0xFF14162A) else Chiaro, fontSize = 14.sp, fontWeight = if (si) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                }
            }
        }
        Text(when (d.modo) { "auto" -> "Mando da solo solo le risposte sicure. Per le altre ti avviso con un suono."; "chiedi" -> "Preparo la risposta e aspetto il tuo sì."; else -> "Leggo soltanto, non rispondo a nessuno." }, color = Grigio, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

/** La statuina di Massi: la tocchi e ti ascolta. */
@Composable private fun Personaggio(a: MainActivity, fa: () -> Fa) {
    Column(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val voce = if (Vivo.ascolta.value) "Ti ascolto, tocca per fermare" else "Parla"
        if (BuildConfig.PROFILO != "francy") Box(Modifier.size(260.dp, 296.dp).clickable(remember { MutableInteractionSource() }, null) { a.ascolta() }.semantics { contentDescription = voce }, contentAlignment = Alignment.TopCenter) {
            OndaViva(Modifier.size(260.dp).offset(y = (-34).dp), fa)
            Statuina(Modifier.fillMaxSize().padding(top = 8.dp), fa)
        } else Box(Modifier.size(210.dp), contentAlignment = Alignment.Center) {
            OndaViva(Modifier.fillMaxSize(), fa)
            Box(Modifier.size(112.dp).clip(CircleShape).background(Grad).clickable { a.ascolta() }.semantics { contentDescription = voce }, contentAlignment = Alignment.Center) {
                if (a.pensa.value) CircularProgressIndicator(color = Color.White) else Icon(Microfono, null, tint = Color.White, modifier = Modifier.size(48.dp))
            }
        }
        val dice = when (fa()) { Fa.ASCOLTA -> "Ti ascolto…"; Fa.PENSA -> "Ci penso…"; Fa.PARLA -> if (BuildConfig.PROFILO == "francy") "Ti rispondo" else ""; else -> "" }
        if (dice.isNotBlank()) Text(dice, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(vertical = 6.dp))
    }
}

/** Un posto solo per tutto: cosa ha detto Massi, la risposta, il lavoro in corso con i passi e com'è finita. */
@Composable private fun Risposta(a: MainActivity) {
    val lavora = Guida.lavora.value; val esito = Guida.esito.value; val passi = Guida.passi.toList()
    val risposta = a.risposta.value; val suo = Guida.attiva && (lavora || risposta.startsWith("Ci penso io") || risposta.startsWith("Apro la fotocamera e"))
    Vetrina(Modifier.animateContentSize()) {
        if (a.sentito.value.isNotBlank()) Text("“${a.sentito.value}”", color = Color(0xFFBFB3FF), fontSize = 14.sp, modifier = Modifier.padding(bottom = 6.dp))
        if (suo && lavora) Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(20.dp), color = Azzurro, strokeWidth = 2.5.dp); Spacer(Modifier.width(12.dp))
            Text(risposta, color = Color.White, fontSize = 16.sp, modifier = Modifier.weight(1f))
            TextButton({ Guida.ferma() }) { Text("Ferma", color = Rosso, fontWeight = FontWeight.Bold) }
        } else Text(if (suo && esito.isNotBlank()) esito else risposta, color = Color.White, fontSize = 17.sp, lineHeight = 24.sp)
        if (suo && lavora) Nascosto.vista.value?.let { b -> Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.Image(b.asImageBitmap(), "Schermo nascosto", Modifier.height(190.dp).clip(RoundedCornerShape(14.dp)).border(1.dp, Bordo, RoundedCornerShape(14.dp))); Spacer(Modifier.width(12.dp))
            Text("Sto lavorando qui, di nascosto. Tu usa pure il telefono.", color = Grigio, fontSize = 14.sp) } }
        if (suo && passi.isNotEmpty()) Column(Modifier.padding(top = 10.dp)) { passi.takeLast(6).forEach { Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Check, null, tint = Verde, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(8.dp)); Text(it, color = Grigio, fontSize = 14.sp) } } }
    }
}

/** Finché manca il permesso, è la prima cosa che si vede sotto la risposta. */
@Composable private fun ServeAccessibilita(a: MainActivity) {
    Store.ver.intValue
    val manca = !a.maniAttive(); if (!manca && a.statoMani.intValue != 2) return
    Vetrina {
        Row { Icon(Icons.Rounded.Warning, null, tint = Giallo); Spacer(Modifier.width(12.dp))
            Text(if (manca) "Per usare le app al posto tuo mi serve il permesso di Accessibilità." else "Il permesso è acceso, ma Android non mi ha collegato. Spegnimi e riaccendimi in Accessibilità.", color = Color.White, fontSize = 15.sp) }
        Button(onClick = { a.apri("mani") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.padding(top = 10.dp)) { Text(if (manca) "Accendi in Accessibilità" else "Apri Accessibilità") }
    }
}

/** Le cose di tutti i giorni: alcune partono subito, le altre preparano la frase nella casella. */
@Composable private fun Rapidi(a: MainActivity, comincia: (String) -> Unit, mostra: () -> Unit) {
    class Voce(val nome: String, val ic: ImageVector, val c: Color, val fai: () -> Unit)
    val voci = listOf(
        Voce("Foto", Fotocamera, Color(0xFFFF5FA8)) { a.comando("Scatta una foto"); mostra() },
        Voce("Registra", Microfono, Rosso) { a.comando("Apri il registratore"); mostra() },
        Voce("WhatsApp", Icons.Rounded.MailOutline, Verde) { comincia("Manda un WhatsApp a ") },
        Voce("Chiama", Icons.Rounded.Call, Azzurro) { comincia("Chiama ") },
        Voce("Agenda", Icons.Rounded.DateRange, Color(0xFF8FB0FF)) { a.comando("Cosa ho in agenda domani?"); mostra() },
        Voce("Sveglia", Icons.Rounded.Notifications, Giallo) { comincia("Sveglia alle ") },
        Voce("Vicino a me", Icons.Rounded.LocationOn, Color(0xFFFFB648)) { comincia("Trovami qui vicino ") },
        Voce("PDF", Icons.Rounded.Create, Color(0xFFBFB3FF)) { comincia("Crea un PDF con ") })
    Sopra("Tocca e vai")
    Column(Modifier.padding(horizontal = 12.dp)) { voci.chunked(4).forEach { riga -> Row { riga.forEach { v ->
        val f = RoundedCornerShape(20.dp)
        Column(Modifier.weight(1f).padding(4.dp).clip(f).background(Vetro.copy(alpha = .90f)).border(1.dp, Bordo, f).clickable(onClick = v.fai).padding(vertical = 14.dp, horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(v.ic, null, tint = v.c, modifier = Modifier.size(26.dp)); Spacer(Modifier.height(8.dp))
            Text(v.nome, color = Chiaro, fontSize = (12.5f / androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)).sp, maxLines = 1, softWrap = false, textAlign = TextAlign.Center, letterSpacing = 0.sp)
        } } } } }
}

@Composable private fun Frase(t: String, ic: ImageVector, fai: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = fai).padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(ic, null, tint = Grigio, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(12.dp)); Text(t, color = Chiaro, fontSize = 15.sp, modifier = Modifier.weight(1f)) }
}

/** Gli ultimi comandi, da rifare con un tocco. Gli esempi stanno chiusi sotto. */
@Composable private fun Recenti(a: MainActivity, mostra: () -> Unit) {
    var tutti by remember { mutableStateOf(false) }
    val ultimi = Store.d.comandi.distinct().take(4)
    if (ultimi.isNotEmpty()) { Sopra("Ultimi comandi"); Vetrina { ultimi.forEach { c -> Frase(c, Icons.Rounded.Refresh) { a.comando(c); mostra() } } } }
    Vetrina(Modifier.animateContentSize()) {
        Row(Modifier.fillMaxWidth().clickable { tutti = !tutti }.semantics { contentDescription = if (tutti) "Chiudi gli esempi" else "Cosa puoi chiedermi" }, verticalAlignment = Alignment.CenterVertically) {
            Text("Cosa puoi chiedermi", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Icon(if (tutti) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null, tint = Grigio) }
        if (tutti) Column(Modifier.padding(top = 6.dp)) {
            listOf("Manda un WhatsApp a Francesco: arrivo alle 8", "Crea un PDF con la lista della spesa per il cenone", "Trovami un parrucchiere qui vicino", "Dammi la ricetta della pasta e patate", "Scatta una foto", "Apri il registratore", "Cosa ho in agenda domani?", "Sveglia alle 3 e 40",
                "Apri OsmAnd", "Leggimi gli ultimi messaggi", "Metti in calendario cena venerdì alle 20", "Rispondi da solo ai messaggi").forEach { e -> Frase(e, Icons.Rounded.PlayArrow) { a.comando(e); mostra() } }
            if (Guida.attiva && a.maniAttive()) { Text("Dentro le app", color = Grigio, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
                listOf("Dimmi quanta memoria libera ha il telefono", "Cerca su YouTube i video di Massi AI", "Apri le impostazioni e metti il tema scuro").forEach { e -> Frase(e, Icons.Rounded.PlayArrow) { a.usaTelefono(e); mostra() } } } }
    }
}

/** Il lavoro nelle app: di nascosto o sullo schermo vero, e i limiti che non supera mai. */
@Composable private fun ComeLavoro(a: MainActivity) {
    Store.ver.intValue
    var regole by remember { mutableStateOf(false) }
    Vetrina(Modifier.animateContentSize()) {
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            LaunchedEffect(Unit) { while (true) { Nascosto.guarda(a); kotlinx.coroutines.delay(1500) } }
            val st = Nascosto.stato.intValue
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    Text("Lavoro di nascosto", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                    Text(when (st) { 0 -> "Uso le app su uno schermo che non vedi, e tu intanto continui a usare il telefono. Serve un'app gratuita, Shizuku."; 1 -> "Shizuku è spento. Va riavviato ogni volta che riaccendi il telefono: dal PC col cavo, oppure con Debug wireless."; 2 -> "Shizuku è acceso. Manca solo il tuo permesso."
                        else -> if (!Nascosto.voluto(a)) "Spento: uso lo schermo che vedi." else if (Nascosto.cieco) "Lo schermo nascosto non si legge: per ora uso quello che vedi." else "Pronto: uso le app su uno schermo che non vedi." }, color = Grigio, fontSize = 14.sp, modifier = Modifier.padding(top = 2.dp))
                }
                if (st == 3) Switch(Nascosto.voluto(a), { Nascosto.voglio(a, it) }, Modifier.semantics { contentDescription = "Lavora di nascosto" })
            }
            if (st < 3) Button(onClick = { when (st) { 0 -> a.apri("market://details?id=" + Nascosto.SHIZUKU); 1 -> a.packageManager.getLaunchIntentForPackage(Nascosto.SHIZUKU)?.let { a.startActivity(it) }; else -> Nascosto.chiediPermesso() } }, shape = RoundedCornerShape(14.dp), modifier = Modifier.padding(top = 10.dp)) { Text(when (st) { 0 -> "Installa Shizuku"; 1 -> "Apri Shizuku"; else -> "Dai il permesso" }) }
            HorizontalDivider(Modifier.padding(vertical = 14.dp), color = Bordo)
        }
        Row(Modifier.fillMaxWidth().clickable { regole = !regole }, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Lock, null, tint = Verde, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(12.dp))
            Text("Cosa non faccio mai da solo", color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Icon(if (regole) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null, tint = Grigio) }
        if (regole) Text("Nelle app apro, cerco, leggo, tocco e scrivo. Prima di mandare, pubblicare, cancellare o chiamare ti chiedo conferma. In banca, pagamenti e password non entro mai.", color = Grigio, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 8.dp))
    }
}
