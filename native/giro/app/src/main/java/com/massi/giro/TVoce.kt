package com.massi.giro

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar

/* "ieri ho lavorato dalle 6 alle 12:20 a Casteggio col camion 12" -> dati del giorno */
class Capito(
    val giorno: String, val tipo: String = "L", val entrata: String? = null, val uscita: String? = null,
    val ore: String? = null, val straordinario: String? = null, val comune: String? = null, val camion: String? = null,
    val dove: String? = null, val con: String? = null, val materiale: List<String> = emptyList(), val extra: Boolean = false, val note: String? = null,
)

object Voce {
    private const val PONTE = "https://script.google.com/macros/s/AKfycbzNr8BLuo6R9ZnzbLGjiKsYBriw5ErPTgHVBBRxpXmL2ogCh-hPzUisDchDRVBD9XAS/exec"
    private val MODELLI = listOf("gemini-2.5-flash", "gemini-flash-latest", "gemini-flash-lite-latest")

    fun chiave(c: Context): String = c.getSharedPreferences("turni", Context.MODE_PRIVATE).getString("gkey", "") ?: ""
    fun salvaChiave(c: Context, k: String) { c.getSharedPreferences("turni", Context.MODE_PRIVATE).edit().putString("gkey", k.trim()).apply() }

    private fun sys(): String {
        val t = Calendar.getInstance()
        fun noti(f: (Giorno) -> String?) = Turni.usati(f).take(20).joinToString(", ").ifBlank { "nessuno" }
        return """Estrai i dati di un turno di lavoro da una frase detta a voce in italiano da un operatore della raccolta rifiuti (provincia di Pavia, Oltrepò).
Oggi è ${GIORNI[t.get(Calendar.DAY_OF_WEEK) - 1]} ${keyDi(t)}. Calcola la data esatta: "oggi", "ieri", "l'altro ieri", "domani", "dopodomani", "lunedì" (= il lunedì più recente, oggi incluso), "il 12" (= questo mese, o il mese scorso se il 12 è nel futuro).
Rispondi SOLO con un oggetto JSON con queste chiavi (metti null se non detto, non inventare):
{"giorno":"AAAA-MM-GG","tipo":"L|F|R|P|X","entrata":"HH:MM","uscita":"HH:MM","ore":"H:MM","straordinario":"H:MM","comune":"","camion":"","dove":"","con":"","materiale":[],"extra":false,"note":""}
- tipo: L lavoro (predefinito), F ferie, R riposo, P permesso, X festivo.
- "dalle 6 alle 12:20" = entrata 06:00 uscita 12:20. "alle 12 e mezza" = 12:30, "e un quarto" = :15. Usa "ore" solo se dice la durata senza orari.
- comune: scrivi il nome corretto; comuni della zona: ${COMUNI_ZONA.joinToString(", ")}.
- camion: solo il nome o numero detto (es. "camion 12" -> "12", "il Porter 5" -> "Porter 5"). Camion già usati: ${noti { it.cm }}.
- con: colleghi nominati. Colleghi già usati: ${noti { it.cn }}.
- dove: via o giro, se detto. materiale: scegli tra Plastica, Carta, Vetro e lattine, Organico, Indifferenziato, Verde, Ingombranti, Spazzamento.
- extra: true se dice turno extra o mercato.
- note: tutto il resto utile (guasti, imprevisti), frase breve. Non ripetere nelle note i dati già messi negli altri campi."""
    }

    private fun post(url: String, body: String, headers: Map<String, String> = emptyMap()): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.instanceFollowRedirects = true
        c.connectTimeout = 12000; c.readTimeout = 30000
        c.setRequestProperty("Content-Type", headers["Content-Type"] ?: "text/plain;charset=utf-8")
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        c.outputStream.use { it.write(body.toByteArray()) }
        val code = c.responseCode
        val txt = try { (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: "" } finally { c.disconnect() }
        return code to txt
    }

    private fun json(t: String): JSONObject {
        val s = t.replace("```json", "").replace("```", "").trim()
        return JSONObject(s.substring(s.indexOf('{'), s.lastIndexOf('}') + 1))
    }

    private fun str(j: JSONObject, k: String): String? = if (j.isNull(k)) null else j.optString(k).trim().ifBlank { null }

    private fun daJson(j: JSONObject): Capito? {
        val g = str(j, "giorno") ?: return null
        if (!Regex("""^\d{4}-\d\d-\d\d$""").matches(g)) return null
        val ma = j.optJSONArray("materiale")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
        return Capito(
            g, str(j, "tipo")?.take(1)?.uppercase() ?: "L", str(j, "entrata"), str(j, "uscita"), str(j, "ore"), str(j, "straordinario"),
            str(j, "comune"), str(j, "camion"), str(j, "dove"), str(j, "con"), ma, j.optBoolean("extra", false), str(j, "note"),
        )
    }

    suspend fun capisci(c: Context, frase: String): Pair<Capito, String> = withContext(Dispatchers.IO) {
        val k = chiave(c)
        if (k.isNotEmpty()) for (m in MODELLI) {
            try {
                val body = JSONObject()
                    .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sys()))))
                    .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", frase)))))
                    .put("generationConfig", JSONObject().put("responseMimeType", "application/json").put("temperature", 0.1))
                val (code, r) = post("https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent", body.toString(),
                    mapOf("Content-Type" to "application/json", "x-goog-api-key" to k))
                if (code >= 400) continue
                val parts = JSONObject(r).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
                val t = (0 until parts.length()).joinToString("") { parts.getJSONObject(it).optString("text") }
                daJson(json(t))?.let { return@withContext it to "Gemini" }
            } catch (_: Exception) {}
        }
        try {
            val body = JSONObject().put("system", sys()).put("json", true)
                .put("messages", JSONArray().put(JSONObject().put("role", "user").put("text", frase))).toString()
            val (_, r) = post(PONTE, body)
            val t = JSONObject(r).optString("text")
            if (t.isNotBlank()) daJson(json(t))?.let { return@withContext it to "Gemini" }
        } catch (_: Exception) {}
        try {
            Riserve.chiedi(sys(), JSONArray().put(JSONObject().put("role", "user").put("text", frase)), true)?.let { t -> daJson(json(t))?.let { return@withContext it to "riserva AI" } }
        } catch (_: Exception) {}
        locale(frase) to "senza internet"
    }

    /* riserva senza internet: capisce le frasi semplici */
    fun locale(f: String): Capito {
        val s = " " + f.lowercase(ITL).replace('’', '\'') + " "
        val t = Calendar.getInstance()
        val d = Calendar.getInstance()
        when {
            Regex("dopodomani|dopo domani").containsMatchIn(s) -> d.add(Calendar.DAY_OF_MONTH, 2)
            Regex("\\bdomani\\b").containsMatchIn(s) -> d.add(Calendar.DAY_OF_MONTH, 1)
            Regex("l'altro ieri|altroieri").containsMatchIn(s) -> d.add(Calendar.DAY_OF_MONTH, -2)
            Regex("\\bieri\\b").containsMatchIn(s) -> d.add(Calendar.DAY_OF_MONTH, -1)
            else -> {
                val n = Regex("""\b(?:il|del|giorno)\s+(\d{1,2})\b""").find(s)
                val w = GIORNI.indexOfFirst { s.contains(" $it") || s.contains(" " + it.replace("ì", "i")) }
                if (n != null) {
                    d.set(Calendar.DAY_OF_MONTH, n.groupValues[1].toInt().coerceIn(1, 31))
                    if (d.after(t)) d.add(Calendar.MONTH, -1)
                } else if (w >= 0) while (d.get(Calendar.DAY_OF_WEEK) - 1 != w) d.add(Calendar.DAY_OF_MONTH, -1)
            }
        }
        val tipo = when {
            Regex("\\bferie\\b").containsMatchIn(s) -> "F"
            Regex("\\briposo\\b").containsMatchIn(s) -> "R"
            Regex("\\bpermesso\\b").containsMatchIn(s) -> "P"
            else -> "L"
        }
        fun ora(x0: String): String {
            val x = x0.trim().replace(Regex("\\s+e\\s+mezza"), ":30").replace(Regex("\\s+e\\s+un\\s+quarto"), ":15")
                .replace(Regex("\\s+e\\s+(\\d{1,2})$"), ":$1").replace(Regex("[.,]"), ":")
            val p = x.split(":")
            return (p[0].toIntOrNull() ?: 0).toString().padStart(2, '0') + ":" + (p.getOrNull(1)?.toIntOrNull() ?: 0).toString().padStart(2, '0')
        }
        val oraRe = """(\d{1,2}(?:[:.,]\d{2}|\s+e\s+(?:mezza|un quarto|\d{1,2}))?)"""
        val o = Regex("""dalle\s+$oraRe\s+(?:alle|fino alle)\s+$oraRe""").find(s)
        val com = (COMUNI_ZONA + Turni.usati { it.co }).sortedByDescending { it.length }.find { s.contains(it.lowercase(ITL)) }
        val cm = Regex("""camion\s+(?:numero\s+)?([a-z0-9-]+(?:\s+\d+)?)""").find(s)?.groupValues?.get(1)?.replaceFirstChar { it.uppercase(ITL) }
        val cn = Regex("""\bcon\s+([a-zà-ù]+(?:\s+e\s+[a-zà-ù]+)*)\s""").find(s)?.groupValues?.get(1)
            ?.takeIf { it !in listOf("il", "lo", "la", "i", "gli", "le", "camion") }
            ?.split(" ")?.joinToString(" ") { if (it == "e") it else it.replaceFirstChar { c -> c.uppercase(ITL) } }
        return Capito(
            keyDi(d), tipo, o?.groupValues?.get(1)?.let(::ora), o?.groupValues?.get(2)?.let(::ora),
            comune = com, camion = cm, con = cn, extra = Regex("extra|mercato").containsMatchIn(s),
        )
    }

    fun matDa(l: List<String>) = l.mapNotNull { n -> MAT.find { it.lowercase(ITL).contains(n.lowercase(ITL)) } }.distinct()

    /* applica quello che è stato capito ai dati del giorno */
    fun applica(g: Giorno, r: Capito): Giorno {
        g.t = r.tipo.takeIf { it in NOMI.keys } ?: "L"
        val ore = Turni.ore
        if (g.t == "L") {
            var tot: Int? = null
            val a = toMin(r.entrata); val b = toMin(r.uscita)
            if (a != null && b != null) { tot = b - a; if (tot <= 0) tot += 1440; g.entrata = r.entrata; g.uscita = r.uscita }
            else if (r.ore != null) tot = toMin(r.ore)
            if (tot != null) {
                tot += toMin(r.straordinario) ?: 0
                val base = minOf(tot, ore)
                g.o = if (base != ore) base else null
                g.s = if (tot > ore) tot - ore else null
            } else if (r.straordinario != null) g.s = toMin(r.straordinario)
        }
        r.comune?.let { g.co = it }; r.camion?.let { g.cm = it }; r.dove?.let { g.dv = it }; r.con?.let { g.cn = it }
        matDa(r.materiale).takeIf { it.isNotEmpty() }?.let { g.ma = it.toMutableList() }
        if (r.extra) g.ex = true
        r.note?.let { g.no = it }
        return g
    }
}
