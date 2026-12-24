package com.massi.melodia

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import android.util.Log
import androidx.compose.runtime.mutableIntStateOf
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/* Una canzone: stessi campi della versione web, l'audio sta in un file. */
data class Song(
    var id: String = "", var t: Long = 0, var title: String = "", var lyrics: String = "",
    var genre: String = "", var voice: String = "", var lang: String? = "", var dur: Int = 0, var desc: String? = "",
    var file: String = "", var mime: String = "audio/wav", var voc: String? = null, var bgm: String? = null,
)

class Errore(msg: String, val quota: Boolean = false) : Exception(msg)

object Store {
    lateinit var dir: File
    lateinit var p: SharedPreferences
    private lateinit var lista: File
    val ver = mutableIntStateOf(0)
    var songs: MutableList<Song> = mutableListOf()

    fun init(c: Context) {
        Riserve.init(c)
        dir = File(c.filesDir, "canzoni").apply { mkdirs() }
        lista = File(c.filesDir, "canzoni.json")
        p = c.getSharedPreferences("melodia", Context.MODE_PRIVATE)
        songs = try {
            Gson().fromJson<MutableList<Song>>(lista.readText(), object : TypeToken<MutableList<Song>>() {}.type) ?: mutableListOf()
        } catch (_: Exception) { mutableListOf() }
        songs.removeAll { !f(it.file).exists() }
        ordina()
    }

    fun ordina() { songs.sortByDescending { it.t } }
    fun salva() {
        try { lista.writeText(Gson().toJson(songs)) } catch (e: Exception) { Log.w("Melodia", "salva: $e") }
        ver.intValue++
    }
    fun f(nome: String) = File(dir, nome)
    fun uid() = java.lang.Long.toString(System.currentTimeMillis(), 36) + (100..999).random()
    fun trova(id: String?) = songs.firstOrNull { it.id == id }

    fun aggiungi(s: Song) { songs.removeAll { it.id == s.id }; songs.add(s); ordina(); salva() }
    fun elimina(s: Song) {
        songs.removeAll { it.id == s.id }
        listOfNotNull(s.file, s.voc, s.bgm).forEach { f(it).delete() }
        salva()
    }

    fun estensione(mime: String) = if (mime.contains("mpeg") || mime.contains("mp3")) "mp3" else if (mime.contains("ogg")) "ogg" else if (mime.contains("mp4") || mime.contains("aac") || mime.contains("m4a")) "m4a" else "wav"

    fun salvaAudio(id: String, dati: ByteArray, mime: String, suffisso: String = ""): String {
        val nome = id + suffisso + "." + estensione(mime)
        f(nome).writeBytes(dati); return nome
    }

    /* impostazioni (stesse chiavi del web) */
    var tok: String get() = p.getString("tok", "") ?: ""; set(v) { p.edit().putString("tok", v).apply() }
    var gn: String get() = p.getString("gn", "Pop") ?: "Pop"; set(v) { p.edit().putString("gn", v).apply() }
    var vi: Int get() = p.getInt("v", 0).coerceIn(0, VOC.size - 1); set(v) { p.edit().putInt("v", v).apply() }
    var di: Int get() = p.getInt("d", 1).coerceIn(0, DUR.size - 1); set(v) { p.edit().putInt("d", v).apply() }
    var li: Int get() = p.getInt("lang", 0).coerceIn(0, LANG.size - 1); set(v) { p.edit().putInt("lang", v).apply() }
    var rep: Boolean get() = p.getBoolean("rep", false); set(v) { p.edit().putBoolean("rep", v).apply() }
    var eng: String get() = p.getString("eng", "free") ?: "free"; set(v) { p.edit().putString("eng", v).apply() }
    var pcode: String get() = p.getString("pcode", "") ?: ""; set(v) { p.edit().putString("pcode", v).apply() }
    var pcred: Int get() = p.getInt("pcred", -1); set(v) { p.edit().putInt("pcred", v).apply() }
    var fn: Int get() = p.getInt("fn", -1); set(v) { p.edit().putInt("fn", v).apply() }
    var migrato: Boolean get() = p.getBoolean("migrato", false); set(v) { p.edit().putBoolean("migrato", v).apply() }
    var grec: List<String>
        get() = (p.getString("grec", "") ?: "").split("|").filter { it.isNotBlank() }
        set(v) { p.edit().putString("grec", v.joinToString("|")).apply() }

    fun gen(): Gen = GEN.firstOrNull { it.n == gn } ?: GEN[0]
    fun lingua(): Lingua = LANG[li]
    fun scegliGenere(n: String) { gn = n; grec = (listOf(n) + grec.filter { it != n }).take(6); ver.intValue++ }
}

fun pretty(t: String?): String = (t ?: "")
    .replace(Regex("\\[verse[^\\]]*\\]", RegexOption.IGNORE_CASE), "— Strofa —")
    .replace(Regex("\\[chorus[^\\]]*\\]", RegexOption.IGNORE_CASE), "— Ritornello —")
    .replace(Regex("\\[bridge[^\\]]*\\]", RegexOption.IGNORE_CASE), "— Ponte —")
    .replace(Regex("\\[intro[^\\]]*\\]", RegexOption.IGNORE_CASE), "— Intro —")
    .replace(Regex("\\[outro[^\\]]*\\]", RegexOption.IGNORE_CASE), "— Finale —")
    .replace(Regex("\\[instrumental\\]", RegexOption.IGNORE_CASE), "(Brano strumentale, senza testo)").trim()

/* Tutto quello che passa da internet: testo (Gemini), musica (ACE-Step su Hugging Face), Pro (Lyria), separazione voce/musica. */
object Rete {
    const val BRIDGE = "https://script.google.com/macros/s/AKfycbzNr8BLuo6R9ZnzbLGjiKsYBriw5ErPTgHVBBRxpXmL2ogCh-hPzUisDchDRVBD9XAS/exec"
    const val SPACE = "https://victor-ace-step-jam.hf.space"
    data class Sep(val url: String, val api: String, val extra: List<String>)
    val SEP = listOf(Sep("https://mcuo-vocal-separation.hf.space", "separate", listOf("BS-RoFormer")),
        Sep("https://tsi-org-music-separation-pixio.hf.space", "inference", listOf()))

    private fun conn(url: String, timeout: Int): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 20000; c.readTimeout = timeout; c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "Melodia/2.0 (app di Massi)")
        val t = Store.tok
        if (t.isNotBlank() && url.contains("hf.space")) c.setRequestProperty("Authorization", "Bearer $t")
        return c
    }

    fun bridge(o: JSONObject, timeout: Int = 60000): JSONObject {
        val c = conn(BRIDGE, timeout)
        c.requestMethod = "POST"; c.doOutput = true
        c.setRequestProperty("Content-Type", "text/plain;charset=utf-8")
        c.outputStream.use { it.write(o.toString().toByteArray()) }
        return try {
            val s = (if (c.responseCode in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: "{}"
            JSONObject(s)
        } finally { c.disconnect() }
    }

    private fun getText(url: String): String { val c = conn(url, 30000); return try { c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() } }
    private fun getBytes(url: String): ByteArray {
        if (url.startsWith("data:")) return Base64.decode(url.substringAfter(","), Base64.DEFAULT)
        val c = conn(url, 120000)
        return try { if (c.responseCode !in 200..299) throw Errore("file ${c.responseCode}"); c.inputStream.use { it.readBytes() } } finally { c.disconnect() }
    }
    private fun postJson(url: String, o: JSONObject): Int {
        val c = conn(url, 30000); c.requestMethod = "POST"; c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json")
        c.outputStream.use { it.write(o.toString().toByteArray()) }
        return try { c.responseCode.also { try { c.inputStream.close() } catch (_: Exception) {} } } finally { c.disconnect() }
    }

    suspend fun scriviTesto(desc: String, g: Gen, voce: String, d: Int): Pair<String, String> = withContext(Dispatchers.IO) {
        val righe = if (d <= 30) "una strofa breve e un ritornello" else if (d <= 60) "una strofa e un ritornello" else if (d <= 90) "due strofe e un ritornello ripetuto" else "due strofe, un ritornello ripetuto e un bridge"
        val system = "Sei un paroliere bravissimo e madrelingua. Scrivi il testo di una canzone interamente in ${Store.lingua().it} (scritto correttamente, nell'alfabeto di quella lingua), il titolo invece in italiano, genere ${g.n}, ${if (voce == "Strumentale") "senza voce" else "da cantare"}, durata circa $d secondi: $righe. Versi brevi, rime semplici, orecchiabile. Rispondi SOLO con JSON valido, senza altro testo, in questo formato: {\"title\":\"titolo breve\",\"lyrics\":\"[verse]\\n...\\n\\n[chorus]\\n...\"}. Usa solo i tag [verse], [chorus], [bridge]."
        repeat(2) {
            try {
                val j = bridge(JSONObject().put("system", system).put("messages", JSONArray().put(JSONObject().put("role", "user").put("text", "Canzone su: $desc"))), 40000)
                leggiTesto(j.optString("text"))?.let { return@withContext it }
            } catch (e: Exception) { Log.w("Melodia", "testo: $e") }
        }
        Riserve.chiedi(system, JSONArray().put(JSONObject().put("role", "user").put("text", "Canzone su: $desc")), true)?.let { leggiTesto(it) }?.let { return@withContext it }
        throw Errore("Non riesco a scrivere il testo adesso: controlla la connessione e riprova.")
    }

    /* Gemini a volte sbaglia il JSON (es. "]}" in fondo): se non si legge, prendo titolo e testo a mano. */
    fun leggiTesto(t: String): Pair<String, String>? {
        val m = Regex("\\{[\\s\\S]*\\}").find(t)
        if (m != null) try {
            val o = JSONObject(m.value); val l = o.optString("lyrics")
            if (l.isNotBlank()) return o.optString("title", "Senza titolo").ifBlank { "Senza titolo" }.take(60) to l
        } catch (_: Exception) {}
        fun campo(k: String): String? = Regex("\"$k\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(t)?.groupValues?.get(1)
            ?.let { try { JSONObject("{\"x\":\"$it\"}").getString("x") } catch (_: Exception) { it.replace("\\n", "\n") } }
        val l = campo("lyrics")?.takeIf { it.isNotBlank() } ?: return null
        return (campo("title")?.ifBlank { null } ?: "Senza titolo").take(60) to l
    }

    /* Legge la coda di Gradio (eventi "data: {...}") finché la canzone è pronta. */
    private fun ascoltaCoda(base: String, sh: String, onp: (String) -> Unit): JSONObject {
        val c = conn("$base/gradio_api/queue/data?session_hash=$sh", 600000)
        c.setRequestProperty("Accept", "text/event-stream")
        try {
            c.inputStream.bufferedReader().use { r ->
                while (true) {
                    val line = r.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val m = try { JSONObject(line.substring(5).trim()) } catch (_: Exception) { continue }
                    when (m.optString("msg")) {
                        "estimation" -> if (m.optInt("rank", 0) > 0) onp("in coda: ${m.optInt("rank")} prima di te")
                        "process_starts" -> onp("start")
                        "process_completed" -> return m
                    }
                }
            }
        } finally { c.disconnect() }
        throw Errore("Il collegamento con il motore musicale si è interrotto. Riprova.")
    }

    private fun urlFile(base: String, o: Any?): String? = when (o) {
        is String -> o
        is JSONObject -> o.optString("url").takeIf { it.isNotBlank() && it != "null" } ?: o.optString("path").takeIf { it.isNotBlank() }?.let { "$base/gradio_api/file=$it" }
        else -> null
    }

    suspend fun musica(tags: String, lyrics: String, d: Int, onp: (String) -> Unit): Pair<ByteArray, String> = withContext(Dispatchers.IO) {
        var fn = Store.fn
        if (fn < 0) {
            val deps = JSONObject(getText("$SPACE/config")).optJSONArray("dependencies") ?: JSONArray()
            for (i in 0 until deps.length()) if (deps.getJSONObject(i).optString("api_name") == "generate") { fn = deps.getJSONObject(i).optInt("id", i); break }
            if (fn < 0) throw Errore("Il motore musicale è cambiato: riprova più tardi.")
        }
        val sh = java.lang.Long.toString((Math.random() * 1e15).toLong(), 36)
        val data = JSONArray().put(tags).put(lyrics).put(d).put(8).put(7).put(-1).put("").put(0.8)
        val code = postJson("$SPACE/gradio_api/queue/join", JSONObject().put("data", data).put("fn_index", fn).put("session_hash", sh).put("event_data", JSONObject.NULL).put("trigger_id", JSONObject.NULL))
        if (code !in 200..299) { if (code == 404 || code == 422) Store.fn = -1; throw Errore("Il motore musicale non risponde ($code). Riprova tra poco.") }
        val m = ascoltaCoda(SPACE, sh, onp)
        if (!m.optBoolean("success", false)) {
            val er = m.optJSONObject("output")?.optString("error")?.takeIf { it.isNotBlank() && it != "null" } ?: m.optString("title", "errore")
            if (er.contains("quota", true)) {
                val w = Regex("Try again in ([\\d:]+)").find(er)?.groupValues?.get(1)
                val quando = w?.let { " (si ricarica tra " + it.replace(Regex(":\\d+$"), "").replace(":", " ore e ") + " minuti)" } ?: ""
                throw Errore("Hai finito le canzoni gratis di oggi su Hugging Face$quando. " + (if (Store.tok.isBlank()) "Con la tua chiave gratuita di Hugging Face (⚙ in alto) ne fai di più." else ""), true)
            }
            throw Errore("Il motore musicale ha dato un errore: " + er.take(140))
        }
        val out = m.optJSONObject("output")?.optJSONArray("data")?.opt(0)
        val u = urlFile(SPACE, out) ?: throw Errore("Risposta inattesa dal motore musicale.")
        val mime = if (u.startsWith("data:")) u.substringAfter("data:").substringBefore(";") else if (u.endsWith(".mp3")) "audio/mpeg" else "audio/wav"
        val b = getBytes(u); if (b.size < 1000) throw Errore("Risposta inattesa dal motore musicale.")
        Store.fn = fn
        b to mime
    }

    suspend fun crediti(code: String): Int? = withContext(Dispatchers.IO) {
        try { val j = bridge(JSONObject().put("action", "credits").put("code", code)); if (j.has("credits") && !j.isNull("credits")) j.optInt("credits") else null } catch (_: Exception) { null }
    }

    suspend fun pro(tags: String, lyrics: String, d: Int): Pair<ByteArray, String> = withContext(Dispatchers.IO) {
        val c = Store.pcode; if (c.isBlank()) throw Errore("Per la qualità Pro serve un pacchetto o un codice Pro.")
        val inst = lyrics == "[instrumental]"
        val prompt = "Crea una canzone completa di circa ${maxOf(d, 60)} secondi. Stile: $tags. " + if (inst) "Solo strumentale, senza voce." else "Cantata in ${Store.lingua().it}, con pronuncia naturale, usando esattamente questo testo:\n\n$lyrics"
        val j = try { bridge(JSONObject().put("action", "lyria").put("code", c).put("prompt", prompt), 300000) } catch (_: Exception) { throw Errore("Il collegamento si è interrotto. Il credito non è stato usato: riprova.") }
        val a = j.optString("audio")
        if (a.isBlank()) {
            val er = j.optString("error", "errore")
            if (er.contains("finiti")) { Store.pcred = 0; throw Errore("Hai finito le canzoni Pro: ricarica per continuare.") }
            throw Errore("Pro non disponibile adesso (" + er.take(120) + "). Il credito ti è stato restituito.")
        }
        if (j.has("credits")) Store.pcred = j.optInt("credits")
        Base64.decode(a, Base64.DEFAULT) to (j.optString("mime").ifBlank { "audio/mpeg" })
    }

    /* Separazione voce / musica: prima BS-RoFormer, poi Demucs di riserva. */
    private fun separaUno(sp: Sep, file: File, mime: String, onp: (String) -> Unit): Pair<ByteArray, ByteArray> {
        val deps = JSONObject(getText(sp.url + "/config")).optJSONArray("dependencies") ?: JSONArray()
        var fn = -1
        for (i in 0 until deps.length()) if (deps.getJSONObject(i).optString("api_name") == sp.api) { fn = deps.getJSONObject(i).optInt("id", i); break }
        if (fn < 0) throw Errore("api")
        val ext = Store.estensione(mime)
        val bd = "----melodia" + System.currentTimeMillis()
        val c = conn(sp.url + "/gradio_api/upload", 180000); c.requestMethod = "POST"; c.doOutput = true
        c.setRequestProperty("Content-Type", "multipart/form-data; boundary=$bd")
        c.outputStream.use { o ->
            o.write("--$bd\r\nContent-Disposition: form-data; name=\"files\"; filename=\"canzone.$ext\"\r\nContent-Type: $mime\r\n\r\n".toByteArray())
            file.inputStream().use { it.copyTo(o) }
            o.write("\r\n--$bd--\r\n".toByteArray())
        }
        val path = try { if (c.responseCode !in 200..299) throw Errore("upload ${c.responseCode}"); JSONArray(c.inputStream.bufferedReader().readText()).getString(0) } finally { c.disconnect() }
        val fd = JSONObject().put("path", path).put("orig_name", "canzone.$ext").put("mime_type", mime).put("meta", JSONObject().put("_type", "gradio.FileData"))
        val data = JSONArray().put(fd); sp.extra.forEach { data.put(it) }
        val sh = java.lang.Long.toString((Math.random() * 1e15).toLong(), 36)
        val code = postJson(sp.url + "/gradio_api/queue/join", JSONObject().put("data", data).put("fn_index", fn).put("session_hash", sh).put("event_data", JSONObject.NULL).put("trigger_id", JSONObject.NULL))
        if (code !in 200..299) throw Errore("join $code")
        val m = ascoltaCoda(sp.url, sh) { s -> onp(if (s == "start") "separo voce e musica…" else s) }
        if (!m.optBoolean("success", false)) {
            val er = m.optJSONObject("output")?.optString("error")?.takeIf { it != "null" } ?: m.optString("title", "errore")
            throw Errore(er, er.contains("quota", true))
        }
        val d = m.optJSONObject("output")?.optJSONArray("data") ?: throw Errore("vuoto")
        val v = getBytes(urlFile(sp.url, d.opt(0)) ?: throw Errore("vuoto"))
        val b = getBytes(urlFile(sp.url, d.opt(1)) ?: throw Errore("vuoto"))
        if (v.size < 1000 || b.size < 1000) throw Errore("file vuoto")
        return v to b
    }

    suspend fun separa(s: Song, onp: (String) -> Unit): Song = withContext(Dispatchers.IO) {
        if (s.voc != null && s.bgm != null && Store.f(s.voc!!).exists() && Store.f(s.bgm!!).exists()) return@withContext s
        var last: Exception? = null
        for (sp in SEP) {
            try {
                onp("mi collego al separatore…")
                val (v, b) = separaUno(sp, Store.f(s.file), s.mime, onp)
                s.voc = Store.salvaAudio(s.id, v, "audio/wav", "-voce"); s.bgm = Store.salvaAudio(s.id, b, "audio/wav", "-musica")
                withContext(Dispatchers.Main) { Store.salva() }
                return@withContext s
            } catch (e: Exception) { Log.w("Melodia", "separa ${sp.url}: $e"); last = e; if ((e as? Errore)?.quota == true) break }
        }
        if ((last as? Errore)?.quota == true) {
            val w = Regex("Try again in ([\\d:]+)").find(last?.message ?: "")?.groupValues?.get(1)
            throw Errore("Hai finito i minuti gratis di oggi su Hugging Face" + (w?.let { " (si ricaricano tra $it)" } ?: "") + ". " + if (Store.tok.isNotBlank()) "Riprova più tardi." else "Metti la tua chiave Hugging Face (⚙ in alto).")
        }
        throw Errore("Il separatore voce/musica non risponde adesso. Riprova tra qualche minuto.")
    }

    @Suppress("unused") private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
