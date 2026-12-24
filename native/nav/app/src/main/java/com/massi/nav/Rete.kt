package com.massi.nav

import android.util.Log
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Luogo(val nome: String, val dett: String, val lat: Double, val lon: Double, val e: String = "📍", val tel: String? = null, val orari: String? = null, val civico: String? = null)

/* 20/12: niente espressioni regolari (lente su Overpass): solo etichette esatte unite.
   Le stesse etichette [k=v] servono anche alla riserva su Nominatim. */
/* solo/escludi (20/12): parola cercata nel nome o nei dettagli, per separare Carabinieri e Polizia (in OSM sono entrambi amenity=police) */
data class Categoria(val e: String, val t: String, val filtri: List<String>, val parola: String, val solo: String? = null, val escludi: String? = null)

val CATEGORIE = listOf(
    Categoria("💊", "Farmacie", listOf("nwr[amenity=pharmacy]"), "farmacia"),
    Categoria("🛒", "Alimentari", listOf("nwr[shop=supermarket]", "nwr[shop=convenience]", "nwr[shop=grocery]"), "supermercato"),
    Categoria("☕", "Bar", listOf("nwr[amenity=cafe]", "nwr[amenity=bar]"), "bar"),
    Categoria("🍕", "Mangiare", listOf("nwr[amenity=restaurant]", "nwr[amenity=fast_food]", "nwr[amenity=pizzeria]"), "ristorante"),
    Categoria("🏧", "Bancomat", listOf("nwr[amenity=atm]", "nwr[amenity=bank]"), "bancomat"),
    Categoria("🚌", "Fermate bus", listOf("node[highway=bus_stop]"), "fermata autobus"),
    Categoria("🚉", "Stazioni", listOf("nwr[railway=station]", "nwr[railway=halt]"), "stazione"),
    Categoria("🚻", "Bagni", listOf("nwr[amenity=toilets]"), "bagni pubblici"),
    Categoria("🚬", "Tabacchi", listOf("nwr[shop=tobacco]"), "tabacchi"),
    Categoria("📮", "Poste", listOf("nwr[amenity=post_office]"), "ufficio postale"),
    Categoria("⛽", "Benzina", listOf("nwr[amenity=fuel]"), "distributore benzina"),
    Categoria("🅿️", "Parcheggi", listOf("nwr[amenity=parking]"), "parcheggio"),
    Categoria("🏥", "Ospedali", listOf("nwr[amenity=hospital]", "nwr[amenity=clinic]"), "ospedale"),
    Categoria("🚰", "Fontanelle", listOf("node[amenity=drinking_water]"), "fontanella"),
    Categoria("🔌", "Ricarica auto", listOf("nwr[amenity=charging_station]"), "colonnina ricarica"),
    Categoria("🏛️", "Comune", listOf("nwr[amenity=townhall]"), "municipio"),
    Categoria("🚓", "Polizia", listOf("nwr[amenity=police]"), "polizia", escludi = "carabinier"),
    Categoria("🚔", "Carabinieri", listOf("nwr[amenity=police]"), "carabinieri", solo = "carabinier"),
    Categoria("🚒", "Vigili del fuoco", listOf("nwr[amenity=fire_station]"), "vigili del fuoco"),
    Categoria("🔧", "Officine", listOf("nwr[shop=car_repair]"), "officina meccanica"),
    Categoria("🛞", "Gommisti", listOf("nwr[shop=tyres]"), "gommista"),
    Categoria("♻️", "Ecocentri", listOf("nwr[amenity=recycling]"), "isola ecologica"),
    Categoria("📸", "Autovelox", listOf("node[highway=speed_camera]"), "autovelox"),
    Categoria("🏰", "Da vedere", listOf("nwr[tourism=attraction]", "nwr[tourism=museum]", "nwr[historic=castle]"), "museo"),
    Categoria("🛏️", "Hotel", listOf("nwr[tourism=hotel]", "nwr[tourism=guest_house]"), "hotel"),
    Categoria("🐾", "Veterinari", listOf("nwr[amenity=veterinary]"), "veterinario"),
    Categoria("💇", "Parrucchieri", listOf("nwr[shop=hairdresser]"), "parrucchiere"),
)

/* tiene solo i posti giusti per solo/escludi */
fun Categoria.filtra(l: List<Luogo>): List<Luogo> = if (solo == null && escludi == null) l else l.filter {
    val t = (it.nome + " " + it.dett).lowercase()
    (solo == null || solo in t) && (escludi == null || escludi !in t)
}

data class Passo(val testo: String, val freccia: String, val lat: Double, val lon: Double, val dist: Double, val voce: String, val tappa: Int = -1)
data class Percorso(val pts: List<GeoPoint>, val passi: List<Passo>, val dist: Double, val durata: Double, val modo: String)

object Rete {
    private const val UA = "MassiNav/1.0 (Android; massimoganz-commits.github.io)"
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    fun get(url: String, timeout: Int = 15000): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.setRequestProperty("User-Agent", UA); c.instanceFollowRedirects = true
        c.connectTimeout = 10000; c.readTimeout = timeout
        return try { c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
    }

    fun post(url: String, body: String, timeout: Int = 25000): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true
        c.setRequestProperty("User-Agent", UA); c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        c.connectTimeout = 10000; c.readTimeout = timeout
        c.outputStream.use { it.write(body.toByteArray()) }
        return try { c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
    }

    fun emoji(cl: String?, t: String?) = when {
        t == "pharmacy" -> "💊"; t in setOf("supermarket", "convenience") -> "🛒"; t in setOf("cafe", "bar") -> "☕"
        t in setOf("restaurant", "fast_food") -> "🍕"; t == "fuel" -> "⛽"; t in setOf("station", "halt") -> "🚉"
        t in setOf("hospital", "clinic", "doctors") -> "🏥"; t == "school" -> "🏫"; t == "place_of_worship" -> "⛪"; t == "parking" -> "🅿️"
        t == "charging_station" -> "🔌"; t == "townhall" -> "🏛️"; t == "police" -> "🚓"; t == "fire_station" -> "🚒"; t == "car_repair" -> "🔧"; t == "tyres" -> "🛞"; t == "hairdresser" -> "💇"
        cl == "place" -> "🏘️"; cl == "highway" -> "🛣️"; cl == "building" -> "🏠"; else -> "📍"
    }

    /* OpenTopoMap risponde? Se no la mappa "Sentieri e rilievi" usa Esri Topo (vedi strato() in Mappa.kt) */
    suspend fun provaTopo() = withContext(Dispatchers.IO) {
        topoOk = try {
            val c = URL("https://a.tile.opentopomap.org/12/2151/1471.png").openConnection() as HttpURLConnection
            c.setRequestProperty("User-Agent", UA); c.connectTimeout = 6000; c.readTimeout = 8000
            val ok = c.responseCode == 200 && c.contentType?.startsWith("image") == true; c.disconnect(); ok
        } catch (e: Exception) { false }
        Log.w("Nav", "opentopo risponde: $topoOk")
    }

    /* indirizzo di un punto */
    suspend fun via(lat: Double, lon: Double): String? = withContext(Dispatchers.IO) {
        try {
            val a = JsonParser.parseString(get("https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=18&accept-language=it&lat=$lat&lon=$lon")).asJsonObject.getAsJsonObject("address") ?: return@withContext null
            fun s(k: String) = a.get(k)?.asString
            val strada = listOfNotNull(s("road") ?: s("pedestrian") ?: s("footway") ?: s("path"), s("house_number")).joinToString(" ")
            val paese = s("village") ?: s("town") ?: s("city") ?: s("hamlet") ?: s("suburb")
            listOfNotNull(strada.ifBlank { null }, paese).joinToString(", ").ifBlank { null }
        } catch (e: Exception) { Log.w("Nav", "reverse: $e"); null }
    }

    /* posti di una categoria intorno a me.
       20/12 sera (2ª volta): sul telefono vero Bar e Alimentari ci mettevano ~20 s. Misurati dal PC: overpass-api.de, lz4, z e
       mail.ru davano 502/504 o nessuna risposta in 25 s, private.coffee una pagina HTML, solo kumi rispondeva (4 s);
       Photon (reverse con osm_tag) 1-3 s, Nominatim per etichetta 0,5 s. Quindi partono TUTTI insieme, con tempi brevi:
       i primi posti che arrivano si vedono subito (parziale), gli altri si aggiungono man mano, al massimo ~9 s.
       Risultati in cache per zona (~1 km) per 12 ore: la seconda volta è istantaneo. */
    private val SERVER_OVERPASS = listOf(
        "https://overpass.kumi.systems/api/interpreter", "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
        "https://overpass-api.de/api/interpreter", "https://lz4.overpass-api.de/api/interpreter", "https://overpass.private.coffee/api/interpreter")

    private fun interroga(u: String, q: String): JsonObject? = try {
        val c = URL(u).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.setRequestProperty("User-Agent", UA)
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded"); c.connectTimeout = 4000; c.readTimeout = 9000
        c.outputStream.use { it.write(("data=" + enc(q)).toByteArray()) }
        try {
            if (c.responseCode != 200) { Log.w("Nav", "overpass $u: " + c.responseCode); null }
            else {
                val j = JsonParser.parseString(c.inputStream.bufferedReader().use { it.readText() }).asJsonObject
                // "remark" con 0 elementi = il server si è arreso (timeout, memoria): non vale come risposta
                val vuoto = (j.getAsJsonArray("elements")?.size() ?: 0) == 0
                if (!j.has("elements") || (vuoto && j.has("remark"))) { Log.w("Nav", "overpass $u: ${j.get("remark")}"); null } else j
            }
        } finally { c.disconnect() }
    } catch (e: Exception) { Log.w("Nav", "overpass $u: $e"); null }

    /* gara fra i server Overpass: vince il primo con una risposta JSON valida */
    private suspend fun overpass(q: String): JsonObject? = coroutineScope {
        val ris = Channel<JsonObject?>(SERVER_OVERPASS.size)
        val lavori = SERVER_OVERPASS.map { u -> launch(Dispatchers.IO) { ris.trySend(interroga(u, q)) } }
        var r: JsonObject? = null
        withTimeoutOrNull(9500) { repeat(SERVER_OVERPASS.size) { val x = ris.receive(); if (x != null) { r = x; return@withTimeoutOrNull } } }
        lavori.forEach { it.cancel() }
        r
    }

    private fun daOverpass(c: Categoria, j: JsonObject): List<Luogo> = j.getAsJsonArray("elements").mapNotNull { e ->
        val o = e.asJsonObject
        val la = o.get("lat")?.asDouble ?: o.getAsJsonObject("center")?.get("lat")?.asDouble ?: return@mapNotNull null
        val lo = o.get("lon")?.asDouble ?: o.getAsJsonObject("center")?.get("lon")?.asDouble ?: return@mapNotNull null
        val tg = o.getAsJsonObject("tags") ?: JsonObject()
        fun s(k: String) = tg.get(k)?.asString
        val dett = listOfNotNull(listOfNotNull(s("addr:street"), s("addr:housenumber")).joinToString(" ").ifBlank { null }, s("brand") ?: s("operator")).joinToString(" · ")
        Luogo(s("name") ?: nomeBase(c), dett, la, lo, c.e, s("phone") ?: s("contact:phone"), s("opening_hours"))
    }

    /* nome se il posto non ne ha: "Farmacie" → "Farmacia" come prima; per le nuove un nome giusto (un posto di polizia senza nome non finisce fra i Carabinieri) */
    private fun nomeBase(c: Categoria) = when (c.t) {
        "Ricarica auto" -> "Colonnina di ricarica"; "Comune" -> "Municipio"; "Polizia" -> "Polizia"
        "Carabinieri" -> "Polizia"; "Vigili del fuoco" -> "Vigili del fuoco"; "Officine" -> "Officina"; "Gommisti" -> "Gommista"; "Parrucchieri" -> "Parrucchiere"; "Ecocentri" -> "Isola ecologica"; "Autovelox" -> "Autovelox"; "Da vedere" -> "Da vedere"; "Hotel" -> "Hotel"; "Veterinari" -> "Veterinario"; else -> c.t.dropLast(1)
    }

    /* etichette [k=v] della categoria */
    private fun etichette(c: Categoria) = c.filtri.mapNotNull { Regex("""\[(\w+)=(\w+)]""").find(it)?.let { m -> m.groupValues[1] to m.groupValues[2] } }

    /* Photon (komoot): i posti con quelle etichette più vicini a me, in una sola richiesta */
    private fun photon(c: Categoria, lat: Double, lon: Double, km: Int): List<Luogo>? = try {
        val tag = etichette(c).joinToString("") { "&osm_tag=${it.first}:${it.second}" }
        val j = JsonParser.parseString(get("https://photon.komoot.io/reverse?lat=$lat&lon=$lon&radius=$km&limit=50$tag", 8000)).asJsonObject
        j.getAsJsonArray("features").mapNotNull { f ->
            val o = f.asJsonObject; val p = o.getAsJsonObject("properties") ?: return@mapNotNull null
            val co = o.getAsJsonObject("geometry")?.getAsJsonArray("coordinates") ?: return@mapNotNull null
            fun s(k: String) = p.get(k)?.asString
            val dett = listOfNotNull(listOfNotNull(s("street"), s("housenumber")).joinToString(" ").ifBlank { null }, s("city")).joinToString(", ")
            Luogo(s("name") ?: nomeBase(c), dett, co[1].asDouble, co[0].asDouble, c.e)
        }
    } catch (e: Exception) { Log.w("Nav", "photon ${c.t}: $e"); null }

    /* Nominatim cerca per etichetta ("[amenity=bar]") dentro un riquadro di ~3 km; al massimo 1 richiesta al secondo */
    private suspend fun nominatim(c: Categoria, lat: Double, lon: Double, d: Double = 0.03, dai: suspend (List<Luogo>) -> Unit): Boolean {
        var ok = false
        for ((i, t) in etichette(c).take(3).withIndex()) {
            if (i > 0) kotlinx.coroutines.delay(1100)
            try {
                val txt = get("https://nominatim.openstreetmap.org/search?format=jsonv2&limit=40&accept-language=it&viewbox=${lon - d * 1.4},${lat + d},${lon + d * 1.4},${lat - d}&bounded=1&q=${enc("[${t.first}=${t.second}]")}", 6000)
                ok = true
                dai(JsonParser.parseString(txt).asJsonArray.map { e ->
                    val o = e.asJsonObject
                    Luogo(o.get("name")?.asString?.ifBlank { null } ?: nomeBase(c), o.get("display_name").asString.split(",").drop(1).take(2).joinToString(",").trim(), o.get("lat").asDouble, o.get("lon").asDouble, c.e)
                })
            } catch (e: Exception) { Log.w("Nav", "nominatim ${t.first}=${t.second}: $e") }
        }
        return ok
    }

    /* unisce senza doppioni: stesso nome entro 40 m, o qualsiasi posto entro 8 m; Overpass (telefono, orari) sostituisce gli altri */
    fun unisci(base: List<Luogo>, nuovi: List<Luogo>): List<Luogo> {
        val out = base.toMutableList()
        for (l in nuovi) {
            val i = out.indexOfFirst { val m = metri(it.lat, it.lon, l.lat, l.lon); m < 8 || (m < 40 && it.nome.equals(l.nome, true)) }
            if (i < 0) out.add(l) else if ((l.tel != null || l.orari != null) && out[i].tel == null && out[i].orari == null) out[i] = l
        }
        return out
    }

    // ---- cache per zona ----
    private class InCache(val t: Long = 0L, val posti: List<Luogo> = emptyList())
    private val cache = mutableMapOf<String, InCache>()
    private var cacheLetta = false
    private fun fileCache() = Ui.ctx?.let { java.io.File(it.cacheDir, "posti.json") }
    private fun chiave(c: Categoria, lat: Double, lon: Double) = "${c.t}|${Math.round(lat * 100)}|${Math.round(lon * 100)}"
    private fun leggiCache() {
        if (cacheLetta) return; cacheLetta = true
        try {
            val f = fileCache() ?: return
            if (f.exists()) {
                val tipo = object : com.google.gson.reflect.TypeToken<Map<String, InCache>>() {}.type
                cache.putAll(com.google.gson.Gson().fromJson<Map<String, InCache>>(f.readText(), tipo) ?: emptyMap())
            }
        } catch (e: Exception) { Log.w("Nav", "cache posti: $e") }
    }
    private fun scriviCache(k: String, l: List<Luogo>) {
        cache[k] = InCache(System.currentTimeMillis(), l)
        val vecchie = cache.entries.sortedByDescending { it.value.t }.drop(40).map { it.key }
        vecchie.forEach { cache.remove(it) }
        try { fileCache()?.writeText(com.google.gson.Gson().toJson(cache)) } catch (e: Exception) { Log.w("Nav", "cache posti: $e") }
    }

    /* parziale(): chiamata sul thread principale ogni volta che la lista cresce, la prima volta appena arriva un posto.
       Ritorna la lista finale (vuota = nessun posto), null = nessun servizio ha risposto. */
    suspend fun vicino(c: Categoria, lat: Double, lon: Double, parziale: (List<Luogo>) -> Unit = {}): List<Luogo>? = withContext(Dispatchers.IO) {
        val t0 = System.currentTimeMillis()
        val k = chiave(c, lat, lon)
        synchronized(cache) { leggiCache(); cache[k] }?.takeIf { System.currentTimeMillis() - it.t < 12 * 3600_000L && it.posti.isNotEmpty() }?.let {
            Log.w("Nav", "posti ${c.t}: ${it.posti.size} dalla cache")
            return@withContext it.posti.sortedBy { l -> metri(lat, lon, l.lat, l.lon) }
        }
        val mutex = kotlinx.coroutines.sync.Mutex()
        var tutti = emptyList<Luogo>(); var risposto = false
        suspend fun dai(fonte: String, l: List<Luogo>?) {
            if (l == null) return
            val l = c.filtra(l)
            mutex.lock()
            try {
                risposto = true
                val prima = tutti.size
                tutti = unisci(tutti, l).sortedBy { metri(lat, lon, it.lat, it.lon) }.take(80)
                Log.w("Nav", "posti ${c.t}: +${l.size} da $fonte dopo ${System.currentTimeMillis() - t0} ms, in tutto ${tutti.size}")
                if (tutti.size > prima) { val x = tutti; withContext(Dispatchers.Main) { parziale(x) } }
            } finally { mutex.unlock() }
        }
        fun q(r: Int) = "[out:json][timeout:8];(" + c.filtri.joinToString("") { "$it(around:$r,$lat,$lon);" } + ");out center tags 80;"
        val gara = launch {
            launch { dai("photon", photon(c, lat, lon, 3)) }
            launch { if (nominatim(c, lat, lon) { dai("nominatim", it) }) risposto = true }
            launch { overpass(q(3000))?.let { dai("overpass", daOverpass(c, it)) } }
        }
        // al massimo 10 s; e una volta arrivati i primi posti aspetto gli altri solo 4 s (Overpass spesso non risponde)
        var primi = 0L
        withTimeoutOrNull(10000) {
            while (gara.isActive) {
                if (primi == 0L && tutti.isNotEmpty()) primi = System.currentTimeMillis()
                if (primi > 0 && System.currentTimeMillis() - primi > 4000) break
                kotlinx.coroutines.delay(100)
            }
        }
        gara.cancel()
        // niente a 3 km: allargo come prima (Overpass 8 km, Nominatim riquadro 0,15°) e in più Photon 10 km, tutti insieme
        if (tutti.isEmpty()) withTimeoutOrNull(10000) {
            coroutineScope {
                launch { dai("photon 10 km", photon(c, lat, lon, 10)) }
                launch { if (nominatim(c, lat, lon, 0.15) { dai("nominatim largo", it) }) risposto = true }
                launch { overpass(q(8000))?.let { dai("overpass 8 km", daOverpass(c, it)) } }
            }
        }
        Log.w("Nav", "posti ${c.t}: ${tutti.size} posti in ${System.currentTimeMillis() - t0} ms")
        if (tutti.isNotEmpty()) synchronized(cache) { scriviCache(k, tutti) }
        if (risposto) tutti else null
    }

    /* percorso con le indicazioni passo passo (OSRM di openstreetmap.de: a piedi, bici, auto) */
    suspend fun percorso(da: GeoPoint, a: GeoPoint, modo: String, tappe: List<Luogo> = emptyList()): Percorso? = percorsi(da, a, modo, tappe)?.firstOrNull()

    /* 24/12: anche strade alternative (senza tappe) e tappe intermedie */
    suspend fun percorsi(da: GeoPoint, a: GeoPoint, modo: String, tappe: List<Luogo> = emptyList(), alternative: Boolean = false): List<Percorso>? = withContext(Dispatchers.IO) {
        val prof = when (modo) { "bici" -> "routed-bike"; "auto" -> "routed-car"; else -> "routed-foot" }
        val punti = (listOf(da.longitude to da.latitude) + tappe.map { it.lon to it.lat } + (a.longitude to a.latitude)).joinToString(";") { "${it.first},${it.second}" }
        val base = "https://routing.openstreetmap.de/$prof/route/v1/driving/$punti?overview=full&geometries=geojson&steps=true" + if (alternative && tappe.isEmpty()) "&alternatives=3" else ""
        fun chiedi(url: String): List<Percorso> {
            val r = JsonParser.parseString(get(url, 20000)).asJsonObject
            return r.getAsJsonArray("routes").map { leggiStrada(it.asJsonObject, modo, tappe) }
        }
        if (modo == "auto" && Store.d.noAutostrada) try { return@withContext chiedi("$base&exclude=motorway").also { Log.w("Nav", "percorso senza autostrada: ok") } }
            catch (e: Exception) { Log.w("Nav", "percorso senza autostrada: $e"); withContext(Dispatchers.Main) { Ui.toast("Adesso non riesco a evitare l'autostrada: ti do la strada normale") } }
        try { chiedi(base).ifEmpty { null }.also { Log.w("Nav", "percorsi: ${it?.size} strade, ${tappe.size} tappe") } } catch (e: Exception) { Log.w("Nav", "percorso: $e"); null }
    }

    private fun leggiStrada(ro: JsonObject, modo: String, tappe: List<Luogo>): Percorso {
        val pts = ro.getAsJsonObject("geometry").getAsJsonArray("coordinates").map { val c = it.asJsonArray; GeoPoint(c[1].asDouble, c[0].asDouble) }
        val passi = mutableListOf<Passo>()
        val legs = ro.getAsJsonArray("legs")
        for (n in 0 until legs.size()) for (st in legs[n].asJsonObject.getAsJsonArray("steps")) {
            val s = st.asJsonObject; val m = s.getAsJsonObject("maneuver")
            val loc = m.getAsJsonArray("location"); val tipo = m.get("type")?.asString ?: ""
            if (tipo == "arrive" && n < legs.size() - 1) {
                val t = "Tappa: ${tappe.getOrNull(n)?.nome ?: "${n + 1}"}"
                passi.add(Passo(t, "🚩", loc[1].asDouble, loc[0].asDouble, 0.0, "Sei alla tappa ${tappe.getOrNull(n)?.nome ?: "${n + 1}"}", n)); continue
            }
            val (t, f) = Indicazioni.testo(tipo, m.get("modifier")?.asString, s.get("name")?.asString ?: "", m.get("exit")?.asInt)
            passi.add(Passo(t, f, loc[1].asDouble, loc[0].asDouble, s.get("distance")?.asDouble ?: 0.0, t))
        }
        var dur = ro.get("duration").asDouble
        val dist = ro.get("distance").asDouble
        if (modo == "piedi") dur = dist / 1.25   // 4,5 km/h
        return Percorso(pts, passi, dist, dur, modo)
    }

    suspend fun chiediOverpass(q: String): JsonObject? = overpass(q)
}

object Indicazioni {
    private fun dir(m: String?) = when (m) {
        "left" -> "a sinistra"; "right" -> "a destra"; "slight left" -> "leggermente a sinistra"; "slight right" -> "leggermente a destra"
        "sharp left" -> "tutto a sinistra"; "sharp right" -> "tutto a destra"; "uturn" -> "con un'inversione a U"; else -> "dritto"
    }
    fun freccia(m: String?) = when (m) {
        "left", "sharp left" -> "⬅️"; "right", "sharp right" -> "➡️"; "slight left" -> "↖️"; "slight right" -> "↗️"; "uturn" -> "↩️"; else -> "⬆️"
    }
    fun testo(tipo: String, mod: String?, nome: String, uscita: Int?): Pair<String, String> {
        val su = if (nome.isNotBlank()) " in $nome" else ""
        return when (tipo) {
            "depart" -> "Parti${if (nome.isNotBlank()) " su $nome" else ""}" to "🧭"
            "arrive" -> "Sei arrivato a destinazione" to "🏁"
            "roundabout", "rotary", "roundabout turn" -> "Alla rotonda prendi la ${uscita ?: 1}ª uscita$su" to "🔄"
            "exit roundabout", "exit rotary" -> "Esci dalla rotonda$su" to "🔄"
            "fork" -> "Al bivio tieni ${dir(mod)}$su" to freccia(mod)
            "merge" -> "Immettiti$su" to freccia(mod)
            "on ramp", "off ramp" -> "Prendi lo svincolo ${dir(mod)}$su" to freccia(mod)
            "continue", "new name" -> (if (mod == null || mod == "straight") "Prosegui dritto$su" else "Tieni ${dir(mod)}$su") to freccia(mod)
            else -> (if (mod == "straight") "Prosegui dritto$su" else "Gira ${dir(mod)}$su") to freccia(mod)
        }
    }
}
