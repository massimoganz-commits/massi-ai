package com.massi.ricette

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.mutableIntStateOf
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class Ricetta(
    var id: Int = 0, var nome: String = "", var cat: String = "", var cucina: String = "", var min: Int = 30,
    var costo: Int = 1, var porz: Int = 2, var ing: List<String> = emptyList(), var passi: List<String> = emptyList(),
    var estero: Boolean = false, var mia: Boolean = false,
    var cont: String = "",
    @com.google.gson.annotations.SerializedName("var") var varianti: List<String>? = null
)

data class Spesa(var t: String = "", var fatto: Boolean = false)

data class Stato(
    var preferiti: MutableSet<Int> = mutableSetOf(),
    var spesa: MutableList<Spesa> = mutableListOf(),
    var mie: MutableList<Ricetta> = mutableListOf(),
    var settimana: MutableList<Int> = mutableListOf(),
    var chiave: String = "",
    var persone: Int = 0,          // 0 = come la ricetta
    var dieta: String = "tutto",   // tutto | vegetariano | vegano | senzaglutine | senzalattosio
    var testoGrande: Boolean = false,
    var voceCucina: Boolean = true,
    var schermoAcceso: Boolean = true,
    var economiche: Boolean = false, // mostra prima le più economiche
    var extra: MutableMap<String, String> = mutableMapOf() // id -> JSON "scopri di più"
)

object Store {
    private val gson = Gson()
    private lateinit var ctx: Context
    lateinit var base: List<Ricetta>
    lateinit var s: Stato
    val ver = mutableIntStateOf(0)

    val CATEGORIE = listOf("Primi", "Zuppe", "Secondi", "Uova", "Contorni", "Pizze e pane", "Dolci")
    val EMOJI = mapOf("Primi" to "🍝", "Zuppe" to "🥣", "Secondi" to "🍗", "Uova" to "🍳", "Contorni" to "🥗",
        "Pizze e pane" to "🍕", "Dolci" to "🍰", "Esteri" to "🌍")

    fun init(c: Context) {
        Riserve.init(c)
        if (::s.isInitialized) return
        ctx = c.applicationContext
        base = gson.fromJson(ctx.assets.open("ricette.json").bufferedReader().readText(), object : TypeToken<List<Ricetta>>() {}.type)
        s = try { ctx.getSharedPreferences("ricette", 0).getString("stato", null)?.let { gson.fromJson(it, Stato::class.java) } ?: Stato() } catch (_: Exception) { Stato() }
    }

    fun salva() { ctx.getSharedPreferences("ricette", 0).edit().putString("stato", gson.toJson(s)).apply(); ver.intValue++ }

    val REGIONI = listOf("Napoletana", "Romana", "Siciliana", "Pugliese", "Calabrese", "Sarda", "Abruzzese", "Toscana", "Emiliana", "Romagnola",
        "Ligure", "Piemontese", "Lombarda", "Veneta", "Trentina", "Friulana", "Italiana")
    val CONTINENTI = listOf("Europa", "Africa", "Asia", "Medio Oriente", "Americhe", "Oceania")
    val PAESI: List<String> by lazy { base.filter { it.estero }.sortedWith(compareBy<Ricetta> { CONTINENTI.indexOf(it.cont) }.thenBy { it.cucina }).map { it.cucina }.distinct() }
    fun paesiDi(cont: String) = PAESI.filter { p -> base.any { it.cucina == p && it.cont == cont } }
    fun ordine(r: Ricetta) = if (r.estero) PAESI.indexOf(r.cucina).let { if (it < 0) 999 else it } else REGIONI.indexOf(r.cucina).let { if (it < 0) 98 else it }
    fun tutte(): List<Ricetta> = (base + s.mie).sortedWith(compareBy<Ricetta> { ordine(it) }.thenBy { Store.CATEGORIE.indexOf(it.cat) })
    fun ricetta(id: Int) = tutte().firstOrNull { it.id == id }
    fun emoji(r: Ricetta) = if (r.estero) bandiera(r.cucina) else EMOJI[r.cat] ?: "🍽️"
    fun bandiera(c: String) = Bandiere.MAPPA[c] ?: "🌍"

    fun vaBene(r: Ricetta) = when (s.dieta) {
        "vegetariano" -> Info.vegetariano(r); "vegano" -> Info.vegano(r); "senzaglutine" -> Info.senzaGlutine(r); "senzalattosio" -> Info.senzaLattosio(r); else -> true
    }

    fun preferito(id: Int) = id in s.preferiti
    fun cambiaPreferito(id: Int) { if (!s.preferiti.add(id)) s.preferiti.remove(id); salva() }

    fun aggiungiSpesa(voci: List<String>) {
        voci.forEach { v -> val t = v.trim(); if (t.isNotBlank() && s.spesa.none { it.t.equals(t, true) && !it.fatto }) s.spesa.add(Spesa(t)) }
        salva()
    }

    fun delGiorno(): Ricetta {
        val l = base.filter { !it.estero && it.cat != "Dolci" }
        return l[(java.time.LocalDate.now().toEpochDay() % l.size).toInt()]
    }

    fun nuovaSettimana() {
        val pranzi = base.filter { it.cat in listOf("Primi", "Zuppe") && !it.estero }.shuffled()
        val cene = base.filter { it.cat in listOf("Secondi", "Uova", "Zuppe", "Pizze e pane") || it.estero && it.cat != "Dolci" }.shuffled()
        s.settimana = (0 until 7).flatMap { listOf(pranzi[it % pranzi.size].id, cene[it % cene.size].id) }.toMutableList(); salva()
    }

    /** scala le quantità all'inizio della riga: "160 g pasta" -> "240 g pasta" */
    fun scala(riga: String, f: Double): String {
        if (f == 1.0) return riga
        val m = Regex("^(\\d+(?:[.,]\\d+)?|\\d+/\\d+)(.*)$").find(riga) ?: return riga
        val n = m.groupValues[1].let { if (it.contains("/")) it.split("/").let { p -> p[0].toDouble() / p[1].toDouble() } else it.replace(",", ".").toDouble() } * f
        val txt = if (n >= 10) (Math.round(n / 5.0) * 5).toString() else if (n % 1.0 == 0.0) n.toInt().toString() else "%.1f".format(Locale.ITALIAN, n).removeSuffix(",0")
        return txt + m.groupValues[2]
    }

    /** ricette che si fanno con quello che hai in casa */
    fun conQuelloCheHo(testo: String): List<Pair<Ricetta, Int>> {
        val ho = testo.lowercase().split(",", " e ", "\n", ";").map { it.trim() }.filter { it.length > 2 }
        if (ho.isEmpty()) return emptyList()
        return tutte().map { r ->
            val ingr = r.ing.joinToString(" ").lowercase()
            r to ho.count { h -> ingr.contains(h.removeSuffix("e").removeSuffix("i").removeSuffix("a").removeSuffix("o").ifBlank { h }) }
        }.filter { it.second > 0 }.sortedWith(compareByDescending<Pair<Ricetta, Int>> { it.second }.thenBy { it.first.ing.size })
    }
}

object Cervello {
    private const val API = "https://script.google.com/macros/s/AKfycbzNr8BLuo6R9ZnzbLGjiKsYBriw5ErPTgHVBBRxpXmL2ogCh-hPzUisDchDRVBD9XAS/exec"
    var errore = ""
    var limite = false
    /* messaggio chiaro per chi usa l'app: limite gratuito o rete */
    fun messaggio(): String = if (limite) "Limite gratuito raggiunto per oggi: riprova domani." else "Non riesco a collegarmi, riprova tra poco."

    private fun http(url: String, body: String, chiave: String?): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.instanceFollowRedirects = true; c.connectTimeout = 15000; c.readTimeout = 60000
        if (chiave != null) { c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("x-goog-api-key", chiave) }
        else c.setRequestProperty("Content-Type", "text/plain;charset=utf-8")
        c.outputStream.use { it.write(body.toByteArray()) }
        return try { val code = c.responseCode; code to ((if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: "") } finally { c.disconnect() }
    }

    fun json(system: String, domanda: String): JSONObject? = chiedi(system, domanda)

    private fun chiedi(system: String, domanda: String): JSONObject? = gemello(system, domanda)
        ?: Riserve.chiedi(system, JSONArray().put(JSONObject().put("role", "user").put("text", domanda)), true)?.let { errore = ""; limite = false; JSONObject(it) }

    private fun gemello(system: String, domanda: String): JSONObject? = try {
        errore = ""; limite = false
        val k = Store.s.chiave.trim()
        val t = if (k.isBlank()) {
            val b = JSONObject().put("system", system).put("messages", JSONArray().put(JSONObject().put("role", "user").put("text", domanda))).put("json", true)
            val (code, r) = http(API, b.toString(), null)
            val jr = JSONObject(r)
            jr.optString("text").also { if (it.isBlank()) { errore = jr.optString("error").ifBlank { "server $code" }
                if (code == 429 || errore.contains("troppe") || errore.contains("non risponde")) limite = true } }
        } else {
            val b = JSONObject().put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
                .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", domanda)))))
                .put("generationConfig", JSONObject().put("responseMimeType", "application/json"))
            val (code, r) = http("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent", b.toString(), k)
            if (code >= 400) { errore = "Gemini $code"; if (code == 429) limite = true; "" } else {
                val p = JSONObject(r).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
                (0 until p.length()).map { p.getJSONObject(it) }.filter { !it.optBoolean("thought") }.joinToString("") { it.optString("text") }
            }
        }
        if (t.isBlank()) null else JSONObject(t.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim())
    } catch (e: Exception) { errore = e.message ?: "errore"; null }

    suspend fun ricetta(richiesta: String): Ricetta? = withContext(Dispatchers.IO) {
        val sys = "Sei un cuoco italiano bravo e pratico. Inventa o richiama UNA ricetta vera, buona, economica e semplice da fare a casa, per 2 persone, " +
            "con ingredienti facili da trovare in un supermercato italiano. Quantità precise in grammi o pezzi all'inizio di ogni ingrediente. Passi brevi e chiari. " +
            "Rispondi SOLO con JSON: {\"nome\":\"\",\"cat\":\"Primi|Zuppe|Secondi|Uova|Contorni|Pizze e pane|Dolci\",\"cucina\":\"Italiana o regione o paese\",\"estero\":false,\"min\":30,\"costo\":1,\"ing\":[\"160 g pasta\"],\"passi\":[\"...\"]}. costo: 1 economica, 2 media, 3 cara."
        chiedi(sys, richiesta)?.let { j ->
            fun lista(n: String) = j.optJSONArray(n)?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
            Ricetta(id = 100000 + (System.currentTimeMillis() % 900000).toInt(), nome = j.optString("nome"), cat = j.optString("cat", "Primi"), cucina = j.optString("cucina", "Italiana"),
                min = j.optInt("min", 30), costo = j.optInt("costo", 1), ing = lista("ing"), passi = lista("passi"), estero = j.optBoolean("estero"), mia = true)
                .takeIf { it.nome.isNotBlank() && it.ing.isNotEmpty() && it.passi.isNotEmpty() }
        }
    }
}

/* approfondimenti scritti da Gemini e salvati sul telefono */
object Approfondisci {
    suspend fun di(r: Ricetta): org.json.JSONObject? = withContext(Dispatchers.IO) {
        Store.s.extra[r.id.toString()]?.let { return@withContext try { JSONObject(it) } catch (_: Exception) { null } }
        val sys = "Sei uno chef e storico della cucina (italiana e di tutto il mondo), pratico e simpatico. Rispondi in italiano SOLO con JSON: " +
            "{\"descrizione\":\"3-4 frasi che fanno venire voglia di cucinarlo\",\"storia\":\"origine e storia vera in 2-3 frasi\",\"segreti\":[\"3-4 trucchi dello chef\"]," +
            "\"errori\":[\"2-3 errori da evitare\"],\"varianti\":[\"2-3 varianti\"],\"abbinamento\":\"vino o bevanda consigliati\",\"stagione\":\"periodo migliore\"," +
            "\"risparmio\":\"come spendere meno su questo piatto\",\"curiosita\":\"una curiosità vera\"}. Non inventare fatti storici: se non sei sicuro, dillo."
        Cervello.json(sys, "Piatto: ${r.nome} (${r.cucina}). Ingredienti: ${r.ing.joinToString()}.")?.also { Store.s.extra[r.id.toString()] = it.toString(); Store.salva() }
    }
}

object Voce {
    private var tts: TextToSpeech? = null
    fun init(c: Context) { if (tts == null) tts = TextToSpeech(c.applicationContext) { if (it == TextToSpeech.SUCCESS) tts?.language = Locale.ITALIAN } }
    fun di(t: String) { tts?.speak(t, TextToSpeech.QUEUE_FLUSH, null, "r") }
    fun zitto() { tts?.stop() }
}
