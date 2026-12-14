package com.massi.scanner

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

object C {
    val fondo = Color(0xFF0F1A17); val card = Color(0xFF172723); val card2 = Color(0xFF1F342E); val linea = Color(0xFF2A443C)
    val verde = Color(0xFF2FBF71); val verdeChiaro = Color(0xFF8FF0B8); val testo = Color(0xFFF1F7F4); val mut = Color(0xFF9DB5AC)
    val rosso = Color(0xFFFF6B6B); val arancio = Color(0xFFFFB347); val giallo = Color(0xFFFFD866)
}

@Composable
fun Tema(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.verde, onPrimary = Color(0xFF062015), background = C.fondo, onBackground = C.testo,
            surface = C.fondo, onSurface = C.testo, surfaceVariant = C.card, onSurfaceVariant = C.mut,
            surfaceContainer = C.card, surfaceContainerHigh = C.card2, surfaceContainerHighest = C.card2, surfaceContainerLow = C.card,
            secondaryContainer = C.card2, onSecondaryContainer = C.testo, outline = C.linea, outlineVariant = C.linea,
            error = C.rosso, tertiary = C.giallo,
        ), content = content,
    )
}

object Ui {
    var snack: SnackbarHostState? = null
    var scope: CoroutineScope? = null
    var domanda by mutableStateOf<Pair<String, () -> Unit>?>(null)
    fun toast(msg: String) { val s = snack ?: return; scope?.launch { s.currentSnackbarData?.dismiss(); s.showSnackbar(msg) } }
    fun chiedi(t: String, fn: () -> Unit) { domanda = t to fn }
}

@Composable
fun App(act: MainActivity) {
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    SideEffect { Ui.snack = snack; Ui.scope = scope }
    Store.ver.intValue
    val voci = listOf("📷" to "Scansiona", "🕘" to "Cronologia", "🛒" to "Spesa", "💬" to "Assistente", "⚙️" to "Opzioni")
    Box(Modifier.fillMaxSize().background(C.fondo)) {
        Scaffold(
            containerColor = C.fondo,
            bottomBar = {
                if (act.vista.value is Vista.Nessuna) NavigationBar(containerColor = C.card) {
                    voci.forEachIndexed { i, (e, t) ->
                        NavigationBarItem(selected = act.tab.intValue == i, onClick = { act.tab.intValue = i }, icon = { Text(e, fontSize = 20.sp) },
                            label = { Text(t, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(indicatorColor = C.card2, selectedTextColor = C.verdeChiaro, unselectedTextColor = C.mut))
                    }
                }
            },
            snackbarHost = { SnackbarHost(snack) },
        ) { pad ->
            Box(Modifier.padding(pad).fillMaxSize()) {
                when (val v = act.vista.value) {
                    Vista.Nessuna -> when (act.tab.intValue) {
                        0 -> Home(act); 1 -> Cronologia(act); 2 -> Spesa(act); 3 -> Assistente(act); else -> Opzioni(act)
                    }
                    Vista.Carico -> Caricamento()
                    is Vista.Risultato -> Risultato(act, v)
                    is Vista.NonTrovato -> NonTrovato(act, v.code)
                    is Vista.Offline -> Offline(act, v.code)
                    is Vista.Confronto -> Confronto(act, v.a, v.b)
                }
            }
        }
        if (act.scansiona.value) Fotocamera({ act.cerca(it) }, { act.scansiona.value = false }, { act.scansiona.value = false; act.manuale.value = true })
    }
    if (act.manuale.value) CodiceAMano(act)
    Ui.domanda?.let { (t, fn) ->
        AlertDialog(onDismissRequest = { Ui.domanda = null }, containerColor = C.card,
            text = { Text(t, fontSize = 16.sp) },
            confirmButton = { TextButton({ Ui.domanda = null; fn() }) { Text("Sì", color = C.verde, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ Ui.domanda = null }) { Text("No", color = C.mut) } })
    }
}

@Composable
fun CodiceAMano(act: MainActivity) {
    var t by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = { act.manuale.value = false }, containerColor = C.card,
        title = { Text("Scrivi il codice a barre") },
        text = {
            Column {
                Text("I numeri sotto le barre (8 o 13 cifre).", color = C.mut, fontSize = 14.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(t, { t = it.filter { c -> c.isDigit() }.take(14) }, singleLine = true, placeholder = { Text("8001234567890") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { Button({ act.cerca(t) }, enabled = t.length >= 6) { Text("Cerca") } },
        dismissButton = { TextButton({ act.manuale.value = false }) { Text("Annulla", color = C.mut) } })
}

@Composable
fun Caricamento(t: String = "Cerco il prodotto…") {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = C.verde); Spacer(Modifier.height(14.dp)); Text(t, color = C.mut)
    }
}

/* ---------- pezzi comuni ---------- */
@Composable
fun Scheda(modifier: Modifier = Modifier, colore: Color = C.card, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colore).padding(16.dp), content = content)
}

@Composable
fun Titolo(t: String, sotto: String? = null) {
    Column(Modifier.padding(bottom = 10.dp)) {
        Text(t, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, color = C.testo)
        sotto?.let { Text(it, color = C.mut, fontSize = 14.sp) }
    }
}

@Composable
fun Sezione(t: String) { Text(t, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = C.verdeChiaro, modifier = Modifier.padding(top = 6.dp, bottom = 8.dp)) }

@Composable
fun Pill(t: String, attivo: Boolean = false, fn: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(if (attivo) C.verde else C.card2).clickable { fn() }.padding(horizontal = 14.dp, vertical = 9.dp)) {
        Text(t, color = if (attivo) Color(0xFF062015) else C.testo, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
fun Bottone(t: String, modifier: Modifier = Modifier, pieno: Boolean = false, fn: () -> Unit) {
    if (pieno) Button(fn, modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp)) { Text(t, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
    else FilledTonalButton(fn, modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = C.card2, contentColor = C.testo)) { Text(t, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }
}

@Composable
fun Foto(url: String, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(RoundedCornerShape(14.dp)).background(Color.White), contentAlignment = Alignment.Center) {
        if (url.isNotBlank()) AsyncImage(url, null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(4.dp))
        else Text("📦", fontSize = (size.value / 2.4).sp)
    }
}

@Composable
fun Anello(score: Int, size: Dp = 110.dp) {
    val col = Color(coloreScore(score))
    val anim by animateFloatAsState(score / 100f, tween(700), label = "s")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val st = this.size.width * 0.1f
            drawArc(C.linea, -90f, 360f, false, Offset(st / 2, st / 2), Size(this.size.width - st, this.size.height - st), style = Stroke(st))
            drawArc(col, -90f, 360f * anim, false, Offset(st / 2, st / 2), Size(this.size.width - st, this.size.height - st), style = Stroke(st, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$score", fontSize = (size.value / 3.2).sp, fontWeight = FontWeight.ExtraBold, color = col)
            Text("/100", fontSize = (size.value / 10).sp, color = C.mut)
        }
    }
}

@Composable
fun Pallino(score: Int?, size: Dp = 40.dp) {
    if (score == null) return
    Box(Modifier.size(size).clip(CircleShape).background(Color(coloreScore(score))), contentAlignment = Alignment.Center) {
        Text("$score", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = (size.value / 2.8).sp)
    }
}

@Composable
fun Grado(lettera: String, titolo: String) {
    val c = Color(COLORE_GRADO[lettera.firstOrNull() ?: 'x'] ?: 0xFF607D74)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(c), contentAlignment = Alignment.Center) {
            Text(lettera.uppercase(), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
        }
        Text(titolo, fontSize = 11.sp, color = C.mut, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
fun AllarmeRiga(a: Allarme) {
    val c = when (a.lv) { Lv.BAD -> C.rosso; Lv.MID -> C.arancio; Lv.OK -> C.verde }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(c.copy(alpha = 0.13f))
        .border(1.dp, c.copy(alpha = 0.5f), RoundedCornerShape(14.dp)).padding(12.dp), verticalAlignment = Alignment.Top) {
        Text(a.ic, fontSize = 22.sp, modifier = Modifier.padding(end = 10.dp))
        Column {
            Text(a.t, fontWeight = FontWeight.Bold, color = C.testo, fontSize = 15.sp)
            if (a.s.isNotBlank()) Text(a.s, color = C.mut, fontSize = 13.sp)
        }
    }
}

@Composable
fun Interruttore(t: String, sotto: String = "", v: Boolean, fn: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { fn(!v) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(t, fontSize = 15.sp, color = C.testo)
            if (sotto.isNotBlank()) Text(sotto, fontSize = 12.sp, color = C.mut)
        }
        Switch(v, fn, colors = SwitchDefaults.colors(checkedTrackColor = C.verde))
    }
}

fun euro(v: Double) = String.format(java.util.Locale.ITALY, "%.2f €", v)
fun numero(v: Double) = if (v == Math.floor(v)) v.toLong().toString() else String.format(java.util.Locale.ITALY, "%.1f", v)
