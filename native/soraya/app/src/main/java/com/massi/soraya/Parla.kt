package com.massi.soraya

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.*
import java.io.File
import java.text.Normalizer
import java.util.Locale

/* Voce di Soraya + labiale: A = apertura bocca, R = bocca arrotondata (o/u) */
object Parla {
    val parla = mutableStateOf(false)
    val stato = mutableStateOf("")
    val A = mutableFloatStateOf(0f)
    val R = mutableFloatStateOf(0f)
    val suona = mutableStateOf<String?>(null)   // testo del messaggio che sta leggendo
    private val main = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var tts: TextToSpeech? = null
    private var ttsPronto = false
    private var mp: MediaPlayer? = null
    private var giro: Job? = null
    private var seq = 0
    private var pezziJob: Job? = null
    private val h = Handler(Looper.getMainLooper())
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    /* aspetta al massimo ms millisecondi: la richiesta lenta resta in background ma Soraya non si blocca */
    private suspend fun attendi(d: Deferred<File?>, ms: Long): File? = withTimeoutOrNull(ms) { d.await() }

    fun init(c: Context) {
        appCtx = c.applicationContext
        if (tts != null) return
        tts = TextToSpeech(c.applicationContext) { s ->
            ttsPronto = s == TextToSpeech.SUCCESS
            if (ttsPronto) {
                tts?.language = Locale.ITALY; tts?.setPitch(1.05f)
                val fem = tts?.voices?.filter { it.locale.language == "it" && !it.isNetworkConnectionRequired }?.filter { !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }?.firstOrNull { Regex("itb|itc|female|-f-", RegexOption.IGNORE_CASE).containsMatchIn(it.name) }
                if (fem != null) tts?.voice = fem
            }
        }
    }

    fun dici(testo: String, fine: () -> Unit = {}) {
        ferma(); val my = ++seq
        suona.value = testo; parla.value = true; stato.value = "Sta pensando a come dirlo…"
        volumeZero()
        if (Store.d.opt.v == "__gemini") {
            pezziJob = main.launch {
                /* 20/12: solo 2 richieste per risposta (inizio corto + tutto il resto), così la quota gratis di Gemini dura.
                   Se Gemini non dà la prima frase entro 8 s → voce Microsoft per tutta la risposta (stessa voce dall'inizio alla fine).
                   La voce del telefono SOLO se manca anche Microsoft (niente internet). */
                val pz = pezzi(testo)
                var gem = System.currentTimeMillis() >= Cervello.ttsFermoFino && !Cervello.soloMs()
                val prima = if (Cervello.gemPreset()) 15000L else 8000L   // "Gemini sensuale": più tempo alla voce bella
                val resto = if (gem && pz.size > 1) pz.drop(1).map { t -> io.async { Cervello.voce(t, 30000, soloGemini = true) } } else emptyList()
                val t0 = System.currentTimeMillis()
                for (i in pz.indices) {
                    var f: File? = null
                    if (gem) f = if (i == 0) attendi(io.async { Cervello.voce(pz[0], prima.toInt() + 1000, soloGemini = true) }, prima) else attendi(resto[i - 1], 35000)
                    if (f == null) { if (gem) stato.value = "Preparo la voce…"; gem = false; resto.forEach { it.cancel() }; f = attendi(io.async { Cervello.voce(pz[i], 15000, soloMicrosoft = true) }, 20000) }
                    android.util.Log.w("Soraya", "VOCE pezzo $i/${pz.size}: " + (if (f == null) "NESSUNA" else if (Cervello.daMicrosoft(f)) "Microsoft" else "Gemini") + " dopo " + (System.currentTimeMillis() - t0) + " ms")
                    if (my != seq) return@launch
                    val ok = f != null && suspendCancellableCoroutine<Boolean> { k ->
                        if (!suonaWav(f, my) { if (k.isActive) k.resumeWith(Result.success(true)) }) k.resumeWith(Result.success(false))
                    }
                    if (my != seq) return@launch
                    if (!ok) { telefono(pz.drop(i).joinToString(" "), my, fine); return@launch }
                }
                finito(my, fine)
            }
        } else telefono(testo, my, fine)
    }

    private fun finito(my: Int, fine: () -> Unit) {
        if (my != seq) return
        giro?.cancel(); A.floatValue = 0f; R.floatValue = 0f; parla.value = false; suona.value = null; stato.value = ""
        fine()
    }

    /* inviluppo del volume ogni 40 ms, letto dal file wav (16 bit mono) */
    private fun inviluppo(f: File): FloatArray {
        val b = f.readBytes(); if (b.size < 100) return FloatArray(0)
        val rate = (b[24].toInt() and 0xff) or ((b[25].toInt() and 0xff) shl 8) or ((b[26].toInt() and 0xff) shl 16)
        val per = maxOf(1, rate * 40 / 1000); val n = (b.size - 44) / 2
        val out = FloatArray(n / per + 1)
        var i = 0
        while (i < out.size) {
            var e = 0.0; val s = i * per; val end = minOf(n, s + per)
            for (k in s until end) { var v = (b[44 + 2 * k].toInt() and 0xff) or (b[45 + 2 * k].toInt() shl 8); if (v > 32767) v -= 65536; val x = v / 32768.0; e += x * x }
            out[i] = if (end > s) minOf(1f, (Math.sqrt(e / (end - s)) * 7).toFloat()) else 0f; i++
        }
        return out
    }

    /* divide il testo: primo pezzo corto (parte subito), poi TUTTO il resto in blocchi grandi (~1500 caratteri) */
    fun pezzi(t: String): List<String> {
        val fr = t.trim().split(Regex("(?<=[.!?…])\\s+|\\n+")).map { it.trim() }.filter { it.isNotBlank() }
        if (fr.size <= 1) return listOf(t.trim())
        val out = mutableListOf<String>(); var cur = ""
        for (x in fr) {
            val lim = if (out.isEmpty()) 90 else 1500
            if (cur.isEmpty()) cur = x else if (cur.length + x.length + 1 <= lim) cur += " " + x else { out.add(cur); cur = x }
        }
        if (cur.isNotBlank()) out.add(cur)
        return out
    }

    private fun suonaWav(f: File, my: Int, dopo: () -> Unit): Boolean = try {
        val env = inviluppo(f)
        try { mp?.release() } catch (_: Exception) {}
        val p = MediaPlayer().apply { setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build()); setDataSource(f.path); setOnCompletionListener { if (my == seq) dopo() }; prepare() }
        mp = p; p.start(); stato.value = "Sta parlando…"
        giro = main.launch {
            var sm = 0f
            while (isActive && mp === p) {
                val pos = try { p.currentPosition } catch (_: Exception) { break }
                val v = env.getOrElse(pos / 40) { 0f }; sm = sm * .5f + v * .5f
                A.floatValue = if (sm > .06f) sm else 0f
                R.floatValue = .3f + .4f * Math.pow(Math.sin(System.currentTimeMillis() / 170.0), 2.0).toFloat()
                delay(40)
            }
        }
        true
    } catch (_: Exception) { false }

    /* labiale dalle sillabe del testo, per la voce del telefono */
    private data class Vis(val t: Long, val a: Float, val r: Float, val ci: Int)
    private fun visemi(text: String, rate: Float): List<Vis> {
        val w = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
        val out = mutableListOf<Vis>(); val step = 165 / rate; var t = 0f
        val re = Regex("([^aeiou\\s.,;:!?]*)([aeiou]+)|([.,;:!?]+)|(\\s+)")
        for (m in re.findAll(w)) {
            if (m.groups[3] != null) { out.add(Vis(t.toLong(), 0f, 0f, m.range.first)); t += if (m.value.contains(',')) 220 else 380; continue }
            if (m.groups[4] != null) { t += 25; continue }
            val c = m.groupValues[1]; val v = m.groupValues[2]
            if (Regex("[mbp]$").containsMatchIn(c)) { out.add(Vis(t.toLong(), 0f, .1f, m.range.first)); t += 55 }
            val tab = when (v[0]) { 'a' -> .95f to 0f; 'e' -> .6f to 0f; 'i' -> .38f to 0f; 'o' -> .72f to .65f; else -> .42f to .95f }
            out.add(Vis(t.toLong(), tab.first * (.8f + Math.random().toFloat() * .25f), tab.second, m.range.first)); t += step * (1 + (v.length - 1) * .4f)
        }
        out.add(Vis(t.toLong(), 0f, 0f, w.length)); return out
    }

    private var appCtx: Context? = null
    fun volumeZero() {
        val c = appCtx ?: return
        val am = c.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        if (am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) == 0) Ui.toast("🔇 Il volume dei contenuti multimediali è a zero: alzalo con il tasto del volume")
    }

    private fun telefono(testo: String, my: Int, fine: () -> Unit, riprova: Boolean = true) {
        if (!ttsPronto) { stato.value = ""; Ui.toast("La voce del telefono non è pronta: riprova tra un attimo"); appCtx?.let { tts = null; init(it) }; finito(my, fine); return }
        var partito = false
        val clean = testo.replace(Regex("[*_#`>]"), "").replace(Regex("https?://\\S+"), "il link").replace(Regex("[\\x{1F300}-\\x{1FAFF}\\x{2600}-\\x{27BF}]"), "")
        val rate = Store.d.opt.rate
        val vz = visemi(clean, rate); var t0 = 0L; var off = 0L
        tts?.setSpeechRate(rate)
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(u: String?) { partito = true; h.post {
                if (my != seq) return@post
                t0 = System.currentTimeMillis(); stato.value = "Sta parlando…"
                giro?.cancel()
                giro = main.launch {
                    while (isActive) {
                        val tt = System.currentTimeMillis() - t0 + off
                        val v = vz.lastOrNull { it.t <= tt } ?: vz.first()
                        A.floatValue = if (tt > vz.last().t + 300) 0f else v.a; R.floatValue = v.r
                        delay(30)
                    }
                }
            } }
            override fun onRangeStart(u: String?, start: Int, end: Int, frame: Int) { h.post {
                val v = vz.firstOrNull { it.ci >= start } ?: return@post
                val cur = System.currentTimeMillis() - t0 + off
                if (Math.abs(cur - v.t) > 120) off += v.t - cur
            } }
            override fun onDone(u: String?) { h.post { finito(my, fine) } }
            @Deprecated("") override fun onError(u: String?) { h.post { finito(my, fine) } }
        })
        val par = android.os.Bundle().apply { putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, android.media.AudioManager.STREAM_MUSIC) }
        val r = tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, par, "s$my")
        // se la voce scelta non parte (non installata), torno alla voce italiana normale e riprovo
        h.postDelayed({
            if (my != seq || partito) return@postDelayed
            if (riprova) { try { tts?.stop(); tts?.voice = tts?.defaultVoice; tts?.language = Locale.ITALY } catch (_: Exception) {}; telefono(testo, my, fine, false) }
            else { Ui.toast("La voce del telefono non risponde: controlla in Impostazioni › Sintesi vocale"); finito(my, fine) }
        }, if (r == TextToSpeech.ERROR) 100L else 5000L)
    }

    /* suona un file registrato (vocale di Massi) */
    fun suonaFile(f: File, chiave: String) {
        ferma(); val my = ++seq
        try { val p = MediaPlayer().apply { setDataSource(f.path); setOnCompletionListener { if (my == seq) { suona.value = null; mp = null } }; prepare() }; mp = p; suona.value = chiave; p.start() } catch (_: Exception) { suona.value = null }
    }

    fun ferma() {
        seq++; giro?.cancel(); pezziJob?.cancel()
        try { mp?.stop(); mp?.release() } catch (_: Exception) {}; mp = null
        tts?.stop(); A.floatValue = 0f; R.floatValue = 0f; parla.value = false; suona.value = null; stato.value = ""
    }
}

/* ---------- vocali: crea il file audio, lo salva in Download o lo condivide ---------- */
object Vocale {
    /* voce Gemini se disponibile, altrimenti la voce del telefono registrata in un file */
    /* La voce bella (Gemini) si fa a pezzi, come quando Soraya parla: i pezzi già ascoltati sono in cache e non consumano quota.
       Prima si chiedeva tutto il testo in un colpo solo con 15 s di tempo: non bastavano e usciva la voce del telefono. */
    /* 18/12 sera: Massi vuole SOLO la voce bella nei vocali. Mai più la voce di Android nel file:
       si prova sempre Gemini (anche se per parlare ha scelto la voce del telefono), con la chiave e poi col server. */
    suspend fun file(c: android.content.Context, testo: String): File? {
        gemini(testo)?.let { return it }
        android.util.Log.w("Soraya", "vocale Gemini non riuscito")
        Ui.toast(if (System.currentTimeMillis() < Cervello.ttsFermoFino) "La voce Gemini gratuita è finita per ora: riprova più tardi (con la tua chiave Gemini in Impostazioni ne hai di più)" else "La voce Gemini non risponde adesso: riprova tra un minuto")
        return null
    }

    private suspend fun gemini(testo: String): File? = withContext(Dispatchers.IO) {
        val o = Store.d.opt
        val out = File(File(Store.app.cacheDir, "voce").apply { mkdirs() }, "intero" + (o.gv + "|" + o.dia + "|" + o.stile + Cervello.chiavePreset() + "|" + testo).hashCode() + ".wav")
        if (out.exists() && out.length() > 1000) return@withContext out
        val r0 = Cervello.riserve
        // meno richieste = meno quota: i pezzi già detti a voce sono in cache, il resto si chiede in blocchi grandi (fino a ~1800 caratteri)
        val pz = Parla.pezzi(testo)
        val blocchi = mutableListOf<MutableList<String>>()
        for (x in pz) { val b = blocchi.lastOrNull(); if (b == null || b.sumOf { it.length } + x.length > 1800) blocchi.add(mutableListOf(x)) else b.add(x) }
        val files = arrayOfNulls<File>(blocchi.size)
        withTimeoutOrNull(200000) {
            for (giro in 0 until 2) {
                if (giro > 0) kotlinx.coroutines.delay(20000)  // "troppe richieste al minuto": si aspetta e si riprova
                for (k in blocchi.indices) {
                    if (files[k] != null) continue
                    val pezziCache = blocchi[k].map { Cervello.voceInCache(it) }
                    files[k] = if (pezziCache.all { it != null }) {
                        if (pezziCache.size == 1) pezziCache[0] else File(out.parentFile, "b" + out.name.hashCode() + "_" + k + ".wav").also { unisci(pezziCache.filterNotNull(), it) }
                    } else (Cervello.voce(blocchi[k].joinToString(" "), 90000, forza = giro == 0)
                        // blocco intero non riuscito: si prova frase per frase (anche con la voce Microsoft), così il vocale si scarica comunque
                        ?: blocchi[k].map { Cervello.voce(it, 30000) }.let { l -> if (l.all { it != null }) File(out.parentFile, "p" + out.name.hashCode() + "_" + k + ".wav").also { unisci(l.filterNotNull(), it) } else null })
                }
                if (files.all { it != null }) break
            }
        }
        if (files.any { it == null }) return@withContext null
        // se è servita la riserva, il vocale non si tiene in cache con il nome della voce scelta
        val dst = if (Cervello.riserve != r0) File(out.parentFile, "r" + out.name) else out
        try { unisci(files.filterNotNull(), dst); if (dst.length() > 1000) dst else null } catch (_: Exception) { null }
    }

    /* unisce più .wav (16 bit mono, stessa frequenza) in uno solo */
    private fun unisci(l: List<File>, out: File) {
        var rate = 24000
        val dati = l.map { f ->
            val b = f.readBytes()
            var p = 12; var inizio = 44; var lung = b.size - 44
            while (p + 8 <= b.size) {
                val id = String(b, p, 4, Charsets.US_ASCII)
                val n = (b[p + 4].toInt() and 0xff) or ((b[p + 5].toInt() and 0xff) shl 8) or ((b[p + 6].toInt() and 0xff) shl 16) or ((b[p + 7].toInt() and 0xff) shl 24)
                if (id == "fmt ") rate = (b[p + 12].toInt() and 0xff) or ((b[p + 13].toInt() and 0xff) shl 8) or ((b[p + 14].toInt() and 0xff) shl 16)
                if (id == "data") { inizio = p + 8; lung = minOf(n, b.size - inizio); break }
                p += 8 + n
            }
            b.copyOfRange(inizio, inizio + lung)
        }
        val tot = dati.sumOf { it.size }
        val h = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()); h.putInt(36 + tot); h.put("WAVE".toByteArray()); h.put("fmt ".toByteArray()); h.putInt(16); h.putShort(1); h.putShort(1)
        h.putInt(rate); h.putInt(rate * 2); h.putShort(2); h.putShort(16); h.put("data".toByteArray()); h.putInt(tot)
        out.outputStream().use { o -> o.write(h.array()); dati.forEach { o.write(it) } }
    }

    private suspend fun telefono(c: android.content.Context, testo: String): File? = withTimeoutOrNull(40000) { kotlinx.coroutines.suspendCancellableCoroutine<File?> { k ->
        val out = File(File(c.cacheDir, "voce").apply { mkdirs() }, "tel" + testo.hashCode() + ".wav")
        if (out.exists() && out.length() > 1000) { k.resumeWith(Result.success(out)); return@suspendCancellableCoroutine }
        var t: TextToSpeech? = null
        t = TextToSpeech(c.applicationContext) { s ->
            if (s != TextToSpeech.SUCCESS) { if (k.isActive) k.resumeWith(Result.success(null)) } else {
            t?.language = Locale.ITALY; t?.setSpeechRate(Store.d.opt.rate)
            t?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(u: String?) {}
                override fun onDone(u: String?) { t?.shutdown(); if (k.isActive) k.resumeWith(Result.success(if (out.length() > 1000) out else null)) }
                @Deprecated("") override fun onError(u: String?) { t?.shutdown(); if (k.isActive) k.resumeWith(Result.success(null)) }
            })
            val clean = testo.replace(Regex("[*_#`>]"), "").replace(Regex("https?://\\S+"), "il link").replace(Regex("[\\x{1F300}-\\x{1FAFF}\\x{2600}-\\x{27BF}]"), "")
            if (t?.synthesizeToFile(clean, null, out, "f" + System.nanoTime()) == TextToSpeech.ERROR) { t?.shutdown(); if (k.isActive) k.resumeWith(Result.success(null)) }
            }
        }
        k.invokeOnCancellation { try { t?.shutdown() } catch (_: Exception) {} }
    } }

    fun scarica(c: android.content.Context, f: File, nome: String, mime: String = "audio/wav"): Boolean = try {
        val v = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, nome); put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mime)
            if (android.os.Build.VERSION.SDK_INT >= 29) put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS + "/Soraya")
        }
        val col = if (android.os.Build.VERSION.SDK_INT >= 29) android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI else android.provider.MediaStore.Files.getContentUri("external")
        c.contentResolver.insert(col, v)?.let { u -> c.contentResolver.openOutputStream(u)?.use { o -> f.inputStream().use { it.copyTo(o) } }; true } ?: false
    } catch (_: Exception) { false }

    fun condividi(c: android.content.Context, f: File, nome: String, mime: String = "audio/wav") {
        try {
            val dst = File(File(c.cacheDir, "manda").apply { mkdirs() }, nome); f.copyTo(dst, true)
            val u = androidx.core.content.FileProvider.getUriForFile(c, c.packageName + ".files", dst)
            c.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType(mime)
                .putExtra(android.content.Intent.EXTRA_STREAM, u).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), "Condividi il vocale")
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {}
    }
}
