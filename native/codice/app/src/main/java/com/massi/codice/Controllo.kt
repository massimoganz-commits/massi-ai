package com.massi.codice

import org.json.JSONArray
import org.json.JSONObject

/** Controlli sui file scritti dall'AI (senza Android: si provano con i test). */
object Controllo {
    /** Il server di Massi tiene solo i primi 4000 caratteri di ogni messaggio e gli ultimi 10 messaggi. */
    private const val MAX = 3800
    private const val QUANTI = 10

    /** Divide i messaggi lunghi in più messaggi, così il server non taglia la parte finale (file da scrivere e righe già scritte). */
    fun spezza(msgs: JSONArray): JSONArray {
        val tutti = (0 until msgs.length()).map { msgs.getJSONObject(it) }.map { m -> pezzi(m.optString("text")).map { JSONObject(m.toString()).put("text", it) } }
        val piatti = tutti.flatten()
        val ultimo = tutti.lastOrNull() ?: return msgs
        // se non ci sta tutto: l'inizio dell'ultimo messaggio (la richiesta) e la coda (cosa scrivere adesso) restano sempre
        val scelti = if (piatti.size <= QUANTI) piatti else if (ultimo.size >= QUANTI) ultimo.take(1) + ultimo.takeLast(QUANTI - 1) else piatti.takeLast(QUANTI)
        return JSONArray().also { a -> scelti.forEach { a.put(it) } }
    }

    private fun pezzi(t: String): List<String> {
        val out = mutableListOf<String>(); var r = t
        while (r.length > MAX) {
            val n = r.lastIndexOf('\n', MAX - 1).let { if (it < MAX / 2) MAX - 1 else it }
            out += r.substring(0, n + 1); r = r.substring(n + 1)
        }
        if (r.isNotBlank() || out.isEmpty()) out += r
        return out.filter { it.isNotBlank() }.ifEmpty { listOf(t) }
    }

    /** Attacca un pezzo nuovo a quello già scritto: se l'AI ripete le ultime righe si tolgono, se ricomincia da capo vale il nuovo. */
    fun attacca(gia: String, nuovo: String): String {
        if (gia.isEmpty()) return nuovo
        val inizio = nuovo.trimStart().lowercase()
        if (inizio.startsWith("<!doctype") || inizio.startsWith("<html")) return nuovo
        val a = gia.trimEnd('\n').lines(); val b = nuovo.lines()
        for (k in minOf(a.size, b.size, 80) downTo 1) {
            // confronto senza spazi ai lati: il server toglie il rientro della prima riga
            val coda = a.takeLast(k).map { it.trim() }
            if (coda.sumOf { it.length } > 20 && coda == b.take(k).map { it.trim() })
                return (a + b.drop(k)).joinToString("\n")
        }
        return gia.trimEnd('\n') + "\n" + nuovo
    }

    /** Perché il file è rotto (manca l'inizio, la fine, parentesi…), oppure null se è intero. */
    /** L'AI a volte ricopia in cima al pezzo la riga "=== script.js ===" del contesto: nel file sarebbe un errore. */
    fun senzaTestata(t: String, percorso: String): String {
        val l = t.lines().toMutableList(); val nome = percorso.substringAfterLast('/')
        while (l.isNotEmpty()) { val x = l[0].trim(); if (x.isEmpty() || Regex("={3,}.*").matches(x) || x == nome || x == percorso || x.equals("FILE DA SCRIVERE ORA: $percorso", true)) l.removeAt(0) else break }
        while (l.isNotEmpty() && Regex("={3,}(.*={3,})?").matches(l.last().trim())) l.removeAt(l.lastIndex)
        return l.joinToString("\n")
    }
    /** true se il file comincia bene ma è interrotto: si può continuare da lì. */
    fun troncato(percorso: String, testo: String): Boolean { if (testo.length < 200) return false; val m = rotto(percorso, testo) ?: return false; return "fine" in m || "chius" in m }

    fun rotto(percorso: String, testo: String): String? {
        val t = testo.trim().removePrefix("\uFEFF"); val b = t.lowercase()
        if (t.isEmpty()) return "è vuoto"
        return when (percorso.substringAfterLast('.', "").lowercase()) {
            "html", "htm" -> when {
                !b.startsWith("<") -> "manca l'inizio della pagina"
                percorso.substringAfterLast('/').lowercase() == "index.html" && !Regex("<(!doctype|html|body|head)").containsMatchIn(b) -> "non è una pagina intera"
                ("<html" in b && "</html>" !in b) || ("<body" in b && "</body>" !in b && "</html>" !in b) -> "manca la fine della pagina"
                Regex("<style[\\s>]").findAll(b).count() > Regex("</style").findAll(b).count() -> "c'è uno <style> non chiuso"
                Regex("<script[\\s>]").findAll(b).count() > Regex("</script").findAll(b).count() -> "c'è uno <script> non chiuso"
                else -> null
            }
            "css" -> {
                if (b.startsWith("<")) return "non contiene stile CSS"
                var aperte = 0
                val pulito = t.replace(Regex("/\\*[\\s\\S]*?\\*/"), "").replace(Regex("\"(\\\\.|[^\"\\\\\\n])*\"|'(\\\\.|[^'\\\\\\n])*'"), "").replace(Regex("url\\([^)]*\\)"), "")
                for (ch in pulito) { if (ch == '{') aperte++ else if (ch == '}' && --aperte < 0) return "c'è una } di troppo (manca l'inizio?)" }
                if (aperte > 0) "manca una } (file tagliato?)" else null
            }
            "js", "mjs" -> if (b.startsWith("<")) "non contiene JavaScript" else null   // la sintassi la controlla il motore web in Verifica
            "json" -> try { if (t.startsWith("[")) JSONArray(t) else JSONObject(t); null } catch (_: Exception) { "JSON non valido" }
            else -> null
        }
    }
}
