package com.massi.agente

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * La statuina di Massi con la testa a molla: dondola da ferma, si piega verso di te quando ascolta,
 * guarda in giro mentre pensa e muove la bocca quando parla. Misure in punti della foto (377 x 1080).
 */
private const val LARGA = 377f; private const val ALTA = 1080f; private const val TESTA = 562f; private const val CORPO = 558f; private const val MX = 58; private const val MY = 112
private fun liscio(a: Float, b: Float, x: Float): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }

class Viso(var occhi: Float = 0f, var bocca: Float = 0f) { val maglia = FloatArray((MX + 1) * (MY + 1) * 2)
    /** Palpebre che scendono e mandibola che si apre, piegando la foto come se fosse di gomma. */
    fun piega() { for (j in 0..MY) for (i in 0..MX) { val x = i * LARGA / MX; val y = j * TESTA / MY; var v = y
        for ((cx, su, giu) in OCCHI) { val lato = 1 - liscio(26f, 42f, abs(x - cx)); if (lato > 0 && y > su - 20 && y < giu + 2) { val arriva = giu - 1f; v += occhi * lato * if (y < su) (arriva - su) * liscio(su - 20, su, y) else (arriva - y).coerceAtLeast(0f) } }
        if (y > 428) { val largo = 62f + (y - 428) * .9f; v += bocca * liscio(430f, 442f, y) * exp(-(x - 175f) * (x - 175f) / (2 * largo * largo)) }
        val n = (j * (MX + 1) + i) * 2; maglia[n] = x; maglia[n + 1] = v } }
    companion object { val OCCHI = listOf(Triple(101f, 257f, 273f), Triple(252f, 260f, 276f)) } }

@Composable fun Statuina(m: Modifier, fa: () -> Fa) { val c = LocalContext.current
    val testa = remember { BitmapFactory.decodeResource(c.resources, R.drawable.massi_testa) }; val corpo = remember { BitmapFactory.decodeResource(c.resources, R.drawable.massi_corpo) }
    val viso = remember { Viso() }; val penna = remember { Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG) }; val buio = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF3A1210.toInt() } }; val lingua = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFB2524F.toInt() } }; val riga = remember { Path() }
    val t = remember { mutableFloatStateOf(0f) }; val st = remember { FloatArray(6) }   // 0 angolo, 1 velocità, 2 altezza, 3 bocca, 4 occhi, 5 prossimo battito
    val spente = remember { !android.animation.ValueAnimator.areAnimatorsEnabled() }
    LaunchedEffect(Unit) { if (spente) return@LaunchedEffect; var prima = 0L; st[5] = 2f; while (true) withFrameNanos { a -> if (prima != 0L) { val d = minOf(.04f, (a - prima) / 1e9f); val T = t.floatValue + d; val f = fa(); val l = Vivo.livello.floatValue
        val vuole = when (f) { Fa.FERMO -> sin(T * 1.15f) * 2.6f; Fa.ASCOLTA -> 6.5f + sin(T * 2f) * 1.5f + l * 5f * sin(T * 9f); Fa.PENSA -> sin(T * 1.9f) * 8f; Fa.PARLA -> sin(T * 2.7f) * 4.5f + sin(T * 5.9f) * 1.6f }
        st[1] += ((vuole - st[0]) * 60f - st[1] * 5f) * d; st[0] = (st[0] + st[1] * d).coerceIn(-14f, 14f)   // molla vera: rimbalza un po'
        st[2] += (when (f) { Fa.PARLA -> 3.2f * sin(T * 7.4f); Fa.ASCOLTA -> 4f * l; else -> 1.2f * sin(T * 1.7f) } - st[2]) * minOf(1f, d * 14)
        val sillaba = abs(sin(T * 10.3f) * .65f + sin(T * 6.1f + 1) * .45f); st[3] += ((if (f == Fa.PARLA) 3f + 17f * sillaba else 0f) - st[3]) * minOf(1f, d * 20)
        if (T > st[5] + .19f) st[5] = T + 1.6f + kotlin.random.Random.nextFloat() * 3.2f; st[4] = if (T in st[5]..(st[5] + .19f)) sin((T - st[5]) / .19f * Math.PI.toFloat()).coerceIn(0f, 1f) else 0f
        t.floatValue = T }; prima = a } }
    Canvas(m) { t.floatValue; val s = minOf(size.width / LARGA, size.height / ALTA); viso.occhi = minOf(1f, st[4] * 1.35f); viso.bocca = st[3]; viso.piega()
        drawIntoCanvas { q -> val k = q.nativeCanvas; k.save(); k.translate((size.width - LARGA * s) / 2, size.height - ALTA * s); k.scale(s, s); k.drawBitmap(corpo, 0f, CORPO, penna)
            k.save(); k.translate(0f, st[2] + 2f); k.rotate(st[0], 176f, 566f); k.drawBitmapMesh(testa, MX, MY, viso.maglia, 0, null, 0, penna)
            if (st[3] > 1f) { val b = st[3]; riga.reset(); riga.moveTo(119f, 419f); riga.quadTo(140f, 432f, 175f, 433f); riga.quadTo(212f, 432f, 231f, 419f); riga.quadTo(216f, 433f + b * .95f, 175f, 434f + b); riga.quadTo(136f, 433f + b * .95f, 119f, 419f); riga.close(); k.save(); k.clipPath(riga); k.drawRect(110f, 410f, 240f, 470f, buio); k.drawOval(142f, 434f + b * .55f, 208f, 446f + b * 1.3f, lingua); k.restore() }
            k.restore(); k.restore() } } }
