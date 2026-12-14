package com.massi.scatto

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

object C {
    val fondo = Color(0xFF111113); val card = Color(0xFF1C1C20); val card2 = Color(0xFF26262B); val linea = Color(0xFF34343A)
    val acc = Color(0xFFF2A93B); val testo = Color(0xFFF4F1EA); val mut = Color(0xFFA6A3A0)
    val ok = Color(0xFF4CD08A); val mid = Color(0xFFF2C14E); val bad = Color(0xFFFF6464); val blu = Color(0xFF6FA8FF)
}

fun coloreCat(c: String) = when (c) { "buona" -> C.ok; "rivedere" -> C.mid; "scartare" -> C.bad; else -> C.blu }
fun coloreScore(s: Int) = if (s >= 80) C.ok else if (s >= 50) C.mid else C.bad

@Composable
fun Tema(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.acc, onPrimary = Color(0xFF2A1A00), background = C.fondo, onBackground = C.testo,
            surface = C.fondo, onSurface = C.testo, surfaceVariant = C.card, onSurfaceVariant = C.mut,
            surfaceContainer = C.card, surfaceContainerHigh = C.card2, surfaceContainerHighest = C.card2, surfaceContainerLow = C.card,
            secondaryContainer = C.card2, onSecondaryContainer = C.testo, outline = C.linea, outlineVariant = C.linea, error = C.bad,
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
    val voci = listOf("🖼️" to "Foto", "⭐" to "Migliori", "⚙️" to "Opzioni")
    Scaffold(
        containerColor = C.fondo,
        bottomBar = {
            if (act.aperta.value == null) NavigationBar(containerColor = C.card) {
                voci.forEachIndexed { i, (e, t) ->
                    NavigationBarItem(selected = act.tab.intValue == i, onClick = { act.tab.intValue = i }, icon = { Text(e, fontSize = 20.sp) },
                        label = { Text(t, fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = C.card2, selectedTextColor = C.acc, unselectedTextColor = C.mut))
                }
            }
        },
        snackbarHost = { SnackbarHost(snack) },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            val id = act.aperta.value
            val f = id?.let { Store.trova(it) }
            if (f != null) Studio(act, f)
            else when (act.tab.intValue) { 0 -> Galleria(act); 1 -> Migliori(act); else -> Opzioni(act) }
            if (Lavoro.attivo.value) Barra(Modifier.align(Alignment.TopCenter))
        }
    }
    Ui.domanda?.let { (t, fn) ->
        AlertDialog(onDismissRequest = { Ui.domanda = null }, containerColor = C.card, text = { Text(t, fontSize = 16.sp) },
            confirmButton = { TextButton({ Ui.domanda = null; fn() }) { Text("Sì", color = C.acc, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ Ui.domanda = null }) { Text("No", color = C.mut) } })
    }
}

@Composable
fun Barra(m: Modifier) {
    Column(m.fillMaxWidth().background(C.card2).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Lavoro.testo.value, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            TextButton({ Lavoro.ferma = true }) { Text("Ferma", color = C.bad) }
        }
        LinearProgressIndicator({ Lavoro.pct.value }, Modifier.fillMaxWidth(), color = C.acc, trackColor = C.linea)
    }
}

@Composable
fun Scheda(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.card).padding(14.dp), content = content)
}

@Composable
fun Titoletto(t: String) { Text(t.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = C.mut, letterSpacing = 1.2.sp, modifier = Modifier.padding(bottom = 8.dp)) }

@Composable
fun Pill(t: String, attivo: Boolean = false, fn: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(if (attivo) C.acc else C.card2).clickable { fn() }.padding(horizontal = 14.dp, vertical = 9.dp)) {
        Text(t, color = if (attivo) Color(0xFF2A1A00) else C.testo, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
fun Bottone(t: String, modifier: Modifier = Modifier, pieno: Boolean = false, fn: () -> Unit) {
    if (pieno) Button(fn, modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp)) { Text(t, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }
    else FilledTonalButton(fn, modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = C.card2, contentColor = C.testo)) { Text(t, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }
}

@Composable
fun Etichetta(t: String, c: Color) {
    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(c.copy(alpha = .18f)).border(1.dp, c.copy(alpha = .6f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(t, color = c, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}
