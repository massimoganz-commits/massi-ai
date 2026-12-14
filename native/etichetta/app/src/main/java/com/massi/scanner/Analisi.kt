package com.massi.scanner

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/* ---------- prodotto (dati di Open Food Facts & co.) ---------- */
class Prodotto(val j: JSONObject) {
    val code: String get() = j.optString("code")
    val src: String get() = j.optString("_src", "food")
    val nome: String get() = Store.d.nomi[code] ?: listOf("product_name_it", "product_name", "generic_name_it").map { j.optString(it) }.firstOrNull { it.isNotBlank() } ?: "Prodotto senza nome"
    val marca: String get() = j.optString("brands")
    val quantita: String get() = j.optString("quantity")
    val immagine: String get() = listOf("image_front_url", "image_url", "image_front_small_url").map { j.optString(it) }.firstOrNull { it.isNotBlank() } ?: ""
    val ingredienti: String get() = j.optString("ingredients_text_it").ifBlank { j.optString("ingredients_text") }
    fun tags(k: String): List<String> = j.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
    val nova: Int get() = j.optInt("nova_group", 0)
    val nutri: String? get() = (j.optString("nutriscore_grade").ifBlank { j.optString("nutrition_grades") }).lowercase().takeIf { it.length == 1 && it[0] in 'a'..'e' }
    val eco: String? get() = (j.optString("environmental_score_grade").ifBlank { j.optString("ecoscore_grade") }).lowercase().replace("a-plus", "a+").takeIf { it.matches(Regex("a\\+|[a-e]")) }
    val liquido: Boolean get() = j.optString("product_quantity_unit").equals("ml", true) || Regex("\\d\\s*(ml|cl|l|lt|litri?)\\b", RegexOption.IGNORE_CASE).containsMatchIn(quantita) ||
        tags("categories_tags").any { Regex("beverages|drinks|bevande").containsMatchIn(it) }
    val libro: JSONObject? get() = j.optJSONObject("book")
    fun nutriente(k: String): Double? = j.optJSONObject("nutriments")?.let { n -> if (n.has("${k}_100g")) n.optDouble("${k}_100g").takeIf { !it.isNaN() } else null }
    val livelli: JSONObject get() = j.optJSONObject("nutrient_levels") ?: JSONObject()
}

data class Additivo(val codice: String, val numero: Int, val nome: String?, val livello: String, val nota: String, val categoria: String) {
    val conservante get() = numero in 200..299
    val daInsetto get() = numero == 120 || numero == 904
}

object Additivi {
    private var A = JSONObject()
    fun carica(c: Context) { try { A = JSONObject(c.assets.open("additivi.json").bufferedReader().readText()) } catch (_: Exception) {} }
    private fun categoria(n: Int) = when (n) {
        in 100..199 -> "Colorante"; in 200..299 -> "Conservante"; in 300..399 -> "Antiossidante / correttore di acidità"
        in 400..499 -> "Addensante / emulsionante"; in 500..599 -> "Correttore di acidità / antiagglomerante"; in 600..699 -> "Esaltatore di sapidità"
        in 900..949 -> "Agente di rivestimento / gas"; in 950..999 -> "Edulcorante"; in 1000..9999 -> "Amido modificato / altro"; else -> "Additivo"
    }
    fun info(tag: String): Additivo? {
        val id = tag.replace(Regex("^[a-z]{2}:"), "").lowercase()
        val m = Regex("^e(\\d{3,4})([a-z]*)").find(id) ?: return null
        val num = m.groupValues[1].toInt(); val base = "e" + m.groupValues[1]
        val d = A.optJSONArray(base + m.groupValues[2]) ?: A.optJSONArray(base)
        return Additivo("E" + m.groupValues[1] + m.groupValues[2], num, d?.optString(0), d?.optString(1) ?: "nd", d?.optString(2, "") ?: "", categoria(num))
    }
}

enum class Lv { BAD, MID, OK }
data class Allarme(val lv: Lv, val ic: String, val t: String, val s: String = "")
data class Analisi(val adds: List<Additivo>, val alerts: List<Allarme>, val score: Int, val parziale: Boolean, val bio: Boolean, val food: Boolean)

val ALLERGENI = linkedMapOf(
    "en:gluten" to "Glutine", "en:milk" to "Latte e lattosio", "en:eggs" to "Uova", "en:nuts" to "Frutta a guscio", "en:peanuts" to "Arachidi",
    "en:soybeans" to "Soia", "en:fish" to "Pesce", "en:crustaceans" to "Crostacei", "en:molluscs" to "Molluschi", "en:celery" to "Sedano",
    "en:mustard" to "Senape", "en:sesame-seeds" to "Sesamo", "en:sulphur-dioxide-and-sulphites" to "Solfiti", "en:lupin" to "Lupini",
)
val SRC_LAB = mapOf("book" to "Libro", "food" to "Alimento", "pet" to "Cibo per animali", "beauty" to "Cosmetico e igiene", "products" to "Prodotto non alimentare", "custom" to "Salvato da te")

private val I = RegexOption.IGNORE_CASE
private val INSECT_TAG = Regex("insect|cricket|mealworm|acheta|tenebrio|locust|alphitobius|grasshopper|grillo|insett")
private val INSECT_TXT = Regex("(farin[ae]|polvere|pasta)\\s+(di\\s+)?(insett[io]|grill[io]|larv[ae]|locust[ae]|camol[ae])|insett[io]|\\bgrill[io]\\b|acheta|tenebrio|locusta|alphitobius|cricket|mealworm|verm[ei] della farina|camola", I)
private val LAB_TXT = Regex("carne\\s+(coltivata|sintetica|in\\s+vitro|da\\s+cellule)|grasso\\s+coltivato|cellule\\s+(animali\\s+)?coltivate|da\\s+coltura\\s+cellulare|cultivated\\s+(meat|fat|chicken|beef|pork)|cultured\\s+meat|lab[-\\s]?grown|cell[-\\s]?(based|cultured|cultivated)", I)
private val LAB_TAG = Regex("cultivated|cultured-meat|lab-grown|cell-based|cell-cultured")
private val PF_TXT = Regex("fermentazione\\s+di\\s+precisione|precision[-\\s]fermentation|animal[-\\s]free\\s+(whey|dairy|protein|milk)|proteine?\\s+del\\s+(latte|siero)\\s+senza\\s+animali", I)
private val INCI = listOf(
    Triple(Regex("butylphenyl\\s+methylpropional|\\blilial\\b", I), Lv.BAD, "Lilial (butylphenyl methylpropional)" to "Vietato nei cosmetici nell'UE dal 2022: tossico per la riproduzione."),
    Triple(Regex("methylisothiazolinone|methylchloroisothiazolinone", I), Lv.MID, "Isotiazolinoni" to "Conservanti molto allergizzanti: nell'UE vietati nei prodotti che restano sulla pelle."),
    Triple(Regex("dmdm\\s+hydantoin|quaternium-15|imidazolidinyl\\s+urea|diazolidinyl\\s+urea|bronopol|2-bromo-2-nitropropane|sodium\\s+hydroxymethylglycinate|\\bformaldehyde\\b", I), Lv.MID, "Rilasciano formaldeide" to "Possono irritare la pelle e dare allergie."),
    Triple(Regex("(iso)?propylparaben|(iso)?butylparaben|phenylparaben|benzylparaben|pentylparaben", I), Lv.MID, "Parabeni" to "Propil- e butilparabene sono ammessi con limiti; altri parabeni sono vietati nell'UE dal 2014."),
    Triple(Regex("triclosan", I), Lv.MID, "Triclosan" to "Antibatterico ammesso nell'UE solo con limiti stretti."),
    Triple(Regex("butylated\\s+hydroxyanisole|\\bbha\\b", I), Lv.MID, "BHA" to "Classificato \"possibile cancerogeno\" (gruppo 2B) dalla IARC."),
    Triple(Regex("cyclotetrasiloxane|cyclopentasiloxane|\\bd4\\b|\\bd5\\b", I), Lv.MID, "Siliconi D4/D5" to "Limitati nell'UE nei prodotti a risciacquo perché si accumulano nell'ambiente."),
)

fun analizza(p: Prodotto): Analisi {
    val pr = Store.d.pref
    val adds = p.tags("additives_tags").distinct().mapNotNull { Additivi.info(it) }
    val ingTxt = p.ingredienti
    val ingTags = p.tags("ingredients_tags").joinToString(" ")
    val ana = p.tags("ingredients_analysis_tags")
    val nl = p.livelli
    val al = ArrayList<Allarme>()
    val insetti = INSECT_TAG.containsMatchIn(ingTags) || INSECT_TXT.containsMatchIn(ingTxt)
    if (pr.insetti) {
        if (insetti) al.add(Allarme(Lv.BAD, "🦗", "Contiene insetti o farina di insetti", "Trovati negli ingredienti. Chi è allergico a crostacei o acari può avere reazioni."))
        adds.filter { it.daInsetto }.takeIf { it.isNotEmpty() }?.let { l -> al.add(Allarme(Lv.MID, "🐞", "Additivo ricavato da insetti", l.joinToString { "${it.codice} ${it.nome ?: ""}" })) }
    }
    val allTxt = listOf(ingTxt, p.j.optString("product_name_it"), p.j.optString("product_name"), p.j.optString("generic_name_it")).joinToString(" ")
    val allTags = ingTags + " " + p.tags("categories_tags").joinToString(" ") + " " + p.tags("labels_tags").joinToString(" ")
    if (pr.sintetica) {
        if (LAB_TXT.containsMatchIn(allTxt) || LAB_TAG.containsMatchIn(allTags)) al.add(Allarme(Lv.BAD, "🧫", "Contiene carne coltivata (sintetica)", "Prodotta da cellule animali coltivate. In Italia è vietata dalla legge 172/2023."))
        if (PF_TXT.containsMatchIn(allTxt)) al.add(Allarme(Lv.MID, "🧬", "Proteine da fermentazione di precisione", "Proteine animali (es. del latte) prodotte da microrganismi, senza animali."))
    }
    for (k in pr.allergeni) {
        val n = ALLERGENI[k]?.lowercase() ?: continue
        if (k in p.tags("allergens_tags")) al.add(Allarme(Lv.BAD, "⚠️", "Contiene $n", "È nella lista delle tue allergie."))
        else if (k in p.tags("traces_tags")) al.add(Allarme(Lv.MID, "⚠️", "Può contenere tracce di $n", "È nella lista delle tue allergie."))
    }
    val alti = adds.filter { it.livello == "alto" }; val mod = adds.filter { it.livello == "moderato" }
    if (pr.rischio && alti.isNotEmpty()) al.add(Allarme(Lv.BAD, "⛔", "Additivi ad alto rischio", alti.joinToString { "${it.codice} ${it.nome}" }))
    if (pr.rischio && mod.isNotEmpty()) al.add(Allarme(Lv.MID, "🟠", "Additivi a rischio moderato", mod.joinToString { "${it.codice} ${it.nome}" }))
    val cons = adds.filter { it.conservante }
    if (pr.conservanti && cons.isNotEmpty()) al.add(Allarme(if (cons.any { it.livello == "alto" }) Lv.BAD else Lv.MID, "🧪",
        if (cons.size == 1) "Contiene un conservante" else "Contiene ${cons.size} conservanti", cons.joinToString { it.codice + (it.nome?.let { n -> " $n" } ?: "") }))
    val palma = "en:palm-oil" in ana || Regex("olio di palm|grasso di palm|palmist|palm oil|palm fat", I).containsMatchIn(ingTxt)
    if (pr.palma && palma) al.add(Allarme(Lv.MID, "🌴", "Contiene olio di palma"))
    else if (pr.palma && "en:may-contain-palm-oil" in ana) al.add(Allarme(Lv.MID, "🌴", "Potrebbe contenere olio di palma", "Alcuni ingredienti non sono specificati."))
    if (pr.ultra && p.nova == 4) al.add(Allarme(Lv.MID, "🏭", "Cibo ultra-processato (NOVA 4)"))
    if (pr.zucchero && nl.optString("sugars") == "high") al.add(Allarme(Lv.MID, "🍬", "Molto zucchero"))
    if (pr.sale && nl.optString("salt") == "high") al.add(Allarme(Lv.MID, "🧂", "Molto sale"))
    if (p.src == "beauty") {
        val t = ingTxt + " " + ingTags.replace('-', ' ')
        if (pr.insetti && Regex("ci\\s*75470|\\bcarmine\\b", I).containsMatchIn(t)) al.add(Allarme(Lv.MID, "🐞", "Colorante ricavato da insetti", "CI 75470 (carminio), dalla cocciniglia."))
        if (pr.rischio) for ((re, lv, ns) in INCI) if (re.containsMatchIn(t)) al.add(Allarme(lv, if (lv == Lv.BAD) "⛔" else "🟠", ns.first, ns.second))
    }
    val g = p.nutri
    var nutri: Int? = g?.let { mapOf('a' to 100, 'b' to 75, 'c' to 50, 'd' to 25, 'e' to 0)[it[0]] }
    if (nutri == null && nl.length() > 0) {
        var n = 80; nl.keys().forEach { k -> when (nl.optString(k)) { "high" -> n -= 20; "moderate" -> n -= 7 } }; nutri = maxOf(0, n)
    }
    val addScore = maxOf(0, 100 - 40 * alti.size - 15 * mod.size)
    val bio = p.tags("labels_tags").any { Regex("organic|bio").containsMatchIn(it) }
    var score = if (nutri == null) Math.round(addScore * 0.75 + (if (bio) 25 else 0)).toInt() else Math.round(nutri * 0.6 + addScore * 0.3 + (if (bio) 10 else 0)).toInt()
    if (p.nova == 4) score -= 10
    if (alti.isNotEmpty()) score = minOf(score, 49)
    score = score.coerceIn(0, 100)
    return Analisi(adds, al, score, nutri == null, bio, p.src == "food" || p.src == "pet")
}

fun coloreScore(s: Int): Long = when { s >= 75 -> 0xFF1F9D55; s >= 50 -> 0xFF7CB342; s >= 25 -> 0xFFE8A317; else -> 0xFFD64541 }
fun etichettaScore(s: Int) = when { s >= 75 -> "Eccellente"; s >= 50 -> "Buono"; s >= 25 -> "Mediocre"; else -> "Scarso" }
val COLORE_GRADO = mapOf('a' to 0xFF038141, 'b' to 0xFF85BB2F, 'c' to 0xFFE6A800, 'd' to 0xFFEE8100, 'e' to 0xFFE63E11)

/* ---------- banche dati pubbliche ---------- */
object Banca {
    private const val OFF = "https://world.openfoodfacts.org"
    private val SOURCES = listOf("food" to OFF, "pet" to "https://world.openpetfoodfacts.org", "beauty" to "https://world.openbeautyfacts.org", "products" to "https://world.openproductsfacts.org")
    const val FIELDS = "product_quantity_unit,code,product_name,product_name_it,generic_name_it,brands,image_front_url,image_front_small_url,image_url,quantity,nutriscore_grade,nutrition_grades,nova_group,additives_tags,allergens_tags,traces_tags,ingredients_text_it,ingredients_text,ingredients_tags,ingredients_analysis_tags,ecoscore_grade,environmental_score_grade,labels_tags,nutrient_levels,nutriments,categories_tags,categories_hierarchy,stores,origins,origins_tags,manufacturing_places,emb_codes,countries_tags,origin_it,origin"

    fun get(url: String, timeout: Int = 10000): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = timeout; c.readTimeout = timeout
        c.setRequestProperty("User-Agent", "EtichettaChiara/2.0 (Android; massimoganz-commits)")
        return try { c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
    }

    sealed class Esito { class Ok(val p: Prodotto, val offline: Boolean = false) : Esito(); object NonTrovato : Esito(); object Offline : Esito() }

    suspend fun cerca(codice: String): Esito = withContext(Dispatchers.IO) {
        val code = codice.filter { it.isDigit() }
        if (Regex("^97[89]\\d{10}$").matches(code)) libro(code)?.let { return@withContext Esito.Ok(it) }
        var rete = false
        fun prova(src: String, host: String): Prodotto? = try {
            val j = JSONObject(get("$host/api/v2/product/$code.json?fields=$FIELDS&lc=it")); rete = true
            if (j.optInt("status") == 1 && j.has("product")) Prodotto(j.getJSONObject("product").put("code", code).put("_src", src)) else null
        } catch (_: Exception) { null }
        var p = prova(SOURCES[0].first, SOURCES[0].second)
        if (p == null) p = coroutineScope { SOURCES.drop(1).map { (k, h) -> async { prova(k, h) } }.awaitAll() }.firstOrNull { it != null }
        if (p != null) return@withContext Esito.Ok(p)
        Store.d.nomi[code]?.let { return@withContext Esito.Ok(Prodotto(JSONObject().put("code", code).put("product_name", it).put("_src", "custom"))) }
        if (!rete) {
            Store.d.storico.find { it.code == code }?.let { return@withContext Esito.Ok(Prodotto(JSONObject(it.p).put("code", code)), true) }
            return@withContext Esito.Offline
        }
        Esito.NonTrovato
    }

    private fun libro(code: String): Prodotto? = try {
        val b = JSONObject(get("https://openlibrary.org/api/books?bibkeys=ISBN:$code&format=json&jscmd=data")).optJSONObject("ISBN:$code")
        b?.let {
            fun nomi(k: String, n: Int = 9) = it.optJSONArray(k)?.let { a -> (0 until minOf(n, a.length())).joinToString(", ") { i -> a.getJSONObject(i).optString("name") } } ?: ""
            Prodotto(JSONObject().put("code", code).put("_src", "book")
                .put("product_name", it.optString("title") + (it.optString("subtitle").takeIf { s -> s.isNotBlank() }?.let { s -> ": $s" } ?: ""))
                .put("brands", nomi("authors")).put("quantity", if (it.has("number_of_pages")) "${it.optInt("number_of_pages")} pagine" else "")
                .put("image_front_url", it.optJSONObject("cover")?.optString("medium") ?: "")
                .put("book", JSONObject().put("editore", nomi("publishers")).put("data", it.optString("publish_date")).put("temi", nomi("subjects", 8))))
        }
    } catch (_: Exception) { null }

    /* prodotti della stessa categoria con Nutri-Score migliore, venduti in Italia */
    suspend fun alternative(p: Prodotto): List<Prodotto> = withContext(Dispatchers.IO) {
        val cats = p.tags("categories_hierarchy").ifEmpty { p.tags("categories_tags") }
        val cat = cats.lastOrNull() ?: return@withContext emptyList()
        try {
            val url = "$OFF/api/v2/search?categories_tags=${URLEncoder.encode(cat, "UTF-8")}&countries_tags=en:italy&fields=$FIELDS&page_size=40&sort_by=unique_scans_n"
            val a = JSONObject(get(url, 15000)).optJSONArray("products") ?: JSONArray()
            val mio = analizza(p).score
            (0 until a.length()).map { Prodotto(a.getJSONObject(it).put("_src", "food")) }
                .filter { it.code != p.code && it.nome != "Prodotto senza nome" }
                .map { it to analizza(it).score }.filter { it.second > mio }.sortedByDescending { it.second }.take(8).map { it.first }
        } catch (_: Exception) { emptyList() }
    }

    data class PrezzoPub(val price: Double, val shop: String, val city: String, val date: String)

    /* prezzi segnalati da chi usa Open Prices */
    suspend fun prezzi(code: String): List<PrezzoPub> = withContext(Dispatchers.IO) {
        try {
            val a = JSONObject(get("https://prices.openfoodfacts.org/api/v1/prices?product_code=$code&currency=EUR&order_by=-date&size=50")).optJSONArray("items") ?: JSONArray()
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i); val l = o.optJSONObject("location")
                PrezzoPub(o.optDouble("price"), l?.optString("osm_name")?.takeIf { it.isNotBlank() && it != "null" } ?: "Negozio",
                    l?.optString("osm_address_city")?.takeIf { it != "null" } ?: "", o.optString("date"))
            }.filter { !it.price.isNaN() }
        } catch (_: Exception) { emptyList() }
    }

    /* ricerca per nome */
    suspend fun perNome(q: String): List<Prodotto> = withContext(Dispatchers.IO) {
        try {
            val url = "$OFF/cgi/search.pl?search_terms=${URLEncoder.encode(q, "UTF-8")}&search_simple=1&json=1&page_size=25&countries_tags_en=italy&fields=$FIELDS"
            val a = JSONObject(get(url, 15000)).optJSONArray("products") ?: JSONArray()
            (0 until a.length()).map { Prodotto(a.getJSONObject(it).put("_src", "food")) }.filter { it.code.isNotBlank() }
        } catch (_: Exception) { emptyList() }
    }
}

/* ---------- provenienza ---------- */
object Provenienza {
    /* prefisso GS1 del codice a barre: dice dove è registrata l'azienda, non per forza dove è prodotto */
    private val GS1 = listOf(
        0..139 to "Stati Uniti e Canada", 300..379 to "Francia", 380..380 to "Bulgaria", 383..383 to "Slovenia", 385..385 to "Croazia",
        400..440 to "Germania", 450..459 to "Giappone", 460..469 to "Russia", 471..471 to "Taiwan", 489..489 to "Hong Kong", 490..499 to "Giappone",
        500..509 to "Regno Unito", 520..521 to "Grecia", 528..528 to "Libano", 529..529 to "Cipro", 539..539 to "Irlanda", 540..549 to "Belgio e Lussemburgo",
        560..560 to "Portogallo", 569..569 to "Islanda", 570..579 to "Danimarca", 590..590 to "Polonia", 594..594 to "Romania", 599..599 to "Ungheria",
        600..601 to "Sudafrica", 611..611 to "Marocco", 619..619 to "Tunisia", 622..622 to "Egitto", 640..649 to "Finlandia", 690..699 to "Cina",
        700..709 to "Norvegia", 729..729 to "Israele", 730..739 to "Svezia", 750..750 to "Messico", 754..755 to "Canada", 760..769 to "Svizzera",
        770..771 to "Colombia", 773..773 to "Uruguay", 775..775 to "Perù", 778..779 to "Argentina", 780..780 to "Cile", 789..790 to "Brasile",
        800..839 to "Italia", 840..849 to "Spagna", 850..850 to "Cuba", 858..858 to "Slovacchia", 859..859 to "Repubblica Ceca", 860..860 to "Serbia",
        865..865 to "Mongolia", 867..867 to "Corea del Nord", 868..869 to "Turchia", 870..879 to "Paesi Bassi", 880..880 to "Corea del Sud",
        885..885 to "Thailandia", 888..888 to "Singapore", 890..890 to "India", 893..893 to "Vietnam", 899..899 to "Indonesia", 900..919 to "Austria",
        930..939 to "Australia", 940..949 to "Nuova Zelanda", 955..955 to "Malesia",
    )

    fun daCodice(code: String): String? {
        if (code.length != 13 || code.startsWith("978") || code.startsWith("979") || code.startsWith("2")) return null
        val n = code.take(3).toIntOrNull() ?: return null
        return GS1.firstOrNull { n in it.first }?.second
    }

    private val PAESI = mapOf("italy" to "Italia", "france" to "Francia", "germany" to "Germania", "spain" to "Spagna", "belgium" to "Belgio",
        "netherlands" to "Paesi Bassi", "switzerland" to "Svizzera", "austria" to "Austria", "united-kingdom" to "Regno Unito", "united-states" to "Stati Uniti",
        "china" to "Cina", "poland" to "Polonia", "portugal" to "Portogallo", "greece" to "Grecia", "turkey" to "Turchia", "romania" to "Romania",
        "european-union" to "Unione Europea", "india" to "India", "brazil" to "Brasile", "argentina" to "Argentina", "morocco" to "Marocco",
        "tunisia" to "Tunisia", "egypt" to "Egitto", "vietnam" to "Vietnam", "thailand" to "Thailandia", "ireland" to "Irlanda", "denmark" to "Danimarca")

    fun paese(tag: String) = tag.substringAfter(":").let { PAESI[it] ?: it.replace('-', ' ').replaceFirstChar { c -> c.uppercase() } }

    /* stabilimento dal bollo CE (es. "IT 1234 L CE"): sigla del paese */
    fun bollo(e: String): String? {
        val m = Regex("^(IT|FR|DE|ES|PL|NL|BE|AT|PT|GR|IE|DK|RO|HU|CZ|UK|CH)\\b", RegexOption.IGNORE_CASE).find(e.trim()) ?: return null
        return mapOf("IT" to "Italia", "FR" to "Francia", "DE" to "Germania", "ES" to "Spagna", "PL" to "Polonia", "NL" to "Paesi Bassi", "BE" to "Belgio",
            "AT" to "Austria", "PT" to "Portogallo", "GR" to "Grecia", "IE" to "Irlanda", "DK" to "Danimarca", "RO" to "Romania", "HU" to "Ungheria",
            "CZ" to "Repubblica Ceca", "UK" to "Regno Unito", "CH" to "Svizzera")[m.value.uppercase()]
    }
}
