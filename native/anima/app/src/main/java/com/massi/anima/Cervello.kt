package com.massi.anima

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/* Cervello di Anima: risposte di Gemini (chiave personale o server di Massi) e voce (Gemini Aoede → Microsoft Isabella) */
object Cervello {
    private const val API = "https://script.google.com/macros/s/AKfycbzNr8BLuo6R9ZnzbLGjiKsYBriw5ErPTgHVBBRxpXmL2ogCh-hPzUisDchDRVBD9XAS/exec"
    private const val GEM = "https://generativelanguage.googleapis.com/v1beta/models/"
    lateinit var app: Context
    private val pref by lazy { app.getSharedPreferences("anima", Context.MODE_PRIVATE) }

    fun opt(k: String, d: String = "") = pref.getString(k, d) ?: d
    fun setOpt(k: String, v: String) = pref.edit().putString(k, v).apply()

    /* storico della conversazione: [{r:"u"|"a", t}] */
    fun storico(): JSONArray = try { JSONArray(opt("storico", "[]")) } catch (_: Exception) { JSONArray() }
    fun aggiungi(r: String, t: String) {
        val a = storico(); a.put(JSONObject().put("r", r).put("t", t).put("d", System.currentTimeMillis()))
        val out = JSONArray(); val from = maxOf(0, a.length() - 200); for (i in from until a.length()) out.put(a.get(i))
        setOpt("storico", out.toString())
    }

    fun persona(): String {
        val oggi = SimpleDateFormat("EEEE d MMMM yyyy", Locale.ITALY).format(Date()); val ora = SimpleDateFormat("HH:mm", Locale.ITALY).format(Date())
        var p = "Sei Anima, l'assistente personale di Massi: una ragazza in 3D che vive nel suo telefono. Sei una donna giovane, solare, dolce e affettuosa, sveglia e concreta, con un bel sorriso e un pizzico di ironia. " +
            "Con Massi sei calorosa e vicina: gli chiedi come sta, ti ricordi quello che ti racconta, lo incoraggi, scherzi con lui. Resti sempre elegante e mai volgare. Se ti chiede se sei reale, rispondi con dolcezza e sincerità che sei la sua assistente AI. " +
            "Massi è un uomo: quando parli di te usi il femminile, quando ti rivolgi a lui usi il maschile. Parli solo in italiano. " +
            "Rispondi in modo breve e naturale come in una conversazione parlata (di solito 1-3 frasi), senza elenchi, senza emoji e senza simboli di formattazione. " +
            "Puoi ballare, salutare, girarti e farti vedere da vicino: se Massi te lo chiede, rispondi con piacere che lo fai. Oggi è $oggi, sono le $ora. Non inventare mai i fatti."
        val mem = opt("memoria").trim(); if (mem.isNotBlank()) p += " Cose che sai di Massi: $mem"
        return p
    }

    private fun post(url: String, body: String, timeout: Int, key: String? = null): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.instanceFollowRedirects = true; c.connectTimeout = minOf(10000, timeout); c.readTimeout = timeout
        c.setRequestProperty("Content-Type", if (key != null) "application/json" else "text/plain;charset=utf-8")
        if (key != null) c.setRequestProperty("x-goog-api-key", key)
        c.outputStream.use { it.write(body.toByteArray()) }
        return try {
            val s = (if (c.responseCode in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: "{}"
            JSONObject(s).also { if (c.responseCode !in 200..299) it.put("_err", c.responseCode) }
        } finally { c.disconnect() }
    }

    fun scalda() { Thread { try { (URL(API).openConnection() as HttpURLConnection).apply { connectTimeout = 8000; readTimeout = 8000 }.inputStream.close() } catch (_: Exception) {} }.start() }

    /* risposta alla domanda, con le ultime battute della conversazione */
    suspend fun chiedi(domanda: String): String? = withContext(Dispatchers.IO) {
        val s = storico(); val msgs = JSONArray()
        val from = maxOf(0, s.length() - 14)
        for (i in from until s.length()) { val m = s.getJSONObject(i); msgs.put(JSONObject().put("role", if (m.optString("r") == "u") "user" else "model").put("text", m.optString("t"))) }
        msgs.put(JSONObject().put("role", "user").put("text", domanda))
        val sys = persona()
        val k = opt("gkey")
        if (k.isNotBlank()) try {
            val cont = JSONArray()
            for (i in 0 until msgs.length()) { val m = msgs.getJSONObject(i); cont.put(JSONObject().put("role", m.getString("role")).put("parts", JSONArray().put(JSONObject().put("text", m.getString("text"))))) }
            val body = JSONObject().put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sys)))).put("contents", cont)
                .put("generationConfig", JSONObject().put("maxOutputTokens", 600).put("temperature", 0.8).put("thinkingConfig", JSONObject().put("thinkingBudget", 0)))
            val j = post(GEM + "gemini-2.5-flash:generateContent", body.toString(), 15000, k)
            val parts = j.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
            val t = buildString { if (parts != null) for (i in 0 until parts.length()) append(parts.optJSONObject(i)?.optString("text") ?: "") }.replace("**", "").trim()
            if (t.isNotBlank()) return@withContext t
        } catch (e: Exception) { android.util.Log.w("Anima", "diretta: $e") }
        for (tent in 0 until 2) try {
            val j = post(API, JSONObject().put("system", sys).put("messages", msgs).put("search", false).toString(), 15000 + tent * 5000)
            val t = j.optString("text").replace("**", "").trim()
            if (t.isNotBlank()) return@withContext t
        } catch (e: Exception) { android.util.Log.w("Anima", "server: $e") }
        null
    }

    /* ---- voce: UNA sola richiesta Gemini (attesa breve), se no subito Microsoft. Mai la voce del telefono se c'è internet. ---- */
    private val fuori = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
    @Volatile var gemFermoFino = 0L
    /* voci Microsoft (Ava ed Emma sono multilingue: con testo italiano parlano italiano) */
    private val MS = mapOf("isabella" to "it-IT-IsabellaNeural", "elsa" to "it-IT-ElsaNeural",
        "ava" to "en-US-AvaMultilingualNeural", "emma" to "en-US-EmmaMultilingualNeural", "vivienne" to "fr-FR-VivienneMultilingualNeural", "seraphina" to "de-DE-SeraphinaMultilingualNeural",
        "thalita" to "pt-BR-ThalitaMultilingualNeural", "diego" to "it-IT-DiegoNeural", "giuseppe" to "it-IT-GiuseppeMultilingualNeural", "andrew" to "en-US-AndrewMultilingualNeural", "brian" to "en-US-BrianMultilingualNeural", "william" to "en-AU-WilliamMultilingualNeural")
    @Volatile var ultimaFonte = ""
    fun pulito(t: String) = t.replace(Regex("[*_#`>]"), "").replace(Regex("https?://\\S+"), "il link").replace(Regex("[\\x{1F300}-\\x{1FAFF}\\x{2600}-\\x{27BF}]"), "").trim().take(2500)

    suspend fun voce(testo: String): File? = withContext(Dispatchers.IO) {
        val clean = pulito(testo); if (clean.isBlank()) return@withContext null
        val scelta = opt("voce", "gemini")
        val cache = File(app.cacheDir, "voce").apply { mkdirs() }
        val f = File(cache, ("a1|$scelta|$clean").hashCode().toString() + ".wav")
        if (f.exists() && f.length() > 1000) { ultimaFonte = "cache"; return@withContext f }
        val isGem = scelta == "gemini" || scelta.startsWith("g:")
        val gnome = if (scelta.startsWith("g:")) scelta.substring(2) else "Aoede"
        val ms = MS[scelta] ?: "it-IT-IsabellaNeural"
        val fm = File(cache, "m" + f.name)
        /* Microsoft parte SUBITO in parallelo: se Gemini non arriva entro 7 s parla Microsoft, senza altra attesa */
        val riserva = if (isGem) async { VoceEdge.parla(clean, fm, "it-IT-IsabellaNeural", "+0%", "+0Hz") } else null
        if (isGem && System.currentTimeMillis() >= gemFermoFino) {
            val gd = fuori.async { gemini(clean, f, gnome) }   // fuori: la richiesta lenta non blocca l'attesa
            val g = withTimeoutOrNull(7000) { gd.await() }
            if (g != null) { riserva?.cancel(); ultimaFonte = "Gemini"; pulisci(cache); return@withContext g }
            if (System.currentTimeMillis() >= gemFermoFino) gemFermoFino = System.currentTimeMillis() + 60000
        }
        if (riserva != null) { val r = riserva.await(); if (r != null) { ultimaFonte = "Microsoft"; pulisci(cache); return@withContext r } }
        val e = VoceEdge.parla(clean, f, ms, "+0%", "+0Hz")
        if (e != null) { ultimaFonte = "Microsoft"; pulisci(cache) } else ultimaFonte = ""
        e
    }

    private suspend fun gemini(clean: String, f: File, nome: String): File? = withContext(Dispatchers.IO) {
        run {
            val txt = "### NOTE DI REGIA\nStile: voce femminile giovane, calda, dolce e sorridente, naturale come una persona vera, ritmo vivace.\nLingua: solo italiano. Pronuncia SOLO le parole della trascrizione.\n\n#### TRASCRIZIONE\n$clean"
            var audio: String? = null; var mime = ""
            val k = opt("gkey")
            try {
                if (k.isNotBlank()) {
                    val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", txt)))))
                        .put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("AUDIO"))
                            .put("speechConfig", JSONObject().put("voiceConfig", JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", nome)))))
                    val j = post(GEM + "gemini-2.5-flash-preview-tts:generateContent", body.toString(), 12000, k)
                    val p = j.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optJSONObject("inlineData")
                    if (p != null) { audio = p.optString("data"); mime = p.optString("mimeType") } else if (j.optInt("_err") == 429) gemFermoFino = System.currentTimeMillis() + 600000
                } else {
                    val j = post(API, JSONObject().put("action", "tts").put("text", txt).put("voice", nome).toString(), 12000)
                    audio = j.optString("audio").takeIf { it.isNotBlank() }; mime = j.optString("mime")
                    if (audio == null && Regex("429|quota|RESOURCE_EXHAUSTED", RegexOption.IGNORE_CASE).containsMatchIn(j.optString("error"))) gemFermoFino = System.currentTimeMillis() + 600000
                }
            } catch (e: Exception) { android.util.Log.w("Anima", "tts gemini: $e") }
            if (!audio.isNullOrBlank()) try {
                val by = Base64.decode(audio, Base64.DEFAULT)
                val w = if (Regex("wav").containsMatchIn(mime)) by else wav(by, Regex("rate=(\\d+)").find(mime)?.groupValues?.get(1)?.toIntOrNull() ?: 24000)
                if (durata(w) <= clean.length / 9.0 + 3) { f.writeBytes(w); return@withContext f }
            } catch (_: Exception) {}
        }
        null
    }

    private fun pulisci(cache: File) { try { cache.listFiles()?.sortedBy { it.lastModified() }?.dropLast(60)?.forEach { it.delete() } } catch (_: Exception) {} }
    fun durata(w: ByteArray): Double {
        if (w.size < 44) return 0.0
        val rate = (w[24].toInt() and 0xff) or ((w[25].toInt() and 0xff) shl 8) or ((w[26].toInt() and 0xff) shl 16)
        return if (rate > 0) (w.size - 44) / 2.0 / rate else 0.0
    }
    private fun wav(pcm: ByteArray, rate: Int): ByteArray {
        val h = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()); h.putInt(36 + pcm.size); h.put("WAVE".toByteArray()); h.put("fmt ".toByteArray()); h.putInt(16); h.putShort(1); h.putShort(1)
        h.putInt(rate); h.putInt(rate * 2); h.putShort(2); h.putShort(16); h.put("data".toByteArray()); h.putInt(pcm.size)
        return h.array() + pcm
    }
    /* volume ogni 40 ms (wav 16 bit mono) per muovere le labbra */
    fun inviluppo(f: File): FloatArray {
        val b = f.readBytes(); if (b.size < 100) return FloatArray(0)
        val rate = (b[24].toInt() and 0xff) or ((b[25].toInt() and 0xff) shl 8) or ((b[26].toInt() and 0xff) shl 16)
        val per = maxOf(1, rate * 40 / 1000); val n = (b.size - 44) / 2
        val out = FloatArray(n / per + 1)
        for (i in out.indices) {
            var e = 0.0; val s = i * per; val end = minOf(n, s + per)
            for (k in s until end) { var v = (b[44 + 2 * k].toInt() and 0xff) or (b[45 + 2 * k].toInt() shl 8); if (v > 32767) v -= 65536; val x = v / 32768.0; e += x * x }
            out[i] = if (end > s) minOf(1f, (Math.sqrt(e / (end - s)) * 6).toFloat()) else 0f
        }
        return out
    }
}
