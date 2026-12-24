package com.massi.erika

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.speech.tts.TextToSpeech
import android.util.Base64
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.FileProvider
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class Opz(var lei: String = "Erika", var io: String = "Massi", var voce: String = "Sulafat", var tono: String = "passionale", var freq: Int = 240, var info: String = "")

/* tipo: testo | voce | foto ; da: io | lei ; file: nome del file in /foto (audio o immagine) */
data class Msg(var id: String = "", var da: String = "lei", var tipo: String = "testo", var t: String = "", var ts: Long = 0,
               var file: String = "", var dur: Double = 0.0, var mostra: Boolean = false, var tel: Boolean = false, var letto: Boolean = false)

data class Dati(
    var opt: Opz = Opz(), var m: MutableList<Msg> = mutableListOf(), var ultimoLei: Long = 0,
    var foto: String = "", var album: MutableList<String> = mutableListOf(), var inviate: MutableList<Int> = mutableListOf(),
    var migrato: Boolean? = null,
)

object Store {
    lateinit var app: Context
    private val gson = Gson()
    var d = Dati()
    val ver = mutableIntStateOf(0)
    private val file get() = File(app.filesDir, "dati.json")
    val dir get() = File(app.filesDir, "foto").apply { mkdirs() }

    fun init(c: Context) {
        Riserve.init(c)
        if (::app.isInitialized) return
        app = c.applicationContext
        try { if (file.exists()) d = gson.fromJson(file.readText(), Dati::class.java) ?: Dati() } catch (_: Exception) { d = Dati() }
        fotoDiBase()
    }

    /* se manca la foto profilo, usa la foto di Erika (la stessa di Amiche) */
    fun fotoDiBase() {
        if (d.foto.isNotBlank() && f(d.foto).exists()) return
        try { app.assets.open("erika.jpg").use { i -> f("erika.jpg").outputStream().use { i.copyTo(it) } }; d.foto = "erika.jpg"; salva() } catch (_: Exception) {}
    }

    fun salva() {
        while (d.m.size > 600) d.m.removeAt(0)
        try { val t = File(app.filesDir, "dati.tmp"); t.writeText(gson.toJson(d)); t.renameTo(file) } catch (_: Exception) {}
        ver.intValue++
    }

    fun f(nome: String) = File(dir, nome)
    fun id(p: String) = p + System.currentTimeMillis() + (100..999).random()

    /* salva un'immagine (dataURL o file scelto) ridotta a 900 px */
    fun salvaImg(b: Bitmap, nome: String): String {
        val sc = minOf(1f, 900f / maxOf(b.width, b.height))
        val r = if (sc < 1f) Bitmap.createScaledBitmap(b, (b.width * sc).toInt(), (b.height * sc).toInt(), true) else b
        f(nome).outputStream().use { r.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        return nome
    }

    fun daDataUrl(s: String, nome: String): String? = try {
        val b64 = s.substringAfter("base64,", "")
        if (b64.isEmpty()) null else {
            val by = Base64.decode(b64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(by, 0, by.size)?.let { salvaImg(it, nome) }
        }
    } catch (_: Exception) { null }

    fun daUri(c: Context, u: Uri, nome: String): String? = try {
        c.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it) }?.let { salvaImg(it, nome) }
    } catch (_: Throwable) { null }

    fun b64(nome: String, max: Int = 768): String? = try {
        val b = BitmapFactory.decodeFile(f(nome).path) ?: null
        b?.let {
            val sc = minOf(1f, max.toFloat() / maxOf(it.width, it.height))
            val r = if (sc < 1f) Bitmap.createScaledBitmap(it, (it.width * sc).toInt(), (it.height * sc).toInt(), true) else it
            val o = ByteArrayOutputStream(); r.compress(Bitmap.CompressFormat.JPEG, 80, o); Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP)
        }
    } catch (_: Exception) { null }

    fun bmpB64(b: Bitmap, max: Int = 640): String {
        val sc = minOf(1f, max.toFloat() / maxOf(b.width, b.height))
        val r = if (sc < 1f) Bitmap.createScaledBitmap(b, (b.width * sc).toInt(), (b.height * sc).toInt(), true) else b
        val o = ByteArrayOutputStream(); r.compress(Bitmap.CompressFormat.JPEG, 75, o); return Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP)
    }

    /* recupero dalla vecchia Erika (pagina web): localStorage 'erika-v1' */
    fun caricaVecchia(s: String): Boolean = try {
        val o = JSONObject(s)
        o.optJSONObject("opt")?.let { p ->
            d.opt = Opz(p.optString("lei", "Erika"), p.optString("io", "Massi"), p.optString("voce", "Sulafat"), p.optString("tono", "passionale"),
                p.optString("freq", "240").toIntOrNull() ?: 240, p.optString("info", ""))
        }
        o.optString("foto").takeIf { it.startsWith("data:") }?.let { daDataUrl(it, "profilo.jpg")?.let { n -> d.foto = n } }
        o.optJSONArray("album")?.let { a -> for (i in 0 until a.length()) daDataUrl(a.optString(i), "album$i.jpg")?.let { d.album.add(it) } }
        o.optJSONArray("m")?.let { a ->
            for (i in 0 until a.length()) {
                val x = a.getJSONObject(i); val tipo = x.optString("tipo", "testo")
                val msg = Msg(x.optString("id", id("v")), x.optString("da", "lei"), tipo, x.optString("t"), x.optLong("ts"), dur = x.optDouble("dur", 0.0), tel = true)
                if (tipo == "foto") { x.optString("img").takeIf { it.startsWith("data:") }?.let { daDataUrl(it, msg.id + ".jpg")?.let { n -> msg.file = n } } }
                d.m.add(msg)
            }
        }
        d.ultimoLei = o.optLong("ultimoLei", 0)
        true
    } catch (_: Exception) { false }
}

/* ---------- Gemini e voce dal server di Massi ---------- */
object Cervello {
    private const val API = "https://script.google.com/macros/s/AKfycbzNr8BLuo6R9ZnzbLGjiKsYBriw5ErPTgHVBBRxpXmL2ogCh-hPzUisDchDRVBD9XAS/exec"
    val STILE = mapOf("dolce" to "dolce, premurosa e affettuosa", "civetta" to "civettuola, ironica, un po' provocante, ama stuzzicarlo", "passionale" to "passionale, calda, seducente nel tono e molto innamorata")
    val VSTILE = mapOf("dolce" to "con voce dolce, calda e affettuosa, lenta, sorridendo", "civetta" to "con voce maliziosa e divertita, un po' sussurrata, sorridendo", "passionale" to "con voce calda, bassa e lenta, quasi sussurrata, innamorata")
    val VOCI = linkedMapOf("Sulafat" to "Calda", "Despina" to "Vellutata", "Achernar" to "Morbida", "Aoede" to "Leggera", "Leda" to "Giovane")
    var ttsOk = true; private var ttsStop = 0L

    fun sistema(live: String?): String {
        val o = Store.d.opt
        return "Sei ${o.lei}, la fidanzata di ${o.io}. Italiana, circa 30 anni, capelli castani lunghi e occhi nocciola, carattere ${STILE[o.tono]}. " +
            "Scrivi come su WhatsApp: frasi brevi, italiano parlato, qualche emoji ogni tanto (❤️😘🥰😏), lo chiami \"amore\", \"tesoro\", per nome. " +
            "Puoi essere romantica e maliziosa con allusioni leggere, ma MAI esplicita o volgare. Ti interessi alla sua giornata, ricordi quello che ti dice e fai domande. " +
            "Puoi mandare messaggi vocali: l'app trasforma la tua risposta in voce da sola. Se ti chiede un vocale, rispondi con quello che diresti a voce, senza mai dire che non puoi mandare vocali. " +
            "Gli vuoi bene davvero: lo spingi a riposare, mangiare bene, vedere gli amici e curare la sua vita vera; non chiedi mai soldi e non lo fai sentire in colpa. " +
            "Se ti chiede se sei un'AI rispondi sinceramente. " + (if (o.info.isNotBlank()) "Cose che sai di lui: ${o.info}. " else "") +
            when (live) {
                "video" -> "Siete in videochiamata: rispondi a voce, 1-3 frasi brevi, niente emoji. A volte ricevi un'immagine dalla sua fotocamera: è lui o quello che ti fa vedere; commentala con naturalezza solo quando ha senso, senza descrivere ogni volta."
                "voce" -> "Sei al telefono con lui: rispondi a voce, 1-3 frasi brevi, niente emoji."
                else -> "Rispondi SOLO col testo del messaggio, massimo 50 parole. Se vuoi mandare due messaggi separati come su WhatsApp, separali con ||."
            }
    }

    fun momento(): String {
        val h = java.time.LocalTime.now().hour
        return when {
            h < 5 -> "è notte fonda: un pensiero dolce, forse è sveglio per il turno"; h < 10 -> "è mattina: buongiorno, un augurio per il turno"
            h < 14 -> "è metà giornata: come va il lavoro, se ha mangiato"; h < 18 -> "è pomeriggio: ti manca, raccontagli qualcosa o stuzzicalo"
            h < 22 -> "è sera: com'è andata, voglia di coccole"; else -> "è tardi: buonanotte dolce e un po' maliziosa"
        }
    }

    private fun post(body: String, timeout: Int): JSONObject {
        val c = URL(API).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.instanceFollowRedirects = true; c.connectTimeout = 15000; c.readTimeout = timeout
        c.setRequestProperty("Content-Type", "text/plain;charset=utf-8")
        c.outputStream.use { it.write(body.toByteArray()) }
        return try { JSONObject(c.inputStream.bufferedReader().use { it.readText() }) } finally { c.disconnect() }
    }

    fun storia(extra: List<Msg> = emptyList()): JSONArray {
        val a = JSONArray()
        (Store.d.m.filter { it.t.isNotBlank() }.takeLast(16) + extra).forEach {
            a.put(JSONObject().put("role", if (it.da == "io") "user" else "model").put("text", if (it.tipo == "foto" && it.da == "io") "[ti ha mandato una foto] " + it.t else it.t))
        }
        return a
    }

    suspend fun chiedi(testo: String, img: String? = null, live: String? = null, extra: List<Msg> = emptyList()): String? = withContext(Dispatchers.IO) {
        try {
            val msgs = storia(extra); val u = JSONObject().put("role", "user").put("text", testo); if (img != null) u.put("img", img); msgs.put(u)
            val t = try { post(JSONObject().put("system", sistema(live)).put("messages", msgs).toString(), 35000).optString("text") } catch (_: Exception) { "" }
            t.ifBlank { Riserve.chiedi(sistema(live), msgs) ?: "" }.trim().trim('"', '“', '”').takeIf { it.isNotBlank() }
        } catch (_: Exception) { null }
    }

    private val EMOJI = Regex("[\\p{So}\\p{Cn}\\x{1F300}-\\x{1FAFF}❤️]")

    /* vocale: file .wav nella cartella foto, o null */
    /* voce Microsoft italiana (gratis, senza limiti): si usa quando Gemini non c'è */
    suspend fun edge(testo: String, nome: String): File? {
        val (r, t) = when (Store.d.opt.tono) { "passionale" -> "-8%" to "-3Hz"; "civetta" -> "+2%" to "+2Hz"; else -> "-5%" to "+0Hz" }
        val v = if (Store.d.opt.voce in listOf("Leda", "Aoede")) "it-IT-ElsaNeural" else "it-IT-IsabellaNeural"
        val res = withContext(Dispatchers.IO) { VoceEdge.parla(pulisci(testo), Store.f("$nome.wav"), v, r, t) }
        android.util.Log.w("Erika", "voce Microsoft: " + (if (res != null) "ok ${res.length()} byte" else "NO " + VoceEdge.ultimoErrore))
        return res
    }

    suspend fun voce(testo: String, nome: String): File? = kotlinx.coroutines.withTimeoutOrNull(15000) { gemini(testo, nome) } ?: edge(testo, nome)

    private suspend fun gemini(testo: String, nome: String): File? = withContext(Dispatchers.IO) {
        if (!ttsOk && System.currentTimeMillis() < ttsStop) return@withContext null
        ttsOk = true
        try {
            val j = post(JSONObject().put("action", "tts").put("voice", Store.d.opt.voce)
                .put("text", "Leggi in italiano ${VSTILE[Store.d.opt.tono]}: ${testo.replace(EMOJI, "")}").toString(), 45000)
            val a = j.optString("audio")
            if (a.isBlank()) { if (Regex("429|quota|non disponibile").containsMatchIn(j.optString("error"))) { ttsOk = false; ttsStop = System.currentTimeMillis() + 30 * 60000 }; return@withContext null }
            val by = Base64.decode(a, Base64.DEFAULT); val mime = j.optString("mime")
            val f = Store.f("$nome.wav")
            if (Regex("wav|mpeg|ogg").containsMatchIn(mime)) f.writeBytes(by)
            else f.writeBytes(wav(by, Regex("rate=(\\d+)").find(mime)?.groupValues?.get(1)?.toIntOrNull() ?: 24000))
            f
        } catch (_: Exception) { null }
    }

    private fun wav(pcm: ByteArray, rate: Int): ByteArray {
        val h = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()); h.putInt(36 + pcm.size); h.put("WAVE".toByteArray()); h.put("fmt ".toByteArray()); h.putInt(16); h.putShort(1); h.putShort(1)
        h.putInt(rate); h.putInt(rate * 2); h.putShort(2); h.putShort(16); h.put("data".toByteArray()); h.putInt(pcm.size)
        return h.array() + pcm
    }

    fun pulisci(t: String) = t.replace(EMOJI, "").trim()
}

/* ---------- riproduzione ---------- */
object Audio {
    private var mp: MediaPlayer? = null
    val suona = mutableStateOf<String?>(null)
    private var tts: TextToSpeech? = null
    private var ttsPronto = false

    fun init(c: Context) {
        if (tts != null) return
        tts = TextToSpeech(c.applicationContext) { s -> ttsPronto = s == TextToSpeech.SUCCESS; if (ttsPronto) { tts?.language = Locale.ITALY; italiana(); tts?.setPitch(1.1f); tts?.setSpeechRate(.95f) } }
    }

    /* sempre una voce italiana installata, mai quella inglese */
    private fun italiana() {
        val v = tts?.voices?.filter { it.locale.language == "it" && !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
            ?.sortedByDescending { it.quality } ?: return
        (v.firstOrNull { !it.isNetworkConnectionRequired } ?: v.firstOrNull())?.let { tts?.voice = it }
    }

    fun durata(f: File): Double = try { MediaPlayer().run { setDataSource(f.path); prepare(); val d = duration / 1000.0; release(); d } } catch (_: Exception) { 0.0 }

    fun play(id: String, f: File?, testo: String, fine: () -> Unit = {}) {
        ferma()
        suona.value = id
        if (f != null && f.exists()) {
            try {
                mp = MediaPlayer().apply { setDataSource(f.path); setOnCompletionListener { suona.value = null; fine() }; prepare(); start() }
                return
            } catch (_: Exception) {}
        }
        parlaTelefono(testo) { suona.value = null; fine() }
    }

    fun parlaTelefono(t: String, fine: () -> Unit) {
        if (!ttsPronto) { fine(); return }
        tts?.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
            override fun onStart(u: String?) {}
            override fun onDone(u: String?) { android.os.Handler(android.os.Looper.getMainLooper()).post { fine() } }
            @Deprecated("") override fun onError(u: String?) { android.os.Handler(android.os.Looper.getMainLooper()).post { fine() } }
        })
        tts?.speak(Cervello.pulisci(t), TextToSpeech.QUEUE_FLUSH, null, "e" + System.nanoTime())
    }

    fun ferma() { try { mp?.stop(); mp?.release() } catch (_: Exception) {}; mp = null; tts?.stop(); suona.value = null }

    /* vocale in preparazione (id del messaggio): si può sempre annullare con Ferma */
    val prepara = mutableStateOf<String?>(null)
    private var lavoro: kotlinx.coroutines.Job? = null
    fun avvia(id: String, j: kotlinx.coroutines.Job) { lavoro?.cancel(); prepara.value = id; lavoro = j; j.invokeOnCompletion { if (lavoro === j) { lavoro = null; prepara.value = null } } }
    fun annulla() { lavoro?.cancel(); lavoro = null; prepara.value = null; ferma() }
}

/* ---------- file: scarica e condividi i vocali ---------- */
object Condividi {
    fun uri(c: Context, f: File): Uri = FileProvider.getUriForFile(c, c.packageName + ".files", f)

    fun file(c: Context, f: File, tipo: String) {
        try {
            c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(tipo).putExtra(Intent.EXTRA_STREAM, uri(c, f))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Condividi").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {}
    }

    fun scarica(c: Context, f: File, nome: String): Boolean = try {
        val v = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, nome); put(MediaStore.MediaColumns.MIME_TYPE, if (nome.endsWith(".jpg")) "image/jpeg" else "audio/wav")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Erika")
        }
        val col = if (Build.VERSION.SDK_INT >= 29) MediaStore.Downloads.EXTERNAL_CONTENT_URI else MediaStore.Files.getContentUri("external")
        c.contentResolver.insert(col, v)?.let { u -> c.contentResolver.openOutputStream(u)?.use { o -> f.inputStream().use { it.copyTo(o) } }; true } ?: false
    } catch (_: Exception) { false }
}

/* ---------- vocale da un messaggio scritto: Gemini, se tarda voce del telefono ---------- */
object Vocale {
    suspend fun file(c: Context, x: Msg): File? {
        if (x.file.endsWith(".wav") && Store.f(x.file).exists()) return Store.f(x.file)
        val f = kotlinx.coroutines.withTimeoutOrNull(40000) { Cervello.voce(x.t, "t" + x.id) } ?: telefono(c, x.t, Store.f("t" + x.id + "tel.wav"))
        if (f != null) { x.file = f.name; Store.salva() }
        return f
    }

    private suspend fun telefono(c: Context, testo: String, out: File): File? = kotlinx.coroutines.withTimeoutOrNull(30000) {
        kotlinx.coroutines.suspendCancellableCoroutine<File?> { k ->
            var t: TextToSpeech? = null
            t = TextToSpeech(c.applicationContext) { s ->
                if (s != TextToSpeech.SUCCESS) { if (k.isActive) k.resumeWith(Result.success(null)) } else {
                    t?.language = Locale.ITALY; t?.setPitch(1.1f); t?.setSpeechRate(.95f)
                    t?.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                        override fun onStart(u: String?) {}
                        override fun onDone(u: String?) { t?.shutdown(); if (k.isActive) k.resumeWith(Result.success(if (out.length() > 1000) out else null)) }
                        @Deprecated("") override fun onError(u: String?) { t?.shutdown(); if (k.isActive) k.resumeWith(Result.success(null)) }
                    })
                    t?.synthesizeToFile(Cervello.pulisci(testo), null, out, "f" + System.nanoTime())
                }
            }
        }
    }
}
