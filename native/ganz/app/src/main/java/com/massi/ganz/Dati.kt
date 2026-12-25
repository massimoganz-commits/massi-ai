package com.massi.ganz

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.mutableIntStateOf
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Azione(var l: String = "", var u: String = "")
/* r: user | model ; img: nome del file in /foto */
data class Msg(var r: String = "user", var t: String = "", var a: MutableList<Azione>? = null, var img: String? = null, var ts: Long = 0, var audio: String? = null, var dur: Int = 0)
data class Conv(var id: String = "", var title: String = "Nuova conversazione", var m: MutableList<Msg> = mutableListOf(), var t: Long = 0)
data class Voce(var id: String = "", var t: String = "", var d: Boolean = false, var w: Long = 0)
data class Promemoria(var id: String = "", var at: Long = 0, var t: String = "")
data class Opz(
    var voce: Boolean = true, var v: String = "__gemini", var gv: String = "Kore", var rate: Float = 1f,
    var fid: Boolean = false, var tono: String = "dolce", var dia: String = "it", var pers: String = "stella", var gvFissa: Boolean = false, var gkey: String = "", var lat: Double? = null, var lon: Double? = null, var voceAccesa1: Boolean = false,
)
data class Dati(
    var chats: MutableList<Conv> = mutableListOf(), var cur: String? = null,
    var notes: MutableList<Voce> = mutableListOf(), var tasks: MutableList<Voce> = mutableListOf(), var mem: MutableList<Voce> = mutableListOf(),
    var timers: MutableList<Promemoria> = mutableListOf(), var opt: Opz = Opz(), var migrato: Boolean? = null, var permessi: Boolean? = null,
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
        sistema()
    }

    /* dopo Gson i campi mancanti possono essere null */
    @Suppress("SENSELESS_COMPARISON")
    fun sistema() {
        if (d.chats == null) d.chats = mutableListOf(); if (d.notes == null) d.notes = mutableListOf(); if (d.tasks == null) d.tasks = mutableListOf()
        if (d.mem == null) d.mem = mutableListOf(); if (d.timers == null) d.timers = mutableListOf(); if (d.opt == null) d.opt = Opz()
        d.chats.forEach { c -> if (c.m == null) c.m = mutableListOf(); if (c.title == null) c.title = "Nuova conversazione"; c.m.removeAll { it == null || it.t == null } }
        if (d.opt.gv.isNullOrBlank()) d.opt.gv = "Kore"; if (d.opt.dia.isNullOrBlank()) d.opt.dia = "it"; if (d.opt.v.isNullOrBlank()) d.opt.v = "__gemini"
        if (d.opt.gkey == null) d.opt.gkey = ""; if (d.opt.tono.isNullOrBlank()) d.opt.tono = "dolce"; if (d.opt.pers.isNullOrBlank()) d.opt.pers = "stella"; d.opt.fid = false; if (d.opt.rate <= 0f) d.opt.rate = 1f
        if (!d.opt.voceAccesa1) { d.opt.voce = true; d.opt.voceAccesa1 = true }   // Massi: risposte lette a voce già accese
        if (chat() == null) nuova()
    }

    fun salva() {
        try { val t = File(app.filesDir, "dati.tmp"); t.writeText(gson.toJson(d)); t.renameTo(file) } catch (_: Exception) {}
        ver.intValue++
    }

    fun uid() = java.lang.Long.toString(System.currentTimeMillis(), 36) + (1000..9999).random()
    fun chat(): Conv? = d.chats.firstOrNull { it.id == d.cur }
    fun nuova() { val c = Conv(uid(), "Nuova conversazione", mutableListOf(), System.currentTimeMillis()); d.chats.add(0, c); d.cur = c.id; salva() }
    fun f(nome: String) = File(dir, nome)

    fun aggiungi(m: Msg) {
        val c = chat() ?: run { nuova(); chat()!! }
        m.ts = System.currentTimeMillis(); c.m.add(m); c.t = m.ts
        if (m.r == "user" && c.title == "Nuova conversazione" && m.t.isNotBlank()) c.title = m.t.take(40)
        d.chats.sortByDescending { it.t }; salva()
    }

    fun salvaImg(b: Bitmap, nome: String): String {
        val sc = minOf(1f, 1024f / maxOf(b.width, b.height))
        val r = if (sc < 1f) Bitmap.createScaledBitmap(b, (b.width * sc).toInt().coerceAtLeast(1), (b.height * sc).toInt().coerceAtLeast(1), true) else b
        f(nome).outputStream().use { r.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        return nome
    }

    fun daUri(c: Context, u: Uri, nome: String): String? = try {
        c.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it) }?.let { salvaImg(it, nome) }
    } catch (_: Throwable) { null }

    fun b64(nome: String): String? = try { Base64.encodeToString(f(nome).readBytes(), Base64.NO_WRAP) } catch (_: Exception) { null }

    /* recupero dalla vecchia Ganz (pagina web): chiavi localStorage 'ganz_*' */
    fun caricaVecchia(o: JSONObject): Boolean = try {
        var ok = false
        fun js(k: String): String? = o.optString(k).takeIf { it.isNotBlank() && it != "null" }
        js("chats")?.let { s -> val a = JSONArray(s); val out = mutableListOf<Conv>()
            for (i in 0 until a.length()) { val c = a.optJSONObject(i) ?: continue; val ms = c.optJSONArray("msgs") ?: JSONArray(); val l = mutableListOf<Msg>()
                for (k in 0 until ms.length()) { val m = ms.optJSONObject(k) ?: continue; if (m.optBoolean("err")) continue
                    val fonti = mutableListOf<Azione>(); m.optJSONArray("src")?.let { sa -> for (z in 0 until minOf(4, sa.length())) sa.optJSONObject(z)?.let { x -> fonti.add(Azione("🔗 " + x.optString("title").ifBlank { x.optString("uri").replace(Regex("^https?://(www\\.)?"), "").substringBefore('/') }.take(30), x.optString("uri"))) } }
                    l.add(Msg(if (m.optString("role") == "user") "user" else "model", m.optString("text"), fonti.ifEmpty { null }, null, 0)) }
                if (l.isNotEmpty()) out.add(Conv(c.optString("id").ifBlank { uid() }, c.optString("title", "Conversazione"), l, System.currentTimeMillis() - i * 60000L)) }
            if (out.isNotEmpty()) { d.chats = out; d.cur = out[0].id; ok = true } }
        js("key")?.let { try { JSONArray("[$it]").optString(0).takeIf { k -> k.isNotBlank() }?.let { k -> d.opt.gkey = k } } catch (_: Exception) {} }
        js("pers")?.let { try { JSONArray("[$it]").optString(0).takeIf { p -> Cervello.PERS.any { x -> x.id == p } }?.let { p -> d.opt.pers = p } } catch (_: Exception) {} }
        js("voice")?.let { if (it.contains("off")) d.opt.voce = false }
        sistema(); ok
    } catch (_: Exception) { false }
}

/* ---------- Gemini (server di Massi o chiave personale) e ricerca sul web ---------- */
object Cervello {
    private const val API = "https://script.google.com/macros/s/AKfycbzNr8BLuo6R9ZnzbLGjiKsYBriw5ErPTgHVBBRxpXmL2ogCh-hPzUisDchDRVBD9XAS/exec"
    private const val SEARCH = "https://script.google.com/macros/s/AKfycbxT7pa69IjVvNduVdYoHDNpxfuRQhldOeu6DDt2FxRDypQuz7r0CkXbtFphMylwaL8x/exec"
    private const val GEM = "https://generativelanguage.googleapis.com/v1beta/models/"

    data class Pers(val id: String, val n: String, val c: String, val img: String, val v: String, val st: String, val acc: String, val saluto: String, val donna: Boolean)
    private const val IMG = "https://d8j0ntlcm91z4.cloudfront.net/user_3ETrrVlPPTcrLCqMBzpwZDm48GN/hf_20261213_"
    val PERS = listOf(
        Pers("stella", "Stella", "Italiano", IMG + "090752_f7bed9d9-95f8-4a5a-a9cf-0efe2c064ffd.png", "Kore", "Parli un italiano chiaro, elegante e caldo.", "", "Ciao Massi, sono Stella. Dimmi pure.", true),
        Pers("romano", "Daniele", "Romano", IMG + "090723_625247a6-9bd3-445c-a572-84018f7302dc.png", "Orus", "Sei un ragazzo romano di Trastevere: parli in romanesco simpatico e verace (aò, daje, mo', che te serve?, stamo a posto), ma resti sempre comprensibile e corretto nei fatti.", "Roman", "Aò Massi, so' Daniele. Che te serve?", false),
        Pers("napoli", "Nunzia", "Napoletana", IMG + "090823_9d063027-cf18-4f25-a879-ebda7fca722f.png", "Aoede", "Sei una signora napoletana allegra e affettuosa: parli italiano con tante espressioni napoletane (uè, bello mio, jamme, nun ce sta problema), calorosa e teatrale, ma chiara e precisa nei fatti.", "Neapolitan", "Uè Massi, so' Nunzia. Dimme tutto!", true),
        Pers("milano", "Ambrogio", "Milanese", IMG + "090855_4489313e-02af-4a7b-8652-78ae6e719d3b.png", "Charon", "Sei un manager milanese: pratico, veloce, vai dritto al punto, con qualche espressione milanese (ué, taaac, andiamo al sodo) e un tocco di ironia.", "Milanese", "Ciao Massi, sono Ambrogio. Andiamo al sodo.", false),
        Pers("sicilia", "Nonno Turi", "Siciliano", IMG + "090919_01a76517-8d0d-4588-bfac-4227e361b953.png", "Fenrir", "Sei un nonno siciliano saggio e affettuoso: parli con espressioni siciliane (picciotto, talìa, amunì), racconti con calma e saggezza, ma dai risposte precise.", "Sicilian", "Picciotto, sono Nonno Turi. Talìa, dimmi.", false),
        Pers("toscana", "Gemma", "Toscana", IMG + "090944_61b4e8d8-603b-40a5-940d-11ed317d6306.png", "Leda", "Sei una ragazza fiorentina spiritosa: parli con la gorgia toscana scritta in modo leggero (la hasa, icché tu vuoi, bimbo), battute pronte, ma risposte chiare e giuste.", "Florentine", "Ciao Massi, so' Gemma. Icché tu vuoi?", true),
    )
    fun P(): Pers = PERS.firstOrNull { it.id == Store.d.opt.pers } ?: PERS[0]
    val DIA = linkedMapOf("it" to listOf("Italiano", "", ""))
    val VOCI = linkedMapOf("Kore" to "Sicura", "Aoede" to "Leggera", "Leda" to "Giovane", "Despina" to "Vellutata", "Sulafat" to "Calda", "Orus" to "Maschile decisa", "Charon" to "Maschile calma", "Fenrir" to "Maschile profonda", "Puck" to "Maschile allegra")
    fun vocePers(): String = if (Store.d.opt.gvFissa) Store.d.opt.gv else P().v

    fun persona(): String {
        val dd = Store.d; val pp = P()
        val oggi = SimpleDateFormat("EEEE d MMMM yyyy", Locale.ITALY).format(Date()); val ora = SimpleDateFormat("HH:mm", Locale.ITALY).format(Date())
        val dove = dd.opt.lat?.let { la -> dd.opt.lon?.let { lo -> " Massi si trova vicino alle coordinate %.3f, %.3f (zona di Casteggio / Oltrepò Pavese se non dice altro).".format(Locale.US, la, lo) } } ?: ""
        var p = "Sei ${pp.n}, l'assistente dentro l'app Ganz di Massi, sul suo telefono. ${pp.st} Sei un super agente: sveglio, concreto, affidabile, mai servile. " +
            "Rispondi in modo breve e naturale, adatto a essere letto a voce, senza simboli di formattazione; elenchi solo se servono davvero. Oggi è $oggi, sono le $ora.$dove " +
            "L'app fa già da sola meteo, timer, sveglie e promemoria che suonano anche ad app chiusa, chiamate, WhatsApp, mappe e percorsi, aprire le app, torcia, ricerche su YouTube e Google, calcoli: non dire mai che non puoi farli, ma se Massi te li chiede in modo strano spiegagli la frase breve da dire (es. \"timer 5 minuti\", \"ricordami alle 18 di chiamare Francesco\", \"che tempo fa a Pavia\", \"portami a Milano\", \"apri WhatsApp\", \"accendi la torcia\"). " +
            "Per i fatti attuali (notizie, meteo, scuole chiuse, ghiaccio, scioperi, orari, prezzi) usa i RISULTATI DI RICERCA DAL WEB che trovi nel messaggio, cita sempre la fonte per nome (es. \"secondo la Provincia Pavese\") e non dire mai che non hai accesso a internet. Se i risultati non bastano dillo onestamente. Non inventare mai."
        if (dd.mem.isNotEmpty()) p += " Cose che sai di Massi: " + dd.mem.joinToString("; ") { it.t } + "."
        val open = dd.tasks.filter { !it.d }; if (open.isNotEmpty()) p += " I suoi compiti aperti: " + open.joinToString("; ") { it.t } + "."
        if (dd.notes.isNotEmpty()) p += " Le sue note: " + dd.notes.take(8).joinToString("; ") { it.t } + "."
        p = p.take(3300) + " IMPORTANTE: adesso sei solo ${pp.n} (${pp.c}). Nella chat ci possono essere risposte date prima da altri personaggi con altri dialetti: non imitarle, usa solo il tuo modo di parlare."
        return p
    }

    private fun post(url: String, body: String, timeout: Int, key: String? = null): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.instanceFollowRedirects = true; c.connectTimeout = 15000; c.readTimeout = timeout
        c.setRequestProperty("Content-Type", if (key != null) "application/json" else "text/plain;charset=utf-8")
        if (key != null) c.setRequestProperty("x-goog-api-key", key)
        c.outputStream.use { it.write(body.toByteArray()) }
        return try {
            val s = (if (c.responseCode in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: "{}"
            JSONObject(s).also { if (c.responseCode !in 200..299) it.put("_err", c.responseCode) }
        } finally { c.disconnect() }
    }

    fun get(url: String, timeout: Int = 12000): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = timeout; c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "Ganz/2.0 (app di Massi)")
        return try { c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
    }

    data class Risposta(val testo: String, val fonti: List<Azione>)

    /* messages: [{role:user|model, text, img?}] */
    suspend fun chiedi(system: String, messages: JSONArray, search: Boolean): Risposta? = withContext(Dispatchers.IO) {
        for (tent in 0 until 2) {
            val t0 = System.currentTimeMillis()
            try {
                val j = post(API, JSONObject().put("system", system).put("messages", messages).put("search", search).toString(), 25000)
                val t = j.optString("text").replace("**", "").trim()
                if (t.isNotBlank()) {
                    val f = mutableListOf<Azione>()
                    j.optJSONArray("sources")?.let { a -> for (i in 0 until minOf(3, a.length())) a.optJSONObject(i)?.let { x -> f.add(Azione("🔗 " + x.optString("t", "Fonte").take(30), x.optString("u"))) } }
                    return@withContext Risposta(t, f)
                }
            } catch (_: Exception) {}
            if (System.currentTimeMillis() - t0 > 8000) break
        }
        val k = Store.d.opt.gkey
        if (k.isNotBlank()) try {
            val cont = JSONArray()
            for (i in 0 until messages.length()) {
                val m = messages.getJSONObject(i); val parts = JSONArray().put(JSONObject().put("text", m.optString("text")))
                m.optString("img").takeIf { it.isNotBlank() }?.let { parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", it))) }
                cont.put(JSONObject().put("role", m.optString("role")).put("parts", parts))
            }
            val body = JSONObject().put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system)))).put("contents", cont)
            if (search) body.put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
            val j = post(GEM + "gemini-2.5-flash:generateContent", body.toString(), 25000, k)
            val parts = j.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
            val t = buildString { if (parts != null) for (i in 0 until parts.length()) append(parts.optJSONObject(i)?.optString("text") ?: "") }.replace("**", "").trim()
            if (t.isNotBlank()) return@withContext Risposta(t, emptyList())
        } catch (_: Exception) {}
        Riserve.chiedi(system, messages)?.let { Risposta(it.replace("**", "").trim(), emptyList()) }
    }

    /* ---- ricerca sul web (server di ricerca di Massi) ---- */
    data class Web(val txt: String, val src: List<Azione>)
    suspend fun cerca(t: String): Web? = withContext(Dispatchers.IO) {
        try {
            val q = t.replace(Regex("^(?:cerca|cercami)(?: su)?(?: google| internet| in rete| sul web)?\\s*", RegexOption.IGNORE_CASE), "").take(200)
            val j = JSONObject(get(SEARCH + "?cerca=" + URLEncoder.encode(q, "UTF-8"), 15000))
            val l = mutableListOf<String>(); val df = SimpleDateFormat("d/M/yyyy", Locale.ITALY)
            val news = j.optJSONArray("news") ?: JSONArray(); val web = j.optJSONArray("web") ?: JSONArray()
            for (i in 0 until minOf(5, news.length())) news.optJSONObject(i)?.let { x ->
                val d = x.optString("d").let { s -> try { df.format(Date(java.time.Instant.parse(s).toEpochMilli())) } catch (_: Exception) { "" } }
                l.add("- NOTIZIA (${x.optString("f")}, $d): ${x.optString("t")}")
            }
            for (i in 0 until minOf(5, web.length())) web.optJSONObject(i)?.let { x -> l.add("- ${x.optString("t")}: ${x.optString("s")} (${x.optString("u").replace(Regex("^https?://(www\\.)?"), "").substringBefore('/')})") }
            val src = mutableListOf<Azione>()
            for (i in 0 until minOf(2, web.length())) web.optJSONObject(i)?.let { src.add(Azione("🔗 " + it.optString("t").take(32), it.optString("u"))) }
            if (news.length() > 0) news.optJSONObject(0)?.let { src.add(Azione("📰 " + it.optString("f").ifBlank { it.optString("t") }.take(32), it.optString("u"))) }
            src.add(Azione("🔎 Google", "https://www.google.com/search?q=" + URLEncoder.encode(q, "UTF-8")))
            if (l.isEmpty()) null else Web(l.joinToString("\n").take(3500), src)
        } catch (_: Exception) { null }
    }

    data class Titoli(val t: List<String>, val a: List<Azione>)
    suspend fun notizie(k: Int): Titoli? = withContext(Dispatchers.IO) {
        try {
            val j = JSONObject(get(SEARCH + "?cerca=" + URLEncoder.encode("notizie oggi Italia", "UTF-8")))
            val n = j.optJSONArray("news") ?: return@withContext null
            val l = (0 until n.length()).mapNotNull { n.optJSONObject(it) }.filter { it.optString("t").isNotBlank() }.take(k)
            if (l.isEmpty()) null else Titoli(l.map { it.optString("t").replace(Regex("\\s+-\\s+[^-]+$"), "") + (it.optString("f").takeIf { f -> f.isNotBlank() }?.let { f -> " ($f)" } ?: "") },
                l.take(3).map { Azione("📰 " + it.optString("f").ifBlank { it.optString("t") }.take(30), it.optString("u")) })
        } catch (_: Exception) { null }
    }

    suspend fun wiki(t: String): String = withContext(Dispatchers.IO) {
        val m = Regex("^(?:chi (?:è|era|sono|erano|ha inventato|ha scritto|ha scoperto)|cos[’']?è|cosa (?:è|significa)|che cos[’']?è|che cosa è|parlami di|raccontami di|dimmi (?:qualcosa )?su)\\s+(?:il |lo |la |i |gli |le |l[’'])?(.+?)\\??$", RegexOption.IGNORE_CASE).find(t.trim()) ?: return@withContext ""
        try {
            val s = JSONObject(get("https://it.wikipedia.org/w/api.php?action=query&list=search&format=json&srlimit=1&srsearch=" + URLEncoder.encode(m.groupValues[1], "UTF-8"), 6000))
            val ti = s.optJSONObject("query")?.optJSONArray("search")?.optJSONObject(0)?.optString("title") ?: return@withContext ""
            val p = JSONObject(get("https://it.wikipedia.org/api/rest_v1/page/summary/" + URLEncoder.encode(ti.replace(' ', '_'), "UTF-8").replace("+", "%20"), 6000))
            p.optString("extract").takeIf { it.isNotBlank() }?.let { ("Da Wikipedia ($ti): $it").take(1500) } ?: ""
        } catch (_: Exception) { "" }
    }

    /* ---- voce naturale Gemini: file .wav in cache (riascoltare non consuma la quota) ---- */
    var ttsFermoFino = 0L
    suspend fun voce(testo: String): File? = withContext(Dispatchers.IO) {
        val o = Store.d.opt
        val clean = testo.replace(Regex("[*_#`>]"), "").replace(Regex("https?://\\S+"), "il link").replace(Regex("[\\x{1F300}-\\x{1FAFF}\\x{2600}-\\x{27BF}]"), "").take(2500)
        val acc = P().acc; val gv = vocePers()
        val txt = if (acc.isNotBlank()) "Leggi SOLO in italiano, con un forte e simpatico accento ${ACCENTI[acc] ?: "italiano"}: $clean" else "Leggi in italiano con tono caldo, naturale e cordiale: $clean"
        // 25/12/2026: i modelli voce 2.5 li ha spenti Google; nei 3.8 il testo si legge alla lettera e il modo di parlare va in speech_metadata
        val stile = if (acc.isNotBlank()) "in italiano, con un forte e simpatico accento ${ACCENTI[acc] ?: "italiano"}" else "in italiano, con tono caldo, naturale e cordiale"
        val cache = File(Store.app.cacheDir, "voce").apply { mkdirs() }
        val f = File(cache, (gv + "|" + o.pers + "|" + clean).hashCode().toString() + ".wav")
        if (f.exists() && f.length() > 1000) return@withContext f
        if (System.currentTimeMillis() < ttsFermoFino) return@withContext edge(clean, f)
        var audio: String? = null; var mime = ""
        if (o.gkey.isBlank()) try {
            val j = post(API, JSONObject().put("action", "tts").put("text", txt).put("voice", gv).toString(), 15000)
            audio = j.optString("audio").takeIf { it.isNotBlank() }; mime = j.optString("mime")
            if (audio == null && Regex("429|quota").containsMatchIn(j.optString("error"))) ttsFermoFino = System.currentTimeMillis() + 20 * 60000
        } catch (_: Exception) {}
        else for (mod in listOf("gemini-3.8-flash-tts", "gemini-3.8-flash-lite-tts")) {
            try {
                val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", clean).put("speech_metadata", JSONObject().put("style", stile))))))
                    .put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("AUDIO"))
                        .put("speechConfig", JSONObject().put("voiceConfig", JSONObject().put("voice", gv))))
                val j = post(GEM + "$mod:generateContent", body.toString(), 15000, o.gkey)
                val p = j.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optJSONObject("inlineData")
                if (p != null) { audio = p.optString("data"); mime = p.optString("mimeType"); break }
            } catch (_: Exception) {}
        }
        if (audio.isNullOrBlank()) return@withContext edge(clean, f)
        try {
            val by = Base64.decode(audio, Base64.DEFAULT)
            if (Regex("wav").containsMatchIn(mime)) f.writeBytes(by)
            else f.writeBytes(wav(by, Regex("rate=(\\d+)").find(mime)?.groupValues?.get(1)?.toIntOrNull() ?: 24000))
            cache.listFiles()?.sortedBy { it.lastModified() }?.dropLast(60)?.forEach { it.delete() }
            f
        } catch (_: Exception) { null }
    }

    val ACCENTI = mapOf("Roman" to "romano", "Neapolitan" to "napoletano", "Milanese" to "milanese", "Sicilian" to "siciliano", "Florentine" to "fiorentino")

    /* voce Microsoft italiana (gratis, senza limiti) per ogni personaggio: nome voce, velocità, tono */
    private fun edgePers(): Triple<String, String, String> = when (P().id) {
        "romano" -> Triple("it-IT-DiegoNeural", "+5%", "+0Hz")
        "napoli" -> Triple("it-IT-ElsaNeural", "+3%", "+2Hz")
        "milano" -> Triple("it-IT-GiuseppeMultilingualNeural", "+8%", "+0Hz")
        "sicilia" -> Triple("it-IT-DiegoNeural", "-12%", "-6Hz")
        "toscana" -> Triple("it-IT-ElsaNeural", "+6%", "+5Hz")
        else -> if (P().donna) Triple("it-IT-IsabellaNeural", "+0%", "+0Hz") else Triple("it-IT-DiegoNeural", "+0%", "+0Hz")
    }

    suspend fun edge(testo: String, f: File? = null): File? {
        val clean = testo.replace(Regex("[*_#`>]"), "").replace(Regex("https?://\\S+"), "il link").replace(Regex("[\\x{1F300}-\\x{1FAFF}\\x{2600}-\\x{27BF}]"), "").take(2500)
        val (v, r, t) = edgePers()
        val cache = File(Store.app.cacheDir, "voce").apply { mkdirs() }
        val out = f ?: File(cache, ("edge|" + v + "|" + clean).hashCode().toString() + ".wav")
        if (out.exists() && out.length() > 1000) return out
        val res = withContext(Dispatchers.IO) { VoceEdge.parla(clean, out, v, r, t) }
        android.util.Log.w("Ganz", "voce Microsoft: " + (if (res != null) "ok ${res.length()} byte" else "NO " + VoceEdge.ultimoErrore))
        return res
    }

    private fun wav(pcm: ByteArray, rate: Int): ByteArray {
        val h = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()); h.putInt(36 + pcm.size); h.put("WAVE".toByteArray()); h.put("fmt ".toByteArray()); h.putInt(16); h.putShort(1); h.putShort(1)
        h.putInt(rate); h.putInt(rate * 2); h.putShort(2); h.putShort(16); h.put("data".toByteArray()); h.putInt(pcm.size)
        return h.array() + pcm
    }

    fun bmpB64(b: Bitmap): String {
        val o = ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.JPEG, 80, o); return Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP)
    }
}

/* foto scattata: ruotata come la fotocamera l'ha presa e ridotta */
fun Store.ruotaESalva(f: File): String? = try {
    val b = BitmapFactory.decodeFile(f.path)
    val o = android.media.ExifInterface(f.path).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL)
    val gradi = when (o) { android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f; android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f; android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f; else -> 0f }
    val r = if (gradi != 0f) Bitmap.createBitmap(b, 0, 0, b.width, b.height, android.graphics.Matrix().apply { postRotate(gradi) }, true) else b
    val n = "s" + System.currentTimeMillis() + ".jpg"; salvaImg(r, n); f.delete(); n
} catch (_: Throwable) { null }

/* immagine generata (Pollinations), salvata nella cartella foto */
suspend fun Cervello.immagine(prompt: String, nome: String): String? = withContext(Dispatchers.IO) {
    for (tent in 0 until 2) try {
        val u = "https://image.pollinations.ai/prompt/" + URLEncoder.encode(prompt, "UTF-8").replace("+", "%20") + "?width=720&height=960&nologo=true&safe=true&seed=" + (1..999999).random()
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 20000; c.readTimeout = 90000; c.instanceFollowRedirects = true
        val by = try { c.inputStream.use { it.readBytes() } } finally { c.disconnect() }
        val b = BitmapFactory.decodeByteArray(by, 0, by.size) ?: continue
        return@withContext Store.salvaImg(b, nome)
    } catch (_: Exception) {}
    null
}

/* posizione attuale e indirizzo */
object Posizione {
    @android.annotation.SuppressLint("MissingPermission")
    suspend fun adesso(c: Context): Pair<Double, Double>? {
        val lm = c.getSystemService(android.location.LocationManager::class.java)
        val fresca = if (android.os.Build.VERSION.SDK_INT >= 30) kotlinx.coroutines.withTimeoutOrNull(12000) {
            kotlinx.coroutines.suspendCancellableCoroutine<android.location.Location?> { k ->
                val prov = listOf(android.location.LocationManager.GPS_PROVIDER, android.location.LocationManager.NETWORK_PROVIDER).firstOrNull { try { lm.isProviderEnabled(it) } catch (_: Exception) { false } }
                if (prov == null) k.resumeWith(Result.success(null))
                else try { lm.getCurrentLocation(prov, null, c.mainExecutor) { l -> if (k.isActive) k.resumeWith(Result.success(l)) } } catch (_: Exception) { k.resumeWith(Result.success(null)) }
            }
        } else null
        val l = fresca ?: listOf(android.location.LocationManager.GPS_PROVIDER, android.location.LocationManager.NETWORK_PROVIDER, android.location.LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { try { lm.getLastKnownLocation(it) } catch (_: Exception) { null } }.maxByOrNull { it.time }
        return l?.let { Store.d.opt.lat = it.latitude; Store.d.opt.lon = it.longitude; it.latitude to it.longitude }
    }

    @Suppress("DEPRECATION")
    fun indirizzo(c: Context, lat: Double, lon: Double): String = try {
        val a = android.location.Geocoder(c, Locale.ITALY).getFromLocation(lat, lon, 1)?.firstOrNull()
        if (a == null) "%.5f, %.5f".format(Locale.US, lat, lon)
        else listOfNotNull(listOfNotNull(a.thoroughfare, a.subThoroughfare).joinToString(" ").ifBlank { null }, a.locality ?: a.subAdminArea).joinToString(", ").ifBlank { "%.5f, %.5f".format(Locale.US, lat, lon) }
    } catch (_: Exception) { "%.5f, %.5f".format(Locale.US, lat, lon) }
}
