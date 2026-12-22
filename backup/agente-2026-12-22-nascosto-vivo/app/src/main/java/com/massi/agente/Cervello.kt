package com.massi.agente

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/* Gemini: server di Massi (gratis), oppure la tua chiave Gemini */
object Cervello {
    private const val API = "https://script.google.com/macros/s/AKfycbzNr8BLuo6R9ZnzbLGjiKsYBriw5ErPTgHVBBRxpXmL2ogCh-hPzUisDchDRVBD9XAS/exec"
    var ultimoErrore = ""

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

    /** Il server di Google ogni tanto risponde con una pagina d'errore (404, 500) invece della risposta: passa da solo, quindi riprovo. Mai mostrare quella pagina a Massi. */
    private fun server(b: String, prove: Int): JSONObject {
        for (n in 1..prove) {
            if (n > 1) Thread.sleep(1200L * n)
            val (code, r) = try { http(API, b, 40000) } catch (e: java.net.SocketTimeoutException) { ultimoErrore = "ci mette troppo a rispondere"; if (n >= 2) break else continue }
                catch (e: java.io.IOException) { ultimoErrore = "manca la connessione a internet"; continue }
            val o = try { JSONObject(r) } catch (_: Exception) { null }
            if (o != null && o.optString("text").isNotBlank()) return o
            ultimoErrore = if (o == null) "il server è occupato, errore $code" else o.optString("error").ifBlank { "risposta vuota" }.take(120)
            android.util.Log.w("Guida", "server: tentativo $n, $ultimoErrore")
            if (o != null && !r.contains("gemini non risponde")) break
        }
        return JSONObject()
    }

    private fun gm(m: String) = "https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent"

    private fun testo(system: String, domanda: String): String? {
        val k = Store.d.chiave.trim()
        if (k.isBlank()) {
            val msgs = JSONArray().put(JSONObject().put("role", "user").put("text", domanda))
            val b = JSONObject().put("system", system).put("messages", msgs).put("json", true)
            return server(b.toString(), 4).optString("text").takeIf { it.isNotBlank() }
        }
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", domanda)))))
            .put("generationConfig", JSONObject().put("responseMimeType", "application/json"))
        for (mod in listOf("gemini-2.5-flash", "gemini-flash-lite-latest")) {
            val (code, r) = http(gm(mod), body.toString(), 40000, k)
            if (code < 400) {
                val p = JSONObject(r).optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: continue
                val t = (0 until p.length()).map { p.getJSONObject(it) }.filter { !it.optBoolean("thought") }.joinToString("") { it.optString("text") }
                if (t.isNotBlank()) return t
            } else { ultimoErrore = "Gemini $code"; if (code != 429 && code < 500) break }
        }
        return null
    }

    /** Il prossimo passo di "Usa il telefono". Il server di Massi tiene 4000 caratteri a messaggio e 10 messaggi: lo schermo lungo si manda a pezzi. */
    suspend fun passo(system: String, domanda: String, foto: String?): JSONObject? = withContext(Dispatchers.IO) {
        try {
            val k = Store.d.chiave.trim()
            val t = if (k.isBlank()) {
                val msgs = JSONArray(); var r = domanda
                while (r.isNotEmpty() && msgs.length() < 9) {
                    val n = if (r.length <= 3800) r.length else r.lastIndexOf('\n', 3799).let { if (it < 1500) 3799 else it + 1 }
                    msgs.put(JSONObject().put("role", "user").put("text", r.substring(0, n))); r = r.substring(n)
                }
                if (foto != null) msgs.getJSONObject(msgs.length() - 1).put("img", foto)
                server(JSONObject().put("system", system).put("messages", msgs).put("json", true).toString(), 2).optString("text").ifBlank { null }
            } else {
                val parti = JSONArray().put(JSONObject().put("text", domanda))
                if (foto != null) parti.put(JSONObject().put("inlineData", JSONObject().put("mimeType", "image/jpeg").put("data", foto)))
                val body = JSONObject().put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
                    .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parti)))
                    .put("generationConfig", JSONObject().put("responseMimeType", "application/json").put("temperature", 0.2)).toString()
                var out: String? = null
                for (mod in listOf("gemini-2.5-flash", "gemini-flash-lite-latest")) {
                    val (code, r) = http(gm(mod), body, 40000, k)
                    if (code >= 400) { ultimoErrore = "Gemini $code"; if (code != 429 && code < 500) break else continue }
                    val p = JSONObject(r).optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: continue
                    out = (0 until p.length()).map { p.getJSONObject(it) }.filter { !it.optBoolean("thought") }.joinToString("") { it.optString("text") }.takeIf { it.isNotBlank() }
                    if (out != null) break
                }
                out
            } ?: return@withContext null
            val a = t.indexOf('{'); val b = t.lastIndexOf('}')
            if (a < 0 || b < a) { ultimoErrore = "risposta non valida"; null } else JSONObject(t.substring(a, b + 1)).takeIf { it.optString("azione").isNotBlank() }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { ultimoErrore = e.message ?: e.javaClass.simpleName; null }
    }

    private fun json(system: String, domanda: String): JSONObject? = try {
        testo(system, domanda)?.let { JSONObject(it.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()) }
    } catch (e: Exception) { ultimoErrore = e.message ?: "risposta non valida"; null }

    fun adesso(): String = LocalDateTime.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy, 'ore' HH:mm", Locale.ITALIAN))

    data class Decisione(val azione: String, val testo: String, val motivo: String, val tipo: String = "", val sicuro: Boolean = false)

    /** decide come rispondere a un messaggio arrivato */
    suspend fun rispondi(p: Profilo, app: String, chi: String, storia: List<String>, msg: String, gruppo: Boolean, pers: Persona? = null): Decisione? = withContext(Dispatchers.IO) {
        val conosci = if (pers != null && pers.tipo.isNotBlank())
            "CHI SCRIVE: $chi è ${if (pers.deciso) "(lo ha detto lui)" else "(lo avevi capito tu)"} un/una ${pers.tipo}.${if (pers.nota.isNotBlank()) " Note: ${pers.nota}." else ""}"
        else "CHI SCRIVE: non sai ancora chi è $chi: capiscilo tu dal nome, dal messaggio e dalla conversazione."
        val sys = "${p.chi}\n\nREGOLE: ${p.regole}\n\nPASSA A LUI (non rispondere tu) quando: ${p.passa}\n\n" +
            "$conosci Tipi possibili: famiglia, amico, cliente, collega, sconosciuto. Adatta il tono a chi è: famiglia e amici alla buona, col tu e con affetto; " +
            "clienti gentile e professionale (del lei se nuovi); colleghi diretto e pratico; sconosciuti cortese e prudente, senza dare informazioni. " +
            "Decidi anche se la tua risposta può partire DA SOLA senza che lui la controlli (sicuro=true): solo saluti, informazioni generiche, raccolta di dati, " +
            "'ti faccio sapere'. sicuro=false se tocca impegni, date, soldi, prezzi, promesse, cose personali o delicate, o se non sei certo di chi è.\n\n" +
            "Adesso è ${adesso()}. Il messaggio arriva da $app${if (gruppo) " (in un gruppo)" else ""}. " +
            "Scrivi come in chat: corto (massimo 45 parole), naturale, niente elenchi. Se la persona ti chiede se sei un'AI rispondi sinceramente di sì. " +
            "IMPORTANTE: sei il suo assistente, NON sei lui. Non parlare mai in prima persona come se fossi lui, non accettare né rifiutare inviti, uscite, impegni " +
            "o appuntamenti a suo nome: con amici e famiglia rispondi con calore che glielo dici tu e ti fa sapere lui appena può (sicuro=false se chiedono di lui). " +
            "Rispondi SOLO con JSON: {\"azione\":\"rispondi\"|\"passa\"|\"ignora\",\"testo\":\"messaggio da mandare (anche quando passi: un breve 'glielo dico subito')\",\"motivo\":\"perché, in 6 parole\",\"tipo\":\"famiglia|amico|cliente|collega|sconosciuto\",\"sicuro\":true|false}. " +
            "Usa \"ignora\" per spam, pubblicità, codici di verifica, messaggi automatici, o quando non serve rispondere (es. solo 'ok', un pollice)."
        val dom = (if (storia.isNotEmpty()) "Conversazione precedente con $chi:\n" + storia.joinToString("\n") + "\n\n" else "") + "Nuovo messaggio da $chi: \"$msg\""
        json(sys, dom)?.let { Decisione(it.optString("azione", "rispondi"), it.optString("testo").trim(), it.optString("motivo"), it.optString("tipo").trim().lowercase(), it.optBoolean("sicuro", false)) }
    }

    /** messaggio per chi ha chiamato e non ha trovato risposta */
    suspend fun chiamataPersa(p: Profilo, chi: String): String? = withContext(Dispatchers.IO) {
        json("${p.chi}\nREGOLE: ${p.regole}\nRispondi solo con JSON {\"testo\":\"...\"}.",
            "Adesso è ${adesso()}. $chi ha chiamato ma non ha potuto rispondere nessuno. Scrivi un SMS breve (massimo 30 parole) che spiega che al momento non può rispondere, che richiamerà appena può, e invita a scrivere qui il motivo della chiamata.")
            ?.optString("testo")?.takeIf { it.isNotBlank() }
    }

    /** trasforma un comando parlato in un'azione */
    suspend fun comando(frase: String, profilo: Profilo, contatti: List<String>, app: List<String>): JSONObject? = withContext(Dispatchers.IO) {
        val sys = "Sei Agente, l'assistente vocale sul telefono Android di Massi (profilo attivo: ${profilo.nome}). Adesso è ${adesso()}. " +
            "Trasforma la richiesta in UNA azione. Rispondi SOLO con JSON: {\"azione\":..., \"chi\":\"nome contatto o numero\", \"testo\":\"testo del messaggio\", \"oggetto\":\"\", \"app\":\"nome app\", " +
            "\"inizio\":\"yyyy-MM-ddTHH:mm\", \"minuti\":0, \"dove\":\"\", \"dire\":\"cosa rispondi a voce, breve e naturale\"}. " +
            "Azioni possibili: whatsapp (manda messaggio WhatsApp), telegram, sms, chiama, email, apri (apre un'app), evento (aggiunge al calendario, usa inizio e minuti di durata), " +
            "agenda (legge gli impegni; inizio = giorno richiesto), sveglia (inizio = orario), timer (minuti), naviga (dove), cerca (testo = cosa cercare sul web), youtube (testo), " +
            "modo (testo = auto|chiedi|spento: come risponde l'agente ai messaggi), profilo (testo = massi|francy|massiai), leggi (legge gli ultimi messaggi arrivati), " +
            "pdf (crea un documento PDF e lo salva nei Download: oggetto = titolo, testo = TUTTO il contenuto già scritto da te, completo e ben fatto, righe separate da \\n, i titoletti cominciano con #, gli elenchi con -; dove = whatsapp|email se chiede anche di mandarlo), " +
            (if (Guida.attiva) "vicino (cerca negozi, locali e servizi qui in zona o in un paese: parrucchiere, farmacia, gommista, ristorante…; testo = cosa cercare, con il paese se lo dice; dove = chiama se vuole che lo chiami, porta se vuole andarci). " else "") +
            "foto (SOLO se chiede di scattare una foto o fare un video: apre la fotocamera e preme lo scatto; testo = foto|selfie|video. Se chiede solo di aprire la fotocamera usa apri con app Fotocamera), " +
            "registra (registratore vocale: apri il registratore, apri il microfono, registra; testo = parti|ferma), torcia (testo = accesa|spenta), " +
            "rispondi (sai fare tutto: domande, conti, consigli, ricette, testi, traduzioni, idee, spiegazioni. In testo metti la risposta COMPLETA già pronta, in italiano semplice, senza asterischi: per una ricetta persone, ingredienti con le dosi, passaggi numerati, tempi. Per una cosa corta bastano due frasi). " +
            "Non dire mai che non sai fare qualcosa se una di queste azioni può farlo. Per chiamare un negozio che non è in rubrica usa vicino con dove = chiama. Se la richiesta si riferisce a prima (\"mandaglielo\", \"fanne un PDF\") guarda gli scambi precedenti e scrivi tutto per intero in testo. " +
            (if (Guida.attiva) "guida (usi TU il telefono toccando lo schermo: quando bisogna fare qualcosa DENTRO un'app, cercare o leggere in un'app, cambiare un'impostazione, o più passaggi che le altre azioni non coprono; testo = la richiesta completa e chiara). " +
                "Se dice di aprire un'app E di farci qualcosa (\"apri la calcolatrice e fai 6 per 8\") usa SEMPRE guida, mai rispondi: vuole vederlo fatto nell'app. " +
                "Preferisci sempre un'azione diretta se basta: per aprire soltanto un'app usa apri, per un WhatsApp a un contatto usa whatsapp. " else "") +
            "Se l'utente detta il messaggio, scrivilo bene in italiano corretto come lo scriverebbe lui, senza firma. " +
            "Contatti in rubrica (alcuni): ${contatti.take(150).joinToString(", ")}. App installate: ${app.take(120).joinToString(", ")}."
        val dom = if (scambi.isEmpty()) frase else "SCAMBI PRECEDENTI (solo per capire a cosa si riferisce):\n${scambi.joinToString("\n") { "Massi: ${it.first}\nTu: ${it.second}" }.takeLast(2600)}\n\nRICHIESTA DI ADESSO: $frase"
        json(sys, dom)
    }
    /** ultimi scambi, per capire "mandaglielo" o "fanne un PDF" */
    private val scambi = ArrayList<Pair<String, String>>()
    fun ricorda(frase: String, risposta: String) { scambi += frase.take(300) to risposta.take(1800); while (scambi.size > 3) scambi.removeAt(0) }

    /** prova di un profilo, dalla schermata Profili */
    suspend fun prova(p: Profilo, msg: String): Decisione? = rispondi(p, "WhatsApp", "Cliente di prova", emptyList(), msg, false)
}
