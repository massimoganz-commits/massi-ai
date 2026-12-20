package com.massi.nav

import android.util.Log
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.osmdroid.util.GeoPoint
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Luogo(val nome: String, val dett: String, val lat: Double, val lon: Double, val e: String = "📍", val tel: String? = null, val orari: String? = null)

/* 20/12: niente espressioni regolari (lente su Overpass): solo etichette esatte unite.
   Le stesse etichette [k=v] servono anche alla riserva su Nominatim. */
data class Categoria(val e: String, val t: String, val filtri: List<String>, val parola: String)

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
)

data class Passo(val testo: String, val freccia: String, val lat: Double, val lon: Double, val dist: Double, val voce: String)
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

    private fun emoji(cl: String?, t: String?) = when {
        t == "pharmacy" -> "💊"; t in setOf("supermarket", "convenience") -> "🛒"; t in setOf("cafe", "bar") -> "☕"
        t in setOf("restaurant", "fast_food") -> "🍕"; t == "fuel" -> "⛽"; t in setOf("station", "halt") -> "🚉"
        t in setOf("hospital", "clinic", "doctors") -> "🏥"; t == "school" -> "🏫"; t == "place_of_worship" -> "⛪"; t == "parking" -> "🅿️"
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

    /* cerca indirizzi e posti per nome, prima vicino a me */
    suspend fun cerca(q: String, lat: Double, lon: Double): List<Luogo> = withContext(Dispatchers.IO) {
        val out = mutableListOf<Luogo>()
        fun leggi(txt: String) {
            for (e in JsonParser.parseString(txt).asJsonArray) {
                val o = e.asJsonObject
                val nome = o.get("name")?.asString?.ifBlank { null } ?: o.get("display_name").asString.substringBefore(",")
                val dett = o.get("display_name").asString.split(",").drop(1).take(3).joinToString(",").trim()
                val l = Luogo(nome, dett, o.get("lat").asDouble, o.get("lon").asDouble, emoji(o.get("category")?.asString, o.get("type")?.asString))
                if (out.none { metri(it.lat, it.lon, l.lat, l.lon) < 40 }) out.add(l)
            }
        }
        try {
            leggi(get("https://nominatim.openstreetmap.org/search?format=jsonv2&limit=10&accept-language=it&viewbox=${lon - 0.25},${lat + 0.2},${lon + 0.25},${lat - 0.2}&bounded=1&q=${enc(q)}"))
            if (out.size < 3) leggi(get("https://nominatim.openstreetmap.org/search?format=jsonv2&limit=10&accept-language=it&countrycodes=it&q=${enc(q)}"))
        } catch (e: Exception) { Log.w("Nav", "cerca: $e") }
        out.sortedBy { metri(lat, lon, it.lat, it.lon) }
    }

    /* posti di una categoria intorno a me: 4 server Overpass in gara (vince il primo con una risposta JSON valida),
       se non c'è niente a 3 km si allarga a 8 km; solo se Overpass non risponde si cerca per etichetta su Nominatim.
       20/12 sera: overpass-api.de dava 502, kumi e private.coffee una pagina HTML d'errore, mail.ru rispondeva in 7-11 s:
       col vecchio limite di 15-18 s Bar e Alimentari scadevano, Farmacie (1 sola etichetta) ce la faceva. */
    private fun interroga(u: String, q: String): JsonObject? = try {
        val c = URL(u).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.setRequestProperty("User-Agent", UA)
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded"); c.connectTimeout = 8000; c.readTimeout = 24000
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

    private val bg = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private suspend fun overpass(q: String): JsonObject? {
        val srv = listOf("https://maps.mail.ru/osm/tools/overpass/api/interpreter", "https://overpass-api.de/api/interpreter", "https://overpass.kumi.systems/api/interpreter", "https://overpass.private.coffee/api/interpreter")
        val ris = Channel<JsonObject?>(srv.size)
        val lavori = srv.map { u -> bg.launch { ris.trySend(interroga(u, q)) } }
        var r: JsonObject? = null
        withTimeoutOrNull(26000) { repeat(srv.size) { val x = ris.receive(); if (x != null) { r = x; return@withTimeoutOrNull } } }
        lavori.forEach { it.cancel() }
        return r
    }

    /* riserva: Nominatim cerca per etichetta ("[amenity=bar]") dentro un riquadro intorno a me */
    private fun etichette(c: Categoria) = c.filtri.mapNotNull { Regex("""\[(\w+)=(\w+)]""").find(it)?.let { m -> "[${m.groupValues[1]}=${m.groupValues[2]}]" } }
    private suspend fun perEtichetta(c: Categoria, lat: Double, lon: Double): List<Luogo>? {
        val out = mutableListOf<Luogo>(); var ok = false
        for (d in listOf(0.05, 0.15)) {
            for ((i, t) in etichette(c).take(3).withIndex()) {
                if (i > 0) kotlinx.coroutines.delay(1100)   // Nominatim: al massimo 1 richiesta al secondo
                try {
                    val txt = get("https://nominatim.openstreetmap.org/search?format=jsonv2&limit=40&accept-language=it&viewbox=${lon - d * 1.4},${lat + d},${lon + d * 1.4},${lat - d}&bounded=1&q=${enc(t)}", 12000)
                    ok = true
                    for (e in JsonParser.parseString(txt).asJsonArray) {
                        val o = e.asJsonObject
                        val l = Luogo(o.get("name")?.asString?.ifBlank { null } ?: c.t.dropLast(1), o.get("display_name").asString.split(",").drop(1).take(2).joinToString(",").trim(), o.get("lat").asDouble, o.get("lon").asDouble, c.e)
                        if (out.none { metri(it.lat, it.lon, l.lat, l.lon) < 25 }) out.add(l)
                    }
                } catch (e: Exception) { Log.w("Nav", "nominatim $t: $e") }
            }
            if (out.isNotEmpty()) break
        }
        Log.w("Nav", "overpass non risponde: riserva Nominatim per etichetta ${c.t}, ${out.size} posti")
        return if (ok) out.sortedBy { metri(lat, lon, it.lat, it.lon) } else null
    }

    suspend fun vicino(c: Categoria, lat: Double, lon: Double, raggio: Int = 3000): List<Luogo>? = withContext(Dispatchers.IO) {
        fun q(r: Int) = "[out:json][timeout:25];(" + c.filtri.joinToString("") { "$it(around:$r,$lat,$lon);" } + ");out center tags 80;"
        var j = overpass(q(raggio))
        if (j != null && (j.getAsJsonArray("elements")?.size() ?: 0) == 0) overpass(q(8000))?.let { j = it }
        val jj = j ?: return@withContext perEtichetta(c, lat, lon)
        Log.w("Nav", "overpass ${c.t}: ${jj.getAsJsonArray("elements").size()} posti")
        jj.getAsJsonArray("elements").mapNotNull { e ->
            val o = e.asJsonObject
            val la = o.get("lat")?.asDouble ?: o.getAsJsonObject("center")?.get("lat")?.asDouble ?: return@mapNotNull null
            val lo = o.get("lon")?.asDouble ?: o.getAsJsonObject("center")?.get("lon")?.asDouble ?: return@mapNotNull null
            val tg = o.getAsJsonObject("tags") ?: JsonObject()
            fun s(k: String) = tg.get(k)?.asString
            val dett = listOfNotNull(listOfNotNull(s("addr:street"), s("addr:housenumber")).joinToString(" ").ifBlank { null }, s("brand") ?: s("operator")).joinToString(" · ")
            Luogo(s("name") ?: c.t.dropLast(1), dett, la, lo, c.e, s("phone") ?: s("contact:phone"), s("opening_hours"))
        }.sortedBy { metri(lat, lon, it.lat, it.lon) }
    }

    /* percorso con le indicazioni passo passo (OSRM di openstreetmap.de: a piedi, bici, auto) */
    suspend fun percorso(da: GeoPoint, a: GeoPoint, modo: String): Percorso? = withContext(Dispatchers.IO) {
        val prof = when (modo) { "bici" -> "routed-bike"; "auto" -> "routed-car"; else -> "routed-foot" }
        val url = "https://routing.openstreetmap.de/$prof/route/v1/driving/${da.longitude},${da.latitude};${a.longitude},${a.latitude}?overview=full&geometries=geojson&steps=true"
        try {
            val r = JsonParser.parseString(get(url, 20000)).asJsonObject
            val ro = r.getAsJsonArray("routes")?.firstOrNull()?.asJsonObject ?: return@withContext null
            val pts = ro.getAsJsonObject("geometry").getAsJsonArray("coordinates").map { val c = it.asJsonArray; GeoPoint(c[1].asDouble, c[0].asDouble) }
            val passi = mutableListOf<Passo>()
            for (lg in ro.getAsJsonArray("legs")) for (st in lg.asJsonObject.getAsJsonArray("steps")) {
                val s = st.asJsonObject; val m = s.getAsJsonObject("maneuver")
                val loc = m.getAsJsonArray("location")
                val (t, f) = Indicazioni.testo(m.get("type")?.asString ?: "", m.get("modifier")?.asString, s.get("name")?.asString ?: "", m.get("exit")?.asInt)
                passi.add(Passo(t, f, loc[1].asDouble, loc[0].asDouble, s.get("distance")?.asDouble ?: 0.0, t))
            }
            var dur = ro.get("duration").asDouble
            val dist = ro.get("distance").asDouble
            if (modo == "piedi") dur = dist / 1.25   // 4,5 km/h
            Percorso(pts, passi, dist, dur, modo)
        } catch (e: Exception) { Log.w("Nav", "percorso: $e"); null }
    }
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
