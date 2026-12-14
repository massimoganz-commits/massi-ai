package com.massi.scatto

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.io.File
import java.io.FileOutputStream
import kotlin.math.*

/* ---------- lettura immagini ---------- */
object Img {
    fun dimensioni(c: Context, u: Uri): Pair<Int, Int> {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        c.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, o) }
        val rot = rotazione(c, u)
        return if (rot == 90 || rot == 270) o.outHeight to o.outWidth else o.outWidth to o.outHeight
    }

    fun rotazione(c: Context, u: Uri): Int = try { c.contentResolver.openInputStream(u)?.use { ExifInterface(it).rotationDegrees } ?: 0 } catch (_: Exception) { 0 }

    /* bitmap col lato lungo al massimo "max", già raddrizzata */
    fun carica(c: Context, u: Uri, max: Int): Bitmap? = try {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        c.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, o) }
        var s = 1; while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= max) s *= 2
        val b = c.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s; inPreferredConfig = Bitmap.Config.ARGB_8888 }) }
        if (b == null) null else {
            val rot = rotazione(c, u)
            val sc = minOf(1f, max.toFloat() / maxOf(b.width, b.height))
            if (rot == 0 && sc >= 1f) b else Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postScale(sc, sc); postRotate(rot.toFloat()) }, true)
        }
    } catch (e: Throwable) { android.util.Log.w("Scatto", "carica $u: $e"); null }

    fun jpeg(b: Bitmap, f: File, q: Int = 85) { FileOutputStream(f).use { b.compress(Bitmap.CompressFormat.JPEG, q, it) } }

    fun base64(b: Bitmap): String {
        val o = java.io.ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.JPEG, 85, o)
        return android.util.Base64.encodeToString(o.toByteArray(), android.util.Base64.NO_WRAP)
    }
}

/* ---------- giudizio tecnico (come la versione web) ---------- */
data class Misure(val mean: Double, val std: Double, val hi: Double, val lo: Double, val sharpN: Double)

object Tecnica {
    fun misure(b: Bitmap): Misure {
        val w = b.width; val h = b.height; val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        val g = FloatArray(w * h); var sum = 0.0; var hi = 0; var lo = 0
        for (j in px.indices) { val p = px[j]; val y = .299f * (p shr 16 and 255) + .587f * (p shr 8 and 255) + .114f * (p and 255); g[j] = y; sum += y; if (y >= 250) hi++; if (y <= 6) lo++ }
        val n = w * h; val mean = sum / n
        var v = 0.0; for (y in g) v += (y - mean) * (y - mean); val std = sqrt(v / n)
        val T = 3; val tv = DoubleArray(9); val tm = DoubleArray(9); val tc = IntArray(9)
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val k = y * w + x; val L = 4 * g[k] - g[k - 1] - g[k + 1] - g[k - w] - g[k + w]
            val t = minOf(T - 1, y * T / h) * T + minOf(T - 1, x * T / w); tv[t] += (L * L).toDouble(); tm[t] += L.toDouble(); tc[t]++
        }
        val lap = (0 until 9).map { if (tc[it] == 0) 0.0 else tv[it] / tc[it] - (tm[it] / tc[it]).pow(2) }
        val sharp = lap.max()
        return Misure(mean, std, hi.toDouble() / n, lo.toDouble() / n, sharp / maxOf(std, 15.0).pow(2) * 100)
    }

    fun dhash(b: Bitmap): String {
        val s = Bitmap.createScaledBitmap(b, 9, 8, true); val sb = StringBuilder()
        for (y in 0 until 8) for (x in 0 until 8) {
            val a = s.getPixel(x, y); val c = s.getPixel(x + 1, y)
            sb.append(if ((a shr 16 and 255) + (a shr 8 and 255) + (a and 255) > (c shr 16 and 255) + (c shr 8 and 255) + (c and 255)) '1' else '0')
        }
        return sb.toString()
    }

    data class Volti(val n: Int, val chiusi: Int, val box: FloatArray?)

    private val det by lazy {
        FaceDetection.getClient(FaceDetectorOptions.Builder().setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL).setMinFaceSize(0.08f).build())
    }

    /* volti e occhi chiusi con ML Kit (sul telefono, senza internet) */
    fun volti(b: Bitmap): Volti = try {
        val l = Tasks.await(det.process(InputImage.fromBitmap(b, 0)), 6, java.util.concurrent.TimeUnit.SECONDS)
        val chiusi = l.count { f -> val a = f.leftEyeOpenProbability; val c = f.rightEyeOpenProbability; a != null && c != null && a < 0.25f && c < 0.25f }
        val big = l.maxByOrNull { it.boundingBox.width() * it.boundingBox.height() }
        Volti(l.size, chiusi, big?.boundingBox?.let { r -> floatArrayOf(r.left.toFloat() / b.width, r.top.toFloat() / b.height, r.width().toFloat() / b.width, r.height().toFloat() / b.height) })
    } catch (e: Exception) { android.util.Log.w("Scatto", "volti: $e"); Volti(0, 0, null) }

    fun giudica(m: Misure, v: Volti, w: Int, h: Int): Triple<Int, String, List<String>> {
        val S = Store.d.severita.toDouble(); var s = 100.0; val R = ArrayList<String>()
        val sh = m.sharpN
        if (sh < .4) { s -= 55 * S; R.add("🌫️ Sfocata") } else if (sh < .9) { s -= 35 * S; R.add("🌫️ Poco nitida") } else if (sh < 1.4) s -= 6 * S else R.add("🔍 Nitida")
        if (m.mean < 45) { s -= 30 * S; R.add("🌑 Troppo scura") } else if (m.mean < 58) { s -= 12 * S; R.add("🌑 Un po' scura") }
        if (m.mean > 215) { s -= 30 * S; R.add("☀️ Troppo chiara") } else if (m.hi > .12) { s -= 18 * S; R.add("☀️ Luci bruciate") } else if (m.hi > .05) { s -= 7 * S; R.add("☀️ Qualche zona bruciata") }
        if (m.lo > .25) { s -= 12 * S; R.add("⬛ Ombre chiuse") }
        if (m.std < 28) { s -= 14 * S; R.add("🩶 Piatta, poco contrasto") }
        if (v.n > 0) { if (v.chiusi > 0) { s -= 45 * S; R.add(if (v.n > 1) "😑 Occhi chiusi (${v.chiusi} su ${v.n})" else "😑 Occhi chiusi") } else R.add(if (v.n > 1) "🙂 ${v.n} volti, occhi aperti" else "🙂 Occhi aperti") }
        if (w.toLong() * h < 1_000_000) { s -= 10; R.add("📏 Bassa risoluzione") }
        var cap = 100.0
        if (sh < .4) cap = minOf(cap, 35.0) else if (sh < .9) cap = minOf(cap, 62.0)
        if (m.mean < 45 || m.mean > 215) cap = minOf(cap, 38.0)
        if (v.chiusi > 0) cap = minOf(cap, 42.0)
        val sc = minOf(s, cap).roundToInt().coerceIn(0, 100)
        return Triple(sc, if (sc >= 80) "buona" else if (sc >= 50) "rivedere" else "scartare", R)
    }
}

/* ---------- colore stile DaVinci: LUT + saturazione + vignetta + nitidezza ---------- */
val LOOKS: List<Triple<String, String, Grade>> = listOf(
    Triple("none", "Nessuno", Grade()),
    Triple("cinema", "Cinema", Grade(con = 18f, sat = -8f, temp = 4f, lift = Ruota(-.3f, .25f, -6f), gain = Ruota(.22f, -.2f, 4f), vig = 25f)),
    Triple("teal", "Teal & Orange", Grade(con = 22f, vib = 18f, lift = Ruota(-.45f, .35f, 0f), gam = Ruota(.12f, -.1f, 0f), gain = Ruota(.35f, -.3f, 0f))),
    Triple("bn", "Bianco e nero", Grade(sat = -100f, con = 30f, bl = -12f, vig = 20f)),
    Triple("pellicola", "Pellicola", Grade(con = -10f, bl = 22f, sat = -12f, temp = 12f, lift = Ruota(.15f, -.1f, 8f), gain = Ruota(.1f, -.05f, -6f))),
    Triple("caldo", "Tramonto", Grade(temp = 40f, tint = 8f, vib = 20f, hi = -15f, gain = Ruota(.3f, -.35f, 0f))),
    Triple("freddo", "Freddo", Grade(temp = -35f, con = 12f, sat = -10f, lift = Ruota(-.3f, .3f, 0f))),
    Triple("vivace", "Vivace", Grade(con = 15f, vib = 45f, sat = 10f, sharp = 30f, sh = 15f)),
    Triple("matte", "Matte", Grade(con = -18f, bl = 35f, sat = -15f, hi = -10f)),
    Triple("noir", "Noir", Grade(sat = -100f, con = 55f, bl = -25f, wh = 15f, vig = 55f)),
    Triple("ritratto", "Ritratto", Grade(ev = .1f, con = 8f, temp = 10f, vib = 12f, sh = 12f, hi = -12f, sharp = 15f, vig = 12f)),
    Triple("paesaggio", "Paesaggio", Grade(con = 20f, vib = 35f, hi = -20f, sh = 18f, sharp = 25f, temp = -4f)),
)

object Colore {
    private fun cl(v: Float) = if (v < 0f) 0f else if (v > 1f) 1f else v

    private fun hueVec(x: Float, y: Float): FloatArray {
        val r = hypot(x, y); if (r < 1e-4f) return floatArrayOf(0f, 0f, 0f)
        val h = ((atan2(x, -y) * 180f / PI.toFloat()) + 360f) % 360f
        fun f(n: Int): Float { val k = (n + h / 60f) % 6f; return 1f - maxOf(0f, minOf(k, 4f - k, 1f)) }
        val c = floatArrayOf(f(5), f(3), f(1)); val m = (c[0] + c[1] + c[2]) / 3f
        return FloatArray(3) { (c[it] - m) * r }
    }

    private fun lut(g: Grade): Array<IntArray> {
        val L = Array(3) { IntArray(256) }
        val lo = hueVec(g.lift.x, g.lift.y); val ga = hueVec(g.gam.x, g.gam.y); val gn = hueVec(g.gain.x, g.gain.y)
        val wb = floatArrayOf(1 + g.temp * .0022f + g.tint * .0008f, 1 - g.tint * .0018f, 1 - g.temp * .0022f + g.tint * .0008f)
        val ex = 2f.pow(g.ev); val k = 1 + g.con / 100f * (if (g.con > 0) .9f else .6f)
        for (c in 0..2) {
            val lift = g.lift.l * .0018f + lo[c] * .12f; val gain = 1 + g.gain.l * .005f + gn[c] * .35f; val gam = maxOf(.2f, 1 + g.gam.l * .006f + ga[c] * .45f)
            for (i in 0..255) {
                var v = i / 255f; v *= ex * wb[c]; v = gain * (v + lift * (1 - v)); v = cl(v).pow(1 / gam)
                v += g.sh * .006f * v * (1 - v) * (1 - v); v += g.hi * .006f * v * v * (1 - v); v += g.bl * .0016f * (1 - v).pow(4); v += g.wh * .0016f * v.pow(4)
                v = cl(v); v = .5f + (v - .5f) * k; if (g.con > 0) { val s = v * v * (3 - 2 * v); v += (s - v) * g.con / 250f }
                L[c][i] = (cl(v) * 255f).roundToInt()
            }
        }
        return L
    }

    fun applica(src: Bitmap, g: Grade): Bitmap {
        val w = src.width; val h = src.height; val d = IntArray(w * h); src.getPixels(d, 0, w, 0, 0, w, h)
        val L = lut(g); val S = 1 + g.sat / 100f; val V = g.vib / 100f; val vs = g.vig / 100f * .85f
        val cx = w / 2f; val cy = h / 2f; val R = hypot(cx, cy)
        for (y in 0 until h) for (x in 0 until w) {
            val j = y * w + x; val p = d[j]
            var r = L[0][p shr 16 and 255].toFloat(); var gg = L[1][p shr 8 and 255].toFloat(); var b = L[2][p and 255].toFloat()
            if (S != 1f || V != 0f) {
                val yy = .299f * r + .587f * gg + .114f * b; var s = S
                if (V != 0f) { val mx = maxOf(r, gg, b); val mn = minOf(r, gg, b); val ch = if (mx > 0) (mx - mn) / mx else 0f; s *= 1 + V * (1 - ch) * (if (V > 0) 1f else .6f) }
                r = yy + (r - yy) * s; gg = yy + (gg - yy) * s; b = yy + (b - yy) * s
            }
            if (vs > 0) { val rr = hypot(x - cx, y - cy) / R; val m = maxOf(0f, (rr - .35f) / .65f).pow(2); val f = 1 - m * vs; r *= f; gg *= f; b *= f }
            d[j] = (0xFF shl 24) or (r.roundToInt().coerceIn(0, 255) shl 16) or (gg.roundToInt().coerceIn(0, 255) shl 8) or b.roundToInt().coerceIn(0, 255)
        }
        if (g.sharp > 0) {
            val a = g.sharp / 100f * .9f; val o = d.copyOf()
            for (y in 1 until h - 1) for (x in 1 until w - 1) {
                val j = y * w + x; var out = 0xFF shl 24
                for (sh in intArrayOf(16, 8, 0)) {
                    val c = d[j] shr sh and 255; val n = 4 * c - (d[j - 1] shr sh and 255) - (d[j + 1] shr sh and 255) - (d[j - w] shr sh and 255) - (d[j + w] shr sh and 255)
                    out = out or ((c + a * n).roundToInt().coerceIn(0, 255) shl sh)
                }
                o[j] = out
            }
            return Bitmap.createBitmap(o, w, h, Bitmap.Config.ARGB_8888)
        }
        return Bitmap.createBitmap(d, w, h, Bitmap.Config.ARGB_8888)
    }

    /* correzione automatica dalle misure */
    fun auto(m: Misure): Grade {
        val g = Grade()
        g.ev = ((118 - m.mean) / 110).toFloat().coerceIn(-1f, 1f)
        if (m.std < 45) g.con = ((45 - m.std) * 1.1).toFloat().coerceAtMost(30f)
        if (m.hi > .04) g.hi = -(m.hi * 250).toFloat().coerceAtMost(40f)
        if (m.lo > .08) g.sh = (m.lo * 120).toFloat().coerceAtMost(35f)
        g.vib = 15f; g.sharp = if (m.sharpN < 1.4) 25f else 10f
        g.look = "auto"
        return g
    }

    fun istogramma(b: Bitmap): Array<IntArray> {
        val s = if (b.width * b.height > 90000) Bitmap.createScaledBitmap(b, 300, (300f * b.height / b.width).roundToInt().coerceAtLeast(1), false) else b
        val H = Array(3) { IntArray(64) }; val px = IntArray(s.width * s.height); s.getPixels(px, 0, s.width, 0, 0, s.width, s.height)
        for (p in px) { H[0][(p shr 16 and 255) shr 2]++; H[1][(p shr 8 and 255) shr 2]++; H[2][(p and 255) shr 2]++ }
        return H
    }
}

/* ---------- ritagli per i social, centrati sul volto o sul soggetto ---------- */
object Ritagli {
    val FORMATI = listOf("1:1" to (1f to 1f), "4:5" to (4f to 5f), "9:16" to (9f to 16f), "16:9" to (16f to 9f), "3:2" to (3f to 2f))

    fun taglia(b: Bitmap, rw: Float, rh: Float, volto: FloatArray?): Bitmap {
        val W = b.width.toFloat(); val H = b.height.toFloat()
        var cw = W; var ch = W * rh / rw
        if (ch > H) { ch = H; cw = H * rw / rh }
        val cx = if (volto != null) (volto[0] + volto[2] / 2) * W else W / 2
        val cy = if (volto != null) (volto[1] + volto[3] / 2) * H + ch * .1f else H / 2
        val x = (cx - cw / 2).coerceIn(0f, W - cw); val y = (cy - ch / 2).coerceIn(0f, H - ch)
        val xi = x.roundToInt().coerceIn(0, b.width - 1); val yi = y.roundToInt().coerceIn(0, b.height - 1)
        return Bitmap.createBitmap(b, xi, yi, cw.roundToInt().coerceIn(1, b.width - xi), ch.roundToInt().coerceIn(1, b.height - yi))
    }
}
