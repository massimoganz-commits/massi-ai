package com.massi.scatto

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.FileProvider
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/* ---------- AI: Gemini con la chiave dell'utente, altrimenti il server di Massi ---------- */
object Gemini {
    private const val PONTE = "https://script.google.com/macros/s/AKfycbzNr8BLuo6R9ZnzbLGjiKsYBriw5ErPTgHVBBRxpXmL2ogCh-hPzUisDchDRVBD9XAS/exec"

    const val PROMPT = "Sei un fotografo professionista e giudice di concorsi MOLTO SEVERO. Giudica la foto come la giudicherebbe un esperto, non essere gentile. " +
        "Scala: 1-3 foto da buttare (mossa, sfocata, storta, scura, soggetto tagliato, inquadratura a caso, foto accidentale, pavimento, tasca, dito davanti); 4-5 scarsa; 6 discreta; 7 buona; 8 ottima; 9-10 eccezionale. " +
        "Una normale foto da telefono senza nulla di speciale vale 5-6. \"tenere\" è true solo se vale la pena conservarla. Analizza a fondo questa foto e rispondi SOLO con JSON valido, in italiano, con questi campi:\n" +
        "{\"voto\":numero da 1 a 10 con un decimale,\"giudizio\":\"2-3 frasi di giudizio complessivo\",\"soggetto\":\"cosa ritrae\",\"esposizione\":\"valutazione\",\"messa_a_fuoco\":\"valutazione\"," +
        "\"composizione\":\"regola dei terzi, linee, equilibrio, inquadratura\",\"luce\":\"qualità e direzione della luce\",\"colori\":\"bilanciamento del bianco, saturazione, armonia\",\"occhi_chiusi\":true/false/null," +
        "\"problemi\":[\"elenco difetti concreti\"],\"punti_forti\":[\"elenco\"],\"consigli\":[\"consigli pratici per migliorarla o per lo scatto successivo\"]," +
        "\"probabilita_ai\":numero 0-100 che sia generata o pesantemente modificata con l'AI,\"motivi_ai\":\"indizi trovati (mani, testo, texture, luci incoerenti) o perché sembra reale\",\"tenere\":true/false}"

    const val SOC = "Sei un social media manager esperto di fotografia. Prepara la pubblicazione di questa foto e rispondi SOLO con JSON valido in italiano:\n" +
        "{\"titolo\":\"titolo breve e d'effetto\",\"instagram\":\"didascalia Instagram di 2-4 frasi, coinvolgente, con una domanda finale per i commenti e qualche emoji\"," +
        "\"facebook\":\"testo per Facebook più discorsivo, 3-5 frasi\",\"tiktok\":\"testo breve per TikTok o Reel\",\"hashtag\":[\"15 hashtag pertinenti, misti tra popolari e di nicchia, anche in italiano, senza #\"]," +
        "\"orario\":\"giorno e fascia oraria consigliati per pubblicare e perché, in una frase\",\"formato\":\"formato consigliato (es. 4:5 per Instagram) e come ritagliarla\"}\n" +
        "Non inventare luoghi o persone che non si vedono: se non sai dov'è, non dirlo."

    var ultimoErrore = ""

    private fun post(url: String, body: String, headers: Map<String, String> = emptyMap(), timeout: Int = 70000): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.instanceFollowRedirects = true
        c.connectTimeout = 15000; c.readTimeout = timeout
        c.setRequestProperty("Content-Type", if (headers.isEmpty()) "text/plain;charset=utf-8" else "application/json")
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        c.outputStream.use { it.write(body.toByteArray()) }
        return try {
            if (c.responseCode >= 400) throw Exception("HTTP ${c.responseCode}")
            c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    private fun json(t: String): String { val a = t.indexOf('{'); val b = t.lastIndexOf('}'); if (a < 0 || b <= a) throw Exception("risposta non leggibile"); return t.substring(a, b + 1) }

    /* ritorna il testo JSON prodotto dal modello */
    suspend fun conFoto(prompt: String, img: String): String? = withContext(Dispatchers.IO) {
        val chiave = Store.d.chiave.trim()
        if (chiave.isNotEmpty()) {
            for (m in listOf("gemini-flash-latest", "gemini-flash-lite-latest")) try {
                val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", JSONArray()
                    .put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", img)))
                    .put(JSONObject().put("text", prompt)))))
                    .put("generationConfig", JSONObject().put("temperature", 0.6).put("responseMimeType", "application/json")).toString()
                val r = JSONObject(post("https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent", body, mapOf("x-goog-api-key" to chiave)))
                val parts = r.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
                val t = (0 until parts.length()).map { parts.getJSONObject(it) }.filter { !it.optBoolean("thought") }.joinToString("") { it.optString("text") }
                return@withContext json(t)
            } catch (e: Exception) { ultimoErrore = "Gemini ($m): ${e.message}" }
        }
        try {
            val m = JSONObject().put("role", "user").put("text", prompt).put("img", img)
            val body = JSONObject().put("json", true).put("system", "Sei un fotografo professionista esperto. Rispondi in italiano.").put("messages", JSONArray().put(m)).toString()
            val t = JSONObject(post(PONTE, body)).optString("text")
            if (t.isBlank()) throw Exception("nessuna risposta")
            json(t.replace("```json", "").replace("```", ""))
        } catch (e: Exception) {
            ultimoErrore = "Server AI: ${e.message}"
            Riserve.chiedi("Sei un fotografo professionista esperto. Rispondi in italiano.", JSONArray().put(JSONObject().put("role", "user").put("text", prompt).put("img", img)), true, 60000)?.also { ultimoErrore = "" }
        }
    }

    suspend fun analizza(b: Bitmap): Ai? = conFoto(PROMPT, Img.base64(b))?.let { try { Gson().fromJson(it, Ai::class.java) } catch (_: Exception) { null } }
    suspend fun social(b: Bitmap): Social? = conFoto(SOC, Img.base64(b))?.let { try { Gson().fromJson(it, Social::class.java) } catch (_: Exception) { null } }
}

/* ---------- salvataggio in galleria e condivisione ---------- */
object File2 {
    fun salvaInGalleria(c: Context, b: Bitmap, nome: String): Uri? = try {
        val v = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$nome.jpg"); put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Scatto")
        }
        val u = c.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v)
        u?.let { c.contentResolver.openOutputStream(it)?.use { o -> b.compress(Bitmap.CompressFormat.JPEG, 95, o) } }
        u
    } catch (_: Exception) { null }

    fun perCondividere(c: Context, b: Bitmap, nome: String): Uri {
        val f = File(c.cacheDir, "$nome.jpg"); Img.jpeg(b, f, 92)
        return FileProvider.getUriForFile(c, c.packageName + ".files", f)
    }

    fun condividi(c: Context, uris: List<Uri>, testo: String = "") {
        val i = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
        else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        i.type = "image/jpeg"; if (testo.isNotBlank()) i.putExtra(Intent.EXTRA_TEXT, testo)
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try { c.startActivity(Intent.createChooser(i, "Condividi").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
    }
}

/* ---------- lavoro in corso (analisi di tante foto) ---------- */
object Lavoro {
    val attivo = mutableStateOf(false)
    val testo = mutableStateOf("")
    val pct = mutableStateOf(0f)
    @Volatile var ferma = false
}
