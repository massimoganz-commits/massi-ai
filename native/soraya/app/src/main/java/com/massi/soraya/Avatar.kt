package com.massi.soraya

import android.graphics.BlurMaskFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.SweepGradient
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import kotlin.math.*
import kotlin.random.Random

/* 20/12 sera: avatar animato con il viso di sempre (bocca-*.jpg, 520x520).
   La foto viene deformata con una griglia (come Live2D): testa che gira, annuisce e si inclina, collo/capelli/spalle che respirano,
   sguardo che si sposta; palpebre disegnate sopra (battito, occhiolino), bacio con labbra strette e cuore. Niente immagini nuove. */
private const val W = 520f
private const val MW = 64; private const val MH = 64   // griglia fine: i bordi della palpebra combaciano col viso
private val OCCHI = arrayOf(floatArrayOf(234f, 193f), floatArrayOf(383f, 196f))   // centro occhio sinistro e destro nella foto
private const val OW = 74f; private const val OH = 30f
private const val BX = 301f; private const val BY = 340f                          // bocca
private const val CX = 305f; private const val CY = 255f                          // centro del viso

class Posa {
    var yaw = 0f; var pitch = 0f; var roll = 0f; var respiro = 0f; var spalle = 0f
    var bacio = 0f; var gx = 0f; var gy = 0f; val chiusi = floatArrayOf(0f, 0f)
}

private fun liscio(a: Float, b: Float, x: Float): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }

/* dove finisce il punto (x, y) della foto con questa posa */
fun deforma(x: Float, y: Float, p: Posa, out: FloatArray, i: Int) {
    val v = y / W
    val wh = 1f - liscio(.80f, 1f, v)          // testa
    val wb = liscio(.72f, 1f, v)                // collo e spalle
    val bx = 1f - min(1f, ((x - CX) / (W * .42f)).pow(2)); val by = 1f - min(1f, ((y - CY) / (W * .45f)).pow(2))
    val bulge = max(0f, bx * by)               // il centro del viso si sposta di più dei bordi: sembra girare in 3D
    var nx = x + p.yaw * (9f + 15f * bulge) * wh
    var ny = y + p.pitch * (7f + 11f * bulge) * wh
    for (e in OCCHI) {                         // sguardo: sposta piano la zona degli occhi
        val d2 = ((x - e[0]) / (OW * .55f)).pow(2) + ((y - e[1]) / (OH * .85f)).pow(2)
        val f = exp(-d2 * 2.4f); nx += p.gx * 3.2f * f; ny += p.gy * 1.8f * f
    }
    if (p.bacio > 0f) {                        // bacio: labbra strette verso il centro
        val dx = x - BX; val dy = y - BY
        val f = exp(-(dx * dx / 3000f + dy * dy / 1300f))
        nx -= dx * .40f * p.bacio * f; ny -= dy * .16f * p.bacio * f
    }
    ny -= p.respiro * (1.4f * wh + 7f * wb)
    nx += p.spalle * 6f * wb
    val a = Math.toRadians((p.roll * (.35f + .65f * wh)).toDouble())
    val px = 300f; val py = 560f; val c = cos(a).toFloat(); val s = sin(a).toFloat()
    val rx = nx - px; val ry = ny - py
    out[i] = px + rx * c - ry * s; out[i + 1] = py + rx * s + ry * c
}

/* chi decide i movimenti: battiti, occhiolino, bacio, sguardo, testa */
/* un battito di ciglia: chiude in 80 ms, resta un attimo, riapre in 160 ms (curve morbide) */
private fun battito(t: Float): Float = when { t < 0f -> 0f; t < .08f -> liscio(0f, .08f, t); t < .10f -> 1f; else -> 1f - liscio(.10f, .24f, t) }

class Regia {
    var t = 0f
    private var blink = 4f; private var blinkT = -1f; private var doppio = false
    private var occh = 18f; private var occhT = -1f
    private var bac = 40f; private var bacT = -1f
    private var sgu = 1f; private var tgx = 0f; private var tgy = 0f
    private var kp = 0f; private var ka = 0f; private var nod = 0f
    var cuore = -1f   // secondi dal cuore lanciato col bacio (-1 = nessuno)
    private val r = Random(System.nanoTime())
    fun bacio() { if (bacT < 0) bacT = 0f }
    fun occhiolino() { if (occhT < 0 && bacT < 0) occhT = 0f }

    fun passo(dt0: Float, parla: Boolean, ascolta: Boolean, a: Float, fid: Boolean, p: Posa) {
        val dt = dt0.coerceIn(0f, .05f); t += dt
        kp += ((if (parla) 1f else 0f) - kp) * min(1f, dt * 3f)
        ka += ((if (ascolta) 1f else 0f) - ka) * min(1f, dt * 3f)
        nod += (a - nod) * min(1f, dt * 9f)
        // testa: movimento lento e continuo, più vivo quando parla
        p.yaw = .30f * sin(.31f * t) + .15f * sin(.73f * t + 1.3f) + kp * (.28f * sin(1.1f * t) + .12f * sin(2.3f * t))
        p.pitch = .22f * sin(.27f * t + .7f) + .10f * sin(.61f * t) + kp * (nod * .7f - .12f) - ka * .18f
        p.roll = 1.8f * sin(.21f * t + 2f) + .8f * sin(.53f * t) + kp * 1.6f * sin(.9f * t) + ka * 4.5f
        p.respiro = (sin(2f * PI.toFloat() * t / (if (parla) 3.2f else 4.2f)) + 1f) / 2f
        p.spalle = .5f * sin(.4f * t) + kp * .6f * sin(1.3f * t + .5f)
        // sguardo: piccoli scatti, quando parla guarda quasi sempre Massi
        sgu -= dt
        if (sgu <= 0f) {
            sgu = .8f + r.nextFloat() * 2.8f
            val m = if (parla || ascolta) .35f else 1f
            tgx = (r.nextFloat() * 2 - 1) * m; tgy = (r.nextFloat() - .5f) * m
            if (r.nextFloat() < .35f) { tgx = 0f; tgy = 0f }
        }
        p.gx += (tgx - p.gx) * min(1f, dt * 22f); p.gy += (tgy - p.gy) * min(1f, dt * 22f)
        p.chiusi[0] = 0f; p.chiusi[1] = 0f
        // battito delle palpebre ogni 2-6 s (a volte doppio)
        blink -= dt
        if (blink <= 0f && blinkT < 0) { blinkT = 0f; doppio = r.nextFloat() < .18f }
        if (blinkT >= 0f) {
            blinkT += dt; val d = if (doppio) .54f else .24f
            val c = battito(blinkT) + (if (doppio) battito(blinkT - .30f) else 0f)
            p.chiusi[0] = c; p.chiusi[1] = c
            if (blinkT >= d) { blinkT = -1f; blink = 2f + r.nextFloat() * 4f }
        }
        // occhiolino ogni 20-45 s quando è tranquilla
        occh -= dt
        if (occh <= 0f && !parla && occhT < 0) { occhiolino(); occh = 20f + r.nextFloat() * 25f }
        if (occhT >= 0f) {
            occhT += dt
            val e = liscio(0f, .16f, occhT) * (1f - liscio(.52f, .78f, occhT))
            p.chiusi[1] = max(p.chiusi[1], e); p.chiusi[0] = max(p.chiusi[0], e * .22f)
            p.roll += e * 4f; p.yaw += e * .25f
            if (occhT > .8f) occhT = -1f
        }
        // bacio ogni 35-70 s se è la fidanzata (o quando lo dice)
        bac -= dt
        if (bac <= 0f && fid && !parla && bacT < 0) { bacio(); bac = 35f + r.nextFloat() * 35f }
        if (bacT >= 0f) {
            bacT += dt
            val e = liscio(0f, .35f, bacT) * (1f - liscio(1.05f, 1.5f, bacT))
            p.bacio = e; p.chiusi[0] = max(p.chiusi[0], e * .6f); p.chiusi[1] = max(p.chiusi[1], e * .6f); p.pitch += e * .45f; p.roll -= e * 2f
            if (bacT > .75f && cuore < 0f) cuore = 0f
            if (bacT > 1.55f) { bacT = -1f; p.bacio = 0f }
        } else p.bacio = 0f
        if (cuore >= 0f) { cuore += dt; if (cuore > 2.2f) cuore = -1f }
    }
}

private val BACI = Regex("\\b(bac(io|i|ino|ini|etto|ione|oni)|smack|mwah)\\b|💋|😘", RegexOption.IGNORE_CASE)

@Composable
fun Volto(size: Dp, modifier: Modifier = Modifier, pieno: Boolean = false) {   // pieno = tutto lo schermo (Live), senza capsula
    val ctx = LocalContext.current
    val b = remember { try { Bocche.get(ctx) } catch (_: Exception) { emptyMap() } }
    val bmp = remember(b) { b.mapValues { it.value.asAndroidBitmap() } }
    val parla = Parla.parla.value; val ascolta = (ctx as? MainActivity)?.ascolta?.value == true
    val a = Parla.A.floatValue; val r = Parla.R.floatValue
    val target = when { !parla || a <= .08f -> ""; r > .5f -> "o"; a > .7f -> "a"; a > .45f -> "e"; else -> "m" }
    val pesi = listOf("a", "e", "o", "m").associateWith { k -> animateFloatAsState(if (target == k) 1f else 0f, tween(90), label = k).value }
    val regia = remember { Regia() }; val posa = remember { Posa() }
    var tick by remember { mutableIntStateOf(0) }
    val fid = Store.d.opt.fid
    // se nella frase c'era un bacio, lo manda quando finisce di parlare; a volte un occhiolino
    var detto by remember { mutableStateOf("") }
    val suona = Parla.suona.value
    LaunchedEffect(suona) { if (suona != null) detto = suona }
    LaunchedEffect(parla) {
        if (!parla && detto.isNotBlank()) { if (BACI.containsMatchIn(detto)) regia.bacio() else if (fid && Random.nextFloat() < .25f) regia.occhiolino(); detto = "" }
    }
    val aOra by rememberUpdatedState(a); val pOra by rememberUpdatedState(parla); val lOra by rememberUpdatedState(ascolta); val fOra by rememberUpdatedState(fid)
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) withFrameNanos { n -> if (last != 0L) regia.passo((n - last) / 1e9f, pOra, lOra, aOra, fOra, posa); last = n; tick++ }
    }
    val alone = if (parla) C.ac else if (ascolta) C.ok else C.viola
    val glow by animateFloatAsState(if (parla) .38f + minOf(1f, a) * .3f else if (ascolta) .42f else .16f, tween(160), label = "g")
    val verts = remember { FloatArray((MW + 1) * (MH + 1) * 2) }
    val pMesh = remember { Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG) }
    // la zona di ogni occhio (con la palpebra e le ciglia vere): si deforma per chiudere l'occhio
    val lidi = remember(bmp) { bmp["chiusa"]?.let { m -> CONTORNI.map { o -> android.graphics.Bitmap.createBitmap(m, o.px0, o.py0, o.px1 - o.px0, o.py1 - o.py0) } } }
    val lv = remember { FloatArray((LN + 1) * (LM + 1) * 2) }
    val bordo = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE } }
    val sweepM = remember { Matrix() }

    Box((if (pieno) modifier.fillMaxSize() else modifier.width(size * .86f).height(size)).semantics { contentDescription = "Volto di Soraya" }, contentAlignment = Alignment.Center) {
        if (pieno) bmp["chiusa"]?.let { fondoFoto ->
            // tutto lo schermo pieno: la stessa foto, grande e sfocata, dietro al viso
            Canvas(Modifier.fillMaxSize().blur(28.dp)) {
                val s2 = max(this.size.height, this.size.width) / W
                drawIntoCanvas { c -> val nc = c.nativeCanvas; nc.save(); nc.translate(this.size.width / 2 - CX * s2, (this.size.height - W * s2) / 2); nc.scale(s2, s2)
                    nc.drawBitmap(fondoFoto, 0f, 0f, pMesh); nc.restore() }
                drawRect(C.fondo.copy(alpha = .45f))
            }
        }
        Canvas(Modifier.fillMaxSize().then(if (pieno) Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen } else Modifier)) {
            tick
            val t = regia.t
            val pw = this.size.width * (if (pieno) 1f else .88f); val ph = this.size.height * (if (pieno) 1f else .9f)
            val left = (this.size.width - pw) / 2; val top = if (pieno) 0f else this.size.height * .02f
            val rad = if (pieno) 0f else pw * .46f
            // scala e posizione della foto: nella Live il viso è il più grande possibile (la foto riempie l'altezza)
            val sc = if (pieno) pw / 340f else ph * 1.07f / W
            val fx = left + pw / 2 - CX * sc; val fy = if (pieno) top + ph * .45f - CY * sc else top - ph * .035f
            if (!pieno) {
            // alone e base luminosa "proiettore"
            drawCircle(Brush.radialGradient(listOf(alone.copy(alpha = glow), Color.Transparent), Offset(center.x, top + ph * .45f), this.size.maxDimension * .62f),
                radius = this.size.maxDimension * .62f, center = Offset(center.x, top + ph * .45f))
            val baseY = top + ph + this.size.height * .035f
            drawOval(Brush.radialGradient(listOf(alone.copy(alpha = .55f * (.6f + glow)), Color.Transparent), Offset(center.x, baseY), pw * .55f),
                Offset(center.x - pw * .55f, baseY - pw * .09f), Size(pw * 1.1f, pw * .18f))
            // particelle che girano piano dietro
            for (i in 0 until 9) {
                val ang = t * (.12f + i * .017f) + i * 0.698f
                val ox = center.x + cos(ang) * pw * (.56f + .05f * sin(t * .5f + i)); val oy = top + ph * .5f + sin(ang) * ph * .5f
                drawCircle(listOf(C.ac, C.ac2, C.viola, C.neon)[i % 4].copy(alpha = .25f + .2f * sin(t * 1.7f + i)), radius = 1.2f + (i % 3) * .8f, center = Offset(ox, oy))
            }
            }
            // capsula con il viso
            val clip = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(left, top, left + pw, top + ph, CornerRadius(rad, rad))) }
            drawContext.canvas.save(); drawContext.canvas.clipPath(clip)
            drawRect(Brush.verticalGradient(listOf(Color(0xFF2A2140), Color(0xFF120E1C)), top, top + ph), Offset(left, top), Size(pw, ph))
            val base = bmp["chiusa"]
            if (base != null) {
                val s = sc; val ox = fx; val oy = fy
                var k = 0
                for (j in 0..MH) for (i in 0..MW) { deforma(W * i / MW, W * j / MH, posa, verts, k); k += 2 }
                drawIntoCanvas { c ->
                    val nc = c.nativeCanvas; nc.save(); nc.translate(ox, oy); nc.scale(s, s)
                    pMesh.alpha = 255; nc.drawBitmapMesh(base, MW, MH, verts, 0, null, 0, pMesh)
                    for ((n, w0) in pesi) {
                        val w = if (n == "o") max(w0, posa.bacio) else w0
                        if (w > .02f) bmp[n]?.let { pMesh.alpha = (255 * min(1f, w)).toInt(); nc.drawBitmapMesh(it, MW, MH, verts, 0, null, 0, pMesh) }
                    }
                    pMesh.alpha = 255
                    lidi?.let { l -> for (e in 0..1) palpebra(nc, CONTORNI[e], posa.chiusi[e], posa, l[e], lv, pMesh) }
                    nc.restore()
                }
            }
            if (pieno) {
                // i bordi della foto nitida sfumano nello sfondo sfocato
                val t0 = fy; val t1 = fy + W * sc
                drawRect(Brush.verticalGradient(0f to Color.Transparent, ((t0 + W * sc * .10f) / ph).coerceIn(0f, 1f) to Color.Black,
                    ((t1 - W * sc * .16f) / ph).coerceIn(0f, 1f) to Color.Black, (t1 / ph).coerceIn(0f, 1f) to Color.Transparent, startY = 0f, endY = ph),
                    Offset.Zero, Size(pw, ph), blendMode = BlendMode.DstIn)
                drawRect(Brush.horizontalGradient(0f to Color.Transparent, .06f to Color.Black, .94f to Color.Black, 1f to Color.Transparent), Offset.Zero, Size(pw, ph), blendMode = BlendMode.DstIn)
            }
            if (pieno) {   // sfumature scure in alto e in basso: si leggono stato e sottotitoli
                drawRect(Brush.verticalGradient(listOf(C.fondo.copy(alpha = .70f), Color.Transparent), 0f, ph * .2f), Offset.Zero, Size(pw, ph * .2f))
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, C.fondo.copy(alpha = .80f)), ph * .66f, ph), Offset(0f, ph * .66f), Size(pw, ph * .34f))
            } else {
            // ologramma: righe sottili che scorrono e un riflesso che passa ogni tanto
            val passo = 3.2f * density
            var y = top + ((t * 14f * density) % passo)
            while (y < top + ph) { drawLine(Color.White.copy(alpha = .035f), Offset(left, y), Offset(left + pw, y), 1f); y += passo }
            val sw = ((t % 7f) / 1.4f)
            if (sw < 1f) { val x = left - pw * .5f + sw * pw * 2f
                drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = .10f), Color.Transparent), Offset(x - pw * .25f, top), Offset(x + pw * .25f, top + ph)), Offset(left, top), Size(pw, ph)) }
            // in basso il viso sfuma come un ologramma
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, C.fondo.copy(alpha = .92f)), top + ph * .74f, top + ph), Offset(left, top + ph * .74f), Size(pw, ph * .26f))
            }
            drawContext.canvas.restore()
            // bordo olografico che ruota
            if (!pieno) drawIntoCanvas { c ->
                val sh = SweepGradient(center.x, top + ph / 2, intArrayOf(C.ac.toArgb(), C.ac2.toArgb(), C.viola.toArgb(), C.neon.toArgb(), C.ac.toArgb()), null)
                sweepM.setRotate(t * 40f, center.x, top + ph / 2); sh.setLocalMatrix(sweepM)
                bordo.shader = sh; bordo.strokeWidth = (if (parla || ascolta) 3f else 2f) * density
                bordo.alpha = (255 * (.65f + glow * .8f).coerceAtMost(1f)).toInt()
                c.nativeCanvas.drawRoundRect(left, top, left + pw, top + ph, rad, rad, bordo)
                if (parla || ascolta) { bordo.shader = null; bordo.color = alone.toArgb(); bordo.alpha = (90 * glow * 2).toInt().coerceAtMost(255); bordo.strokeWidth = 7f * density
                    bordo.maskFilter = BlurMaskFilter(6f * density, BlurMaskFilter.Blur.NORMAL); c.nativeCanvas.drawRoundRect(left, top, left + pw, top + ph, rad, rad, bordo); bordo.maskFilter = null }
            }
            // onda della voce sotto il viso
            if ((parla || ascolta) && !pieno) {
                val n = 23; val wv = pw * .62f; val x0 = center.x - wv / 2; val yb = top + ph - ph * .07f
                for (i in 0 until n) {
                    val h = (if (parla) (.2f + a) else .25f) * ph * .05f * (.4f + .6f * abs(sin(t * 7f + i * .7f))) * (1f - abs(i - n / 2f) / (n / 2f) * .7f)
                    drawLine(alone.copy(alpha = .85f), Offset(x0 + wv * i / (n - 1), yb - h), Offset(x0 + wv * i / (n - 1), yb + h), 2f * density, cap = StrokeCap.Round)
                }
            }
            // cuore del bacio che sale e svanisce
            if (regia.cuore >= 0f) {
                val k = regia.cuore / 2.2f
                val m = FloatArray(2); deforma(BX, BY, posa, m, 0)
                val s = sc; val hx = fx + m[0] * s + k * pw * .32f + sin(k * 9f) * pw * .04f
                val hy = fy + m[1] * s - k * ph * (if (pieno) .3f else .55f)
                val hs = pw * (.035f + .03f * liscio(0f, .25f, k)); val al = 1f - liscio(.6f, 1f, k)
                drawPath(cuore(hx, hy, hs), Brush.linearGradient(listOf(C.ac, C.ac2), Offset(hx - hs, hy - hs), Offset(hx + hs, hy + hs)), alpha = al)
                drawPath(cuore(hx, hy, hs), Color.White.copy(alpha = .35f * al), style = Stroke(1.2f * density))
            }
        }
    }
}

private fun cuore(x: Float, y: Float, s: Float) = Path().apply {
    moveTo(x, y + s * .9f)
    cubicTo(x - s * 1.4f, y, x - s * .9f, y - s * 1.1f, x, y - s * .35f)
    cubicTo(x + s * .9f, y - s * 1.1f, x + s * 1.4f, y, x, y + s * .9f); close()
}

/* contorno vero di ogni occhio nella foto (misurato ingrandito): palpebra di sopra e di sotto, da sinistra a destra, angoli compresi */
private class Occhio(val su: FloatArray, val giu: FloatArray) {
    val x0 = su[0]; val x1 = su[su.size - 2]
    val px0 = (x0 - 10f).toInt(); val px1 = (x1 + 10f).toInt()
    val py0 = ((0 until su.size / 2).minOf { su[2 * it + 1] } - 26f).toInt(); val py1 = ((0 until giu.size / 2).maxOf { giu[2 * it + 1] } + 8f).toInt()
    fun y(l: FloatArray, x: Float): Float {
        for (i in 0 until l.size / 2 - 1) { val ax = l[2 * i]; val bx = l[2 * i + 2]
            if (x <= bx) { val t = ((x - ax) / (bx - ax)).coerceIn(0f, 1f); return l[2 * i + 1] + (l[2 * i + 3] - l[2 * i + 1]) * t } }
        return l[l.size - 1]
    }
}
private val CONTORNI = arrayOf(
    Occhio(floatArrayOf(205f, 197f, 213f, 188f, 222f, 182f, 232f, 178f, 243f, 177f, 253f, 179f, 262f, 184f, 268f, 192f, 272f, 206f),
        floatArrayOf(205f, 197f, 215f, 203f, 228f, 207f, 240f, 208f, 252f, 208f, 262f, 207f, 272f, 206f)),
    Occhio(floatArrayOf(345f, 211f, 352f, 200f, 360f, 192f, 370f, 187f, 381f, 185f, 392f, 186f, 402f, 190f, 409f, 196f, 412f, 203f),
        floatArrayOf(345f, 211f, 355f, 214f, 368f, 216f, 381f, 216f, 394f, 213f, 404f, 208f, 412f, 203f)),
)
private const val LN = 28; private const val LM = 22

/* dove va il punto (x, y) quando l'occhio è chiuso per c (0 aperto, 1 chiuso): la palpebra vera (con le sue ciglia) scende
   lungo la curva dell'occhio fino alla palpebra di sotto; agli angoli e fuori dall'occhio non si muove niente */
private fun chiudi(o: Occhio, x: Float, y: Float, c: Float): Float {
    if (c <= 0f || x <= o.x0 || x >= o.x1) return y
    val yu = o.y(o.su, x); val yl = o.y(o.giu, x) - .5f
    if (yl <= yu) return y
    val bordo = yu + (yl - yu) * c
    return when {
        y <= yu -> o.py0 + (y - o.py0) * (bordo - o.py0) / (yu - o.py0)   // la pelle della palpebra si allunga
        y <= yl -> max(y, bordo + (y - yu) * .15f * (1f - c))            // l'occhio resta sotto la palpebra
        else -> y
    }
}

private fun palpebra(nc: android.graphics.Canvas, o: Occhio, c: Float, p: Posa, lid: android.graphics.Bitmap, v: FloatArray, pm: Paint) {
    if (c < .01f) return
    var k = 0
    for (j in 0..LM) for (i in 0..LN) {
        val x = o.px0 + (o.px1 - o.px0).toFloat() * i / LN; val y = o.py0 + (o.py1 - o.py0).toFloat() * j / LM
        deforma(x, chiudi(o, x, y, c.coerceAtMost(1f)), p, v, k); k += 2
    }
    pm.alpha = 255; nc.drawBitmapMesh(lid, LN, LM, v, 0, null, 0, pm)
}
