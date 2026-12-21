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

    fun avvia(c: Context) {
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

    fun apri(c: Context, p: File) {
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

/** L'agente AI: legge i file del progetto e risponde con testo + file da scrivere. */
object Agente {
    private const val API = "https://script.google.com/macros/s/AKfycbzNr8BLuo6R9ZnzbLGjiKsYBriw5ErPTgHVBBRxpXmL2ogCh-hPzUisDchDRVBD9XAS/exec"

    private val SISTEMA = """Sei l'agente di programmazione dentro "Codice Massi", un'app Android per programmare dal telefono.
Parli sempre in italiano, in modo semplice e chiaro: chi ti scrive può essere un principiante.
Lavori sui file del progetto aperto (te li mando sotto). Puoi creare, modificare ed eliminare file.
I progetti web partono da index.html: l'anteprima e il tasto "Crea APK" usano index.html (diventa un'app Android).
Rispondi SOLO con JSON: {"testo":"cosa hai fatto o la tua risposta, breve","file":[{"percorso":"percorso/relativo.ext","contenuto":"contenuto COMPLETO del file"}],"elimina":["percorso"]}
Regole: in "contenuto" scrivi sempre il file intero, mai pezzi né "...". Percorsi relativi alla cartella del progetto.
Se è solo una domanda, lascia "file" ed "elimina" vuoti. Le pagine devono funzionare senza internet quando possibile e stare bene sullo schermo di un telefono."""

    private fun contesto(aperto: File?): String {
        val sb = StringBuilder("\n\n--- PROGETTO \"${S.progetto.value?.name}\" ---\n")
        var spazio = 60_000
        val tutti = S.tutti()
        if (tutti.isEmpty()) sb.append("(nessun file)\n")
        // il file aperto nell'editor va per primo, così entra sempre
        for (f in tutti.sortedBy { if (it == aperto) 0 else 1 }) {
            val r = S.rel(f)
            if (S.eTesto(f) && f.length() < spazio) {
                val t = f.readText(); spazio -= t.length
                sb.append("\n=== $r ===\n").append(t).append('\n')
            } else sb.append("\n=== $r === (${f.length()} byte, contenuto non mostrato)\n")
        }
        aperto?.let { sb.append("\nFile aperto nell'editor: ${S.rel(it)}\n") }
        return sb.toString()
    }

    suspend fun chiedi(storia: List<Msg>, aperto: File?): JSONObject = withContext(Dispatchers.IO) {
        val msgs = JSONArray()
        val ultimi = storia.takeLast(12)
        ultimi.forEachIndexed { i, m ->
            var t = m.t + if (m.file.isNotEmpty()) "\n(file cambiati: ${m.file.joinToString()})" else ""
            if (i == ultimi.lastIndex) t += contesto(aperto)
            msgs.put(JSONObject().put("role", m.r).put("text", t))
        }
        val body = JSONObject().put("system", SISTEMA).put("messages", msgs).put("json", true).toString()
        var errore = ""
        // un secondo tentativo solo se il primo è fallito in fretta (Gemini a volte rifiuta e poi risponde)
        for (tentativo in 1..2) {
            val inizio = System.currentTimeMillis()
            val c = URL(API).openConnection() as HttpURLConnection
            // scrivere codice è lento: tempo lungo
            c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 15000; c.readTimeout = 120000
            c.setRequestProperty("Content-Type", "text/plain;charset=utf-8")
            try {
                c.outputStream.use { it.write(body.toByteArray()) }
                val code = c.responseCode
                val r = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
                val j = try { JSONObject(r) } catch (_: Exception) { JSONObject() }
                val t = j.optString("text")
                if (t.isNotBlank()) return@withContext leggi(t)
                Log.w("Codice", "server $code: ${r.take(200)}")
                errore = j.optString("error").ifBlank { "errore $code" }
            } finally { c.disconnect() }
            if (System.currentTimeMillis() - inizio > 20000) break
            if (tentativo == 1) kotlinx.coroutines.delay(3000)
        }
        JSONObject().put("testo", "L'AI adesso non risponde ($errore). Riprova tra poco: il tuo messaggio è qui sopra.")
    }

    /** JSON dell'AI, anche se arriva con ```json o con roba in fondo. */
    fun leggi(t: String): JSONObject {
        val s = t.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        try { return JSONObject(s) } catch (_: Exception) {}
        val a = s.indexOf('{'); val b = s.lastIndexOf('}')
        if (a >= 0 && b > a) try { return JSONObject(s.substring(a, b + 1)) } catch (_: Exception) {}
        return JSONObject().put("testo", s)  // niente JSON: mostro il testo così com'è, nessun file toccato
    }

    /** Scrive i file della risposta; restituisce i percorsi cambiati e il contenuto di prima (per Annulla). */
    fun applica(j: JSONObject): Pair<List<String>, Map<String, String?>> {
        val cambiati = mutableListOf<String>(); val prima = mutableMapOf<String, String?>()
        j.optJSONArray("file")?.let { a ->
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val r = o.optString("percorso"); if (r.isBlank()) continue
                val f = S.dentro(r) ?: continue
                if (f.isDirectory) continue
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
