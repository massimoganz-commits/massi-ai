package com.massi.codice

import android.content.Context
import android.util.Log
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class Msg(val r: String, val t: String, val file: List<String> = emptyList(), val annulla: Map<String, String?> = emptyMap(), var annullato: Boolean = false)
data class Riga(val t: String, val comando: Boolean = false)

object S {
    lateinit var radice: File
    val ver = mutableIntStateOf(0)          // cambia a ogni modifica di file: le schermate si ridisegnano
    val progetto = mutableStateOf<File?>(null)
    val aperto = mutableStateOf<File?>(null)
    val chat = mutableStateListOf<Msg>()
    val terminale = mutableStateListOf<Riga>()
    val cartellaTerm = mutableStateOf<File?>(null)
    val pensa = mutableStateOf(false)

    val TESTO = setOf("html", "htm", "css", "js", "mjs", "ts", "json", "md", "txt", "kt", "kts", "java", "py", "sh", "xml", "svg", "c", "cpp", "h", "gradle", "yml", "yaml", "csv", "toml", "ini", "")

    lateinit var app: Context   // per la prova automatica dell'agente (WebView nascosta)

    fun avvia(c: Context) {
        app = c.applicationContext
        radice = File(c.filesDir, "progetti").apply { mkdirs() }
        if (progetti().isEmpty()) nuovo("Benvenuto", true)
        val ultimo = c.getSharedPreferences("s", 0).getString("ultimo", null)
        apri(c, progetti().firstOrNull { it.name == ultimo } ?: progetti().first())
    }

    fun progetti(): List<File> = radice.listFiles()?.filter { it.isDirectory }?.sortedByDescending { it.lastModified() } ?: emptyList()

    fun nomeSicuro(n: String) = n.trim().replace(Regex("[^A-Za-z0-9 _.-]"), "").trim('.', ' ').take(40)

    fun nuovo(nome: String, web: Boolean): File? {
        val d = File(radice, nomeSicuro(nome).ifBlank { return null })
        if (d.exists() || !d.mkdirs()) return null
        if (web) {
            File(d, "index.html").writeText(MODELLO_HTML.replace("TITOLO", d.name))
            File(d, "style.css").writeText(MODELLO_CSS)
            File(d, "script.js").writeText(MODELLO_JS)
        }
        ver.intValue++
        return d
    }

    /** Progetto già pronto con fotocamera, registratore, posizione e file: funziona da solo e l'agente può partire da lì. */
    fun nuovoStrumenti(nome: String): File? {
        val d = nuovo(nome, false) ?: return null
        for (n in listOf("index.html", "style.css", "script.js"))
            File(d, n).writeText(app.assets.open("strumenti/$n").bufferedReader().use { it.readText() }.replace("TITOLO", d.name))
        ver.intValue++
        return d
    }

    fun apri(c: Context, p: File) {
        if (progetto.value != p) com.massi.codice.ferma()   // l'agente scriveva nel progetto di prima
        progetto.value = p; aperto.value = null; cartellaTerm.value = p
        c.getSharedPreferences("s", 0).edit().putString("ultimo", p.name).apply()
        chat.clear(); chat.addAll(caricaChat(p)); terminale.clear()
        ver.intValue++
    }

    /** Percorso dentro il progetto: rifiuta "../" e percorsi assoluti (arrivano anche dall'AI). */
    fun dentro(rel: String): File? {
        val p = progetto.value ?: return null
        val f = File(p, rel.trim().trimStart('/'))
        return f.takeIf { it.canonicalPath.startsWith(p.canonicalPath + File.separator) }
    }

    fun rel(f: File): String = f.relativeTo(progetto.value!!).path

    /** Nome dell'app: il <title> di index.html, altrimenti il nome del progetto. */
    fun nomeApp(): String = dentro("index.html")?.takeIf { it.isFile }?.readText()
        ?.let { Regex("<title>\\s*([^<]{1,40}?)\\s*</title>", RegexOption.IGNORE_CASE).find(it)?.groupValues?.get(1) }
        ?.takeIf { it.isNotBlank() } ?: progetto.value?.name ?: "App"

    fun eTesto(f: File) = f.extension.lowercase() in TESTO && f.length() < 400_000

    /** Tutti i file del progetto (niente file nascosti). */
    fun tutti(): List<File> = progetto.value?.walkTopDown()?.onEnter { !it.name.startsWith(".") || it == progetto.value }
        ?.filter { it.isFile && !it.name.startsWith(".") }?.toList()?.sortedBy { it.path } ?: emptyList()

    fun scrivi(f: File, t: String) { f.parentFile?.mkdirs(); f.writeText(t); progetto.value?.setLastModified(System.currentTimeMillis()); ver.intValue++ }

    fun elimina(f: File) { f.deleteRecursively(); if (aperto.value?.path?.startsWith(f.path) == true) aperto.value = null; ver.intValue++ }

    fun rinomina(f: File, nuovo: String): Boolean {
        val n = nomeSicuro(nuovo).ifBlank { return false }
        val dest = File(f.parentFile, n)
        if (dest.exists() || !f.renameTo(dest)) return false
        if (aperto.value == f) aperto.value = dest
        if (progetto.value == f) { progetto.value = dest; cartellaTerm.value = dest }
        ver.intValue++; return true
    }

    fun zip(c: Context, p: File): File {
        val out = File(c.cacheDir, "apk/${p.name}.zip").apply { parentFile?.mkdirs() }
        ZipOutputStream(out.outputStream()).use { z ->
            p.walkTopDown().filter { it.isFile && !it.name.startsWith(".") }.forEach { f ->
                z.putNextEntry(ZipEntry(f.relativeTo(p).path)); f.inputStream().use { it.copyTo(z) }; z.closeEntry()
            }
        }
        return out
    }

    // ---------- chat salvata per progetto ----------
    private fun fileChat(p: File) = File(p, ".chat.json")
    fun caricaChat(p: File): List<Msg> = try {
        val a = JSONArray(fileChat(p).readText())
        (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
            Msg(o.getString("r"), o.getString("t"), o.optJSONArray("f")?.let { f -> (0 until f.length()).map { f.getString(it) } } ?: emptyList())
        }
    } catch (_: Exception) { emptyList() }
    fun salvaChat() {
        val p = progetto.value ?: return
        val a = JSONArray()
        chat.takeLast(60).forEach { a.put(JSONObject().put("r", it.r).put("t", it.t).put("f", JSONArray(it.file))) }
        fileChat(p).writeText(a.toString())
    }

    // ---------- terminale ----------
    @Volatile var processo: Process? = null
    suspend fun esegui(cmd: String) {
        val dir = cartellaTerm.value ?: progetto.value ?: return
        terminale.add(Riga("${dir.name} $ $cmd", true))
        val c = cmd.trim()
        if (c == "clear") { terminale.clear(); return }
        if (c == "cd" || c.startsWith("cd ")) {
            val dest = c.removePrefix("cd").trim().ifBlank { progetto.value!!.path }
            val f = (if (dest.startsWith("/")) File(dest) else File(dir, dest)).canonicalFile
            if (f.isDirectory) cartellaTerm.value = f else terminale.add(Riga("cd: cartella non trovata: $dest"))
            return
        }
        withContext(Dispatchers.IO) {
            try {
                val pb = ProcessBuilder("sh", "-c", c).directory(dir).redirectErrorStream(true)
                pb.environment()["HOME"] = progetto.value!!.path
                val pr = pb.start(); processo = pr
                pr.inputStream.bufferedReader().useLines { righe ->
                    righe.forEach { r -> withContext(Dispatchers.Main) { terminale.add(Riga(r)) } }
                }
                val codice = pr.waitFor()
                withContext(Dispatchers.Main) { if (codice != 0) terminale.add(Riga("(uscito con codice $codice)")); ver.intValue++ }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { terminale.add(Riga("errore: ${e.message}")) }
            } finally { processo = null }
        }
    }
    fun ferma() { processo?.destroy() }
}

/** Risultato di un lavoro dell'agente: testo per la chat, file cambiati, contenuto di prima (per Annulla). */
data class Esito(val testo: String, val file: List<String>, val prima: Map<String, String?>)

/** L'agente AI: legge i file del progetto e risponde con testo + file da scrivere. */
object Agente {
    private const val API = "https://script.google.com/macros/s/AKfycbzNr8BLuo6R9ZnzbLGjiKsYBriw5ErPTgHVBBRxpXmL2ogCh-hPzUisDchDRVBD9XAS/exec"

    private val SISTEMA = """Sei l'agente di programmazione dentro "Codice Massi", un'app Android per programmare dal telefono.
Parli sempre in italiano, in modo semplice e chiaro: chi ti scrive può essere un principiante.
Lavori sui file del progetto aperto (te li mando sotto). Puoi creare, modificare ed eliminare file.
I progetti web partono da index.html: l'anteprima e il tasto "Crea APK" usano index.html (diventa un'app Android).
Rispondi SOLO con JSON: {"testo":"cosa hai fatto o la tua risposta, breve","file":[{"percorso":"percorso/relativo.ext","contenuto":"contenuto COMPLETO del file"}],"elimina":["percorso"]}
Regole: in "contenuto" scrivi sempre il file intero, mai pezzi né "...". Percorsi relativi alla cartella del progetto.
Se è solo una domanda, lascia "file" ed "elimina" vuoti. Le pagine devono funzionare senza internet quando possibile e stare bene sullo schermo di un telefono.
REGOLE FISSE per ogni app che ti chiedono (es. "crea un diario personale"):
- Scrivi TUTTO il codice nei file (in "file"), mai solo nel testo della risposta.
- Metti ogni tasto, comando e grafica che l'utente chiede, funzionanti davvero: niente segnaposto, niente "da completare".
- Quando l'utente chiede di aggiungere o modificare, cambia solo quello: non togliere tasti, funzioni, grafica o dati salvati che ci sono già, se non te lo chiede lui.
- I dati che l'utente inserisce (note, punteggi, liste) si salvano con localStorage, così restano anche chiudendo l'app.
- Dopo di te l'app viene provata in automatico e ricontrollata: scrivi codice pulito e senza errori."""

    /** Cosa sanno fare le app sul telefono (Ponte.kt): senza queste righe l'AI inventa cose che nel WebView non esistono. */
    private const val TELEFONO = """
TELEFONO (usa queste cose SOLO se l'app chiesta ne ha bisogno; funzionano nell'anteprima e nell'APK, i permessi li chiede il telefono da solo):
- Fotocamera dal vivo: navigator.mediaDevices.getUserMedia({video:{facingMode:"environment"}}) dentro <video autoplay playsinline muted>; "user" = davanti. Scatto: canvas.drawImage(video) e toBlob. Quando si chiude: stream.getTracks().forEach(t=>t.stop()).
- Foto veloce: <input type="file" accept="image/*" capture="environment"> apre l'app Fotocamera.
- Microfono: getUserMedia({audio:true}) + MediaRecorder; crea il Blob con recorder.mimeType e ascoltalo in <audio controls>.
- Posizione: navigator.geolocation.getCurrentPosition(ok, errore, {enableHighAccuracy:true, timeout:20000}). Mappa: link "geo:LAT,LON?q=LAT,LON".
- Scegliere file: <input type="file"> (anche multiple e accept). Salvare un file: <a download="nome.ext"> con URL.createObjectURL(blob): foto e video vanno in Galleria, il resto in Download.
- Accendi fotocamera, microfono e posizione solo quando l'utente tocca un tasto, mai all'avvio. In catch mostra nella pagina un messaggio semplice in italiano.
- Foto e audio da conservare: IndexedDB (localStorage è troppo piccolo).
- NON esistono: riconoscimento vocale (SpeechRecognition), speechSynthesis, navigator.share, notifiche, bluetooth."""

    // il server taglia le risposte JSON a ~2000 token: i file lunghi si scrivono a pezzi
    // a pezzi si chiede testo semplice: col codice dentro un JSON Gemini si blocca, col testo scrive il file intero in pochi secondi
    private val SISTEMA_PEZZI = """Sei l'agente di programmazione dentro "Codice Massi". Stai scrivendo UN file di codice, un pezzo alla volta.
Rispondi SOLO con le prossime righe del file (al massimo 80), senza ``` e senza spiegazioni. Continua esattamente dopo l'ultima riga già scritta, senza ripetere niente.
Quando il file è completo e funzionante scrivi come ultima riga: $FINE
Il codice deve andare d'accordo con gli altri file del progetto (stessi id, classi e nomi).""" + TELEFONO
    // primo passo di ogni richiesta: cosa fare e quali file, senza codice (risposta corta: arriva sempre intera)
    private val SISTEMA_PIANO = SISTEMA.substringBefore("Rispondi SOLO con JSON") +
        """Adesso decidi solo COSA fare e QUALI file scrivere: il codice dei file lo scriverai dopo, un file alla volta.
Rispondi SOLO con JSON: {"testo":"cosa hai fatto o la tua risposta, breve","file":[{"percorso":"index.html","cosa":"cosa contiene: id, classi, funzioni e tasti, così gli altri file vanno d'accordo"}],"elimina":["percorso"],"icona":"una sola emoji che rappresenta l'app"}
Metti in "file" ogni file da creare o cambiare (per un'app nuova di solito index.html, style.css, script.js). Se è solo una domanda, rispondi in "testo" e lascia "file" vuoto.
""" + "REGOLE FISSE" + SISTEMA.substringAfter("REGOLE FISSE") + TELEFONO

    /** Cosa sta facendo l'agente (si vede in chat mentre aspetti). */
    val fase = androidx.compose.runtime.mutableStateOf("")
    private suspend fun dici(t: String) = withContext(Dispatchers.Main) { fase.value = t }

    private fun contesto(aperto: File?, nuovi: Map<String, String> = emptyMap()): String {
        val sb = StringBuilder("\n\n--- PROGETTO \"${S.progetto.value?.name}\" ---\n")
        var spazio = 60_000
        val tutti = S.tutti()
        if (tutti.isEmpty() && nuovi.isEmpty()) sb.append("(nessun file)\n")
        // il file aperto nell'editor va per primo, così entra sempre
        for (f in tutti.sortedBy { if (it == aperto) 0 else 1 }) {
            val r = S.rel(f)
            if (r in nuovi) continue
            if (S.eTesto(f) && f.length() < spazio) {
                val t = f.readText(); spazio -= t.length
                sb.append("\n=== $r ===\n").append(t).append('\n')
            } else sb.append("\n=== $r === (${f.length()} byte, contenuto non mostrato)\n")
        }
        // file appena scritti in questa risposta (non ancora salvati: si salvano tutti insieme alla fine, così Annulla funziona)
        nuovi.forEach { (r, t) -> sb.append("\n=== $r (nuovo) ===\n").append(t.take(spazio.coerceAtLeast(0))).append('\n'); spazio -= t.length }
        aperto?.let { sb.append("\nFile aperto nell'editor: ${S.rel(it)}\n") }
        return sb.toString()
    }

    /** Una richiesta all'AI: prova i modelli in ordine di riserva (Modelli). Testo della risposta, oppure null + motivo dell'errore. */
    private suspend fun chiama(sistema: String, msgs: JSONArray, json: Boolean = true): Pair<String?, String> = Modelli.chiedi(sistema, msgs, json) { dici(it) }
    /** Come chiama, ma non si arrende: se tutti i modelli sono occupati aspetta e riprova da solo, invece di lasciare l'app a metà. */
    private suspend fun insisti(sistema: String, msgs: JSONArray, json: Boolean = true): Pair<String?, String> {
        var r = chiama(sistema, msgs, json)
        for (s in intArrayOf(8, 20, 40)) {
            if (r.first != null) return r
            for (k in s downTo 1) { dici("L'AI è occupata: riprovo da solo tra $k secondi…"); kotlinx.coroutines.delay(1000) }
            r = chiama(sistema, msgs, json)
        }
        return r
    }
    private const val FINE = "###FINE###"

    private const val ERRORE = "L'AI adesso non risponde"

    private fun un(ruolo: String, t: String) = JSONArray().put(JSONObject().put("role", ruolo).put("text", t))

    suspend fun chiedi(storia: List<Msg>, aperto: File?): JSONObject = withContext(Dispatchers.IO) {
        try { chiediDavvero(storia, aperto) } finally { dici("") }
    }

    private suspend fun chiediDavvero(storia: List<Msg>, aperto: File?): JSONObject {
        val msgs = JSONArray()
        // i tentativi falliti (messaggio d'errore + domanda prima) non vanno all'AI: con quelli nella storia Gemini non risponde più
        val buoni = storia.filterIndexed { i, m -> !m.t.startsWith(ERRORE) && !(m.r == "user" && storia.getOrNull(i + 1)?.t?.startsWith(ERRORE) == true) }
        val ultimi = buoni.takeLast(12)
        ultimi.forEachIndexed { i, m ->
            var t = m.t + if (m.file.isNotEmpty()) "\n(file cambiati: ${m.file.joinToString()})" else ""
            if (i == ultimi.lastIndex) t += contesto(aperto)
            msgs.put(JSONObject().put("role", m.r).put("text", t))
        }
        val richiesta = ultimi.lastOrNull()?.t ?: ""
        // 1) piano corto in JSON (cosa fare, quali file) 2) ogni file scritto come testo semplice: così il codice arriva sempre intero nei file
        dici("L'agente decide cosa fare…")
        val (pt, errore) = insisti(SISTEMA_PIANO, msgs)
        if (pt == null) return JSONObject().put("testo", "$ERRORE ($errore). Riprova tra poco: il tuo messaggio è qui sopra.")
        val pj = leggiOk(pt) ?: return daBlocchi(pt) ?: leggi(pt)   // non è JSON: risposta a parole (o codice da salvare)
        val elenco = LinkedHashMap<String, String>()
        pj.optJSONArray("file")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i)
                val r = (o?.optString("percorso") ?: a.optString(i)).trim().trimStart('/')
                // se il piano contiene già il codice intero (risposta piccola), si usa quello
                if (r.isNotBlank()) elenco[r] = o?.optString("contenuto")?.takeIf { it.isNotBlank() }?.let { "\u0000$it" } ?: (o?.optString("cosa") ?: "")
            }
        }
        var testo = pj.optString("testo").trim()
        val pronti = LinkedHashMap<String, String>()
        val nonFiniti = mutableListOf<String>()
        val piano = elenco.entries.joinToString("\n") { (r, c) -> "- $r: ${c.removePrefix("\u0000").take(300)}" }
        for ((r, cosa) in elenco) {
            if (cosa.startsWith("\u0000")) { pronti[r] = cosa.substring(1); continue }
            var f = aPezzi(r, "", "$richiesta\nPIANO DEI FILE:\n$piano", elenco.keys.toList(), pronti, aperto)
            // file arrivato rotto (senza inizio o senza fine): si riscrive da capo una volta
            if (f != null && Controllo.rotto(r, f.first) != null) {
                Log.w("Codice", "$r rotto: ${Controllo.rotto(r, f.first)}, lo riscrivo")
                aPezzi(r, "", "$richiesta\nPIANO DEI FILE:\n$piano", elenco.keys.toList(), pronti, aperto)?.let { g -> if (Controllo.rotto(r, g.first) == null) f = g }
            }
            val g = f
            if (g != null) pronti[r] = g.first
            if (g == null || !g.second || Controllo.rotto(r, g.first) != null) nonFiniti += r
        }
        // quello che manca si finisce adesso, senza chiedere all'utente di scrivere "continua"
        for (giro in 1..2) for (r in nonFiniti.toList()) {
            val mezzo = pronti[r] ?: ""; val da = if (Controllo.troncato(r, mezzo)) mezzo else ""
            Log.w("Codice", "finisco $r (giro $giro, ripreso da ${da.length} caratteri)")
            val f = aPezzi(r, da, "$richiesta\nPIANO DEI FILE:\n$piano", elenco.keys.toList(), pronti - r, aperto) ?: continue
            if (Controllo.rotto(r, f.first) == null || Controllo.rotto(r, mezzo) != null) pronti[r] = f.first
            if (f.second && Controllo.rotto(r, f.first) == null) nonFiniti -= r
        }
        val a = JSONArray()
        pronti.forEach { (r, c) -> a.put(JSONObject().put("percorso", r).put("contenuto", c)) }
        if (testo.isBlank()) testo = if (pronti.isEmpty()) "Non ho una risposta, prova a dirlo in un altro modo." else "Fatto."
        if (nonFiniti.isNotEmpty()) testo += "\n\n⚠ Non sono riuscito a finire: ${nonFiniti.joinToString()}. Scrivimi \"continua\" e lo completo."
        return JSONObject().put("testo", testo).put("file", a).put("elimina", pj.optJSONArray("elimina") ?: JSONArray()).put("icona", pj.optString("icona"))
    }

    /** Scrive un file a pezzi da 80 righe. (contenuto, finito) oppure null se il server non risponde mai. */
    private suspend fun aPezzi(r: String, inizio: String, richiesta: String, tutti: List<String>, pronti: Map<String, String>, aperto: File?): Pair<String, Boolean>? {
        val sb = StringBuilder(inizio)
        for (pezzo in 1..15) {
            dici("Scrivo $r, parte $pezzo…")
            val q = "RICHIESTA: $richiesta\nFile di questa risposta: ${tutti.joinToString()}\n" + contesto(aperto, pronti) +
                "\n\nFILE DA SCRIVERE ORA: $r\n" +
                (if (sb.isEmpty()) (if (S.dentro(r)?.isFile == true) "Il file esiste già (è sopra): riscrivilo INTERO con le modifiche richieste, senza togliere niente. Comincia dalla prima riga." else "Non hai ancora scritto niente: comincia dalla prima riga.") else "Hai già scritto questo (continua esattamente dopo l'ultima riga):\n$sb")
            val (t, _) = insisti(SISTEMA_PEZZI, un("user", q), json = false)
            if (t == null) return if (sb.isEmpty()) null else sb.toString() to false
            var righe = Controllo.senzaTestata(t.trim('\n').lines().filterNot { it.trim().startsWith("```") }.joinToString("\n"), r)
            val finito = FINE in righe
            righe = righe.substringBefore(FINE).trimEnd()
            // senza il segno di fine la risposta può essere tagliata a metà riga: l'ultima riga si riscrive al giro dopo
            if (!finito && righe.contains('\n')) righe = righe.substringBeforeLast('\n')
            if (righe.isNotBlank()) { val unito = Controllo.attacca(sb.toString(), righe); sb.setLength(0); sb.append(unito) }
            if (finito || righe.isBlank()) return sb.toString().trimEnd() + "\n" to true
        }
        return sb.toString() to false
    }

    /** Da un JSON interrotto: file arrivati interi in [pronti], quello tagliato a metà (con l'inizio) in [iniziati]. */
    fun recupera(t: String, pronti: MutableMap<String, String>, iniziati: MutableMap<String, String>) {
        val str = "\"((?:\\\\.|[^\"\\\\])*)\""
        val interi = Regex("\"percorso\"\\s*:\\s*$str\\s*,\\s*\"contenuto\"\\s*:\\s*$str")
        var fine = 0
        for (m in interi.findAll(t)) { pronti[senzaEscape(m.groupValues[1])] = senzaEscape(m.groupValues[2]); fine = m.range.last + 1 }
        Regex("\"percorso\"\\s*:\\s*$str\\s*,\\s*\"contenuto\"\\s*:\\s*\"([\\s\\S]*)$").find(t, fine)?.let { m ->
            val r = senzaEscape(m.groupValues[1])
            if (r !in pronti) {
                // tolgo l'ultima riga (può essere a metà) e un eventuale escape spezzato
                var c = m.groupValues[2]; val n = c.lastIndexOf("\\n")
                c = if (n >= 0) c.substring(0, n) else ""
                iniziati[r] = senzaEscape(c.trimEnd('\\'))
            }
        }
        // percorsi nominati ma senza contenuto
        Regex("\"percorso\"\\s*:\\s*$str").findAll(t).map { senzaEscape(it.groupValues[1]) }.filter { it !in pronti && it !in iniziati }.forEach { iniziati[it] = "" }
    }

    private fun senzaEscape(s: String): String = try { JSONObject("{\"x\":\"$s\"}").getString("x") } catch (_: Exception) { s.replace("\\n", "\n").replace("\\\"", "\"").replace("\\\\", "\\") }

    /** Blocchi ```html / ```css / ```js nel testo → file. null se non ci sono blocchi di codice. */
    fun daBlocchi(t: String): JSONObject? {
        val blocchi = Regex("```([a-zA-Z0-9]*)[^\\n]*\\n([\\s\\S]*?)```").findAll(t).toList()
        if (blocchi.isEmpty()) return null
        val file = LinkedHashMap<String, String>()
        var finePrima = 0
        for (b in blocchi) {
            val lingua = b.groupValues[1].lowercase(); val codice = b.groupValues[2].trimEnd() + "\n"
            // nome del file scritto poco prima del blocco (es. **script.js**) o nella prima riga del codice
            // solo il testo tra il blocco precedente e questo: un nome scritto prima appartiene al blocco di prima
            val prima = t.substring(maxOf(finePrima, b.range.first - 160), b.range.first) + "\n" + codice.lineSequence().first()
            finePrima = b.range.last + 1
            val nome = Regex("([\\w-]+(?:/[\\w-]+)*\\.(?:html|htm|css|js|json|txt|md|svg|py))").findAll(prima).lastOrNull()?.value
                ?: when {
                    lingua in setOf("html", "htm", "xml") || codice.trimStart().startsWith("<") -> "index.html"
                    lingua == "css" -> "style.css"
                    lingua in setOf("js", "javascript") -> "script.js"
                    else -> continue
                }
            file[nome] = if (nome in file) file[nome] + "\n" + codice else codice
        }
        if (file.isEmpty()) return null
        var testo = t
        blocchi.reversed().forEach { testo = testo.replaceRange(it.range, "") }
        testo = testo.replace(Regex("\\n{3,}"), "\n\n").trim().ifBlank { "Fatto." }
        val a = JSONArray(); file.forEach { (r, c) -> a.put(JSONObject().put("percorso", r).put("contenuto", c)) }
        return JSONObject().put("testo", "$testo\n\n(codice salvato in ${file.keys.joinToString()})").put("file", a)
    }

    /** JSON dell'AI, anche se arriva con ```json o con roba in fondo; null se non è JSON. */
    fun leggiOk(t: String): JSONObject? {
        val s = t.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        try { return JSONObject(s) } catch (_: Exception) {}
        val a = s.indexOf('{'); val b = s.lastIndexOf('}')
        if (a >= 0 && b > a) try { return JSONObject(s.substring(a, b + 1)) } catch (_: Exception) {}
        return null
    }

    /** JSON dell'AI, anche se arriva con ```json o con roba in fondo. */
    fun leggi(t: String): JSONObject = leggiOk(t) ?: JSONObject().put("testo", t.trim())  // niente JSON: mostro il testo così com'è

    /**
     * Il lavoro completo: scrive i file, prova l'app da solo (tasti, errori, cose tolte per sbaglio),
     * fa ricontrollare il codice all'agente e corregge i difetti (al massimo 3 giri); una correzione che peggiora l'app viene annullata.
     */
    suspend fun lavora(c: android.content.Context, storia: List<Msg>, aperto: File?): Esito? {
        val p0 = S.progetto.value ?: return null
        val j = chiedi(storia, aperto)
        if (S.progetto.value != p0) return null
        val (camb, prima) = withContext(Dispatchers.Main) { applica(j) }
        var testo = j.optString("testo").trim().ifBlank { if (camb.isNotEmpty()) "Fatto." else "Non ho una risposta, prova a dirlo in un altro modo." }
        val rifiutati = scartati.map { "file arrivato rotto e non salvato, va riscritto intero: $it" }
        if (camb.isEmpty() && rifiutati.isEmpty()) return Esito(testo, camb, prima)
        withContext(Dispatchers.IO) { runCatching { Icona.proponi(p0, j.optString("icona")) } }   // l'icona dell'APK (si può cambiare in "Crea APK")
        val tutti = camb.toMutableList(); val primaTot = prima.toMutableMap()
        val richiesta = storia.lastOrNull { it.r == "user" }?.t ?: ""
        try {
            dici("Provo l'app e premo i tasti…")
            var errori = Verifica.prova(c, p0) + rifiutati
            for (giro in 1..3) {
                val mancanti = primaTot.flatMap { (r, vecchio) ->
                    // la pagina di prova di un progetto nuovo non conta: l'app chiesta la sostituisce
                    if (vecchio == null || vecchio == MODELLO_CSS || vecchio == MODELLO_JS || vecchio == MODELLO_HTML.replace("TITOLO", p0.name)) emptyList() else {
                        val ora = S.dentro(r)?.takeIf { it.isFile }?.readText() ?: ""
                        (Verifica.elementi(vecchio) - Verifica.elementi(ora)).map { "$it (era in $r)" }
                    }
                }
                Log.w("Codice", "ricontrollo $giro: ${errori.size} errori, ${mancanti.size} mancanti ${errori.take(3)}")
                dici(if (errori.isEmpty() && mancanti.isEmpty()) "Ricontrollo il codice…" else "Correggo i difetti trovati…")
                val q = "RICONTROLLO AUTOMATICO (giro $giro). Richiesta dell'utente: \"$richiesta\"\n" +
                    "Rileggi tutti i file e controlla che l'app faccia TUTTO quello che è stato chiesto (ogni tasto, comando e grafica) e che funzioni davvero.\n" +
                    (if (errori.isNotEmpty()) "Ho aperto l'app e premuto i tasti: ci sono questi errori:\n- ${errori.joinToString("\n- ")}\n" else "Ho aperto l'app e premuto i tasti: nessun errore.\n") +
                    (if (mancanti.isNotEmpty()) "Rispetto a prima della modifica mancano questi elementi: rimettili (l'utente non ha chiesto di toglierli):\n- ${mancanti.take(20).joinToString("\n- ")}\n" else "") +
                    "Se c'è un difetto o manca qualcosa, riscrivi i file da correggere COMPLETI, senza togliere niente. Se è tutto a posto lascia \"file\" vuoto e in \"testo\" scrivi: tutto a posto."
                val rj = chiedi(listOf(Msg("user", q)), aperto)
                if (S.progetto.value != p0) break
                val (c2, p2) = withContext(Dispatchers.Main) { applica(rj) }
                // errori ancora aperti e nessun file corretto: si riprova al giro dopo invece di arrendersi
                if (c2.isEmpty() && (errori.isNotEmpty() || mancanti.isNotEmpty()) && giro < 3) continue
                if (c2.isEmpty()) {
                    testo += if (errori.isEmpty() && mancanti.isEmpty()) "\n\n✔ Ho provato l'app premendo i tasti e ricontrollato il codice: funziona."
                    else "\n\n⚠ Ho trovato questi problemi ma non sono riuscito a correggerli:\n- ${(errori + mancanti).take(5).joinToString("\n- ")}"
                    break
                }
                dici("Riprovo l'app dopo le correzioni…")
                val dopo = Verifica.prova(c, p0)
                Log.w("Codice", "dopo la correzione $giro: ${dopo.size} errori ${dopo.take(3)}")
                if (dopo.size > errori.size) {
                    // la correzione ha peggiorato l'app: rimetto i file com'erano
                    withContext(Dispatchers.Main) { p2.forEach { (r, v) -> S.dentro(r)?.let { f -> if (v == null) S.elimina(f) else S.scrivi(f, v) } } }
                    if (errori.isEmpty() && mancanti.isEmpty()) { testo += "\n\n✔ Ho provato l'app premendo i tasti: nessun errore."; break }
                    if (giro == 3) testo += "\n\n⚠ Restano questi problemi:\n- ${(errori + mancanti).take(5).joinToString("\n- ")}"
                    continue
                }
                p2.forEach { (r, v) -> if (r !in primaTot) primaTot[r] = v }
                c2.forEach { if (it !in tutti) tutti += it }
                errori = dopo
                testo += "\n\n🔧 Ricontrollo: ${rj.optString("testo").trim().take(400)}"
                if (dopo.isEmpty() && (mancanti.isEmpty() || giro == 3)) { testo += "\n✔ Riprovata dopo le correzioni: nessun errore."; break }
                if (giro == 3) testo += "\n⚠ Restano questi errori:\n- ${dopo.take(5).joinToString("\n- ")}"
            }
        } finally { dici("") }
        val usa = withContext(Dispatchers.IO) { runCatching { Permessi.leggi(p0) }.getOrDefault(emptySet()) }
        if (usa.isNotEmpty()) testo += "\n\n📱 Quest'app usa ${Permessi.elenco(usa)}: la prima volta il telefono ti chiede il permesso. Provala in Anteprima."
        if (Modelli.ultimo.value.isNotBlank()) testo += "\n\n(modello: ${Modelli.ultimo.value})"
        return Esito(testo, tutti, primaTot)
    }

    /** File rotti dell'ultima risposta, non salvati. */
    private val scartati = mutableListOf<String>()

    /** Scrive i file della risposta; restituisce i percorsi cambiati e il contenuto di prima (per Annulla). */
    fun applica(j: JSONObject): Pair<List<String>, Map<String, String?>> {
        val cambiati = mutableListOf<String>(); val prima = mutableMapOf<String, String?>(); scartati.clear()
        j.optJSONArray("file")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val r = o.optString("percorso"); if (r.isBlank()) continue
                val f = S.dentro(r) ?: continue
                if (f.isDirectory) continue
                val c = o.optString("contenuto")
                // un file rotto non prende mai il posto di uno buono
                val rotto = Controllo.rotto(r, c)
                if (rotto != null && f.isFile && Controllo.rotto(r, f.readText()) == null) { scartati += "$r: $rotto"; Log.w("Codice", "scartato $r: $rotto"); continue }
                prima[r] = if (f.exists()) f.readText() else null
                S.scrivi(f, o.optString("contenuto")); cambiati += r
            }
        }
        j.optJSONArray("elimina")?.let { a ->
            for (i in 0 until a.length()) {
                val r = a.optString(i); if (r.isBlank()) continue
                val f = S.dentro(r)?.takeIf { it.isFile } ?: continue
                prima[r] = f.readText(); S.elimina(f); cambiati += "$r (eliminato)"
            }
        }
        return cambiati to prima
    }

    fun annulla(m: Msg) {
        m.annulla.forEach { (r, t) -> val f = S.dentro(r) ?: return@forEach; if (t == null) S.elimina(f) else S.scrivi(f, t) }
        m.annullato = true; S.ver.intValue++
    }
}

private const val MODELLO_HTML = """<!DOCTYPE html>
<html lang="it">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>TITOLO</title>
  <link rel="stylesheet" href="style.css">
</head>
<body>
  <main>
    <h1>TITOLO</h1>
    <p>Modifica questi file con l'editor, oppure chiedi all'agente di farlo per te.</p>
    <button id="tasto">Toccami</button>
    <p id="conta">Tocchi: 0</p>
  </main>
  <script src="script.js"></script>
</body>
</html>
"""
private const val MODELLO_CSS = """body {
  margin: 0;
  font-family: system-ui, sans-serif;
  background: #0e1117;
  color: #e6edf3;
}
main { padding: 24px; }
h1 { color: #7c9cff; }
button {
  font-size: 18px;
  padding: 12px 24px;
  border: 0;
  border-radius: 12px;
  background: #7c9cff;
  color: #0e1117;
}
"""
private const val MODELLO_JS = """let tocchi = 0;
const conta = document.getElementById("conta");
document.getElementById("tasto").addEventListener("click", () => {
  tocchi++;
  conta.textContent = "Tocchi: " + tocchi;
});
"""
