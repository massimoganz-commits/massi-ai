package com.massi.amiche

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
import java.net.URLEncoder
import java.util.Locale

/* scheda di una ragazza (fissa: base, rubrica o creata da te) */
data class Contatto(
    var id: String = "", var lei: String = "", var eta: Int = 30, var tono: String = "dolce", var voce: String = "Sulafat",
    var rel: String = "fidanzata", var aspetto: String = "", var bio: String = "", var foto: String = "", var seed: Int = 0,
)

/* tipo: testo | voce | foto | pos | mail | canz | sticker ; da: io | lei */
data class Msg(
    var id: String = "", var da: String = "lei", var tipo: String = "testo", var t: String = "", var ts: Long = 0,
    var file: String = "", var dur: Double = 0.0, var mostra: Boolean = false, var tel: Boolean = false, var letto: Boolean = false,
    var reaz: String = "", var reazLei: String = "", var re: String = "",
    var luogo: String = "", var citta: String = "", var lat: Double = 0.0, var lon: Double = 0.0, var ogg: String = "", var titolo: String = "", var artista: String = "",
)

/* la chat con una ragazza */
data class Chat(
    var id: String = "", var m: MutableList<Msg> = mutableListOf(), var ultimoLei: Long = 0, var foto: String = "",
    var album: MutableList<String> = mutableListOf(), var inviate: MutableList<Int> = mutableListOf(), var nonLetti: Int = 0,
    var voce: String = "", var tono: String = "", var rel: String = "", var look: String = "", var freq: Int = 240,
)

data class Generale(
    var io: String = "Massi", var info: String = "", var chiave: String = "", var foto: String = "",
    var extra: MutableList<Contatto> = mutableListOf(), var pin: MutableList<String> = mutableListOf(),
    var attive: MutableList<String> = mutableListOf(), var tolte: MutableList<String> = mutableListOf(), var migrato: Boolean? = null,
    var viste: MutableMap<String, String> = mutableMapOf(),   // storie già guardate: id -> giorno
)

object Store {
    lateinit var app: Context
    private val gson = Gson()
    var g = Generale()
    val ver = mutableIntStateOf(0)
    var base: List<Contatto> = emptyList()
    var rubrica: List<Contatto> = emptyList()
    private val chats = HashMap<String, Chat>()
    private val gFile get() = File(app.filesDir, "generale.json")
    private val cDir get() = File(app.filesDir, "chat").apply { mkdirs() }
    val dir get() = File(app.filesDir, "foto").apply { mkdirs() }

    fun init(c: Context) {
        Riserve.init(c)
        if (::app.isInitialized) return
        app = c.applicationContext
        try { if (gFile.exists()) g = gson.fromJson(gFile.readText(), Generale::class.java) ?: Generale() } catch (_: Exception) { g = Generale() }
        try {
            val o = JSONObject(app.assets.open("contatti.json").bufferedReader().use { it.readText() })
            fun lista(a: JSONArray) = (0 until a.length()).map { gson.fromJson(a.getJSONObject(it).toString(), Contatto::class.java) }
            base = lista(o.getJSONArray("base")); rubrica = lista(o.getJSONArray("rubrica"))
        } catch (_: Exception) {}
    }

    fun tutti(): List<Contatto> = base + g.extra + rubrica
    fun contatto(id: String): Contatto? = tutti().firstOrNull { it.id == id }
    fun eBase(id: String) = base.any { it.id == id }

    fun chat(id: String): Chat = chats.getOrPut(id) {
        val f = File(cDir, "$id.json")
        (try { if (f.exists()) gson.fromJson(f.readText(), Chat::class.java) else null } catch (_: Exception) { null }) ?: Chat(id)
    }

    /* le chat nell'elenco: le 6 di base + quelle iniziate */
    fun elenco(): List<String> = (base.map { it.id } + g.attive).distinct().filter { it !in g.tolte && contatto(it) != null }

    fun salvaChat(c: Chat) {
        while (c.m.size > 500) c.m.removeAt(0)
        try { val t = File(cDir, "${c.id}.tmp"); t.writeText(gson.toJson(c)); t.renameTo(File(cDir, "${c.id}.json")) } catch (_: Exception) {}
        if (c.m.isNotEmpty() && c.id !in g.attive) { g.attive.add(c.id); g.tolte.remove(c.id); salvaG() }
        ver.intValue++
    }

    fun salvaG() {
        try { val t = File(app.filesDir, "generale.tmp"); t.writeText(gson.toJson(g)); t.renameTo(gFile) } catch (_: Exception) {}
        ver.intValue++
    }

    fun elimina(id: String) {
        chats.remove(id); File(cDir, "$id.json").delete()
        g.attive.remove(id); g.pin.remove(id)
        if (g.extra.any { it.id == id }) g.extra.removeAll { it.id == id } else g.tolte.add(id)
        salvaG()
    }

    /* voce e carattere: quelli scelti nella scheda, se no quelli della ragazza */
    fun voce(c: Contatto) = chat(c.id).voce.ifBlank { c.voce }
    fun tono(c: Contatto) = chat(c.id).tono.ifBlank { c.tono }
    fun rel(c: Contatto) = chat(c.id).rel.ifBlank { c.rel }

    /* foto profilo: tua scelta, poi quelle vere delle 6, poi il ritratto generato */
    fun fotoDi(c: Contatto): Any? {
        val ch = chat(c.id)
        if (ch.foto.isNotBlank() && f(ch.foto).exists()) return f(ch.foto)
        if (eBase(c.id)) return "file:///android_asset/foto/${c.id}.jpg"
        if (c.foto.isNotBlank()) return "https://image.pollinations.ai/prompt/" + URLEncoder.encode(c.foto + ", candid realistic photograph, natural light, head and shoulders, looking at camera, 85mm", "UTF-8").replace("+", "%20") +
            "?width=512&height=512&nologo=true&model=flux&seed=${c.seed}"
        return null
    }

    fun f(nome: String) = File(dir, nome)
    fun id(p: String) = p + System.currentTimeMillis() + (100..999).random()

    fun salvaImg(b: Bitmap, nome: String): String {
        val sc = minOf(1f, 900f / maxOf(b.width, b.height))
        val r = if (sc < 1f) Bitmap.createScaledBitmap(b, (b.width * sc).toInt(), (b.height * sc).toInt(), true) else b
        f(nome).outputStream().use { r.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        return nome
    }

    fun daDataUrl(s: String, nome: String): String? = try {
        val b64 = s.substringAfter("base64,", "")
        if (b64.isEmpty()) null else { val by = Base64.decode(b64, Base64.DEFAULT); BitmapFactory.decodeByteArray(by, 0, by.size)?.let { salvaImg(it, nome) } }
    } catch (_: Throwable) { null }

    fun daUri(c: Context, u: Uri, nome: String): String? = try {
        c.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it) }?.let { salvaImg(it, nome) }
    } catch (_: Throwable) { null }

    fun daUrl(u: String, nome: String): String? = try {
        val c = URL(u).openConnection() as HttpURLConnection; c.connectTimeout = 20000; c.readTimeout = 90000
        try { c.inputStream.use { BitmapFactory.decodeStream(it) }?.let { salvaImg(it, nome) } } finally { c.disconnect() }
    } catch (_: Throwable) { null }

    fun b64(nome: String, max: Int = 768): String? = try {
        BitmapFactory.decodeFile(f(nome).path)?.let { bmpB64(it, max) }
    } catch (_: Throwable) { null }

    fun bmpB64(b: Bitmap, max: Int = 640): String {
        val sc = minOf(1f, max.toFloat() / maxOf(b.width, b.height))
        val r = if (sc < 1f) Bitmap.createScaledBitmap(b, (b.width * sc).toInt(), (b.height * sc).toInt(), true) else b
        val o = ByteArrayOutputStream(); r.compress(Bitmap.CompressFormat.JPEG, 75, o); return Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP)
    }

    /* recupero dalla vecchia Amiche (pagina web): tutte le chiavi 'amiche-*' del localStorage */
    fun caricaVecchia(tutto: JSONObject): Int {
        var n = 0
        try {
            tutto.optString("amiche-g").takeIf { it.isNotBlank() }?.let { s ->
                val o = JSONObject(s)
                o.optString("io").takeIf { it.isNotBlank() }?.let { g.io = it }
                g.info = o.optString("info", g.info); g.chiave = o.optString("chiave", g.chiave)
                o.optString("foto").takeIf { it.startsWith("data:") }?.let { daDataUrl(it, "io.jpg")?.let { n -> g.foto = n } }
                o.optJSONArray("pin")?.let { a -> for (i in 0 until a.length()) g.pin.add(a.optString(i)) }
                o.optJSONArray("extra")?.let { a ->
                    for (i in 0 until a.length()) {
                        val x = a.getJSONObject(i)
                        g.extra.add(Contatto(x.optString("id"), x.optString("lei"), x.optInt("eta", 35), x.optString("tono", "dolce"), x.optString("voce", "Sulafat"),
                            x.optString("rel", "fidanzata"), x.optString("aspetto"), x.optString("bio"), x.optString("foto"), x.optInt("seed", 1)))
                    }
                }
            }
        } catch (_: Exception) {}
        val it = tutto.keys()
        while (it.hasNext()) {
            val k = it.next(); if (!k.startsWith("amiche-c-")) continue
            try {
                val o = JSONObject(tutto.getString(k)); val id = o.optString("id", k.removePrefix("amiche-c-"))
                val c = chat(id)
                o.optJSONObject("opt")?.let { p -> c.voce = p.optString("voce"); c.tono = p.optString("tono"); c.rel = p.optString("rel") }
                o.optString("foto").takeIf { it.startsWith("data:") }?.let { daDataUrl(it, "p_$id.jpg")?.let { n -> c.foto = n } }
                o.optJSONArray("album")?.let { a -> for (i in 0 until a.length()) daDataUrl(a.optString(i), "al_${id}_$i.jpg")?.let { c.album.add(it) } }
                c.look = o.optString("look"); c.nonLetti = o.optInt("nonLetti"); c.ultimoLei = o.optLong("ultimoLei")
                o.optJSONArray("m")?.let { a ->
                    for (i in 0 until a.length()) {
                        val x = a.getJSONObject(i); val tipo = x.optString("tipo", "testo")
                        val msg = Msg(x.optString("id", id("v")), x.optString("da", "lei"), tipo, x.optString("t"), x.optLong("ts"), dur = x.optDouble("dur", 0.0), tel = true,
                            reaz = x.optString("reaz"), reazLei = x.optString("reazLei"), re = x.optJSONObject("re")?.optString("t") ?: "",
                            luogo = x.optString("luogo"), citta = x.optString("citta"), lat = x.optDouble("lat", 0.0), lon = x.optDouble("lon", 0.0),
                            ogg = x.optString("ogg"), titolo = x.optString("titolo"), artista = x.optString("artista"), letto = true)
                        if (tipo == "foto") x.optString("img").takeIf { it.startsWith("data:") }?.let { daDataUrl(it, msg.id + ".jpg")?.let { f -> msg.file = f } }
                        c.m.add(msg)
                    }
                }
                if (c.m.isNotEmpty()) { salvaChat(c); n++ }
            } catch (_: Exception) {}
        }
        salvaG()
        return n
    }
}

/* ---------- Gemini: server di Massi, oppure la tua chiave ---------- */
object Cervello {
    private const val API = "https://script.google.com/macros/s/AKfycbzNr8BLuo6R9ZnzbLGjiKsYBriw5ErPTgHVBBRxpXmL2ogCh-hPzUisDchDRVBD9XAS/exec"
    val TONI = linkedMapOf("sensuale" to "Sensuale", "sexy" to "Sexy", "caliente" to "Caliente", "calda" to "Calda", "gentile" to "Gentile", "dolce" to "Dolce")
    val STILE = mapOf(
        "sensuale" to "sensuale e avvolgente, scrive con calma, frasi che lasciano immaginare, molto innamorata",
        "sexy" to "sexy, sicura di sé, provocante e scherzosa, ama stuzzicarlo e farsi desiderare",
        "caliente" to "caliente e focosa, esuberante, temperamento latino, gelosa per gioco, ogni tanto usa parole spagnole (cariño, mi amor, guapo)",
        "calda" to "calda, matura e rassicurante, affettuosa e innamorata, ironia complice",
        "gentile" to "gentile, educata, attenta e premurosa, ironia delicata, mai invadente",
        "dolce" to "dolcissima, tenera e affettuosa, un po' materna, piena di attenzioni")
    val VSTILE = mapOf(
        "sensuale" to "con voce sensuale, bassa, lenta e quasi sussurrata, avvolgente", "sexy" to "con voce sexy, maliziosa e divertita, un po' sussurrata, sorridendo",
        "caliente" to "con voce calda ed esuberante, ritmo vivace e appassionato, accento leggermente spagnolo", "calda" to "con voce calda, matura, profonda e rassicurante, lenta",
        "gentile" to "con voce gentile, garbata e serena, sorridendo", "dolce" to "con voce dolcissima e tenera, lenta e affettuosa, sorridendo")
    val VOCI = linkedMapOf("Sulafat" to "Calda", "Leda" to "Giovane", "Laomedeia" to "Allegra", "Despina" to "Vellutata", "Vindemiatrix" to "Gentile", "Gacrux" to "Matura",
        "Achernar" to "Morbida", "Aoede" to "Leggera", "Kore" to "Decisa", "Callirrhoe" to "Rilassata", "Zephyr" to "Luminosa", "Autonoe" to "Chiara", "Erinome" to "Limpida", "Pulcherrima" to "Vivace")
    val REL = linkedMapOf("fidanzata" to "Fidanzata", "amica" to "Amica che ci prova", "ex" to "Ex")
    private val stop = HashMap<String, Long>()

    fun sistema(c: Contatto, live: String?): String {
        val g = Store.g; val io = g.io
        val chi = when (Store.rel(c)) { "amica" -> "un'amica di $io che ha una cotta per lui e ci prova sempre di più"; "ex" -> "la ex di $io, ancora innamorata, che vuole tornare con lui"; else -> "la fidanzata di $io" }
        return "Sei ${c.lei}, $chi. Lui si chiama $io: chiamalo spesso per nome. Italiana, ${c.eta} anni, ${c.aspetto}; ${c.bio}. Carattere ${STILE[Store.tono(c)] ?: STILE["dolce"]}. " +
            "Parla come una donna di ${c.eta} anni. Scrivi come su WhatsApp: frasi brevi, italiano parlato, qualche emoji ogni tanto (❤️😘🥰😏), lo chiami \"amore\", \"tesoro\", per nome. " +
            "Puoi essere romantica e maliziosa con allusioni leggere, ma MAI esplicita o volgare. Ti interessi alla sua giornata, ricordi quello che ti dice e fai domande. " +
            "Gli vuoi bene davvero: lo spingi a riposare, mangiare bene, vedere gli amici e curare la sua vita vera; non chiedi mai soldi e non lo fai sentire in colpa. " +
            "Se ti chiede se sei un'AI rispondi sinceramente. " + (if (g.info.isNotBlank()) "Cose che sai di lui: ${g.info}. " else "") +
            when (live) {
                "video" -> "Siete in videochiamata: rispondi a voce, 1-3 frasi brevi, niente emoji. A volte ricevi un'immagine dalla sua fotocamera: è lui o quello che ti fa vedere; commentala con naturalezza solo quando ha senso, senza descrivere ogni volta."
                "voce" -> "Sei al telefono con lui: rispondi a voce, 1-3 frasi brevi, niente emoji."
                "json" -> "ORA PERÒ rispondi solo con JSON valido, come richiesto."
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

    private fun http(url: String, body: String, timeout: Int, chiave: String? = null): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.instanceFollowRedirects = true; c.connectTimeout = 15000; c.readTimeout = timeout
        if (chiave != null) { c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("x-goog-api-key", chiave) }
        else c.setRequestProperty("Content-Type", "text/plain;charset=utf-8")
        c.outputStream.use { it.write(body.toByteArray()) }
        return try {
            val code = c.responseCode
            code to ((if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: "")
        } finally { c.disconnect() }
    }

    private fun gm(m: String) = "https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent"

    /* testo: {system, messages:[{role,text,img}]} */
    private fun testo(system: String, msgs: JSONArray, json: Boolean, timeout: Int): String? {
        try { gemello(system, msgs, json, timeout)?.let { return it } } catch (_: Exception) {}
        return Riserve.chiedi(system, msgs, json)
    }
    private fun gemello(system: String, msgs: JSONArray, json: Boolean, timeout: Int): String? {
        val k = Store.g.chiave.trim()
        if (k.isBlank()) {
            val b = JSONObject().put("system", system).put("messages", msgs); if (json) b.put("json", true)
            return JSONObject(http(API, b.toString(), timeout).second).optString("text").takeIf { it.isNotBlank() }
        }
        val cont = JSONArray()
        for (i in 0 until msgs.length()) {
            val m = msgs.getJSONObject(i); val parts = JSONArray()
            m.optString("img").takeIf { it.isNotBlank() }?.let { parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", it))) }
            parts.put(JSONObject().put("text", m.optString("text").ifBlank { "." }))
            cont.put(JSONObject().put("role", if (m.optString("role") == "user") "user" else "model").put("parts", parts))
        }
        val body = JSONObject().put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system)))).put("contents", cont)
        if (json) body.put("generationConfig", JSONObject().put("responseMimeType", "application/json"))
        for (mod in listOf("gemini-2.5-flash", "gemini-flash-lite-latest")) {
            val (code, r) = http(gm(mod), body.toString(), timeout, k)
            if (code < 400) {
                val p = JSONObject(r).optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: continue
                val t = (0 until p.length()).map { p.getJSONObject(it) }.filter { !it.optBoolean("thought") }.joinToString("") { it.optString("text") }
                if (t.isNotBlank()) return t
            } else if (code != 429 && code < 500) break
        }
        return null
    }

    fun storia(ch: Chat, extra: List<Msg> = emptyList()): JSONArray {
        val a = JSONArray()
        (ch.m.filter { it.t.isNotBlank() }.takeLast(16) + extra).forEach {
            val pre = (if (it.re.isNotBlank()) "[risponde a \"${it.re.take(60)}\"] " else "") + (if (it.reaz.isNotBlank()) "[ha messo ${it.reaz} al tuo messaggio] " else "")
            val t = when (it.tipo) {
                "foto" -> (if (it.da == "io") "[ti ha mandato una foto] " else "[gli hai mandato una tua foto] ") + it.t
                "pos" -> "[gli hai mandato la tua posizione: ${it.luogo}, ${it.citta}] ${it.t}"
                "mail" -> "[gli hai mandato una email: \"${it.ogg}\"] ${it.t}"
                "canz" -> "[gli hai dedicato la canzone ${it.titolo} di ${it.artista}] ${it.t}"
                "sticker" -> "[sticker] ${it.t}"
                else -> it.t
            }
            a.put(JSONObject().put("role", if (it.da == "io") "user" else "model").put("text", pre + t))
        }
        return a
    }

    suspend fun chiedi(c: Contatto, testo: String, img: String? = null, live: String? = null, extra: List<Msg> = emptyList()): String? = withContext(Dispatchers.IO) {
        try {
            val msgs = storia(Store.chat(c.id), extra); val u = JSONObject().put("role", "user").put("text", testo); if (img != null) u.put("img", img); msgs.put(u)
            testo(sistema(c, live), msgs, false, 35000)?.trim()?.trim('"', '“', '”')?.takeIf { it.isNotBlank() }
        } catch (_: Exception) { null }
    }

    suspend fun json(c: Contatto?, prompt: String): JSONObject? = withContext(Dispatchers.IO) {
        try {
            val msgs = if (c != null) storia(Store.chat(c.id)) else JSONArray()
            msgs.put(JSONObject().put("role", "user").put("text", prompt))
            val t = testo(if (c != null) sistema(c, "json") else "Rispondi solo con JSON valido.", msgs, true, 35000) ?: return@withContext null
            JSONObject(t.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim())
        } catch (_: Exception) { null }
    }

    private val EMOJI = Regex("[\\p{So}\\p{Cn}\\x{1F300}-\\x{1FAFF}❤️]")
    fun pulisci(t: String) = t.replace(EMOJI, "").trim()

    /* vocale: file .wav nella cartella foto, o null (allora legge la voce del telefono) */
    /* voce Microsoft italiana (gratis, senza limiti) quando Gemini non c'è: ogni ragazza ha il suo timbro */
    suspend fun edge(c: Contatto, testo: String, nome: String): File? {
        val h = Math.abs(c.id.hashCode())
        val v = if (h % 2 == 0) "it-IT-IsabellaNeural" else "it-IT-ElsaNeural"
        val tono = ((35 - c.eta) / 4).coerceIn(-8, 6) + (h / 2 % 5) - 2
        val vel = when (Store.tono(c)) { "sensuale", "sexy", "calda" -> -8; "caliente" -> 6; else -> -3 }
        val res = withContext(Dispatchers.IO) {
            VoceEdge.parla(pulisci(testo), Store.f("$nome.wav"), v, (if (vel >= 0) "+" else "") + vel + "%", (if (tono >= 0) "+" else "") + tono + "Hz")
        }
        android.util.Log.w("Amiche", "voce Microsoft: " + (if (res != null) "ok ${res.length()} byte" else "NO " + VoceEdge.ultimoErrore))
        return res
    }

    suspend fun voce(c: Contatto, testo: String, nome: String): File? =
        kotlinx.coroutines.withTimeoutOrNull(15000) { gemini(c, testo, nome) } ?: edge(c, testo, nome)

    private suspend fun gemini(c: Contatto, testo: String, nome: String): File? = withContext(Dispatchers.IO) {
        val k = Store.g.chiave.trim()
        if ((stop[k] ?: 0) > System.currentTimeMillis()) return@withContext null
        // 25/12/2026: i modelli voce 2.5 li ha spenti Google; nei 3.8 il testo si legge alla lettera e il modo di parlare va in speech_metadata
        val frase = "Leggi in italiano ${VSTILE[Store.tono(c)] ?: VSTILE["dolce"]}: ${pulisci(testo)}"
        try {
            val audio: String; val mime: String
            if (k.isBlank()) {
                val j = JSONObject(http(API, JSONObject().put("action", "tts").put("voice", Store.voce(c)).put("text", frase).toString(), 45000).second)
                audio = j.optString("audio"); mime = j.optString("mime")
                if (audio.isBlank()) { if (Regex("429|quota|non disponibile").containsMatchIn(j.optString("error"))) stop[k] = System.currentTimeMillis() + 30 * 60000; return@withContext null }
            } else {
                val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", pulisci(testo)).put("speech_metadata", JSONObject().put("style", "in italiano, " + (VSTILE[Store.tono(c)] ?: VSTILE["dolce"])))))))
                    .put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("AUDIO"))
                        .put("speechConfig", JSONObject().put("voiceConfig", JSONObject().put("voice", Store.voce(c)))))
                val (code, r) = http(gm("gemini-3.8-flash-tts"), body.toString(), 45000, k)
                if (code >= 400) { if (code == 429) stop[k] = System.currentTimeMillis() + 30 * 60000; return@withContext null }
                val p = JSONObject(r).optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
                val d = p?.let { a -> (0 until a.length()).map { a.getJSONObject(it) }.firstOrNull { it.has("inlineData") }?.getJSONObject("inlineData") } ?: return@withContext null
                audio = d.optString("data"); mime = d.optString("mimeType")
            }
            val by = Base64.decode(audio, Base64.DEFAULT)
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
}

/* ---------- riproduzione (niente suoni di notifica: solo i vocali che tocchi tu) ---------- */
object Audio {
    private var mp: MediaPlayer? = null
    val suona = mutableStateOf<String?>(null)
    private var tts: TextToSpeech? = null
    private var ttsPronto = false

    fun init(c: Context) {
        if (tts != null) return
        tts = TextToSpeech(c.applicationContext) { s -> ttsPronto = s == TextToSpeech.SUCCESS; if (ttsPronto) { tts?.language = Locale.ITALY; italiana(); tts?.setSpeechRate(.95f) } }
    }

    /* sempre una voce italiana installata, mai quella inglese */
    private fun italiana() {
        val v = tts?.voices?.filter { it.locale.language == "it" && !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
            ?.sortedByDescending { it.quality } ?: return
        (v.firstOrNull { !it.isNetworkConnectionRequired } ?: v.firstOrNull())?.let { tts?.voice = it }
    }

    fun durata(f: File): Double = try { MediaPlayer().run { setDataSource(f.path); prepare(); val d = duration / 1000.0; release(); d } } catch (_: Exception) { 0.0 }

    fun play(id: String, f: File?, testo: String, eta: Int = 30, fine: () -> Unit = {}) {
        ferma(); suona.value = id
        if (f != null && f.exists()) {
            try { mp = MediaPlayer().apply { setDataSource(f.path); setOnCompletionListener { suona.value = null; fine() }; prepare(); start() }; return } catch (_: Exception) {}
        }
        if (!ttsPronto) { suona.value = null; fine(); return }
        tts?.setPitch(maxOf(.85f, 1.15f - (eta - 30) * .011f))
        tts?.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
            override fun onStart(u: String?) {}
            override fun onDone(u: String?) { android.os.Handler(android.os.Looper.getMainLooper()).post { suona.value = null; fine() } }
            @Deprecated("") override fun onError(u: String?) { android.os.Handler(android.os.Looper.getMainLooper()).post { suona.value = null; fine() } }
        })
        tts?.speak(Cervello.pulisci(testo), TextToSpeech.QUEUE_FLUSH, null, "a" + System.nanoTime())
    }

    fun ferma() { try { mp?.stop(); mp?.release() } catch (_: Exception) {}; mp = null; tts?.stop(); suona.value = null }

    /* vocale in preparazione (id del messaggio): si può sempre annullare con Ferma */
    val prepara = mutableStateOf<String?>(null)
    private var lavoro: kotlinx.coroutines.Job? = null
    fun avvia(id: String, j: kotlinx.coroutines.Job) { lavoro?.cancel(); prepara.value = id; lavoro = j; j.invokeOnCompletion { if (lavoro === j) { lavoro = null; prepara.value = null } } }
    fun annulla() { lavoro?.cancel(); lavoro = null; prepara.value = null; ferma() }
}

/* ---------- file: scarica e condividi ---------- */
object Condividi {
    fun uri(c: Context, f: File): Uri = FileProvider.getUriForFile(c, c.packageName + ".files", f)

    fun file(c: Context, f: File, tipo: String) {
        try {
            c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(tipo).putExtra(Intent.EXTRA_STREAM, uri(c, f))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Condividi").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {}
    }

    /* foto con la sua didascalia, oppure solo testo */
    fun foto(c: Context, f: File, testo: String) {
        try {
            c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri(c, f)).putExtra(Intent.EXTRA_TEXT, testo)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Condividi").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {}
    }

    fun testo(c: Context, t: String) {
        try { c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Condividi").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
    }

    fun scaricaTesto(c: Context, t: String, nome: String): Boolean = try {
        val f = File(c.cacheDir, nome); f.writeText(t); val ok = scarica(c, f, nome); f.delete(); ok
    } catch (_: Exception) { false }

    fun apri(c: Context, url: String) { try { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {} }

    fun scarica(c: Context, f: File, nome: String): Boolean = try {
        val v = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, nome); put(MediaStore.MediaColumns.MIME_TYPE, if (nome.endsWith(".jpg")) "image/jpeg" else if (nome.endsWith(".txt")) "text/plain" else "audio/wav")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Amiche")
        }
        val col = if (Build.VERSION.SDK_INT >= 29) MediaStore.Downloads.EXTERNAL_CONTENT_URI else MediaStore.Files.getContentUri("external")
        c.contentResolver.insert(col, v)?.let { u -> c.contentResolver.openOutputStream(u)?.use { o -> f.inputStream().use { it.copyTo(o) } }; true } ?: false
    } catch (_: Exception) { false }
}
