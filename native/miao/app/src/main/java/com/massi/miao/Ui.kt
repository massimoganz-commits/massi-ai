package com.massi.miao

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

object C {
    val fondo = Color(0xFF1D1A3D); val card = Color(0xFF2A2652); val card2 = Color(0xFF332E63)
    val giallo = Color(0xFFFFD23F); val rosa = Color(0xFFFF8FAB); val testo = Color(0xFFFFF8E7); val mut = Color(0xFFBDB7E6)
    val linea = Color(0xFF3D3770); val rosso = Color(0xFFFF7A7A); val verde = Color(0xFF7EE0A1)
}

fun hex(s: String): Color = try { Color(android.graphics.Color.parseColor(s)) } catch (_: Exception) { Color(0xFFF0A63A) }

@Composable
fun Tema(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.giallo, onPrimary = C.fondo, background = C.fondo, onBackground = C.testo,
            surface = C.fondo, onSurface = C.testo, surfaceVariant = C.card, onSurfaceVariant = C.mut,
            surfaceContainer = C.card, surfaceContainerHigh = C.card2, surfaceContainerHighest = C.card2, surfaceContainerLow = C.card,
            secondaryContainer = C.card2, onSecondaryContainer = C.testo, outline = C.linea, outlineVariant = C.linea,
            error = C.rosso, tertiary = C.rosa,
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
    val voci = listOf("🎙️" to "Ascolta", "📖" to "Diario", "🐾" to "Scheda", "💡" to "Guida")
    Scaffold(
        containerColor = C.fondo,
        bottomBar = {
            NavigationBar(containerColor = C.card) {
                voci.forEachIndexed { i, (e, t) ->
                    NavigationBarItem(selected = act.tab.intValue == i, onClick = { act.tab.intValue = i }, icon = { Text(e, fontSize = 21.sp) },
                        label = { Text(t, fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = C.card2, selectedTextColor = C.giallo, unselectedTextColor = C.mut))
                }
            }
        },
        snackbarHost = { SnackbarHost(snack) },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Gatti()
            Box(Modifier.weight(1f)) {
                when (act.tab.intValue) {
                    0 -> AscoltaTab(act)
                    1 -> DiarioTab(act)
                    2 -> SchedaTab()
                    else -> GuidaTab()
                }
            }
        }
    }
    Ui.domanda?.let { q ->
        AlertDialog(onDismissRequest = { Ui.domanda = null }, containerColor = C.card,
            text = { Text(q.first, fontSize = 17.sp) },
            confirmButton = { TextButton({ Ui.domanda = null; q.second() }) { Text("Sì", fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ Ui.domanda = null }) { Text("No") } })
    }
}

/* barra dei gatti: tocca per scegliere, tieni premuto per togliere */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Gatti() {
    var nuovo by remember { mutableStateOf<String?>(null) }
    Row(Modifier.fillMaxWidth().padding(12.dp, 10.dp, 12.dp, 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Miao", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = C.giallo, modifier = Modifier.padding(end = 4.dp))
        Row(Modifier.weight(1f).horizontalScrollBar(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Store.d.gatti.forEach { g ->
                val on = g == Store.d.sel
                Column(
                    Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) C.card2 else Color.Transparent)
                        .combinedClickable(onClick = { Store.d.sel = g; Store.salva() },
                            onLongClick = { if (Store.d.gatti.size > 1) Ui.chiedi("Togliere $g e il suo diario?") { Store.togli(g) } })
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MiniGatto(hex(Store.colore(g)), Modifier.size(38.dp))
                    Text(g, fontSize = 12.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, color = if (on) C.giallo else C.mut, maxLines = 1)
                }
            }
            Column(Modifier.clip(RoundedCornerShape(14.dp)).clickable { nuovo = "" }.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(38.dp).clip(CircleShape).background(C.card), contentAlignment = Alignment.Center) { Text("＋", fontSize = 20.sp, color = C.mut) }
                Text("Aggiungi", fontSize = 12.sp, color = C.mut)
            }
        }
    }
    nuovo?.let { n ->
        AlertDialog(onDismissRequest = { nuovo = null }, containerColor = C.card,
            title = { Text("Nuovo gatto") },
            text = { OutlinedTextField(n, { nuovo = it.take(20) }, singleLine = true, placeholder = { Text("Nome") }) },
            confirmButton = { TextButton({ Store.aggiungi(n); nuovo = null }) { Text("Aggiungi", fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ nuovo = null }) { Text("Annulla") } })
    }
}

@Composable
fun Modifier.horizontalScrollBar(): Modifier = this.then(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()))

@Composable
fun MiniGatto(c: Color, mod: Modifier) {
    Canvas(mod) {
        val s = size.width / 60f
        val p = Path().apply { moveTo(12 * s, 26 * s); lineTo(15 * s, 6 * s); lineTo(28 * s, 17 * s); close(); moveTo(48 * s, 26 * s); lineTo(45 * s, 6 * s); lineTo(32 * s, 17 * s); close() }
        drawPath(p, c)
        drawOval(c, Offset(8 * s, 15 * s), Size(44 * s, 38 * s))
        drawCircle(C.giallo, 4 * s, Offset(22 * s, 32 * s)); drawCircle(C.giallo, 4 * s, Offset(38 * s, 32 * s))
        drawCircle(C.fondo, 1.6f * s, Offset(22 * s, 32 * s)); drawCircle(C.fondo, 1.6f * s, Offset(38 * s, 32 * s))
        drawPath(Path().apply { moveTo(28 * s, 40 * s); lineTo(32 * s, 40 * s); lineTo(30 * s, 42 * s); close() }, C.rosa)
    }
}

/* il muso grande: le pupille si allargano quando ascolta, le orecchie si muovono, sbatte gli occhi */
@Composable
fun Muso(col: Color, ascolta: Boolean, livello: Float, mod: Modifier) {
    val inf = rememberInfiniteTransition(label = "m")
    val batt by inf.animateFloat(0f, 1f, infiniteRepeatable(keyframes { durationMillis = 4200; 0f at 0; 0f at 3900; 1f at 4020; 0f at 4200 }), label = "b")
    val orecchie by inf.animateFloat(-1f, 1f, infiniteRepeatable(tween(if (ascolta) 260 else 1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "o")
    val pup by animateFloatAsState(if (ascolta) 1f else 0f, tween(350), label = "p")
    Canvas(mod) {
        val s = size.width / 230f
        fun o(x: Float, y: Float) = Offset(x * s, y * s)
        val rot = orecchie * (if (ascolta) 7f else 2f)
        rotate(-rot, o(80f, 90f)) {
            drawPath(Path().apply { moveTo(38 * s, 100 * s); lineTo(52 * s, 18 * s); lineTo(110 * s, 60 * s); close() }, col)
            drawPath(Path().apply { moveTo(52 * s, 82 * s); lineTo(60 * s, 38 * s); lineTo(92 * s, 62 * s); close() }, C.rosa.copy(alpha = 0.55f))
        }
        rotate(rot, o(150f, 90f)) {
            drawPath(Path().apply { moveTo(192 * s, 100 * s); lineTo(178 * s, 18 * s); lineTo(120 * s, 60 * s); close() }, col)
            drawPath(Path().apply { moveTo(178 * s, 82 * s); lineTo(170 * s, 38 * s); lineTo(138 * s, 62 * s); close() }, C.rosa.copy(alpha = 0.55f))
        }
        val gonfia = 1f + livello.coerceAtMost(0.3f) * 0.25f
        drawOval(col, o(115 - 92 * gonfia, 130 - 82 * gonfia), Size(184 * s * gonfia, 164 * s * gonfia))
        for (cx in listOf(78f, 152f)) {
            drawOval(C.giallo, o(cx - 20, 98f), Size(40 * s, 44 * s))
            val rx = 5f + 8f * pup; val ry = 17f - 1f * pup
            drawOval(C.fondo, o(cx - rx, 122 - ry), Size(2 * rx * s, 2 * ry * s))
            drawCircle(Color.White, 4 * s, o(cx + 6, 112f))
            if (batt > 0.01f && batt < 0.99f) drawRect(col, o(cx - 22, 96f), Size(44 * s, 48 * s * batt))
        }
        drawPath(Path().apply { moveTo(106 * s, 152 * s); lineTo(124 * s, 152 * s); lineTo(115 * s, 162 * s); close() }, C.rosa)
        val bocca = Path().apply {
            moveTo(115 * s, 162 * s); quadraticTo(105 * s, 176 * s, 93 * s, 168 * s)
            moveTo(115 * s, 162 * s); quadraticTo(125 * s, 176 * s, 137 * s, 168 * s)
        }
        drawPath(bocca, Color(0xFF2A2346), style = Stroke(3 * s, cap = StrokeCap.Round))
        if (ascolta) drawOval(Color(0xFF2A2346), o(108f, 166f), Size(14 * s, (6 + livello * 40).coerceAtMost(14f) * s))
        val baffi = Color(0xFFFFF8E7).copy(alpha = 0.8f)
        listOf(70f to 160f to (22f to 152f), 70f to 168f to (24f to 172f), 160f to 160f to (208f to 152f), 160f to 168f to (206f to 172f)).forEach { (a, b) ->
            drawLine(baffi, o(a.first, a.second), o(b.first, b.second), 2.5f * s, StrokeCap.Round)
        }
    }
}

@Composable
fun Onda(onda: FloatArray, mod: Modifier) {
    Canvas(mod) {
        if (onda.isEmpty()) return@Canvas
        val p = Path()
        onda.forEachIndexed { i, v ->
            val x = i / (onda.size - 1f) * size.width; val y = size.height / 2 + v * size.height * 2.2f
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        drawPath(p, C.giallo, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    }
}

/* ===== mattoncini ===== */
@Composable
fun Riquadro(mod: Modifier = Modifier, bordo: Color = C.linea, content: @Composable ColumnScope.() -> Unit) {
    Surface(mod.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = C.card, contentColor = C.testo, border = BorderStroke(1.dp, bordo)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
fun Piccolo(t: String, col: Color = C.mut) = Text(t, color = col, fontSize = 13.5.sp, lineHeight = 19.sp)

@Composable
fun Titolo(t: String) = Text(t, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = C.testo, modifier = Modifier.padding(top = 4.dp))

@Composable
fun Bottone(t: String, mod: Modifier = Modifier, prim: Boolean = false, fn: () -> Unit) {
    Surface(mod.clip(RoundedCornerShape(16.dp)).clickable(onClick = fn), shape = RoundedCornerShape(16.dp),
        color = if (prim) C.giallo else C.card2, contentColor = if (prim) C.fondo else C.testo) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), contentAlignment = Alignment.Center) { Text(t, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1) }
    }
}
