package com.massi.codice

import android.content.Context
import android.util.Log
import androidx.compose.runtime.mutableStateOf
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * I modelli AI dell'agente, in ordine di riserva: Gemini (server Massi), Pollinations, Qwen e DeepSeek su OpenRouter,
 * Kimi su NVIDIA, Ollama sul PC. Se uno non risponde, va in timeout o dà errore si passa da soli al successivo.
 * Le chiavi (gratuite) di OpenRouter e NVIDIA le mette l'utente in Impostazioni: restano solo sul telefono.
 */
object Modelli {
    class Modello(val id: String, val nome: String, val nota: String)

    val TUTTI = listOf(
        Modello("mio", "La tua chiave", "Gemini (AIza…) o qualsiasi servizio compatibile OpenAI: chiave, indirizzo e modello in Impostazioni"),
        Modello("gemini", "Gemini", "server di Massi, senza chiave"),
        Modello("pollinations", "Pollinations", "text.pollinations.ai, senza chiave (1 risposta ogni 45 s)"),
        Modello("qwen", "Qwen Coder", "OpenRouter, modello gratuito: serve la chiave OpenRouter"),
        Modello("deepseek", "DeepSeek", "OpenRouter, modello gratuito: serve la chiave OpenRouter"),
        Modello("kimi", "Kimi", "build.nvidia.com: serve la chiave NVIDIA"),
        Modello("ollama", "Ollama sul PC", "quando il PC è acceso e raggiungibile"),
    )
    const val MIO_URL = "https://generativelanguage.googleapis.com/v1beta/openai/"
    const val MIO_MODELLO = "gemini-2.5-flash"
    private const val GEMINI = "https://script.google.com/macros/s/AKfycbzNr8BLuo6R9ZnzbLGjiKsYBriw5ErPTgHVBBRxpXmL2ogCh-hPzUisDchDRVBD9XAS/exec"

    private fun pref() = S.app.getSharedPreferences("modelli", Context.MODE_PRIVATE)
    fun leggi(k: String, def: String = "") = pref().getString(k, def) ?: def
    fun salva(k: String, v: String) = pref().edit().putString(k, v.trim()).apply()

    /** Chi ha risposto l'ultima volta (si vede in chat). */
    val ultimo = mutableStateOf("")
    // modelli che hanno appena fallito: per 3 minuti vanno in fondo alla fila, così i pezzi successivi non riaspettano
    private val guasti = mutableMapOf<String, Long>()

    fun ordine(): List<Modello> {
        val pref = leggi("preferito", "auto")
        val base = TUTTI.sortedBy { if (it.id == pref) 0 else 1 }
        val ora = System.currentTimeMillis()
        return base.sortedBy { if (it.id != pref && (guasti[it.id] ?: 0) > ora - 180_000) 1 else 0 }
    }

    /** Prova i modelli uno dopo l'altro. Testo della risposta, oppure null + l'ultimo errore. */
    suspend fun chiedi(sistema: String, msgs: JSONArray, json: Boolean, dici: suspend (String) -> Unit): Pair<String?, String> {
        var errore = ""
        val errori = mutableListOf<String>()
        for (m in ordine()) {
            kotlinx.coroutines.currentCoroutineContext().let { if (!it[kotlinx.coroutines.Job]!!.isActive) throw kotlinx.coroutines.CancellationException() }   // dopo "Ferma" non si prova il modello successivo
            if (errori.size > 0) dici("${errori.last()}: provo con ${m.nome}…")
            val (t, e) = try { uno(m.id, sistema, msgs, json) } catch (x: Exception) { null to (x.javaClass.simpleName + " " + (x.message ?: "")).trim() }
            if (!t.isNullOrBlank()) {
                guasti.remove(m.id); ultimo.value = m.nome
                return t to ""
            }
            if (e != "salta") {
                // solo timeout e rete in fondo alla fila: un rifiuto veloce (es. Gemini su risposte lunghe) non fa perdere tempo
                if ("Timeout" in e || "Exception" in e) guasti[m.id] = System.currentTimeMillis()
                errori += "${m.nome} non risponde"; errore = "${m.nome}: ${e.take(120)}"
            }
            Log.w("Codice", "modello ${m.id}: $e")
        }
        return null to errore.ifBlank { "nessun modello raggiungibile" }
    }

    /** Un modello solo. "salta" = non configurato (manca chiave o indirizzo). */
    private suspend fun uno(id: String, sistema: String, msgs: JSONArray, json: Boolean): Pair<String?, String> = when (id) {
        "mio" -> {
            // presa da Codice AI: qualsiasi servizio compatibile OpenAI con la chiave di Massi (di base Gemini di Google AI Studio)
            val k = leggi("mio_chiave"); if (k.isBlank()) null to "salta" else {
                val base = leggi("mio_url", MIO_URL).ifBlank { MIO_URL }.trim()
                val url = if (base.endsWith("/chat/completions")) base else base.trimEnd('/') + "/chat/completions"
                openai(url, k, leggi("mio_modello", MIO_MODELLO).ifBlank { MIO_MODELLO }, sistema, msgs, 150_000)
            }
        }
        "gemini" -> gemini(sistema, msgs, json)
        "pollinations" -> {
            // i nomi dei modelli gratis cambiano spesso: si usa il primo che il server accetta e lo si ricorda
            var r: Pair<String?, String> = null to "nessun modello"
            for (mod in (listOf(leggi("pollinations_ok")) + listOf("openai-fast", "openai", "mistral", "qwen-coder", "gemini-fast", "deepseek")).filter { it.isNotBlank() }.distinct()) {
                // seme a caso: Pollinations altrimenti può ridare una risposta vecchia dalla cache
                r = openai("https://text.pollinations.ai/openai", null, mod, sistema, msgs, 120_000, extra = { it.put("seed", (1..2_000_000_000).random()) })
                val attesa = Regex("[Rr]etry after (\\d+)").find(r.second)?.groupValues?.get(1)?.toIntOrNull()
                if (r.first == null && attesa != null && attesa <= 50) { kotlinx.coroutines.delay((attesa + 1) * 1000L); r = openai("https://text.pollinations.ai/openai", null, mod, sistema, msgs, 120_000, extra = { it.put("seed", (1..2_000_000_000).random()) }) }
                if (r.first != null) { salva("pollinations_ok", mod); break }
                if ("model" !in r.second.lowercase() && "400" !in r.second && "404" !in r.second) break
            }
            r
        }
        "qwen", "deepseek" -> {
            val k = leggi("openrouter"); if (k.isBlank()) null to "salta" else {
                val mod = gratisOpenRouter(if (id == "qwen") "qwen" else "deepseek")
                if (mod == null) null to "oggi su OpenRouter non c'è un modello ${if (id == "qwen") "Qwen" else "DeepSeek"} gratuito"
                else openai("https://openrouter.ai/api/v1/chat/completions", k, mod, sistema, msgs, 150_000)
            }
        }
        "kimi" -> {
            val k = leggi("nvidia"); if (k.isBlank()) null to "salta" else {
                val mod = leggi("kimi_modello").ifBlank { modelliNvidia().firstOrNull { "kimi" in it } ?: "moonshotai/kimi-k3.1-pro" }
                openai("https://integrate.api.nvidia.com/v1/chat/completions", k, mod, sistema, msgs, 150_000)
            }
        }
        "ollama" -> {
            val base = leggi("ollama").trimEnd('/'); if (base.isBlank()) null to "salta" else {
                var r: Pair<String?, String> = null to "nessun modello su Ollama"
                for (mod in modelliOllama(base)) {
                    r = openai("$base/v1/chat/completions", null, mod, sistema, msgs, 120_000)   // oltre 2 minuti sul PC lento non vale la pena
                    if (!r.first.isNullOrBlank()) break
                }
                r
            }
        }
        else -> null to "salta"
    }

    // la richiesta in corso: "Ferma" la chiude, così l'attesa si interrompe subito
    @Volatile private var corrente: HttpURLConnection? = null
    fun ferma() { Thread { try { corrente?.disconnect() } catch (_: Exception) {} }.start() }

    private fun connessione(url: String, lettura: Int): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000; readTimeout = lettura; useCaches = false
        setRequestProperty("Cache-Control", "no-cache")
        corrente = this
    }

    private fun leggiRisposta(c: HttpURLConnection): Pair<Int, String> {
        val code = c.responseCode
        return code to ((if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: "")
    }

    /** Il server di Massi (Gemini): stesso formato di prima, un secondo tentativo solo se il primo fallisce in fretta. */
    private suspend fun gemini(sistema: String, msgs: JSONArray, json: Boolean): Pair<String?, String> {
        val body = JSONObject().put("system", sistema).put("messages", Controllo.spezza(msgs)).put("json", json).toString()
        var errore = ""
        // il server di Gemini a volte dice "non risponde" e 3 secondi dopo risponde: qualche tentativo veloce costa poco
        for (tentativo in 1..4) {
            val inizio = System.currentTimeMillis()
            val c = connessione(GEMINI, 120_000); c.requestMethod = "POST"; c.doOutput = true
            c.setRequestProperty("Content-Type", "text/plain;charset=utf-8")
            try {
                c.outputStream.use { it.write(body.toByteArray()) }
                val (code, r) = leggiRisposta(c)
                val j = try { JSONObject(r) } catch (_: Exception) { JSONObject() }
                val t = j.optString("text")
                if (t.isNotBlank()) return t to ""
                errore = j.optString("error").ifBlank { "errore $code" }
            } finally { c.disconnect() }
            if (System.currentTimeMillis() - inizio > 20000) break
            if (tentativo < 4) kotlinx.coroutines.delay(2000)
        }
        return null to errore
    }

    /** Qualsiasi servizio compatibile OpenAI (Pollinations, OpenRouter, NVIDIA, Ollama). */
    private fun openai(url: String, chiave: String?, modello: String, sistema: String, msgs: JSONArray, lettura: Int,
                       extra: (JSONObject) -> Unit = {}): Pair<String?, String> {
        val m = JSONArray().put(JSONObject().put("role", "system").put("content", sistema))
        for (i in 0 until msgs.length()) {
            val x = msgs.getJSONObject(i)
            m.put(JSONObject().put("role", if (x.optString("role") == "model") "assistant" else "user").put("content", x.optString("text")))
        }
        val body = JSONObject().put("model", modello).put("messages", m).put("temperature", 0.4).put("max_tokens", 16000).put("stream", false)
        extra(body)
        val c = connessione(url, lettura); c.requestMethod = "POST"; c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json")
        if (chiave != null) c.setRequestProperty("Authorization", "Bearer $chiave")
        try {
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val (code, r) = leggiRisposta(c)
            val j = try { JSONObject(r) } catch (_: Exception) { return null to "errore $code ${r.take(100)}" }
            val t = j.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content") ?: ""
            // i modelli che "pensano" (qwen3, deepseek-r1) mettono il ragionamento tra <think></think>
            val pulito = t.replace(Regex("(?s)<think>.*?</think>"), "").trim()
            if (pulito.isNotBlank()) return pulito to ""
            val e = j.optJSONObject("error")?.optString("message") ?: j.optString("error")
            return null to "errore $code ${e.ifBlank { r }.take(120)}"
        } finally { c.disconnect() }
    }

    private fun getJson(url: String, chiave: String? = null, lettura: Int = 20_000): JSONObject? = try {
        val c = connessione(url, lettura); c.connectTimeout = minOf(10_000, lettura); if (chiave != null) c.setRequestProperty("Authorization", "Bearer $chiave")
        try { JSONObject(leggiRisposta(c).second) } finally { c.disconnect() }
    } catch (_: Exception) { null }

    /** Il modello gratuito di OpenRouter con quel nome (per Qwen si preferisce "coder"); cambia spesso, quindi si cerca ogni volta. */
    private fun gratisOpenRouter(chi: String): String? {
        val a = getJson("https://openrouter.ai/api/v1/models")?.optJSONArray("data") ?: return null
        val ids = (0 until a.length()).map { a.getJSONObject(it).optString("id") }.filter { it.endsWith(":free") && chi in it.lowercase() }
        return ids.firstOrNull { "coder" in it } ?: ids.firstOrNull()
    }

    private fun modelliNvidia(): List<String> {
        val a = getJson("https://integrate.api.nvidia.com/v1/models")?.optJSONArray("data") ?: return emptyList()
        return (0 until a.length()).map { a.getJSONObject(it).optString("id") }
    }

    /** Modelli di Ollama: quello scelto in Impostazioni, poi quelli installati (i "cloud" per ultimi: chiedono crediti). */
    private fun modelliOllama(base: String): List<String> {
        val scelto = leggi("ollama_modello")
        val a = getJson("$base/api/tags", lettura = 5_000)?.optJSONArray("models") ?: return emptyList()   // PC spento, occupato o non raggiungibile: si salta subito
        val tutti = (0 until a.length()).map { a.getJSONObject(it) }
            .sortedWith(compareBy<JSONObject> { if (":cloud" in it.optString("name")) 1 else 0 }.thenByDescending { it.optLong("size") })
            .map { it.optString("name") }
        return (listOfNotNull(scelto.ifBlank { null }) + tutti).distinct().take(1)   // un modello solo: sul PC lento provarne tre vuol dire aspettare troppo
    }
}
