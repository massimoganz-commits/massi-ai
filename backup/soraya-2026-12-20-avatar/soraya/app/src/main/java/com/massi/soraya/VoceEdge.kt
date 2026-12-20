package com.massi.soraya

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/* Voci neurali italiane di Microsoft (le stesse di Edge "Leggi ad alta voce"): gratis, senza chiave, sempre in italiano.
   Si usano quando la voce Gemini non c'è (quota finita), prima della voce del telefono. */
object VoceEdge {
    val VOCI = linkedMapOf("it-IT-IsabellaNeural" to "Isabella", "it-IT-ElsaNeural" to "Elsa", "it-IT-DiegoNeural" to "Diego",
        "it-IT-GiuseppeMultilingualNeural" to "Giuseppe")
    private const val TOKEN = "6A5AA1D4EAFF4E9FB37E23D68491D6F4"
    private const val VER = "143.0.3650.75"
    private val http by lazy { OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build() }
    var ultimoErrore = ""

    /* scrive l'audio (WAV) in f; ritorna f o null. velocita/tono: es. "-5%", "+0Hz" */
    suspend fun parla(testo: String, f: File, voce: String = "it-IT-IsabellaNeural", velocita: String = "+0%", tono: String = "+0Hz"): File? {
        val t = testo.replace("&", " e ").replace("<", " ").replace(">", " ").trim().take(3000)
        if (t.isBlank()) return null
        ultimoErrore = ""
        /* 20/12: il formato "riff" non arriva mai (si aspettavano 25 s a vuoto): solo mp3, poi convertito in WAV per labiale e vocali */
        val t0 = System.currentTimeMillis()
        val b = withTimeoutOrNull(if (voce.contains("Multilingual")) 30000L else 15000L) { scarica(t, voce, velocita, tono, "audio-24khz-48kbitrate-mono-mp3") }
        val t1 = System.currentTimeMillis()
        if (b == null || b.size < 2000) { if (b != null) ultimoErrore = "audio troppo corto (${b.size} byte)" else if (ultimoErrore.isBlank()) ultimoErrore = "nessuna risposta in 15 s"; return null }
        val mp3 = File(f.path + ".mp3"); mp3.writeBytes(b)
        ultimoErrore = ""
        val ok = try { mp3inWav(mp3, f) } catch (e: Exception) { android.util.Log.w("Soraya", "mp3->wav: $e"); false }
        if (!ok) mp3.copyTo(f, true)
        mp3.delete()
        android.util.Log.w("Soraya", "Microsoft $voce: ${t.length} caratteri, scaricato in ${t1 - t0} ms (${b.size} byte), convertito in ${System.currentTimeMillis() - t1} ms")
        return f
    }

    /* decodifica l'mp3 in PCM 16 bit mono e scrive un WAV vero */
    private fun mp3inWav(src: File, out: File): Boolean {
        val ex = android.media.MediaExtractor(); ex.setDataSource(src.path)
        val fmt = ex.getTrackFormat(0); ex.selectTrack(0)
        val mime = fmt.getString(android.media.MediaFormat.KEY_MIME) ?: return false
        var rate = fmt.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE); var ch = fmt.getInteger(android.media.MediaFormat.KEY_CHANNEL_COUNT)
        val dec = android.media.MediaCodec.createDecoderByType(mime); dec.configure(fmt, null, null, 0); dec.start()
        val pcm = ByteArrayOutputStream(); val info = android.media.MediaCodec.BufferInfo(); var finIn = false; var finOut = false
        val t0 = System.currentTimeMillis()
        while (!finOut && System.currentTimeMillis() - t0 < 10000) {
            if (!finIn) { val i = dec.dequeueInputBuffer(5000); if (i >= 0) { val buf = dec.getInputBuffer(i)!!; val n = ex.readSampleData(buf, 0)
                if (n < 0) { dec.queueInputBuffer(i, 0, 0, 0, android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM); finIn = true } else { dec.queueInputBuffer(i, 0, n, ex.sampleTime, 0); ex.advance() } } }
            val o = dec.dequeueOutputBuffer(info, 5000)
            if (o == android.media.MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { val nf = dec.outputFormat; rate = nf.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE); ch = nf.getInteger(android.media.MediaFormat.KEY_CHANNEL_COUNT) }
            else if (o >= 0) { val buf = dec.getOutputBuffer(o)!!; val a = ByteArray(info.size); buf.get(a); pcm.write(a); dec.releaseOutputBuffer(o, false)
                if (info.flags and android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) finOut = true }
        }
        dec.stop(); dec.release(); ex.release()
        var d = pcm.toByteArray(); if (d.size < 2000) return false
        if (ch == 2) { val m = ByteArray(d.size / 2); var j = 0; var i = 0; while (i + 3 < d.size) { m[j] = d[i]; m[j + 1] = d[i + 1]; j += 2; i += 4 }; d = m }
        val h = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()); h.putInt(36 + d.size); h.put("WAVE".toByteArray()); h.put("fmt ".toByteArray()); h.putInt(16); h.putShort(1); h.putShort(1)
        h.putInt(rate); h.putInt(rate * 2); h.putShort(2); h.putShort(16); h.put("data".toByteArray()); h.putInt(d.size)
        out.outputStream().use { it.write(h.array()); it.write(d) }
        return true
    }

    private suspend fun scarica(t: String, voce: String, vel: String, tono: String, formato: String): ByteArray? = suspendCancellableCoroutine { k ->
        val audio = ByteArrayOutputStream()
        val maj = VER.substringBefore(".")
        val url = "wss://speech.platform.bing.com/consumer/speech/synthesize/readaloud/edge/v1?TrustedClientToken=$TOKEN" +
            "&ConnectionId=${id()}&Sec-MS-GEC=${gec(System.currentTimeMillis() / 1000.0)}&Sec-MS-GEC-Version=2-$VER"
        val req = Request.Builder().url(url)
            .header("Pragma", "no-cache").header("Cache-Control", "no-cache")
            .header("Origin", "chrome-extension://jdiccldimpdaibmpdkjnbmckianbfold")
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$maj.0.0.0 Safari/537.36 Edg/$maj.0.0.0")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Cookie", "muid=${id().uppercase()};")
            .build()
        var fatto = false
        fun fine(r: ByteArray?) { if (!fatto) { fatto = true; if (k.isActive) k.resume(r) } }
        val ws = http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(w: WebSocket, response: Response) {
                w.send("X-Timestamp:${data()}\r\nContent-Type:application/json; charset=utf-8\r\nPath:speech.config\r\n\r\n" +
                    "{\"context\":{\"synthesis\":{\"audio\":{\"metadataoptions\":{\"sentenceBoundaryEnabled\":\"true\",\"wordBoundaryEnabled\":\"false\"}," +
                    "\"outputFormat\":\"$formato\"}}}}\r\n")
                val ssml = "<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='it-IT'><voice name='$voce'>" +
                    "<prosody pitch='$tono' rate='$vel' volume='+0%'>$t</prosody></voice></speak>"
                w.send("X-RequestId:${id()}\r\nContent-Type:application/ssml+xml\r\nX-Timestamp:${data()}Z\r\nPath:ssml\r\n\r\n$ssml")
            }
            override fun onMessage(w: WebSocket, text: String) {
                if (text.contains("Path:turn.end")) { w.close(1000, null); fine(audio.toByteArray()) }
            }
            override fun onMessage(w: WebSocket, bytes: ByteString) {
                val b = bytes.toByteArray(); if (b.size < 2) return
                val hl = ((b[0].toInt() and 0xFF) shl 8) or (b[1].toInt() and 0xFF)
                if (hl + 2 > b.size) return
                val head = String(b, 2, hl, Charsets.UTF_8)
                if (head.contains("Path:audio")) audio.write(b, 2 + hl, b.size - 2 - hl)
            }
            override fun onFailure(w: WebSocket, e: Throwable, response: Response?) {
                ultimoErrore = (response?.code?.toString() ?: "") + " " + (e.message ?: ""); fine(null)
            }
            override fun onClosed(w: WebSocket, code: Int, reason: String) { fine(audio.toByteArray().takeIf { it.isNotEmpty() }) }
        })
        k.invokeOnCancellation { ws.cancel() }
    }

    private fun id() = UUID.randomUUID().toString().replace("-", "")
    private fun data(): String = SimpleDateFormat("EEE MMM dd yyyy HH:mm:ss 'GMT+0000 (Coordinated Universal Time)'", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())

    /* ---------- token Sec-MS-GEC (versione 2, come edge-tts 7.x) ---------- */
    fun gec(unix: Double): String {
        var ticks = unix + 11644473600.0
        ticks -= ticks % 300
        val s = "%.0f".format(Locale.US, ticks * 1e7) + TOKEN
        val data = s.toByteArray(Charsets.US_ASCII)
        val dg = sha(data)
        val (c0, c1) = cs64(data, dg)
        val cs = le(c0) + le(c1)
        return hex(cs) + "-" + hex(dg)
    }

    private fun hex(b: ByteArray) = b.joinToString("") { "%02X".format(it.toInt() and 0xFF) }
    private fun le(v: Int) = byteArrayOf(v.toByte(), (v ushr 8).toByte(), (v ushr 16).toByte(), (v ushr 24).toByte())
    private fun rol16(v: Int) = Integer.rotateLeft(v, 16)
    private fun s0(v: Int) = Integer.rotateRight(v, 7) xor Integer.rotateRight(v, 18) xor (v ushr 3)
    private fun s1(v: Int) = Integer.rotateRight(v, 17) xor Integer.rotateRight(v, 19) xor (v ushr 10)

    private val INIT = intArrayOf(0x6A09E667, 0xBB67AE85.toInt(), 0x3C6EF372, 0xA54FF53A.toInt(), 0x510E527F, 0x9B05688C.toInt(), 0x1F83D9AB, 0x5BE0CD19)
    private val STATE = intArrayOf(0xFD9FBEA2.toInt(), 0x91243CE7.toInt(), 0xBE499094.toInt(), 0xCD2E1E0A.toInt(), 0x6C006F49, 0x04BD35AB, 0xFEB0A7E4.toInt(), 0x03EFFBD2)
    private val SCHED = longArrayOf(0xEB24BF9E, 0x1558691F, 0xA0C09EE2, 0x0CFA32BA, 0xA622EE8C, 0xD1DD9491, 0xC0DD25A0,
        0xF9E70AB6, 0xF0C31573, 0x7058CE4E, 0x7188E606, 0x00E5AB33, 0xD258B060, 0x72766564).map { it.toInt() }.toIntArray()
    private val K = longArrayOf(0x428A2F98, 0x71374491, 0xB5C0FBCF, 0xE9B5DBA5, 0x3956C25B, 0x59F111F1, 0x923F82A4, 0xAB1C5ED5,
        0xD807AA98, 0x12835B01, 0x243185BE, 0x550C7DC3, 0x72BE5D74, 0x80DEB1FE, 0x9BDC06A7, 0xC19BF174, 0xE49B69C1, 0xEFBE4786,
        0x0FC19DC6, 0x240CA1CC, 0x2DE92C6F, 0x4A7484AA, 0x5CB0A9DC, 0x76F988DA, 0x983E5152, 0xA831C66D, 0xB00327C8, 0xBF597FC7,
        0xC6E00BF3, 0xD5A79147, 0x06CA6351, 0x14292967, 0x27B70A85, 0x2E1B2138, 0x4D2C6DFC, 0x53380D13, 0x650A7354, 0x766A0ABB,
        0x81C2C92E, 0x92722C85, 0xA2BFE8A1, 0xA81A664B, 0xC24B8B70, 0xC76C51A3, 0xD192E819, 0xD6990624, 0xF40E3585, 0x106AA070,
        0x19A4C116, 0x1E376C08, 0x2748774C, 0x34B0BCB5, 0x391C0CB3, 0x4ED8AA4A, 0x5B9CCA4F, 0x682E6FF3, 0x748F82EE, 0x78A5636F,
        0x84C87814, 0x8CC70208, 0x90BEFFFA, 0xA4506CEB, 0xBEF9A3F7, 0xC67178F2).map { it.toInt() }.toIntArray()
    private const val ADJ = 0xC9DC06A7.toInt()
    private val KB = K.copyOf().also { it[14] = ADJ }
    private const val S0ADJ = 0x059C0B80
    private const val S1ADJ = 0x000B92C0
    private val CS = longArrayOf(0xE82E91B1, 0xB32700D0, 0x44DE24C6, 0x88DFF51D, 0x3BEB65BC, 0x29514038, 0xC89C5933, 0xB328CBDF,
        0x8D1EC211, 0xD405B4D5, 0x314EF5D5, 0x26E55F3C, 0xE92491B1, 0x607801C6, 0xF0A5B9D5, 0x82B2C1FB, 0x06064CF3, 0xFA51A3DA,
        0xDA79FA60, 0x207CC464, 0xBED20560, 0x3C3C74F3, 0x89F9C9F8, 0xD2D14B61, 0x35FA38C6, 0xBB04A2C1, 0xCB49E3C6, 0xC5626167).map { it.toInt() }
    private const val CSF = 0x82893933.toInt()

    private fun rounds(st: IntArray, w: IntArray, first: Int): IntArray {
        var a = st[0]; var b = st[1]; var c = st[2]; var d = st[3]; var e = st[4]; var f = st[5]; var g = st[6]; var h = st[7]
        val kk = if (first == 14) KB else K
        for (i in first until 64) {
            val t1 = h + (Integer.rotateRight(e, 6) xor Integer.rotateRight(e, 11) xor Integer.rotateRight(e, 25)) + (g xor (e and (f xor g))) + kk[i] + w[i]
            val t2 = (Integer.rotateRight(a, 2) xor Integer.rotateRight(a, 13) xor Integer.rotateRight(a, 22)) + ((a and b) or (c and (a or b)))
            h = g; g = f; f = e; e = d + t1; d = c; c = b; b = a; a = t1 + t2
        }
        return intArrayOf(a, b, c, d, e, f, g, h)
    }

    private fun espandi(w: IntArray, from: Int) { for (i in from until 64) w[i] = s1(w[i - 2]) + w[i - 7] + s0(w[i - 15]) + w[i - 16] }

    private fun be(b: ByteArray, o: Int, n: Int): Int { var v = 0; for (i in 0 until n) v = (v shl 8) or (b[o + i].toInt() and 0xFF); return v }

    private fun shaInit(d: ByteArray): IntArray {
        val w = IntArray(64)
        w[14] = be(d, 0, 3); w[15] = be(d, 3, 4)
        for (i in 16 until 30) {
            var v = SCHED[i - 16]
            if (i - 2 >= 14) v += if (i == 16) s1(w[i - 2]) xor S1ADJ else s1(w[i - 2])
            if (i - 7 >= 14) v += w[i - 7]
            if (i - 15 >= 14) v += if (i == 29) s0(w[i - 15]) xor S0ADJ else s0(w[i - 15])
            w[i] = v
        }
        w[30] = s1(w[28]) + w[23] + s0(w[15]) + w[14] + ADJ - K[14]
        espandi(w, 31)
        val r = rounds(STATE, w, 14)
        return IntArray(8) { INIT[it] + r[it] }
    }

    private fun sha(d: ByteArray): ByteArray {
        val len = 57 + d.size
        val pad = ((55 - len) % 64 + 64) % 64
        val p = ByteArray(d.size - 7 + 1 + pad + 8)
        System.arraycopy(d, 7, p, 0, d.size - 7); p[d.size - 7] = 0x80.toByte()
        val bits = len.toLong() * 8
        for (i in 0 until 8) p[p.size - 1 - i] = (bits ushr (8 * i)).toByte()
        var st = shaInit(d.copyOfRange(0, 7))
        var o = 0
        while (o < p.size) {
            val w = IntArray(64); for (i in 0 until 16) w[i] = be(p, o + 4 * i, 4)
            espandi(w, 16)
            val r = rounds(st, w, 0); st = IntArray(8) { st[it] + r[it] }
            o += 64
        }
        val out = ByteArray(32); for (i in 0 until 8) for (j in 0 until 4) out[4 * i + j] = (st[i] ushr (24 - 8 * j)).toByte()
        return out
    }

    private fun lei(b: ByteArray, o: Int): Int = (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8) or
        ((b[o + 2].toInt() and 0xFF) shl 16) or ((b[o + 3].toInt() and 0xFF) shl 24)

    private fun cs64(d: ByteArray, dg: ByteArray): Pair<Int, Int> {
        val ka = lei(dg, 0) or 1; val kb = lei(dg, 4) or 1
        val fa = ka * CSF; val fb = kb * CSF
        val terms = ArrayList<Int>(); val offs = ArrayList<Int>()
        for (i in 0 until 14) { terms.add(CS[2 * i] * (if (i % 2 == 0) fa else fb)); offs.add(CS[2 * i + 1]) }
        var x = byteArrayOf(0) + d
        x += ByteArray(((-x.size) % 4 + 4) % 4)
        var words = IntArray(x.size / 4) { lei(x, 4 * it) }
        if (words.size % 2 == 1) words += 0
        for ((i, wd) in words.withIndex()) {
            var term = wd * (if (i % 2 == 0) ka else kb)
            var off = rol16(wd) * (if (i % 2 == 0) 0xEF0569FB.toInt() else 0xC31713DB.toInt())
            if (i == 0) { term += 0xF2F90B1A.toInt() * fa; off += 0x0B1A0000 }
            terms.add(term); offs.add(off)
        }
        var swapAcc = 0; var swapLast = 0; var state = 0; var acc = 0
        var i = 0
        while (i < terms.size) {
            val a = terms[i]; val b = terms[i + 1]
            var t = rol16(offs[i] + a); var q = t * 0x76F50F34
            swapAcc += rol16(q) * 0xC3EFEA97.toInt() + q
            t = rol16(offs[i + 1] + b); q = t * 0x1881CE3C
            swapLast = rol16(q) * 0x35BD1EC9 + q
            swapAcc += swapLast
            state = state * ka + a
            state = rol16(state) * 0xCF98B111.toInt()
            state = rol16(state) * 0x87085B9F.toInt()
            state = rol16(state) * 0x12CEB96D
            state = rol16(state) * 0x257E1D83
            acc += state
            t = state * kb + b
            t = rol16(t) * 0xA27416F5.toInt()
            t = rol16(t) * 0xD38396FF.toInt()
            state = rol16(rol16(t) * 0x7C932B89) * 0xBFA49F69.toInt()
            acc += state
            i += 2
        }
        return Pair(swapLast xor state, swapAcc xor acc)
    }
}
