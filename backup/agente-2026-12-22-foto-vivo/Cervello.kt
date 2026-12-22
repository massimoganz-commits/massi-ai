package com.massi.agente

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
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
    // Modelli attuali con quota gratuita separata per modello. gemini-2.5-flash dal
    // 1/12/2026 viene girato da Google a gemini-3.5-flash-lite: non va più usato, e sui
    // modelli nuovi i vecchi parametri (temperature, thinkingBudget) possono dare 400.
    private val MODELLI = listOf("gemini-3.5-flash-lite", "gemini-3.1-flash-lite", "gemini-4-hydrogen", "gemini-3.8-flash", "gemini-2.5-flash-lite")
    var ultimoErrore = ""
    /** falso quando riprovare subito non serve: quota giornaliera finita, chiave sbagliata, modello inesistente */
    var riprovabile = true
    var riprovaTraSecondi = 0
    // una strada con la quota giornaliera finita non si riprova a ogni passo: spreca tempo e chiamate
    @Volatile private var direttoFermoFino = 0L
    @Volatile private var serverFermoFino = 0L
    @Volatile private var groqFermoFino = 0L
    @Volatile private var chiaveVista = 0
    @Volatile private var chiaveGroqVista = 0

    private class RispostaHttp(val codice: Int, val corpo: String, val riprovaTra: Int)

    private fun http(url: String, body: String, timeout: Int, intestazioni: Map<String, String> = emptyMap()): RispostaHttp {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"; c.doOutput = true; c.instanceFollowRedirects = true
            c.connectTimeout = 12000; c.readTimeout = timeout
            c.setRequestProperty("Accept", "application/json")
            if (intestazioni.isEmpty()) c.setRequestProperty("Content-Type", "text/plain;charset=utf-8")
            intestazioni.forEach { (k, v) -> c.setRequestProperty(k, v) }
            // niente streaming mode: con i redirect di Apps Script può dare HttpRetryException
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val corpo = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            val attesa = c.getHeaderField("Retry-After")?.toIntOrNull() ?: 0
            return RispostaHttp(code, corpo, attesa)
        } finally { c.disconnect() }
    }

    /** Il vero errore di Gemini/Groq in una frase: codice, stato, messaggio. Ritorna anche se è quota giornaliera. */
    private fun descriviErrore(chi: String, code: Int, corpo: String): Pair<String, Boolean> {
        var stato = ""; var messaggio = ""; var giornaliera = false; var attesa = 0
        try {
            val err = JSONObject(corpo).optJSONObject("error")
            if (err != null) {
                stato = err.optString("status").ifBlank { err.optString("code") }
                messaggio = err.optString("message")
                val dett = err.optJSONArray("details")
                if (dett != null) for (i in 0 until dett.length()) {
                    val d = dett.optJSONObject(i) ?: continue
                    val viol = d.optJSONArray("violations")
                    if (viol != null) for (j in 0 until viol.length())
                        if (viol.optJSONObject(j)?.optString("quotaId")?.contains("PerDay", true) == true) giornaliera = true
                    Regex("([\\d.]+)s").find(d.optString("retryDelay"))?.let { attesa = it.groupValues[1].toDouble().toInt() + 1 }
                }
            }
        } catch (_: Exception) {}
        if (messaggio.isBlank()) messaggio = corpo.replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim().take(160)
        if (attesa > 0) riprovaTraSecondi = attesa
        val quota = if (giornaliera) " (quota gratuita di oggi finita)" else ""
        return "$chi $code${if (stato.isNotBlank()) " $stato" else ""}$quota${if (messaggio.isNotBlank()) ": ${messaggio.take(160)}" else ""}" to giornaliera
    }

    /**
     * Il server di Massi: prova già lui più modelli Gemini in fila, quindi qui si chiama
     * UNA volta sola. Si riprova una seconda volta solo se torna una pagina HTML o un
     * errore del server Google (404/5xx senza JSON), che ogni tanto capita e passa da solo.
     * Mai mostrare quella pagina a Massi, e mai riprovare quando il server ha già detto
     * l'errore vero di Gemini: sarebbe solo quota bruciata.
     */
    private suspend fun server(b: String): String? {
        for (n in 1..2) {
            currentCoroutineContext().ensureActive()
            if (n > 1) delay(1500)
            val r = try { http(API, b, 60000) } catch (e: java.net.SocketTimeoutException) { ultimoErrore = "il server ci mette troppo a rispondere"; riprovabile = true; return null }
                catch (e: java.io.IOException) { ultimoErrore = "manca la connessione a internet"; riprovabile = true; return null }
            val o = try { JSONObject(r.corpo) } catch (_: Exception) { null }
            if (o == null) {
                ultimoErrore = "il server è occupato, errore ${r.codice}"
                riprovabile = true
                android.util.Log.w("Guida", "server: tentativo $n, $ultimoErrore")
                if (r.codice == 404 || r.codice >= 500) continue else return null
            }
            val t = o.optString("text")
            if (t.isNotBlank()) { ultimoErrore = ""; riprovabile = true; riprovaTraSecondi = 0; return t }
            val httpGemini = o.optInt("http", 0)
            val giornaliera = o.optBoolean("quotaGiornaliera")
            riprovaTraSecondi = o.optInt("riprovaTraSecondi", 0)
            riprovabile = !giornaliera && httpGemini !in listOf(400, 401, 403, 404) && o.optString("stato") != "CHIAVE_MANCANTE"
            if (giornaliera) serverFermoFino = System.currentTimeMillis() + 10 * 60_000
            val tent = o.optJSONArray("tentativi")
            val ultimoTent = if (tent != null && tent.length() > 0) tent.optJSONObject(tent.length() - 1) else null
            ultimoErrore = buildString {
                append("Gemini")
                if (httpGemini > 0) append(" $httpGemini")
                if (o.optString("stato").isNotBlank()) append(" ${o.optString("stato")}")
                ultimoTent?.optString("modello")?.takeIf { it.isNotBlank() }?.let { append(" ($it)") }
                if (giornaliera) append(" (quota gratuita di oggi finita su tutti i modelli del server)")
                val dett = o.optString("dettaglio").ifBlank { o.optString("error") }
                if (dett.isNotBlank()) append(": ${dett.take(160)}")
            }
            android.util.Log.w("Guida", "server: $ultimoErrore")
            return null
        }
        return null
    }

    private fun gm(m: String) = "https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent"

    /** Gemini diretto con la chiave di Massi: più modelli in fila, ognuno con la sua quota. */
    private suspend fun diretto(system: String, domanda: String, foto: String?, chiave: String): String? {
        val parti = JSONArray().put(JSONObject().put("text", domanda))
        if (foto != null) parti.put(JSONObject().put("inlineData", JSONObject().put("mimeType", "image/jpeg").put("data", foto)))
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parti)))
            .put("generationConfig", JSONObject().put("responseMimeType", "application/json"))
            .toString()
        var tuttiGiornaliera = true
        for (mod in MODELLI) {
            currentCoroutineContext().ensureActive()
            val r = try { http(gm(mod), body, 40000, mapOf("Content-Type" to "application/json", "x-goog-api-key" to chiave)) }
                catch (e: java.io.IOException) { ultimoErrore = "manca la connessione a internet"; riprovabile = true; return null }
            if (r.codice < 400) {
                val p = try { JSONObject(r.corpo).optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") } catch (_: Exception) { null }
                val t = if (p == null) "" else (0 until p.length()).mapNotNull { p.optJSONObject(it) }.filter { !it.optBoolean("thought") }.joinToString("") { it.optString("text") }
                if (t.isNotBlank()) { ultimoErrore = ""; riprovabile = true; riprovaTraSecondi = 0; return t }
                ultimoErrore = "Gemini $mod: risposta vuota"; riprovabile = true; tuttiGiornaliera = false; continue
            }
            val (desc, giornaliera) = descriviErrore("Gemini $mod", r.codice, r.corpo)
            ultimoErrore = desc
            android.util.Log.w("Guida", "diretto: $desc")
            if (!giornaliera) tuttiGiornaliera = false
            when {
                giornaliera -> riprovabile = true   // quota di oggi finita per QUESTO modello: il prossimo ha la sua
                r.codice == 401 || r.codice == 403 -> { direttoFermoFino = Long.MAX_VALUE; riprovabile = false; return null }
                r.codice == 400 -> { riprovabile = false; return null }
                else -> riprovabile = true   // 404 modello, 429 al minuto, 5xx: prova il modello dopo
            }
        }
        if (tuttiGiornaliera) { direttoFermoFino = System.currentTimeMillis() + 30 * 60_000; riprovabile = false }
        return null
    }

    /**
     * Riserva gratuita: Groq con la chiave gratuita di Massi (Impostazioni), usata SOLO
     * quando Gemini non risponde. Senza chiave non si manda niente a Groq. Niente foto:
     * i modelli gratuiti qui sotto leggono solo testo.
     */
    private suspend fun groq(system: String, domanda: String, maxToken: Int): String? {
        val k = Store.d.chiaveGroq.trim()
        if (k.isBlank() || System.currentTimeMillis() < groqFermoFino) return null
        if (system.length + domanda.length > 24000) { android.util.Log.w("Guida", "groq: richiesta troppo lunga, salto"); return null }
        for (mod in listOf("openai/gpt-oss-20b", "openai/gpt-oss-120b")) {
            currentCoroutineContext().ensureActive()
            val body = JSONObject().put("model", mod)
                .put("messages", JSONArray()
                    .put(JSONObject().put("role", "system").put("content", system))
                    .put(JSONObject().put("role", "user").put("content", domanda)))
                .put("response_format", JSONObject().put("type", "json_object"))
                .put("max_completion_tokens", maxToken)
                .put("temperature", 0.2).toString()
            val r = try { http("https://api.groq.com/openai/v1/chat/completions", body, 40000,
                mapOf("Content-Type" to "application/json", "Authorization" to "Bearer $k")) }
                catch (e: java.io.IOException) { ultimoErrore = "manca la connessione a internet"; riprovabile = true; return null }
            if (r.codice < 400) {
                val t = try { JSONObject(r.corpo).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content") ?: "" } catch (_: Exception) { "" }
                if (t.isNotBlank()) { ultimoErrore = ""; riprovabile = true; riprovaTraSecondi = 0; android.util.Log.i("Guida", "riserva Groq: $mod"); return t }
                ultimoErrore = "Groq $mod: risposta vuota"; continue
            }
            val (desc, _) = descriviErrore("Groq $mod", r.codice, r.corpo)
            ultimoErrore = desc
            android.util.Log.w("Guida", "groq: $desc")
            if (r.codice == 429) { riprovaTraSecondi = r.riprovaTra.takeIf { it > 0 } ?: riprovaTraSecondi; riprovabile = false; continue }
            if (r.codice == 401 || r.codice == 403) { groqFermoFino = Long.MAX_VALUE; riprovabile = false; return null }
            if (r.codice != 404) { riprovabile = r.codice >= 500; return null }
            // 404: quel modello non c'è più, prova l'altro
        }
        if (!riprovabile) groqFermoFino = System.currentTimeMillis() + (riprovaTraSecondi.coerceIn(60, 600) * 1000L)
        return null
    }

    /**
     * Una sola richiesta, tre strade in fila senza moltiplicare le chiamate:
     * chiave Gemini di Massi (se c'è) → server di Massi → riserva Groq (se c'è la chiave).
     * Ogni strada prova già i suoi modelli; qui non si riprova niente da capo.
     */
    private suspend fun testo(system: String, domanda: String, foto: String? = null, passo: Boolean = false): String? {
        val k = Store.d.chiave.trim()
        if (k.hashCode() != chiaveVista) { chiaveVista = k.hashCode(); direttoFermoFino = 0 }
        if (Store.d.chiaveGroq.trim().hashCode() != chiaveGroqVista) { chiaveGroqVista = Store.d.chiaveGroq.trim().hashCode(); groqFermoFino = 0 }
        val errori = ArrayList<String>()
        if (k.isNotBlank() && System.currentTimeMillis() >= direttoFermoFino) {
            diretto(system, domanda, foto, k)?.let { return it }
            if (ultimoErrore.isNotBlank()) errori += ultimoErrore
            if (ultimoErrore.contains("manca la connessione")) return null
        }
        currentCoroutineContext().ensureActive()
        if (System.currentTimeMillis() >= serverFermoFino) {
            // a pezzi da 3800: il server di prima taglia i messaggi più lunghi, quello nuovo li riunisce da solo
            val msgs = JSONArray(); var resto = domanda
            while (resto.isNotEmpty() && msgs.length() < 9) {
                val n = if (resto.length <= 3800) resto.length else resto.lastIndexOf('\n', 3799).let { if (it < 1500) 3799 else it + 1 }
                msgs.put(JSONObject().put("role", "user").put("text", resto.substring(0, n))); resto = resto.substring(n)
            }
            if (foto != null && msgs.length() > 0) msgs.getJSONObject(msgs.length() - 1).put("img", foto)
            val b = JSONObject().put("system", system).put("messages", msgs)
                .put("json", true).put("veloce", true).put("passo", passo)
            server(b.toString())?.let { return it }
            if (ultimoErrore.isNotBlank()) errori += ultimoErrore
            if (ultimoErrore.contains("manca la connessione")) return null
        } else errori += "server fermo per quota giornaliera finita"
        currentCoroutineContext().ensureActive()
        if (foto == null) {
            val prima = ultimoErrore
            groq(system, domanda, if (passo) 600 else 2000)?.let { return it }
            if (ultimoErrore.isNotBlank() && ultimoErrore != prima) errori += ultimoErrore
        }
        if (errori.isNotEmpty()) ultimoErrore = errori.joinToString(" · ").take(300)
        if (errori.any { it.contains("quota gratuita di oggi finita") || it.contains("server fermo") }) riprovabile = false
        return null
    }

    /** Il prossimo passo di "Usa il telefono": una chiamata sola, schermo intero in un messaggio solo. */
    suspend fun passo(system: String, domanda: String, foto: String?): JSONObject? = withContext(Dispatchers.IO) {
        try {
            val t = testo(system, domanda.take(9500), foto, passo = true) ?: return@withContext null
            val a = t.indexOf('{'); val b = t.lastIndexOf('}')
            if (a < 0 || b < a) { ultimoErrore = "risposta non valida"; riprovabile = true; null }
            else JSONObject(t.substring(a, b + 1)).takeIf { it.optString("azione").isNotBlank() }
                ?: run { ultimoErrore = "risposta senza azione"; riprovabile = true; null }
        } catch (e: CancellationException) { throw e } catch (e: Exception) { ultimoErrore = e.message ?: e.javaClass.simpleName; null }
    }

    private suspend fun json(system: String, domanda: String): JSONObject? = try {
        testo(system, domanda)?.let { t ->
            val a = t.indexOf('{'); val b = t.lastIndexOf('}')
            if (a < 0 || b < a) null else JSONObject(t.substring(a, b + 1))
        }
    } catch (e: CancellationException) { throw e } catch (e: Exception) { ultimoErrore = e.message ?: "risposta non valida"; null }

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
            "Contatti in rubrica (alcuni): ${contatti.take(100).joinToString(", ")}. App installate: ${app.take(90).joinToString(", ")}."
        val dom = if (scambi.isEmpty()) frase else "SCAMBI PRECEDENTI (solo per capire a cosa si riferisce):\n${scambi.joinToString("\n") { "Massi: ${it.first}\nTu: ${it.second}" }.takeLast(1800)}\n\nRICHIESTA DI ADESSO: $frase"
        json(sys, dom)
    }
    /** ultimi scambi, per capire "mandaglielo" o "fanne un PDF" */
    private val scambi = ArrayList<Pair<String, String>>()
    fun ricorda(frase: String, risposta: String) { scambi += frase.take(300) to risposta.take(1800); while (scambi.size > 3) scambi.removeAt(0) }

    /** prova di un profilo, dalla schermata Profili */
    suspend fun prova(p: Profilo, msg: String): Decisione? = rispondi(p, "WhatsApp", "Cliente di prova", emptyList(), msg, false)
}
