@file:OptIn(ExperimentalMaterial3Api::class)

package com.massi.ristorante

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object Col {
    var occ = Color(0xFFB5452B); var conto = Color(0xFFC98A12); var pren = Color(0xFF2F6DB5); var ok = Color(0xFF2E7D4F)
    var mut = Color(0xFF7A6E62); var libero = Color.White; var testo = Color(0xFF2A1F17)
}

@Composable
fun Tema(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    if (dark) { Col.occ = Color(0xFFE8795C); Col.conto = Color(0xFFF2BD4B); Col.pren = Color(0xFF7FB0F0); Col.ok = Color(0xFF5FCB8C); Col.mut = Color(0xFFB3A698); Col.libero = Color(0xFF241A14); Col.testo = Color(0xFFF4EBE1) }
    else { Col.occ = Color(0xFFB5452B); Col.conto = Color(0xFFB07A0E); Col.pren = Color(0xFF2F6DB5); Col.ok = Color(0xFF2E7D4F); Col.mut = Color(0xFF7A6E62); Col.libero = Color.White; Col.testo = Color(0xFF2A1F17) }
    val cs = if (dark) darkColorScheme(
        primary = Color(0xFFE8795C), onPrimary = Color(0xFF2A120A),
        background = Color(0xFF17110D), onBackground = Color(0xFFF4EBE1),
        surface = Color(0xFF17110D), onSurface = Color(0xFFF4EBE1),
        surfaceVariant = Color(0xFF241A14), onSurfaceVariant = Color(0xFFB3A698),
        surfaceContainer = Color(0xFF211813), surfaceContainerHigh = Color(0xFF2A2019), surfaceContainerHighest = Color(0xFF33281F),
        surfaceContainerLow = Color(0xFF1C1510), secondaryContainer = Color(0xFF4A2A1E), onSecondaryContainer = Color(0xFFF4EBE1),
        outline = Color(0xFF3A2E25), outlineVariant = Color(0xFF3A2E25), error = Color(0xFFFF8A73), tertiary = Color(0xFFF2BD4B),
    ) else lightColorScheme(
        primary = Color(0xFFB5452B), onPrimary = Color.White,
        background = Color(0xFFF7F1E8), onBackground = Color(0xFF2A1F17),
        surface = Color(0xFFF7F1E8), onSurface = Color(0xFF2A1F17),
        surfaceVariant = Color.White, onSurfaceVariant = Color(0xFF7A6E62),
        surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFF1E8DC), surfaceContainerHighest = Color(0xFFEDE2D3),
        surfaceContainerLow = Color(0xFFFBF7F1), secondaryContainer = Color(0xFFF6D9CE), onSecondaryContainer = Color(0xFF4A1C10),
        outline = Color(0xFFE3D8C9), outlineVariant = Color(0xFFE3D8C9), error = Color(0xFFC0392B), tertiary = Color(0xFFB07A0E),
    )
    MaterialTheme(colorScheme = cs, content = content)
}

data class Testo(val titolo: String, val valore: String, val numero: Boolean, val fn: (String) -> Unit)
data class Scelta(val titolo: String, val voci: List<String>, val fn: (String) -> Unit)

object Ui {
    var snack: SnackbarHostState? = null
    var scope: CoroutineScope? = null
    var domanda by mutableStateOf<Pair<String, () -> Unit>?>(null)
    var testo by mutableStateOf<Testo?>(null)
    var scelta by mutableStateOf<Scelta?>(null)
    var tick by mutableIntStateOf(0)
    var tab by mutableIntStateOf(0)
    // schermate sopra la principale (si vede solo quella più in alto)
    var tavolo by mutableStateOf<String?>(null)
    var conto by mutableStateOf<String?>(null)
    var sposta by mutableStateOf<String?>(null)
    var asporto by mutableStateOf(false)
    var piatto by mutableStateOf<Piatto?>(null)
    var pren by mutableStateOf<Pren?>(null)
    var storico by mutableStateOf<Conto?>(null)
    var impostazioni by mutableStateOf(false)
    // filtri ricordati
    var zona by mutableStateOf("Tutte")
    var curCat by mutableStateOf("")
    var mcat by mutableStateOf("")
    var kf by mutableStateOf("tutti")
    var pdata by mutableStateOf(oggi())
    var periodo by mutableStateOf("oggi")

    fun toast(msg: String) {
        val s = snack ?: return
        scope?.launch { s.currentSnackbarData?.dismiss(); s.showSnackbar(msg, duration = SnackbarDuration.Short) }
    }
    fun chiedi(t: String, fn: () -> Unit) { domanda = t to fn }
    fun scrivi(titolo: String, valore: String, numero: Boolean = false, fn: (String) -> Unit) { testo = Testo(titolo, valore, numero, fn) }
    fun scegli(titolo: String, voci: List<String>, fn: (String) -> Unit) { scelta = Scelta(titolo, voci, fn) }
}

@Composable
fun App(act: MainActivity) {
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    SideEffect { Ui.snack = snack; Ui.scope = scope }
    LaunchedEffect(Unit) { while (true) { delay(30000); Ui.tick++ } }
    Store.ver.intValue
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when {
            Ui.conto != null -> ContoPagina(Ui.conto!!, act)
            Ui.sposta != null -> SpostaPagina(Ui.sposta!!)
            Ui.tavolo != null -> TavoloPagina(Ui.tavolo!!)
            Ui.asporto -> AsportoPagina(act)
            Ui.piatto != null -> PiattoPagina(Ui.piatto!!)
            Ui.pren != null -> PrenPagina(Ui.pren!!, act)
            Ui.storico != null -> StoricoPagina(Ui.storico!!)
            Ui.impostazioni -> Impostazioni(act)
            else -> Principale(act)
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(bottom = 84.dp))
    }
    Dialoghi()
}

@Composable
fun Principale(act: MainActivity) {
    Store.ver.intValue; Ui.tick
    val d = Store.d
    val k = d.ordini.values.flatMap { it.righe }.count { it.stato == "nuovo" || it.stato == "cottura" }
    val p = d.pren.count { it.data == oggi() && it.arrivati != true }
    val voci = listOf("🍽️" to "Sala", "👨‍🍳" to "Cucina", "📋" to "Menu", "📅" to "Prenota", "💶" to "Cassa")
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(d.loc.nome ?: "Tavola", fontWeight = FontWeight.Bold) },
                actions = {
                    TextButton(onClick = { Ui.impostazioni = true }, modifier = Modifier.semantics { contentDescription = "Impostazioni" }) { Text("⚙️", fontSize = 22.sp) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                voci.forEachIndexed { i, (ic, nome) ->
                    val n = when (i) { 1 -> k; 3 -> p; else -> 0 }
                    NavigationBarItem(
                        selected = Ui.tab == i, onClick = { Ui.tab = i },
                        icon = { BadgedBox(badge = { if (n > 0) Badge { Text("$n") } }) { Text(ic, fontSize = 20.sp) } },
                        label = { Text(nome, maxLines = 1, fontSize = 12.sp) },
                    )
                }
            }
        },
        floatingActionButton = {
            when (Ui.tab) {
                2 -> ExtendedFloatingActionButton(onClick = { Ui.piatto = Piatto(cat = Ui.mcat.ifBlank { d.cat.firstOrNull() ?: "" }) },
                    icon = { Text("＋", fontSize = 18.sp) }, text = { Text("Nuovo piatto") })
                3 -> ExtendedFloatingActionButton(onClick = { Ui.pren = Pren(data = Ui.pdata) },
                    icon = { Text("＋", fontSize = 18.sp) }, text = { Text("Nuova prenotazione") })
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (Ui.tab) { 0 -> Sala(); 1 -> Cucina(act); 2 -> MenuTab(); 3 -> PrenTab(act); else -> Cassa() }
        }
    }
}

@Composable
fun Dialoghi() {
    Ui.domanda?.let { (t, fn) ->
        AlertDialog(onDismissRequest = { Ui.domanda = null },
            text = { Text(t, fontSize = 16.sp) },
            confirmButton = { TextButton(onClick = { Ui.domanda = null; fn() }) { Text("Sì") } },
            dismissButton = { TextButton(onClick = { Ui.domanda = null }) { Text("No") } })
    }
    Ui.testo?.let { t ->
        var v by remember(t) { mutableStateOf(t.valore) }
        AlertDialog(onDismissRequest = { Ui.testo = null },
            title = { Text(t.titolo, fontSize = 17.sp) },
            text = {
                OutlinedTextField(v, { v = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = if (t.numero) KeyboardType.Decimal else KeyboardType.Text))
            },
            confirmButton = { TextButton(onClick = { Ui.testo = null; t.fn(v) }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { Ui.testo = null }) { Text("Annulla") } })
    }
    Ui.scelta?.let { s ->
        AlertDialog(onDismissRequest = { Ui.scelta = null },
            title = { Text(s.titolo, fontSize = 17.sp) },
            text = {
                Column {
                    s.voci.forEach { x ->
                        Text(x, fontSize = 17.sp, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .clickable { Ui.scelta = null; s.fn(x) }.padding(vertical = 12.dp, horizontal = 8.dp))
                    }
                }
            },
            confirmButton = {}, dismissButton = { TextButton(onClick = { Ui.scelta = null }) { Text("Annulla") } })
    }
}

/* ---------- pezzi comuni ---------- */

@Composable
fun Pagina(titolo: String, extra: String? = null, onBack: () -> Unit, content: LazyListScope.() -> Unit) {
    BackHandler { onBack() }
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    TextButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = "Indietro" }) { Text("←", fontSize = 24.sp) }
                },
                title = { Text(titolo, fontWeight = FontWeight.Bold, maxLines = 1) },
                actions = { if (extra != null) Pill(extra, Col.mut); Spacer(Modifier.width(10.dp)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize().imePadding(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun Chips(voci: List<String>, sel: String, etichetta: (String) -> String = { it }, extra: (@Composable () -> Unit)? = null, on: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
        items(voci) { v ->
            FilterChip(selected = v == sel, onClick = { on(v) }, label = { Text(etichetta(v)) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary))
        }
        if (extra != null) item { extra() }
    }
}

@Composable
fun Pill(t: String, c: Color) {
    Text(t, color = c, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(c.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 2.dp))
}

@Composable
fun Riga2(sx: String, dx: String, forte: Boolean = false, grande: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(sx, Modifier.weight(1f), fontSize = if (grande) 20.sp else 15.sp, fontWeight = if (forte || grande) FontWeight.Bold else FontWeight.Normal, color = MaterialTheme.colorScheme.onBackground)
        Text(dx, fontSize = if (grande) 20.sp else 15.sp, fontWeight = if (forte || grande) FontWeight.Bold else FontWeight.Normal, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
fun Scheda(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface)) {
        Column(Modifier.padding(14.dp), content = content)
    }
}

/* tipo: 0 normale, 1 principale, 2 verde, 3 rosso */
@Composable
fun Bottone(t: String, modifier: Modifier = Modifier, tipo: Int = 0, on: () -> Unit) {
    when (tipo) {
        1, 2 -> Button(onClick = on, modifier = modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = if (tipo == 2) Col.ok else MaterialTheme.colorScheme.primary, contentColor = Color.White)) { Text(t, fontSize = 15.sp) }
        3 -> OutlinedButton(onClick = on, modifier = modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(t, fontSize = 15.sp) }
        else -> OutlinedButton(onClick = on, modifier = modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onBackground)) { Text(t, fontSize = 15.sp) }
    }
}

/* due bottoni per riga */
@Composable
fun Bottoni(vararg b: Triple<String, Int, () -> Unit>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        b.toList().chunked(2).forEach { r ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                r.forEach { (t, tipo, fn) -> Bottone(t, Modifier.weight(1f), tipo, fn) }
                if (r.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun Campo(etichetta: String, v: String, numero: Boolean = false, modifier: Modifier = Modifier.fillMaxWidth(), on: (String) -> Unit) {
    OutlinedTextField(v, on, label = { Text(etichetta) }, singleLine = true, modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = if (numero) KeyboardType.Decimal else KeyboardType.Text))
}

@Composable
fun Titolo(t: String) {
    Text(t, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 10.dp))
}

@Composable
fun Vuoto(t: String) {
    Text(t, color = Col.mut, fontSize = 15.sp, modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
}

@Composable
fun Barra(f: Float) {
    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        Box(Modifier.fillMaxWidth(if (f.isNaN()) 0f else f.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.primary))
    }
}
