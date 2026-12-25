package com.massi.differenziata

import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

val Smeraldo = Color(0xFF10B981)
val SmeraldoScuro = Color(0xFF0B7A55)
val Ambra = Color(0xFFF59E0B)
val RossoGiro = Color(0xFFEF4444)
val Blu = Color(0xFF3B82F6)

@Composable
fun Tema(content: @Composable () -> Unit) {
    val cs = if (isSystemInDarkTheme()) darkColorScheme(
        primary = Color(0xFF34D399), onPrimary = Color(0xFF052E21),
        primaryContainer = Color(0xFF0E3B2E), onPrimaryContainer = Color(0xFFB7F5DC),
        background = Color(0xFF0B1A16), onBackground = Color(0xFFE7F3EE),
        surface = Color(0xFF0B1A16), onSurface = Color(0xFFE7F3EE),
        surfaceVariant = Color(0xFF13261F), onSurfaceVariant = Color(0xFF9FB9AE),
        surfaceContainer = Color(0xFF13261F), surfaceContainerHigh = Color(0xFF1A3229),
        surfaceContainerHighest = Color(0xFF213D32), surfaceContainerLow = Color(0xFF10211B),
        secondaryContainer = Color(0xFF1F4A3A), onSecondaryContainer = Color(0xFFE7F3EE),
        tertiary = Ambra, error = Color(0xFFF87171), outline = Color(0xFF2B4A3E), outlineVariant = Color(0xFF2B4A3E),
        inverseSurface = Color(0xFFE7F3EE), inverseOnSurface = Color(0xFF0B1A16),
    ) else lightColorScheme(
        primary = SmeraldoScuro, onPrimary = Color.White,
        primaryContainer = Color(0xFFD1FAE5), onPrimaryContainer = Color(0xFF064E3B),
        background = Color(0xFFF2F7F4), onBackground = Color(0xFF10231B),
        surface = Color(0xFFF2F7F4), onSurface = Color(0xFF10231B),
        surfaceVariant = Color.White, onSurfaceVariant = Color(0xFF557066),
        surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFE6F0EA),
        surfaceContainerHighest = Color(0xFFDCE9E1), surfaceContainerLow = Color(0xFFF7FBF9),
        secondaryContainer = Color(0xFFD1E7DC), onSecondaryContainer = Color(0xFF10231B),
        tertiary = Color(0xFFB45309), error = Color(0xFFDC2626), outline = Color(0xFFCFE0D6), outlineVariant = Color(0xFFCFE0D6),
    )
    MaterialTheme(colorScheme = cs, content = content)
}

object Ui {
    var snack: SnackbarHostState? = null
    var scope: CoroutineScope? = null
    var domanda by mutableStateOf<Pair<String, () -> Unit>?>(null)
    var tab by mutableIntStateOf(0)
    fun toast(msg: String, label: String? = null, fn: (() -> Unit)? = null) {
        val s = snack ?: return
        scope?.launch {
            s.currentSnackbarData?.dismiss()
            val r = s.showSnackbar(msg, actionLabel = label, duration = if (label != null) SnackbarDuration.Long else SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) fn?.invoke()
        }
    }
    fun chiedi(t: String, fn: () -> Unit) { domanda = t to fn }
}

@Composable
fun App(act: MainActivity) {
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    SideEffect { Ui.snack = snack; Ui.scope = scope }
    Store.ver.intValue
    val inGiro = Store.d.cur != null
    DisposableEffect(inGiro) {
        if (inGiro) act.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else act.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {}
    }
    LaunchedEffect(Unit) { while (true) { Rete.carica(); kotlinx.coroutines.delay(120000) } }
    val voci = listOf("🗺️" to "Mappa", "📋" to "Archivio", "➕" to "Segnala", "🛣️" to "Giri", "📖" to "Guida")
    val cs = MaterialTheme.colorScheme
    Scaffold(
        containerColor = cs.background,
        bottomBar = {
            NavigationBar(containerColor = cs.surfaceContainer, tonalElevation = 0.dp) {
                voci.forEachIndexed { i, (e, t) ->
                    if (i == 2) NavigationBarItem(
                        selected = Ui.tab == i, onClick = { Ui.tab = i },
                        icon = {
                            Box(Modifier.size(46.dp).shadow(6.dp, CircleShape).clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Color(0xFF34D399), SmeraldoScuro))), contentAlignment = Alignment.Center) {
                                Text("+", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                            }
                        },
                        label = { Text(t, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = cs.primary) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent),
                    ) else NavigationBarItem(
                        selected = Ui.tab == i, onClick = { Ui.tab = i },
                        icon = { BadgedBox(badge = { if (i == 3 && inGiro) Badge(containerColor = RossoGiro) { Text("●", color = Color.White) } }) { Text(e, fontSize = 21.sp) } },
                        label = { Text(t, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, color = if (Ui.tab == i) cs.primary else cs.onSurfaceVariant) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = cs.primaryContainer),
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snack) },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (Ui.tab) {
                0 -> MappaTab(act)
                1 -> ArchivioTab()
                2 -> SegnalaTab(act)
                3 -> GiriTab(act)
                else -> GuidaTab(act)
            }
        }
    }
    Store.aperta?.let { id -> Store.items.find { it.id == id }?.let { s -> Dettaglio(s, act) { Store.aperta = null } } }
    Ui.domanda?.let { (t, fn) ->
        AlertDialog(
            onDismissRequest = { Ui.domanda = null },
            text = { Text(t, fontSize = 17.sp, color = cs.onSurface) },
            confirmButton = { TextButton({ Ui.domanda = null; fn() }) { Text("Sì", fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ Ui.domanda = null }) { Text("No") } },
        )
    }
}

/* ---------- pezzi comuni ---------- */
@Composable
fun Scheda(mod: Modifier = Modifier, pad: Dp = 14.dp, content: @Composable ColumnScope.() -> Unit) {
    Surface(mod.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Column(Modifier.padding(pad), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun Titolo(t: String, mod: Modifier = Modifier) = Text(t, mod, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)

@Composable
fun Testo(t: String, mod: Modifier = Modifier, size: Int = 15, bold: Boolean = false, muto: Boolean = false, col: Color? = null) =
    Text(t, mod, fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        color = col ?: if (muto) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)

@Composable
fun Pillola(t: String, on: Boolean = false, mod: Modifier = Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(mod.clip(RoundedCornerShape(50)).clickable(onClick = onClick), shape = RoundedCornerShape(50),
        color = if (on) cs.primary else cs.surfaceContainerHigh, border = BorderStroke(1.dp, if (on) cs.primary else cs.outline)) {
        Text(t, Modifier.padding(horizontal = 13.dp, vertical = 8.dp), fontSize = 14.sp, maxLines = 1,
            fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, color = if (on) cs.onPrimary else cs.onSurface)
    }
}

@Composable
fun Bottone(t: String, mod: Modifier = Modifier, sec: Boolean = false, col: Color? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Button(onClick, mod.heightIn(min = 46.dp), enabled = enabled, shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = col ?: if (sec) cs.primaryContainer else cs.primary, contentColor = if (sec && col == null) cs.onPrimaryContainer else Color.White),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        Text(t, fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun Stato(s: String?) {
    Surface(shape = RoundedCornerShape(7.dp), color = Color(statoCol(s))) {
        Text(statoTxt(s), Modifier.padding(horizontal = 8.dp, vertical = 2.dp), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

/* una riga sola: se non ci sta rimpicciolisce, non va a capo a metà parola */
@Composable
fun Stretto(t: String, col: Color, max: Float = 12f) {
    var s by remember(t) { mutableFloatStateOf(max) }
    Text(t, color = col, fontSize = s.sp, maxLines = 1, softWrap = false, onTextLayout = { if (it.didOverflowWidth && s > 7f) s -= .5f })
}

@Composable
fun TastoTondo(e: String, desc: String, on: Boolean = false, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(modifier = Modifier.size(48.dp).shadow(5.dp, CircleShape).semantics { contentDescription = desc }, shape = CircleShape,
        color = if (on) cs.primary else cs.surfaceContainer, onClick = onClick) {
        Box(contentAlignment = Alignment.Center) { Text(e, fontSize = 21.sp) }
    }
}

@Composable
fun Campo(label: String, v: String, ph: String = "", mod: Modifier = Modifier, righe: Int = 1, onV: (String) -> Unit) {
    OutlinedTextField(v, onV, mod.fillMaxWidth(), label = { Text(label) }, placeholder = { Text(ph) },
        singleLine = righe == 1, minLines = righe, shape = RoundedCornerShape(14.dp))
}
