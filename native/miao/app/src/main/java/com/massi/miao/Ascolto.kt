package com.massi.miao

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.*

/* Ascolta il miagolio con il microfono e lo analizza nel telefono (niente internet):
   tono che sale o scende, durata, fusa, soffio — come negli studi di Schötz, Tavernier, Nicastro. */
data class Fr(val t: Double, val rms: Double, val p: Double, val lo: Double, val hi: Double, val flat: Double)
data class Misure(val dur: Double, val pitch: Int, val pend: Double, val voce: Double, val bassi: Double, val acuti: Double, val rumore: Double, val volume: Double, val pezzi: Int)
data class Esito(val k: String, val c: Double, val m: Misure)

class Sig(val e: String, val t: String, val f: List<String>, val s: String)

val SIG = linkedMapOf(
    "fame" to Sig("🍽️", "Ho fame / voglio qualcosa", listOf("Umano, la ciotola è vuota. Lo vedi anche tu.", "Pappa. Adesso. Grazie.", "Ti ho chiamato per un motivo importante: il cibo."), "Miagolio lungo, forte e con il tono che sale alla fine: è il classico \"per favore\" rivolto a te."),
    "attenzione" to Sig("👋", "Cerco attenzione", listOf("Ehi, guardami! Sono qui.", "Vieni a giocare con me?", "Coccole, per favore."), "Miagolio medio con il tono che sale: una richiesta gentile, di solito di attenzioni o di aprire una porta."),
    "saluto" to Sig("😺", "Ciao, che bello vederti", listOf("Oh, sei tornato!", "Ciao ciao!", "Brrrp! Eccomi."), "Suono corto e acuto, tipo trillo: è il saluto amichevole che i gatti usano con chi conoscono."),
    "lamento" to Sig("😾", "Qualcosa non mi piace", listOf("Non mi va, lasciami stare.", "Uffa, non sono contento.", "Così no, eh."), "Tono che scende e voce più bassa: di solito vuol dire fastidio, disagio o \"non sono d'accordo\"."),
    "stress" to Sig("⚠️", "Sono agitato o mi fa male qualcosa", listOf("Non sto bene, aiutami.", "Ho paura, qualcosa non va.", "Sono molto agitato."), "Miagolio lungo, forte e basso, ripetuto: può essere stress, paura o dolore. Se continua, meglio sentire il veterinario."),
    "fusa" to Sig("😻", "Sono tranquillo e contento", listOf("Sto benissimo qui.", "Continua così, mi piace.", "Pace e relax."), "Vibrazione bassa e continua: le fusa. Di solito è contentezza (a volte i gatti fanno le fusa anche per calmarsi)."),
    "soffio" to Sig("🙀", "Stai lontano, ho paura", listOf("Non ti avvicinare!", "Sono spaventato, dammi spazio.", "Fermo lì!"), "Soffio o ringhio senza tono: è difesa. Non toccarlo, lascialo calmare da solo."),
    "caccia" to Sig("🐦", "Ho visto una preda", listOf("Uccellino... ti prendo!", "Ek-ek-ek! Guarda là fuori!", "Che voglia di cacciare."), "Versi corti e veloci ripetuti (il \"chattering\"): eccitazione davanti a uccelli o insetti."),
)

object Ascolto {
    const val SR = 22050
    private const val N = 2048
    private const val MAX_S = 6.0
    var onda by mutableStateOf(FloatArray(0))   // forma d'onda per il disegno
    var livello by mutableStateOf(0f)
    var attivo by mutableStateOf(false)
    @Volatile var ferma = false

    @SuppressLint("MissingPermission")
    suspend fun registra(): List<Fr>? = withContext(Dispatchers.Default) {
        val min = AudioRecord.getMinBufferSize(SR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = try {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, SR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, N * 4))
        } catch (_: Exception) { return@withContext null }
        if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); return@withContext null }
        val frames = ArrayList<Fr>()
        val buf = ShortArray(N); val f = DoubleArray(N)
        ferma = false; attivo = true
        try {
            rec.startRecording()
            var letti = 0L
            while (coroutineContext.isActive && !ferma && letti < SR * MAX_S) {
                var pos = 0
                while (pos < N) { val r = rec.read(buf, pos, N - pos); if (r <= 0) break; pos += r }
                if (pos < N) break
                letti += N
                for (i in 0 until N) f[i] = buf[i] / 32768.0
                frames.add(analizzaFrame(f, letti.toDouble() / SR))
                onda = FloatArray(128) { (f[it * (N / 128)]).toFloat() }
                livello = frames.last().rms.toFloat()
            }
        } catch (_: Exception) {} finally {
            try { rec.stop() } catch (_: Exception) {}
            rec.release(); attivo = false; livello = 0f
        }
        frames
    }

    private val win = DoubleArray(N) { 0.5 - 0.5 * cos(2 * PI * it / (N - 1)) }

    fun analizzaFrame(b: DoubleArray, t: Double): Fr {
        var s = 0.0; for (v in b) s += v * v
        val rms = sqrt(s / b.size)
        // spettro
        val re = DoubleArray(N) { b[it] * win[it] }; val im = DoubleArray(N)
        fft(re, im)
        val bin = SR.toDouble() / N
        var lo = 0.0; var tot = 0.0; var hi = 0.0; var lg = 0.0; var ar = 0.0; var cnt = 0
        for (i in 1 until N / 2) {
            val p = re[i] * re[i] + im[i] * im[i]; val fq = i * bin
            tot += p; if (fq < 250) lo += p; if (fq > 3000) hi += p
            if (fq > 200 && fq < 8000) { lg += ln(p + 1e-12); ar += p; cnt++ }
        }
        val flat = if (cnt > 0) exp(lg / cnt) / (ar / cnt + 1e-12) else 0.0
        return Fr(t, rms, pitch(b, rms), if (tot > 0) lo / tot else 0.0, if (tot > 0) hi / tot else 0.0, flat)
    }

    /* tono con l'autocorrelazione normalizzata, tra 180 e 1500 Hz */
    private fun pitch(b: DoubleArray, rms: Double): Double {
        if (rms < 0.01) return 0.0
        val minL = SR / 1500; val maxL = SR / 180
        var best = 0.0; var bl = 0
        for (l in minL..maxL) {
            var c = 0.0; var n1 = 0.0; var n2 = 0.0; var i = 0
            while (i + l < b.size) { c += b[i] * b[i + l]; n1 += b[i] * b[i]; n2 += b[i + l] * b[i + l]; i += 2 }
            val v = c / sqrt(n1 * n2 + 1e-9)
            if (v > best) { best = v; bl = l }
        }
        return if (best > 0.6 && bl > minL + 1 && bl < maxL - 1) SR.toDouble() / bl else 0.0
    }

    private fun fft(re: DoubleArray, im: DoubleArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) { var t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t }
        }
        var len = 2
        while (len <= n) {
            val a = -2 * PI / len; val wr = cos(a); val wi = sin(a)
            var i = 0
            while (i < n) {
                var cr = 1.0; var ci = 0.0
                for (k in 0 until len / 2) {
                    val ur = re[i + k]; val ui = im[i + k]
                    val vr = re[i + k + len / 2] * cr - im[i + k + len / 2] * ci
                    val vi = re[i + k + len / 2] * ci + im[i + k + len / 2] * cr
                    re[i + k] = ur + vr; im[i + k] = ui + vi
                    re[i + k + len / 2] = ur - vr; im[i + k + len / 2] = ui - vi
                    val nr = cr * wr - ci * wi; ci = cr * wi + ci * wr; cr = nr
                }
                i += len
            }
            len = len shl 1
        }
    }

    /* stessa logica della versione web */
    fun capisci(frames: List<Fr>): Esito? {
        if (frames.isEmpty()) return null
        val thr = max(0.015, (frames.maxOf { it.rms }) * 0.25)
        val on = frames.filter { it.rms > thr }
        if (on.size < 3) return null
        val dur = on.last().t - on.first().t + N.toDouble() / SR
        val voc = on.filter { it.p > 0 }; val ps = voc.map { it.p }
        val vr = voc.size.toDouble() / on.size
        val lo = on.sumOf { it.lo } / on.size; val hi = on.sumOf { it.hi } / on.size; val flat = on.sumOf { it.flat } / on.size
        val loud = on.sumOf { it.rms } / on.size
        var seg = 0; var prev = false
        for (f in frames) { val o = f.rms > thr; if (o && !prev) seg++; prev = o }
        var media = 0.0; var pend = 0.0
        if (ps.size >= 3) {
            media = ps.average(); val q = max(1, ps.size / 3)
            val a = ps.take(q).average(); val b = ps.takeLast(q).average(); pend = (b - a) / a
        }
        val m = Misure((dur * 100).roundToInt() / 100.0, media.roundToInt(), (pend * 100).roundToInt() / 100.0, (vr * 100).roundToInt() / 100.0,
            (lo * 100).roundToInt() / 100.0, (hi * 100).roundToInt() / 100.0, (flat * 100).roundToInt() / 100.0, (loud * 1000).roundToInt() / 1000.0, seg)
        val (k, c) = when {
            lo > 0.6 || (vr < 0.25 && lo > 0.4) -> "fusa" to (if (lo > 0.8) 0.8 else 0.65)
            vr < 0.25 && (flat > 0.3 || hi > 0.3) -> "soffio" to 0.75
            seg >= 4 && dur < 3.5 && vr > 0.3 -> "caccia" to 0.55
            dur < 0.6 && media > 500 -> "saluto" to 0.65
            pend > 0.08 -> (if (dur > 1.2 || loud > 0.15) "fame" else "attenzione") to (0.6 + min(0.25, pend))
            pend < -0.08 -> (if (dur > 1.5 && media < 500) "stress" else "lamento") to (0.55 + min(0.25, -pend))
            dur > 1.5 && media > 0 && media < 450 -> "stress" to 0.5
            else -> (if (dur > 1) "fame" else "attenzione") to 0.45
        }
        return Esito(k, c, m)
    }
}
