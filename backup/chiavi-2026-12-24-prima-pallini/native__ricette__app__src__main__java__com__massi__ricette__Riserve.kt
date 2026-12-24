package com.massi.ricette

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Chiavi di riserva gratuite: quando Gemini non risponde o ha finito la quota si passa da soli a Groq e poi a OpenRouter.
 * Senza chiavi non parte niente. Ognuno mette le sue: restano solo sul telefono. Stesso file in tutte le app (cambia solo il package).
 */
object Riserve {
    private lateinit var app: Context
    fun init(c: Context) { app = c.applicationContext }
    private fun pref() = app.getSharedPreferences("riserve", Context.MODE_PRIVATE)
    fun leggi(k: String) = if (::app.isInitialized) pref().getString(k, "") ?: "" else ""
    fun salva(k: String, v: String) { pref().edit().putString(k, v.replace(Regex("\\s+"), "")).apply(); fermo.remove(k) }
    fun ci() = leggi("groq").isNotBlank() || leggi("router").isNotBlank()

    // una chiave rifiutata o senza quota si salta per un po', senza perdere tempo a ogni domanda
    private val fermo = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /** messaggi: [{role: user|model, text, img? (jpeg base64)}]. Da chiamare fuori dal thread principale. Mai eccezioni: null se non risponde nessuno. */
    fun chiedi(system: String, messaggi: JSONArray, json: Boolean = false, attesa: Int = 25000): String? {
        val foto = (0 until messaggi.length()).any { messaggi.optJSONObject(it)?.optString("img").orEmpty().isNotBlank() }
        // i modelli gratuiti di Groq usati qui leggono solo testo
        if (!foto) for (m in listOf("openai/gpt-oss-120b", "openai/gpt-oss-20b")) una("groq", "https://api.groq.com/openai/v1/chat/completions", m, system, messaggi, json, attesa)?.let { return it }
        // "openrouter/free" sceglie da solo un modello gratis: non si paga mai
        return una("router", "https://openrouter.ai/api/v1/chat/completions", "openrouter/free", system, messaggi, json, attesa)
    }

    private fun una(chi: String, url: String, modello: String, system: String, messaggi: JSONArray, json: Boolean, attesa: Int): String? {
        val k = leggi(chi)
        if (k.isBlank() || (fermo[chi] ?: 0L) > System.currentTimeMillis()) return null
        return try {
            val l = JSONArray().put(JSONObject().put("role", "system").put("content", system + if (json) "\nRispondi solo con JSON valido." else ""))
            for (i in 0 until messaggi.length()) {
                val m = messaggi.getJSONObject(i); val t = m.optString("text").ifBlank { "." }; val img = m.optString("img")
                val cont: Any = if (img.isBlank()) t else JSONArray().put(JSONObject().put("type", "text").put("text", t))
                    .put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$img")))
                l.put(JSONObject().put("role", if (m.optString("role") == "user") "user" else "assistant").put("content", cont))
            }
            val b = JSONObject().put("model", modello).put("messages", l).put(if (chi == "groq") "max_completion_tokens" else "max_tokens", 4000)
            if (json && chi == "groq") b.put("response_format", JSONObject().put("type", "json_object"))
            val c = URL(url).openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 10000; c.readTimeout = attesa
                c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("Authorization", "Bearer $k")
                c.outputStream.use { it.write(b.toString().toByteArray()) }
                val code = c.responseCode
                val r = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
                if (code >= 400) {
                    Log.w("Riserve", "$chi $modello: errore $code")
                    if (code == 401 || code == 403) fermo[chi] = System.currentTimeMillis() + 3_600_000L
                    else if (chi == "router" && (code == 402 || code == 429)) fermo[chi] = System.currentTimeMillis() + 60_000L
                    return null
                }
                val msg = JSONObject(r).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                val t = (if (msg == null || msg.isNull("content")) "" else msg.optString("content")).replace(Regex("(?s)<think>.*?</think>"), "").trim()
                if (json) {
                    val x = t.indexOf('{'); val y = t.lastIndexOf('}')
                    if (x < 0 || y < x) return null
                    t.substring(x, y + 1).also { JSONObject(it) }
                } else t.ifBlank { null }
            } finally { c.disconnect() }
        } catch (e: Exception) { Log.w("Riserve", "$chi: ${e.javaClass.simpleName}"); null }
    }
}

/** I due campi da mettere sotto la chiave Gemini: si salvano da soli mentre si scrive. */
@Composable
fun ChiaviRiserva(colore: Color = MaterialTheme.colorScheme.onSurface) {
    val ctx = LocalContext.current
    Riserve.init(ctx)
    var g by remember { mutableStateOf(Riserve.leggi("groq")) }
    var o by remember { mutableStateOf(Riserve.leggi("router")) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Chiavi di riserva (gratuite, facoltative): se Gemini finisce la quota, l'app passa da sola alla successiva. Restano sul telefono.", color = colore, fontSize = 13.sp)
        OutlinedTextField(g, { g = it.trim(); Riserve.salva("groq", g) }, Modifier.fillMaxWidth().semantics { contentDescription = "Chiave Groq" }, label = { Text("Chiave Groq") }, singleLine = true)
        PrendiChiave("Groq")
        OutlinedTextField(o, { o = it.trim(); Riserve.salva("router", o) }, Modifier.fillMaxWidth().semantics { contentDescription = "Chiave OpenRouter" }, label = { Text("Chiave OpenRouter") }, singleLine = true)
        PrendiChiave("OpenRouter")
    }
}

/** Il tasto che porta alla pagina giusta per creare la chiave gratis. Va sotto ogni campo dove si incolla una chiave. */
@Composable
fun PrendiChiave(chi: String) {
    val ctx = LocalContext.current
    val u = mapOf("Gemini" to "https://aistudio.google.com/apikey", "Groq" to "https://console.groq.com/keys", "OpenRouter" to "https://openrouter.ai/settings/keys", "Hugging Face" to "https://huggingface.co/settings/tokens")[chi] ?: return
    OutlinedButton({ try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {} }, Modifier.fillMaxWidth()) { Text("Prendi la chiave $chi") }
}
