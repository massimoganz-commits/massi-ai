package com.massi.agente

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Cosa sta facendo l'agente: le luci e l'onda del microfono cambiano di conseguenza. */
enum class Fa { FERMO, ASCOLTA, PENSA, PARLA }
object Vivo { val ascolta = mutableStateOf(false); val livello = mutableFloatStateOf(0f); val parla = mutableStateOf(false)
    fun ora(pensa: Boolean) = if (ascolta.value) Fa.ASCOLTA else if (pensa) Fa.PENSA else if (parla.value) Fa.PARLA else Fa.FERMO }

private val TINTE = listOf(Color(0xFF7C5CFF), Color(0xFF2EC5E6), Color(0xFFFF5FA8), Color(0xFF34D399), Color(0xFFFFB648), Color(0xFF5B8CFF))
private class Scia(val x: Float, val v: Float, val lunga: Float, val largo: Float, val c: Color, val fase: Float, val luce: Float)

/** Il tempo che scorre, fermo quando le animazioni del telefono sono spente. passo: quanto veloce va adesso. */
@Composable private fun tempo(passo: () -> Float): FloatState { val t = remember { mutableFloatStateOf(0f) }
    val spente = remember { !android.animation.ValueAnimator.areAnimatorsEnabled() }
    LaunchedEffect(Unit) { if (spente) { t.floatValue = 3f; return@LaunchedEffect }; var prima = 0L; var v = passo(); while (true) withFrameNanos { a -> if (prima != 0L) { val d = minOf(.05f, (a - prima) / 1e9f); v += (passo() - v) * minOf(1f, d * 2.5f); t.floatValue += d * v }; prima = a } }
    return t }

/** Luci colorate che scendono piano, una accanto all'altra: più svelte e accese quando ascolta, pensa o parla. */
@Composable fun LuciCheScorrono(m: Modifier, fa: () -> Fa) {
    val scie = remember { val r = kotlin.random.Random(7); List(30) { i -> Scia((i + .15f + r.nextFloat() * .7f) / 30, .05f + r.nextFloat() * .11f, .14f + r.nextFloat() * .26f, .8f + r.nextFloat() * 1.8f, TINTE[r.nextInt(6)], r.nextFloat(), .35f + r.nextFloat() * .65f) } }
    val t = tempo { when (fa()) { Fa.FERMO -> 1f; Fa.ASCOLTA -> 1.5f; Fa.PENSA -> 3.2f; Fa.PARLA -> 2f } }
    val forza = androidx.compose.animation.core.animateFloatAsState(if (fa() == Fa.FERMO) .55f else .95f, androidx.compose.animation.core.tween(900), label = "luci")
    Canvas(m) { val T = t.floatValue; val w = size.width; val h = size.height; val d = density
        // due aloni grandi e morbidi che girano dietro
        for (i in 0..2) { val c = TINTE[(i * 2) % 6]; val o = Offset(w * (.5f + .42f * sin(T * .16f + i * 2.1f)), h * (.42f + .36f * cos(T * .12f + i * 1.7f))); drawCircle(Brush.radialGradient(listOf(c.copy(alpha = .20f * forza.value), Color.Transparent), o, w * .62f), w * .62f, o) }
        for (s in scie) { val y = ((T * s.v + s.fase) % 1f) * (1 + s.lunga * 2) - s.lunga; val testa = y * h; val coda = testa - s.lunga * h; val x = w * s.x + sin(T * .5f + s.fase * 9) * 5 * d
            val a = forza.value * s.luce * (.78f + .22f * sin(T * 1.7f + s.fase * 20)); val g = s.largo * d
            drawLine(Brush.verticalGradient(listOf(Color.Transparent, s.c.copy(alpha = a * .22f), s.c.copy(alpha = a * .80f)), coda, testa), Offset(x, coda), Offset(x, testa), g, StrokeCap.Round)
            drawCircle(Brush.radialGradient(listOf(s.c.copy(alpha = a * .75f), Color.Transparent), Offset(x, testa), g * 5.5f), g * 5.5f, Offset(x, testa)); drawCircle(Color.White.copy(alpha = a * .85f), g * .85f, Offset(x, testa)) } } }

/** L'onda viva intorno al microfono: respira da ferma, segue la voce, gira mentre pensa, pulsa quando parla lui. */
@Composable fun OndaViva(m: Modifier, fa: () -> Fa) {
    val t = tempo { when (fa()) { Fa.FERMO -> .7f; Fa.ASCOLTA -> 1.7f; Fa.PENSA -> 2.8f; Fa.PARLA -> 2.1f } }
    val alta = androidx.compose.animation.core.animateFloatAsState(when (fa()) { Fa.FERMO -> .22f; Fa.ASCOLTA -> .42f + Vivo.livello.floatValue * .75f; Fa.PENSA -> .5f; Fa.PARLA -> .85f }, androidx.compose.animation.core.spring(stiffness = 220f), label = "onda")
    val p = remember { List(4) { Path() } }
    Canvas(m) { val T = t.floatValue; val parla = fa() == Fa.PARLA; val o = center; val r0 = size.minDimension * .262f; val k = alta.value * (if (parla) .62f + .38f * kotlin.math.abs(sin(T * 2.3f) * cos(T * 3.7f)) else 1f)
        drawCircle(Brush.radialGradient(listOf(Viola.copy(alpha = .5f + .3f * k), Azzurro.copy(alpha = .16f), Color.Transparent), o, size.minDimension * .5f), size.minDimension * .5f, o)
        for (j in 0..3) { val q = p[j]; q.reset(); val n = 72; for (i in 0..n) { val a = i * 2 * PI.toFloat() / n; val e = sin(a * 3 + T * (1.5f + j * .35f) + j * 1.4f) * .5f + sin(a * 5 - T * (1.1f + j * .3f) + j) * .3f + sin(a * 2 + T * .8f - j) * .35f; val r = r0 * (1.05f + j * .07f + k * (.34f + j * .05f) * (.5f + .5f * e)); val x = o.x + cos(a) * r; val y = o.y + sin(a) * r; if (i == 0) q.moveTo(x, y) else q.lineTo(x, y) }; q.close(); val c = TINTE[listOf(0, 2, 1, 4)[j]]
            drawPath(q, c.copy(alpha = .20f)); drawPath(q, c.copy(alpha = .85f), style = Stroke(1.7f * density)) }
        if (fa() == Fa.PENSA) for (i in 0..5) { val a = T * 1.4f + i * PI.toFloat() / 3; drawCircle(TINTE[i], 4.2f * density * (.6f + .4f * sin(T * 3 + i)), Offset(o.x + cos(a) * r0 * 1.62f, o.y + sin(a) * r0 * 1.62f)) } } }
