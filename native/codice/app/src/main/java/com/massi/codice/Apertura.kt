package com.massi.codice

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

private val MX_VERDE = Color(0xFF00FF66)
private val MX_SCURO = Color(0xFF00B347)
private const val SEGNI = "アイウエオカキクケコサシスセソタチツテトナニヌネノハヒフヘホマミムメモヤユヨラリルレロワン0123456789{}<>/=;+*#$"

/** Apertura stile "pioggia di codice": caratteri verdi che cadono, poi il logo si accende. Dura ~3,5 s, un tocco la salta. */
@Composable
fun Apertura(fine: () -> Unit) {
    val misura = rememberTextMeasurer()
    var t by remember { mutableFloatStateOf(0f) }          // secondi passati
    val logo = remember { Animatable(0f) }
    val uscita = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    var finito by remember { mutableStateOf(false) }
    fun chiudi() { if (!finito) { finito = true; scope.launch { uscita.animateTo(0f, tween(250)); fine() } } }

    LaunchedEffect(Unit) {
        val inizio = withFrameNanos { it }
        launch { delay(1200); logo.animateTo(1f, tween(900, easing = LinearEasing)) }
        while (isActive && !finito) {
            withFrameNanos { t = (it - inizio) / 1e9f }
            if (t > 3.5f) chiudi()
        }
    }

    // colonne: posizione di partenza, velocità e caratteri a caso (fisse per tutta l'apertura)
    val colonne = remember {
        List(60) { Triple(Random.nextFloat() * -1.2f, 0.35f + Random.nextFloat() * 0.55f, List(40) { SEGNI.random() }) }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black).alpha(uscita.value)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { chiudi() }
            .semantics { contentDescription = "Apertura, tocca per saltare" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val passo = 16.dp.toPx()
            val n = (size.width / passo).toInt().coerceIn(1, colonne.size)
            val stile = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp)
            for (c in 0 until n) {
                val (y0, vel, car) = colonne[c]
                val testa = (y0 + t * vel) * size.height * 1.4f      // y della testa della colonna
                for (k in 0 until 22) {
                    val y = testa - k * passo
                    if (y < -passo || y > size.height) continue
                    val ch = car[(k + (t * 12).toInt() * (if (k % 3 == 0) 1 else 0)) % car.size]
                    val col = if (k == 0) Color(0xFFCCFFDD) else MX_VERDE.copy(alpha = (1f - k / 22f) * 0.85f)
                    drawText(misura, ch.toString(), Offset(c * passo, y), stile.copy(color = col))
                }
            }
            // emblema: due anelli luminosi che compaiono col logo
            val a = logo.value
            if (a > 0f) {
                val centro = Offset(size.width / 2, size.height / 2 - 60.dp.toPx())
                drawCircle(Color.Black.copy(alpha = 0.75f * a), 150.dp.toPx(), Offset(size.width / 2, size.height / 2))
                drawCircle(MX_VERDE.copy(alpha = 0.25f * a), 58.dp.toPx() * (0.6f + 0.4f * a), centro, style = Stroke(10.dp.toPx()))
                drawCircle(MX_VERDE.copy(alpha = 0.9f * a), 58.dp.toPx() * (0.6f + 0.4f * a), centro, style = Stroke(2.dp.toPx()))
                drawCircle(MX_SCURO.copy(alpha = 0.6f * a), 70.dp.toPx() * (0.6f + 0.4f * a), centro, style = Stroke(1.dp.toPx()))
            }
        }
        val a = logo.value
        Column(Modifier.alpha(a).scale(0.9f + 0.1f * a), horizontalAlignment = Alignment.CenterHorizontally) {
            val bagliore = Shadow(MX_VERDE, Offset.Zero, 24f)
            Box(Modifier.size(116.dp), contentAlignment = Alignment.Center) {
                Text("</>", color = MX_VERDE, fontSize = 40.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, style = TextStyle(shadow = bagliore))
            }
            Spacer(Modifier.height(10.dp))
            Text("CODICE MASSI", color = MX_VERDE, fontSize = 30.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, letterSpacing = 4.sp, style = TextStyle(shadow = bagliore))
            Spacer(Modifier.height(6.dp))
            Text("crea app dal telefono", color = MX_SCURO, fontSize = 14.sp, fontFamily = FontFamily.Monospace)
        }
        Text("tocca per saltare", color = MX_SCURO.copy(alpha = 0.7f), fontSize = 12.sp, fontFamily = FontFamily.Monospace,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 48.dp))
    }
}
