package com.massi.giro

import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.BitmapFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val Verde = Color(0xFF7ED957)
val Rosso = Color(0xFFFF7B6B)
val Giallo = Color(0xFFFFD25E)

@Composable
fun GiroTheme(content: @Composable () -> Unit) {
    val cs = if (isSystemInDarkTheme()) darkColorScheme(
        primary = Verde, onPrimary = Color(0xFF0F1A14),
        background = Color(0xFF0F1A14), onBackground = Color(0xFFECF5EF),
        surface = Color(0xFF0F1A14), onSurface = Color(0xFFECF5EF),
        surfaceVariant = Color(0xFF16241C), onSurfaceVariant = Color(0xFF9DB5A7),
        surfaceContainer = Color(0xFF16241C), surfaceContainerHigh = Color(0xFF1D2F25),
        surfaceContainerHighest = Color(0xFF1D2F25), surfaceContainerLow = Color(0xFF13201A),
        secondaryContainer = Color(0xFF2A4134), onSecondaryContainer = Color(0xFFECF5EF),
        outline = Color(0xFF2A4134), outlineVariant = Color(0xFF2A4134),
        error = Rosso, tertiary = Giallo, inverseSurface = Color(0xFFECF5EF), inverseOnSurface = Color(0xFF0F1A14),
        inversePrimary = Color(0xFF2F8F1F),
    ) else lightColorScheme(
        primary = Color(0xFF2F8F1F), onPrimary = Color.White,
        background = Color(0xFFF3F6F1), onBackground = Color(0xFF17251D),
        surface = Color(0xFFF3F6F1), onSurface = Color(0xFF17251D),
        surfaceVariant = Color.White, onSurfaceVariant = Color(0xFF5B6F62),
        surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFE9F0E6),
        surfaceContainerHighest = Color(0xFFE9F0E6), surfaceContainerLow = Color(0xFFF7FAF5),
        secondaryContainer = Color(0xFFD6E2D3), onSecondaryContainer = Color(0xFF17251D),
        outline = Color(0xFFD6E2D3), outlineVariant = Color(0xFFD6E2D3),
        error = Color(0xFFC9412F), tertiary = Color(0xFFA87400),
    )
    MaterialTheme(colorScheme = cs, content = content)
}

/* messaggi in basso e domande sì/no, usabili da ovunque */
object Ui {
    var snack: SnackbarHostState? = null
    var scope: CoroutineScope? = null
    var domanda by mutableStateOf<Pair<String, () -> Unit>?>(null)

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
    Turni.ver.intValue
    val inGiro = Store.d.cur != null
    DisposableEffect(inGiro) {
        if (inGiro) act.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else act.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {}
    }
    val voci = listOf("☀️" to "Oggi", "🚛" to "Giro", "🗺️" to "Mappa", "🗓️" to "Turni", "📊" to "Numeri")
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                voci.forEachIndexed { i, (e, t) ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Text(e, fontSize = 21.sp) },
                        label = { Text(t, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1) },
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snack) },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> OggiTab(act) { tab = 1 }
                1 -> GiroTab(act)
                2 -> MappaTab(act)
                3 -> TurniTab()
                else -> NumeriTab(act)
            }
        }
    }
    Store.scheda?.let { s -> key(s) { SchedaDialog(s) } }
    Turni.aperto?.let { k -> key(k) { GiornoDialog(k) } }
    if (Turni.voce) VoceDialog()
    Store.navGiro?.let { g -> NavigatoreDialog(g) }
    Store.nuovoSegnalibro?.let { (p, n) -> key(p) { SegnalibroNuovo(p, n) } }
    Ui.domanda?.let { q ->
        AlertDialog(
            onDismissRequest = { Ui.domanda = null },
            text = { Text(q.first, fontSize = 17.sp) },
            confirmButton = { TextButton({ Ui.domanda = null; q.second() }) { Text("Sì", fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ Ui.domanda = null }) { Text("No") } },
        )
    }
}

/* altezza massima delle finestre: resta sempre spazio sopra e sotto, così i tasti in fondo si vedono */
@Composable
fun altezzaFinestra() = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * .84f).dp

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

/* una riga sola: se non ci sta rimpicciolisce, non va mai a capo a metà parola */
@Composable
fun Stretto(t: String) {
    var s by remember(t) { mutableFloatStateOf(13.5f) }
    Text(t, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = s.sp, maxLines = 1, softWrap = false, onTextLayout = { if (it.didOverflowWidth && s > 7f) s -= .5f })
}

@Composable
fun Titolo2(t: String) = Text(t, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))

@Composable
fun Grande(t: String, mod: Modifier = Modifier, col: Color = MaterialTheme.colorScheme.primary, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick, mod.fillMaxWidth().heightIn(min = 56.dp), enabled = enabled, shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = col),
    ) { Text(t, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp) }
}

@Composable
fun Bottone(t: String, mod: Modifier = Modifier, col: Color = MaterialTheme.colorScheme.onSurface, enabled: Boolean = true, onClick: () -> Unit) {
    OutlinedButton(
        onClick, mod, enabled = enabled, shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, if (col == MaterialTheme.colorScheme.onSurface) MaterialTheme.colorScheme.outline else col),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = col),
    ) { Text(t, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
}

@Composable
fun Campo(label: String, v: String, ph: String = "", mod: Modifier = Modifier, righe: Int = 1, coperto: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        v, onChange, mod.fillMaxWidth(), label = { Text(label) },
        placeholder = { if (ph.isNotEmpty()) Text(ph) },
        singleLine = righe == 1, minLines = righe, shape = RoundedCornerShape(12.dp),
        visualTransformation = if (coperto) Nascosta else androidx.compose.ui.text.input.VisualTransformation.None,
    )
}

@Composable
fun Scelta(label: String, valore: String, opzioni: List<Pair<String, String>>, mod: Modifier = Modifier, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column(mod) {
        Piccolo(label)
        Box {
            OutlinedButton(
                { open = true }, Modifier.fillMaxWidth().padding(top = 4.dp), shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                contentPadding = PaddingValues(12.dp, 12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            ) {
                Text(opzioni.find { it.first == valore }?.second ?: valore, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 16.sp)
                Text("▾")
            }
            DropdownMenu(open, { open = false }) {
                opzioni.forEach { (v, t) -> DropdownMenuItem(text = { Text(t) }, onClick = { open = false; onPick(v) }) }
            }
        }
    }
}

@Composable
fun Foto(id: String, size: Dp, mod: Modifier = Modifier) {
    val bmp by produceState<ImageBitmap?>(null, id) {
        value = withContext(Dispatchers.IO) {
            try { BitmapFactory.decodeFile(Store.fotoFile(id).path, BitmapFactory.Options().apply { inSampleSize = 2 })?.asImageBitmap() } catch (_: Exception) { null }
        }
    }
    Box(mod.size(size).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

@Composable
fun Pallino(col: Color, size: Dp = 10.dp) = Box(Modifier.size(size).clip(RoundedCornerShape(50)).background(col))

@Composable
fun RigaInfo(sinistra: String, destra: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(sinistra, Modifier.weight(1f), fontSize = 15.sp)
        Text(destra, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
}
