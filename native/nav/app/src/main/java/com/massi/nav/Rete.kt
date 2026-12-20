package com.massi.nav

import android.util.Log
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.osmdroid.util.GeoPoint
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Luogo(val nome: String, val dett: String, val lat: Double, val lon: Double, val e: String = "📍", val tel: String? = null, val orari: String? = null)

data class Categoria(val e: String, val t: String, val filtro: String)

val CATEGORIE = listOf(
    Categoria("💊", "Farmacie", "nwr[amenity=pharmacy]"),
    Categoria("🛒", "Alimentari", "nwr[shop~\"^(supermarket|convenience|greengrocer|bakery|butcher)$\"]"),
    Categoria("☕", "Bar", "nwr[amenity~\"^(cafe|bar)$\"]"),
    Categoria("🍕", "Mangiare", "nwr[amenity~\"^(restaurant|fast_food|pizzeria)$\"]"),
    Categoria("🏧", "Bancomat", "nwr[amenity~\"^(atm|bank)$\"]"),
    Categoria("🚌", "Fermate bus", "node[highway=bus_stop]"),
    Categoria("🚉", "Stazioni", "nwr[railway~\"^(station|halt)$\"]"),
    Categoria("🚻", "Bagni", "nwr[amenity=toilets]"),
    Categoria("🚬", "Tabacchi", "nwr[shop=tobacco]"),
    Categoria("📮", "Poste", "nwr[amenity=post_office]"),
    Categoria("⛽", "Benzina", "nwr[amenity=fuel]"),
    Categoria("🅿️", "Parcheggi", "nwr[amenity=parking]"),
    Categoria("🏥", "Ospedali", "nwr[amenity~\"^(hospital|clinic)$\"]"),
    Categoria("🚰", "Fontanelle", "node[amenity=drinking_water]"),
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

    /* posti di una categoria intorno a me (Overpass, con server di riserva) */
    suspend fun vicino(c: Categoria, lat: Double, lon: Double, raggio: Int = 3000): List<Luogo>? = withContext(Dispatchers.IO) {
        val q = "[out:json][timeout:20];${c.filtro}(around:$raggio,$lat,$lon);out center tags 80;"
        val srv = listOf("https://overpass-api.de/api/interpreter", "https://overpass.private.coffee/api/interpreter", "https://overpass.kumi.systems/api/interpreter")
        var j: JsonObject? = null
        for (u in srv) {
            j = withTimeoutOrNull(25000) {
                try { JsonParser.parseString(post(u, "data=" + enc(q))).asJsonObject.takeIf { it.has("elements") } } catch (e: Exception) { Log.w("Nav", "overpass $u: $e"); null }
            }
            if (j != null) break
        }
        val jj = j ?: return@withContext null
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
