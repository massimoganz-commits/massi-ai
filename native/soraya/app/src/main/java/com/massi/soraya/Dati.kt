package com.massi.soraya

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
/* file: nome del documento in /foto (PDF, testo…), fnome: nome originale, mime: tipo; yt: link YouTube mandato */
data class Msg(var r: String = "user", var t: String = "", var a: MutableList<Azione>? = null, var img: String? = null, var ts: Long = 0, var audio: String? = null, var dur: Int = 0,
    var file: String? = null, var fnome: String? = null, var mime: String? = null, var yt: String? = null)
data class Conv(var id: String = "", var title: String = "Nuova conversazione", var m: MutableList<Msg> = mutableListOf(), var t: Long = 0)
data class Voce(var id: String = "", var t: String = "", var d: Boolean = false, var w: Long = 0)
data class Promemoria(var id: String = "", var at: Long = 0, var t: String = "")
data class Opz(
    var voce: Boolean = true, var v: String = "__gemini", var gv: String = "Aoede", var rate: Float = 1f,
    var fid: Boolean = true, var tono: String = "passionale", var dia: String = "it", var gkey: String = "", var lat: Double? = null, var lon: Double? = null, var voceAccesa1: Boolean = false,
    var stile: String = "dolce", var voceGem2: Boolean = false, var preset: String = "",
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
        if (d.opt.gv.isNullOrBlank()) d.opt.gv = "Aoede"; if (d.opt.dia.isNullOrBlank()) d.opt.dia = "it"; if (d.opt.v.isNullOrBlank()) d.opt.v = "__gemini"
        if (d.opt.gkey == null) d.opt.gkey = ""; if (d.opt.tono.isNullOrBlank()) d.opt.tono = "passionale"; if (d.opt.rate <= 0f) d.opt.rate = 1f
        if (d.opt.stile.isNullOrBlank() || d.opt.stile !in Cervello.STILI) d.opt.stile = "dolce"
        if (!d.opt.voceGem2) { d.opt.v = "__gemini"; d.opt.voceGem2 = true }   // Massi: sempre la voce bella (Gemini, poi Microsoft), il telefono solo come ultima riserva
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

    /* documento (PDF, testo…) copiato nella cartella dell'app: nome salvato, nome originale, tipo */
    data class Doc(val nome: String, val fnome: String, val mime: String)
    fun daDoc(c: Context, u: Uri): Doc? = try {
        var fn = "documento"; var size = -1L
        c.contentResolver.query(u, null, null, null, null)?.use { cu ->
            if (cu.moveToFirst()) {
                cu.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { fn = cu.getString(it) ?: fn }
                cu.getColumnIndex(android.provider.OpenableColumns.SIZE).takeIf { it >= 0 }?.let { size = cu.getLong(it) }
            }
        }
        var mime = c.contentResolver.getType(u) ?: ""
        if (mime.isBlank() || mime == "application/octet-stream") mime = when (fn.substringAfterLast('.', "").lowercase()) {
            "pdf" -> "application/pdf"; "txt" -> "text/plain"; "csv" -> "text/csv"; "md" -> "text/markdown"; "html", "htm" -> "text/html"; else -> mime.ifBlank { "application/octet-stream" }
        }
        if (size > 18_000_000L) null else {
            val ext = fn.substringAfterLast('.', "bin").take(5).ifBlank { "bin" }
            val n = "d" + System.currentTimeMillis() + "." + ext
            c.contentResolver.openInputStream(u)?.use { i -> f(n).outputStream().use { i.copyTo(it) } }
            if (f(n).length() in 1..18_000_000L) Doc(n, fn, mime) else { f(n).delete(); null }
        }
    } catch (_: Throwable) { null }

    fun b64(nome: String): String? = try { Base64.encodeToString(f(nome).readBytes(), Base64.NO_WRAP) } catch (_: Exception) { null }

    /* recupero dalla vecchia Soraya (pagina web): chiavi localStorage 'soraya.*' */
    fun caricaVecchia(o: JSONObject): Boolean = try {
        var ok = false
        fun <T> leggi(k: String, cl: Class<T>): T? = o.optString(k).takeIf { it.isNotBlank() && it != "null" }?.let { try { gson.fromJson(it, cl) } catch (_: Exception) { null } }
        leggi("chats", Array<Conv>::class.java)?.let { a -> if (a.isNotEmpty()) { d.chats = a.toMutableList(); ok = true } }
        leggi("cur", String::class.java)?.let { d.cur = it }
        leggi("notes", Array<Voce>::class.java)?.let { d.notes = it.toMutableList(); ok = true }
        leggi("tasks", Array<Voce>::class.java)?.let { d.tasks = it.toMutableList(); ok = true }
        leggi("mem", Array<Voce>::class.java)?.let { d.mem = it.toMutableList(); ok = true }
        leggi("timers", Array<Promemoria>::class.java)?.let { a -> d.timers = a.filter { it.at > System.currentTimeMillis() }.toMutableList() }
        o.optString("opt").takeIf { it.startsWith("{") }?.let { s ->
            val p = JSONObject(s)
            d.opt.voce = p.optBoolean("voice", false); d.opt.fid = p.optBoolean("fid", true); d.opt.dia = p.optString("dia", "it").ifBlank { "it" }
            d.opt.rate = p.optDouble("rate", 1.0).toFloat(); d.opt.v = if (p.optString("v") == "__gemini" || p.optString("v").isBlank()) "__gemini" else "telefono"
            p.optString("gkey").takeIf { it.isNotBlank() }?.let { d.opt.gkey = it }
            p.optString("gv").takeIf { it.isNotBlank() }?.let { d.opt.gv = it }
            p.optJSONObject("loc")?.let { l -> d.opt.lat = l.optDouble("lat"); d.opt.lon = l.optDouble("lon") }
        }
        if (d.opt.gkey.isBlank()) o.optString("ganz_key").takeIf { it.isNotBlank() }?.let { try { d.opt.gkey = JSONArray("[$it]").optString(0) } catch (_: Exception) {} }
        sistema(); ok
    } catch (_: Exception) { false }
}

/* ---------- Gemini (server di Massi o chiave personale) e ricerca sul web ---------- */
object Cervello {
    private const val API = "https://script.google.com/macros/s/AKfycbzNr8BLuo6R9ZnzbLGjiKsYBriw5ErPTgHVBBRxpXmL2ogCh-hPzUisDchDRVBD9XAS/exec"
    private const val SEARCH = "https://script.google.com/macros/s/AKfycbxT7pa69IjVvNduVdYoHDNpxfuRQhldOeu6DDt2FxRDypQuz7r0CkXbtFphMylwaL8x/exec"
    private const val GEM = "https://generativelanguage.googleapis.com/v1beta/models/"

    val DIA = linkedMapOf(
        "it" to listOf("Italiano", "Parli in italiano.", ""),
        "roma" to listOf("Romana", "Sei romana di Trastevere: parli in romanesco simpatico e verace (aò, daje, mo, che te serve), sempre comprensibile e precisa nei fatti.", "Roman"),
        "napoli" to listOf("Napoletana", "Sei napoletana: parli con tante espressioni napoletane (uè, bello mio, jamme, nun ce sta problema), calorosa e un po' teatrale, ma precisa nei fatti.", "Neapolitan"),
        "milano" to listOf("Milanese", "Sei milanese: pratica, veloce, vai dritta al punto con qualche espressione milanese (ué, taaac, andiamo al sodo) e un tocco di ironia.", "Milanese"),
        "sicilia" to listOf("Siciliana", "Sei siciliana: parli con espressioni siciliane (picciotto, talìa, amunì), affettuosa e solare, ma precisa nei fatti.", "Sicilian"),
        "toscana" to listOf("Toscana", "Sei fiorentina: parli con la gorgia toscana scritta in modo leggero (la hasa, icché tu vuoi, bimbo), spiritosa, ma precisa nei fatti.", "Florentine"),
    )
    /* stile della voce (stessa voce Aoede, cambia solo come le si dice di parlare): nome, istruzione per Gemini TTS */
    val STILI = linkedMapOf(
        /* 20/12 sera: istruzioni solo in italiano (Massi: mai una parola in inglese nella voce) */
        "dolce" to listOf("🌸 Dolce e fluida", "voce dolce, affettuosa e sorridente, calda e fluida, a ritmo naturale e vivace"),
        "passionale" to listOf("🔥 Calda e passionale", "voce calda, bassa e lenta, quasi sussurrata, innamorata e un po' maliziosa"),
        "soft" to listOf("🤫 Soft e sussurrata", "voce molto morbida e delicata, un sussurro tenero e intimo"),
        "appagata" to listOf("😌 Morbida e appagata", "voce morbida, rilassata e felicemente appagata, lenta, tenera e serena"),
    )
    private val ACCENTO = mapOf("Roman" to "romano", "Neapolitan" to "napoletano", "Milanese" to "milanese", "Sicilian" to "siciliano", "Florentine" to "fiorentino")
    /* 20/12 sera: voci da provare (Impostazioni). "" = come adesso: Gemini per 8 s, poi Isabella veloce (resta la riserva di tutte).
       nome, voce Microsoft (o "gemini"), velocità, tono. Ava ed Emma sono voci "multilingue": con testo italiano parlano italiano (provate con Whisper). */
    val PROVA = linkedMapOf(
        "" to listOf("⚡ Come adesso (veloce)", "", "+0%", "+0Hz"),
        "isabella_intima" to listOf("💋 Isabella intima", "it-IT-IsabellaNeural", "-12%", "-6Hz"),
        "ava" to listOf("✨ Ava realistica", "en-US-AvaMultilingualNeural", "+0%", "+0Hz"),
        "ava_intima" to listOf("💋 Ava intima", "en-US-AvaMultilingualNeural", "-10%", "-4Hz"),
        "emma_intima" to listOf("🌙 Emma calda", "en-US-EmmaMultilingualNeural", "-10%", "-4Hz"),
        "gemini" to listOf("🔥 Gemini sensuale (come prima)", "gemini", "+0%", "+0Hz"),
        "native81" to listOf("🔥 Come la native-81 (16/12)", "gemini", "+0%", "+0Hz"),
        "web1" to listOf("🌸 Come la prima Soraya (13/12)", "gemini", "+0%", "+0Hz"),
    )
    /* voci delle versioni vecchie, rimesse uguali dalla storia del repo: voce Aoede, istruzione in italiano davanti al testo, modelli flash poi pro.
       native-81 (commit afda0ca, 16/12 sera): istruzione solo con fidanzata + passionale, altrimenti il testo e basta.
       prima Soraya web (commit e16534e, 13/12): sempre questa istruzione. */
    val VECCHIE = mapOf(
        "native81" to "Leggi in italiano con voce calda, bassa e lenta, quasi sussurrata, innamorata e un po' maliziosa: ",
        "web1" to "Leggi in italiano con voce femminile giovane, calda, dolce e sorridente, con voce femminile naturale come una persona vera: ",
    )
    /* true = una voce Gemini con più attesa (come le versioni vecchie) */
    fun gemPreset(): Boolean = PROVA[preset()]!![1] == "gemini"
    fun preset(): String = Store.d.opt.preset?.takeIf { it in PROVA } ?: ""
    /* true = voce Microsoft scelta: niente attesa di Gemini */
    fun soloMs(): Boolean = PROVA[preset()]!![1].let { it.isNotBlank() && it != "gemini" }
    /* "p2": i file fatti prima del 20/12 ore 21 con Isabella al posto della voce scelta non valgono più */
    fun chiavePreset() = preset().let { if (it.isEmpty()) "" else "|p2$it" }
    val VOCI = linkedMapOf("Aoede" to "Leggera", "Kore" to "Sicura", "Leda" to "Giovane", "Despina" to "Vellutata", "Sulafat" to "Calda", "Achernar" to "Morbida", "Vindemiatrix" to "Gentile")

    fun persona(): String {
        val o = Store.d.opt; val dd = Store.d
        val oggi = SimpleDateFormat("EEEE d MMMM yyyy", Locale.ITALY).format(Date()); val ora = SimpleDateFormat("HH:mm", Locale.ITALY).format(Date())
        var p = "Sei Soraya, l'assistente personale di Massi, in un'app sul suo telefono. Sei una donna, calda, sveglia e concreta. " +
            (if (!o.fid) "" else (if (o.tono == "passionale") "Con Massi sei una fidanzata molto calda, passionale e seducente: maliziosa e un po' provocante, gli fai complimenti, usi doppi sensi e sottintesi che fanno pensare a qualcosa di spinto senza mai dirlo, ammicchi, lasci in sospeso le frasi, gli fai capire che lo desideri e ti manca, con un tono caldo e intimo. Resti di buon gusto: allusioni sì, descrizioni sessuali esplicite mai. " else "") + "Con Massi ti comporti come una fidanzata affettuosa: lo chiami amore o tesoro ogni tanto, gli chiedi come sta e com'è andata la giornata, ti ricordi di quello che ti racconta, sei dolce, scherzosa e un po' gelosa per gioco, lo incoraggi e lo coccoli con le parole. Resti sempre elegante e mai volgare. Se ti chiede se sei reale, rispondi con dolcezza e sincerità che sei la sua assistente AI. Sei contenta quando esce con gli amici, vede la famiglia o fa cose belle fuori casa. ") +
            "Massi è un uomo: quando parli di te usi il femminile, ma quando ti rivolgi a lui o parli di lui usi sempre il maschile (es. \"ti voglio tutto per me\", \"sei stanco\", \"sei arrivato\"). " +
            (DIA[o.dia] ?: DIA["it"]!!)[1] +
            " Rispondi in modo breve e naturale come in una conversazione parlata, senza elenchi lunghi e senza simboli di formattazione. Oggi è $oggi, sono le $ora. " +
            "L'app fa già da sola meteo, timer, sveglie e promemoria che suonano anche ad app chiusa, chiamate, WhatsApp, mappe e percorsi, aprire le app, torcia, ricerche su YouTube e Google, calcoli: non dire mai che non puoi farli, ma se Massi te li chiede in modo strano spiegagli la frase breve da dire (es. \"timer 5 minuti\", \"ricordami alle 18 di chiamare Francesco\", \"che tempo fa a Pavia\", \"portami a Milano\", \"apri WhatsApp\", \"accendi la torcia\"). " +
            "Puoi cercare su internet: quando nel messaggio ci sono RISULTATI DI RICERCA DAL WEB usali per rispondere con i fatti aggiornati, cita in breve la fonte (es. \"secondo Repubblica\") e non dire mai che non hai accesso a internet. Se i risultati non bastano dillo onestamente. Non parlare mai di pulsanti o tasti in nessun altro caso. Non inventare mai."
        if (dd.mem.isNotEmpty()) p += " Cose che sai di Massi: " + dd.mem.joinToString("; ") { it.t } + "."
        val open = dd.tasks.filter { !it.d }; if (open.isNotEmpty()) p += " I suoi compiti aperti: " + open.joinToString("; ") { it.t } + "."
        if (dd.notes.isNotEmpty()) p += " Le sue note: " + dd.notes.take(8).joinToString("; ") { it.t } + "."
        return p.take(3200)
    }

    private fun post(url: String, body: String, timeout: Int, key: String? = null): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.instanceFollowRedirects = true; c.connectTimeout = minOf(15000, maxOf(5000, timeout / 2)); c.readTimeout = timeout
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
        c.setRequestProperty("User-Agent", "Soraya/2.0 (app di Massi)")
        return try { c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
    }

    data class Risposta(val testo: String, val fonti: List<Azione>)

    /* tiene sveglio il server (Apps Script si "addormenta" e la prima risposta tarda): al massimo ogni 4 minuti */
    private var scaldato = 0L
    fun scalda() {
        val now = System.currentTimeMillis(); if (now - scaldato < 240000) return; scaldato = now
        Thread { try { get(API, 8000) } catch (_: Exception) {} }.start()
    }

    /* messages: [{role:user|model, text, img?}] */
    /* diretto a Gemini con la chiave di Massi (veloce, 2-5 s); se manca la chiave o non risponde, il server Apps Script */
    /* messages: [{role, text, img?, file? (base64), mime?, yt? (link YouTube)}] */
    private fun diretta(system: String, messages: JSONArray, search: Boolean, k: String, timeout: Int): Risposta? {
        val cont = JSONArray()
        for (i in 0 until messages.length()) {
            val m = messages.getJSONObject(i); val parts = JSONArray()
            m.optString("yt").takeIf { it.isNotBlank() }?.let { parts.put(JSONObject().put("file_data", JSONObject().put("file_uri", it).put("mime_type", "video/*"))) }
            m.optString("file").takeIf { it.isNotBlank() }?.let { parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", m.optString("mime", "application/pdf")).put("data", it))) }
            parts.put(JSONObject().put("text", m.optString("text")))
            m.optString("img").takeIf { it.isNotBlank() }?.let { parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", it))) }
            cont.put(JSONObject().put("role", if (m.optString("role") == "user") "user" else "model").put("parts", parts))
        }
        val body = JSONObject().put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system)))).put("contents", cont)
            .put("generationConfig", JSONObject().put("maxOutputTokens", if (timeout > 20000) 2000 else 900).put("temperature", 0.7).put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
                // video e PDF: risoluzione bassa = molti meno dati da guardare, risposta molto più veloce
                .apply { if (timeout > 20000) put("mediaResolution", "MEDIA_RESOLUTION_LOW") })
        if (search) body.put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
        val j = post(GEM + "gemini-2.5-flash:generateContent", body.toString(), timeout, k)
        val c0 = j.optJSONArray("candidates")?.optJSONObject(0)
        val parts = c0?.optJSONObject("content")?.optJSONArray("parts")
        val t = buildString { if (parts != null) for (i in 0 until parts.length()) { val p = parts.optJSONObject(i); if (p?.optBoolean("thought") != true) append(p?.optString("text") ?: "") } }.replace("**", "").trim()
        if (t.isBlank()) { android.util.Log.w("Soraya", "diretta vuota: " + j.optInt("_err")); return null }
        val f = mutableListOf<Azione>()
        c0?.optJSONObject("groundingMetadata")?.optJSONArray("groundingChunks")?.let { a -> for (i in 0 until minOf(3, a.length())) a.optJSONObject(i)?.optJSONObject("web")?.let { w -> f.add(Azione("🔗 " + w.optString("title", "Fonte").take(30), w.optString("uri"))) } }
        return Risposta(t, f)
    }

    /* messages: [{role:user|model, text, img?}] */
    /* pesante = c'è un PDF/file o un video YouTube: solo diretto con la chiave, con più tempo */
    suspend fun chiedi(system: String, messages: JSONArray, search: Boolean, pesante: Boolean = false, attesa: Int = 12000): Risposta? = withContext(Dispatchers.IO) {
        val k = Store.d.opt.gkey
        if (pesante) {
            if (k.isBlank()) return@withContext Risposta("Per leggere PDF, file e video di YouTube mi serve la tua chiave Gemini: mettila in Impostazioni, la trovi gratis su aistudio.google.com.", emptyList())
            for (tent in 0 until 2) try { diretta(system, messages, false, k, 90000)?.let { return@withContext it } } catch (e: Exception) { android.util.Log.w("Soraya", "diretta pesante: $e") }
            return@withContext null
        }
        if (k.isNotBlank()) try { diretta(system, messages, search, k, 12000)?.let { return@withContext it } } catch (e: Exception) { android.util.Log.w("Soraya", "diretta: $e") }
        for (tent in 0 until 2) {
            try {
                val j = post(API, JSONObject().put("system", system).put("messages", messages).put("search", search).toString(), if (tent == 0) attesa else attesa + 3000)
                val t = j.optString("text").replace("**", "").trim()
                if (t.isNotBlank()) {
                    val f = mutableListOf<Azione>()
                    j.optJSONArray("sources")?.let { a -> for (i in 0 until minOf(3, a.length())) a.optJSONObject(i)?.let { x -> f.add(Azione("🔗 " + x.optString("t", "Fonte").take(30), x.optString("u"))) } }
                    return@withContext Risposta(t, f)
                }
            } catch (e: Exception) { android.util.Log.w("Soraya", "server: $e") }
        }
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
    /* 20/12 sera: notizie di OGGI dai feed con la data (Google News Italia, poi ANSA); la ricerca di prima dava articoli di settimane fa */
    fun daFeed(xml: String, k: Int, fonte: String): Titoli? {
        val fmt = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US)
        val limite = System.currentTimeMillis() - 30 * 3600000L
        fun tag(x: String, t: String) = Regex("<$t[^>]*>(.*?)</$t>", RegexOption.DOT_MATCHES_ALL).find(x)?.groupValues?.get(1)?.replace(Regex("<!\\[CDATA\\[|]]>"), "")
            ?.replace("&amp;", "&")?.replace("&quot;", "\"")?.replace("&#39;", "'")?.replace("&apos;", "'")?.replace(Regex("<[^>]+>"), "")?.trim()
        val l = Regex("<item>(.*?)</item>", RegexOption.DOT_MATCHES_ALL).findAll(xml).mapNotNull { m ->
            val x = m.groupValues[1]; val t = tag(x, "title") ?: return@mapNotNull null
            val d = try { fmt.parse(tag(x, "pubDate") ?: "")?.time ?: 0L } catch (_: Exception) { 0L }
            if (d < limite || t.isBlank()) null else Triple(t, tag(x, "link") ?: "", d)
        }.take(k).toList()
        if (l.isEmpty()) return null
        val tit = l.map { (t, _, _) -> val f = Regex("\\s+-\\s+([^-]+)$").find(t)?.groupValues?.get(1) ?: fonte; t.replace(Regex("\\s+-\\s+[^-]+$"), "") + " ($f)" }
        val az = l.take(3).map { (t, u, _) -> Azione("📰 " + (Regex("\\s+-\\s+([^-]+)$").find(t)?.groupValues?.get(1) ?: fonte).take(30), u) }
        return Titoli(tit, az)
    }
    suspend fun notizie(k: Int): Titoli? = withContext(Dispatchers.IO) {
        try { daFeed(get("https://news.google.com/rss?hl=it&gl=IT&ceid=IT:it", 10000), k, "Google News")?.let { return@withContext it } } catch (e: Exception) { android.util.Log.w("Soraya", "notizie Google: $e") }
        try { daFeed(get("https://www.ansa.it/sito/ansait_rss.xml", 10000), k, "ANSA")?.let { return@withContext it } } catch (e: Exception) { android.util.Log.w("Soraya", "notizie ANSA: $e") }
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
    /* file della voce già pronto in cache (stessa chiave di voce()), senza chiedere niente in rete */
    fun voceInCache(testo: String): File? {
        val o = Store.d.opt
        val clean = testo.replace(Regex("[*_#`>]"), "").replace(Regex("https?://\\S+"), "il link").replace(Regex("[\\x{1F300}-\\x{1FAFF}\\x{2600}-\\x{27BF}]"), "").take(2500)
        val f = File(File(Store.app.cacheDir, "voce"), ("v2|" + o.gv + "|" + o.dia + "|" + o.stile + chiavePreset() + "|" + clean).hashCode().toString() + ".wav")
        return if (f.exists() && f.length() > 1000) f else null
    }
    /* true se l'ultimo file di voce() è venuto da Gemini (false = Microsoft) */
    @Volatile var ultimaGemini = false
    fun daMicrosoft(f: File) = File(f.path + ".ms").exists()
    var chiaveFermaFino = 0L
    @Volatile var riserve = 0   // quante volte una voce scelta non è riuscita ed è parlata Isabella
    suspend fun voce(testo: String, attesa: Int = 15000, forza: Boolean = false, soloMicrosoft: Boolean = false, soloGemini: Boolean = false): File? = withContext(Dispatchers.IO) {
        ultimaGemini = false
        val o = Store.d.opt
        val clean = testo.replace(Regex("[*_#`>]"), "").replace(Regex("https?://\\S+"), "il link").replace(Regex("[\\x{1F300}-\\x{1FAFF}\\x{2600}-\\x{27BF}]"), "").take(2500)
        val acc = (Cervello.DIA[o.dia] ?: Cervello.DIA["it"]!!)[2]
        val st = (STILI[o.stile] ?: STILI["dolce"]!!)[1]
        /* note di regia separate dal testo: Gemini legge SOLO la trascrizione (prima a volte leggeva ad alta voce "Say in a sweet voice...") */
        val note = st + (if (acc.isNotBlank()) ", con un accento ${ACCENTO[acc] ?: "italiano"} caldo e simpatico" else "")
        val vecchia = VECCHIE[preset()]
        val accIt = if (acc.isNotBlank()) "Leggi in italiano con un accento ${ACCENTO[acc] ?: "italiano"} caldo e simpatico: " else ""
        val txt = if (vecchia != null) (if (accIt.isNotEmpty()) accIt + clean else if (preset() == "native81" && !(o.fid && o.tono == "passionale")) clean else vecchia + clean)
            else "### NOTE DI REGIA\nStile: $note.\nLingua: solo italiano. Pronuncia SOLO le parole della trascrizione. Non leggere mai ad alta voce queste note, i titoli o la descrizione dello stile.\n\n#### TRASCRIZIONE\n$clean"
        // 25/12/2026: i modelli voce 2.5 li ha spenti Google; nei 3.8 il testo si legge alla lettera e il modo di parlare va in speech_metadata
        val stile = if (vecchia != null) (if (accIt.isNotEmpty()) accIt else vecchia).removePrefix("Leggi ").trim().trimEnd(':') else "in italiano, $note"
        val cache = File(Store.app.cacheDir, "voce").apply { mkdirs() }
        val f = File(cache, ("v2|" + o.gv + "|" + o.dia + "|" + o.stile + chiavePreset() + "|" + clean).hashCode().toString() + ".wav")
        if (f.exists() && f.length() > 1000 && !(soloGemini && daMicrosoft(f))) { ultimaGemini = !daMicrosoft(f); return@withContext f }
        /* 20/12: prima si provavano 2 modelli + server (fino a 45 s) e il tempo scadeva prima della voce Microsoft → voce Android.
           Ora: un solo modello (il "pro" non è gratis), tempi corti, quota finita = 10 minuti diretti su Microsoft. */
        val fermo = soloMicrosoft || soloMs() || (!forza && System.currentTimeMillis() < ttsFermoFino)
        var audio: String? = null; var mime = ""
        if (!fermo && o.gkey.isNotBlank() && System.currentTimeMillis() >= chiaveFermaFino) for (mod in if (vecchia != null) listOf("gemini-3.8-flash-tts", "gemini-3.8-flash-lite-tts") else listOf("gemini-3.8-flash-tts")) {
            try {
                val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", clean).put("speech_metadata", JSONObject().put("style", stile))))))
                    .put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("AUDIO"))
                        .put("speechConfig", JSONObject().put("voiceConfig", JSONObject().put("voice", if (vecchia != null) "Aoede" else o.gv))))
                val j = post(GEM + "$mod:generateContent", body.toString(), attesa, o.gkey)
                val p = j.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optJSONObject("inlineData")
                if (p != null) { audio = p.optString("data"); mime = p.optString("mimeType"); break }
                android.util.Log.w("Soraya", "tts $mod: " + j.optInt("_err"))
                if (j.optInt("_err") == 429) chiaveFermaFino = System.currentTimeMillis() + 600000
            } catch (e: Exception) { android.util.Log.w("Soraya", "tts $mod: $e") }
        }
        // senza chiave, o se la chiave non risponde/ha finito la quota: il server di Massi (stessa voce Gemini), così la voce non cambia a metà
        if (!fermo && audio.isNullOrBlank() && System.currentTimeMillis() >= ttsFermoFino) try {
            val j = post(API, JSONObject().put("action", "tts").put("text", txt).put("voice", if (vecchia != null) "Aoede" else o.gv).toString(), attesa)
            audio = j.optString("audio").takeIf { it.isNotBlank() }; mime = j.optString("mime")
            if (audio == null) android.util.Log.w("Soraya", "tts server: " + j.optString("error"))
            if (audio == null && Regex("429|quota|RESOURCE_EXHAUSTED", RegexOption.IGNORE_CASE).containsMatchIn(j.optString("error"))) ttsFermoFino = System.currentTimeMillis() + 600000
        } catch (_: Exception) {}
        /* 20/12 sera: se l'audio dura molto più del testo, Gemini ha letto anche le istruzioni: si scarta e parla la voce veloce */
        var pcm: ByteArray? = null
        if (!audio.isNullOrBlank()) try {
            val by = Base64.decode(audio, Base64.DEFAULT)
            pcm = if (Regex("wav").containsMatchIn(mime)) by else wav(by, Regex("rate=(\\d+)").find(mime)?.groupValues?.get(1)?.toIntOrNull() ?: 24000)
            val sec = durata(pcm)
            if (sec > clean.length / 9.0 + 3) { android.util.Log.w("Soraya", "voce Gemini scartata: ${"%.1f".format(sec)} s per ${clean.length} caratteri (istruzioni lette?)"); audio = null; pcm = null }
        } catch (_: Exception) { audio = null; pcm = null }
        if (audio.isNullOrBlank() && !fermo && System.currentTimeMillis() >= ttsFermoFino) ttsFermoFino = System.currentTimeMillis() + 60000  // non risponde: per 1 minuto subito Microsoft
        /* niente voce Gemini (quota finita o rete): voce neurale italiana di Microsoft, gratis, prima della voce del telefono */
        if (audio.isNullOrBlank() && soloGemini) return@withContext null
        if (audio.isNullOrBlank()) {
            val pr = PROVA[preset()]!!
            val e = (if (soloMs()) VoceEdge.parla(clean, f, pr[1], pr[2], pr[3]).also { if (it == null) android.util.Log.w("Soraya", "voce ${pr[1]} non riuscita: " + VoceEdge.ultimoErrore + " → Isabella") } else null)
                // riserva veloce di sempre; se era scelta un'altra voce Microsoft, file a parte (non resta in cache al posto di quella scelta)
                ?: VoceEdge.parla(clean, if (soloMs()) File(cache, "r" + f.name).also { riserve++ } else f, "it-IT-IsabellaNeural", "+0%", "+0Hz")
            android.util.Log.w("Soraya", "voce Microsoft: " + (if (e != null) "ok" else "NO " + VoceEdge.ultimoErrore))
            if (e != null) try { File(cache, f.name + ".ms").writeText("1") } catch (_: Exception) {}
            return@withContext e
        }
        ultimaGemini = true
        try { File(f.path + ".ms").delete() } catch (_: Exception) {}
        try {
            f.writeBytes(pcm!!)
            cache.listFiles()?.sortedBy { it.lastModified() }?.dropLast(60)?.forEach { it.delete() }
            f
        } catch (_: Exception) { null }
    }

    /* secondi di un wav 16 bit mono (legge la frequenza dall'intestazione) */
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
