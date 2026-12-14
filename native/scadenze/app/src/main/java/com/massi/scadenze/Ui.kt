package com.massi.scadenze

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

object Col {
    var rosso = Color(0xFFC8402F); var giallo = Color(0xFFD99A1E); var verde = Color(0xFF1F7A5C)
    var chip = Color(0xFFEFEAE0); var mut = Color(0xFF6B707A)
}

@Composable
fun Tema(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    if (dark) { Col.rosso = Color(0xFFFF7A66); Col.giallo = Color(0xFFF2BD4B); Col.verde = Color(0xFF3FBF8F); Col.chip = Color(0xFF262B33); Col.mut = Color(0xFF9AA1AD) }
    else { Col.rosso = Color(0xFFC8402F); Col.giallo = Color(0xFFB07A0E); Col.verde = Color(0xFF1F7A5C); Col.chip = Color(0xFFEFEAE0); Col.mut = Color(0xFF6B707A) }
    val cs = if (dark) darkColorScheme(
        primary = Color(0xFF3FBF8F), onPrimary = Color(0xFF0D1512),
        background = Color(0xFF14171C), onBackground = Color(0xFFEEF0F3),
        surface = Color(0xFF14171C), onSurface = Color(0xFFEEF0F3),
        surfaceVariant = Color(0xFF1D2128), onSurfaceVariant = Color(0xFF9AA1AD),
        surfaceContainer = Color(0xFF1D2128), surfaceContainerHigh = Color(0xFF242932), surfaceContainerHighest = Color(0xFF2A3039),
        surfaceContainerLow = Color(0xFF181B21), secondaryContainer = Color(0xFF26453A), onSecondaryContainer = Color(0xFFEEF0F3),
        outline = Color(0xFF2C313A), outlineVariant = Color(0xFF2C313A), error = Color(0xFFFF7A66), tertiary = Color(0xFFF2BD4B),
    ) else lightColorScheme(
        primary = Color(0xFF1F7A5C), onPrimary = Color.White,
        background = Color(0xFFF6F3EC), onBackground = Color(0xFF1D2127),
        surface = Color(0xFFF6F3EC), onSurface = Color(0xFF1D2127),
        surfaceVariant = Color.White, onSurfaceVariant = Color(0xFF6B707A),
        surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFF2EEE5), surfaceContainerHighest = Color(0xFFEFEAE0),
        surfaceContainerLow = Color(0xFFFAF8F3), secondaryContainer = Color(0xFFD5EADF), onSecondaryContainer = Color(0xFF12382A),
        outline = Color(0xFFE5E0D6), outlineVariant = Color(0xFFE5E0D6), error = Color(0xFFC8402F), tertiary = Color(0xFFB07A0E),
    )
    MaterialTheme(colorScheme = cs, content = content)
}

object Ui {
    var snack: SnackbarHostState? = null
    var scope: CoroutineScope? = null
    var domanda by mutableStateOf<Pair<String, () -> Unit>?>(null)
    var permessoNotifiche by mutableStateOf(true)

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
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    SideEffect { Ui.snack = snack; Ui.scope = scope }
    Store.ver.intValue
    val voci = listOf("📋" to "Lista", "📅" to "Calendario", "📊" to "Spese", "⚙️" to "Altro")
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                voci.forEachIndexed { i, (e, t) ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Text(e, fontSize = 21.sp) },
                        label = { Text(t, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1) })
                }
            }
        },
        floatingActionButton = {
            if (tab < 3) ExtendedFloatingActionButton(
                onClick = { Store.scheda = Voce(data = oggi().toString()) },
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
            ) { Text("＋  Nuova scadenza", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        },
        snackbarHost = { SnackbarHost(snack) },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> ListaTab(act)
                1 -> CalTab()
                2 -> SpeseTab(act)
                else -> AltroTab(act)
            }
        }
    }
    Store.scheda?.let { v -> key(v.id + v.hashCode()) { SchedaDialog(act, v) } }
    Ui.domanda?.let { q ->
        AlertDialog(
            onDismissRequest = { Ui.domanda = null },
            text = { Text(q.first, fontSize = 17.sp) },
            confirmButton = { TextButton({ Ui.domanda = null; q.second() }) { Text("Sì", fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ Ui.domanda = null }) { Text("No") } },
        )
    }
}

/* ===== mattoncini ===== */
@Composable
fun Riquadro(mod: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        mod.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content) }
}

@Composable
fun Piccolo(t: String, mod: Modifier = Modifier, col: Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    Text(t, mod, color = col, fontSize = 13.5.sp, lineHeight = 18.sp)

@Composable
fun Titolo(t: String, mod: Modifier = Modifier) = Text(t, mod.padding(top = 6.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold)

@Composable
fun Chip(t: String, on: Boolean, fn: () -> Unit) {
    Surface(
        Modifier.clip(RoundedCornerShape(50)).clickable(onClick = fn), shape = RoundedCornerShape(50),
        color = if (on) MaterialTheme.colorScheme.primary else Col.chip,
        contentColor = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
    ) { Text(t, Modifier.padding(horizontal = 14.dp, vertical = 8.dp), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
}

fun coloreStato(c: Char): Color = when (c) { 'r' -> Col.rosso; 'g' -> Col.giallo; else -> Col.mut }

/* una riga della lista: icona, nome, stato, importo e tasto Pagato */
@Composable
fun RigaVoce(v: Voce, sotto: String? = null, conPagato: Boolean = true) {
    val (c, t) = stato(v)
    Surface(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { Store.scheda = v.copy() },
        shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (c == 'r') Col.rosso.copy(alpha = .55f) else MaterialTheme.colorScheme.outline),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(Col.chip), contentAlignment = Alignment.Center) {
                Text(CAT[v.cat]?.first ?: "📌", fontSize = 22.sp)
            }
            Column(Modifier.weight(1f)) {
                Text(v.nome, fontWeight = FontWeight.Bold, fontSize = 16.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(sotto ?: t, color = if (sotto == null) coloreStato(c) else Col.mut, fontWeight = if (sotto == null && c != 'v') FontWeight.Bold else FontWeight.Normal, fontSize = 13.5.sp)
                    if (v.rip != "no" && sotto == null) Text(" · " + (RIP[v.rip] ?: "").lowercase(ITL), color = Col.mut, fontSize = 13.5.sp, maxLines = 1)
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (v.imp > 0) Text(euro(v.imp), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                if (conPagato) Surface(
                    Modifier.clip(RoundedCornerShape(50)).clickable {
                        val m = Store.paga(v.id)
                        if (m != null) Ui.toast(m, "Annulla") { Store.annullaUltimo() }
                    },
                    shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer,
                ) { Text("✓ Pagato", Modifier.padding(horizontal = 12.dp, vertical = 6.dp), fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSecondaryContainer) }
            }
        }
    }
}
