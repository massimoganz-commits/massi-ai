package com.massi.differenziata

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Luogo(val nome: String, val dett: String, val lat: Double, val lon: Double, val e: String = "📍", val tel: String? = null, val orari: String? = null, val sito: String? = null)
data class Risultato(val t: String, val u: String, val s: String)

object Rete {
    const val API = "https://script.google.com/macros/s/AKfycbxT7pa69IjVvNduVdYoHDNpxfuRQhldOeu6DDt2FxRDypQuz7r0CkXbtFphMylwaL8x/exec"
    const val SITO = "https://massimoganz-commits.github.io/massi-ai/differenziata/"
    private const val UA = "CasteggioPulita/2.0 (Android; massimoganz-commits.github.io)"
    private val gson = Gson()
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    fun get(url: String, timeout: Int = 15000): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.setRequestProperty("User-Agent", UA)
        c.instanceFollowRedirects = true
        c.connectTimeout = 10000; c.readTimeout = timeout
        return try { c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
    }

    fun post(url: String, body: String, type: String = "text/plain;charset=utf-8", timeout: Int = 60000): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.instanceFollowRedirects = false
        c.setRequestProperty("User-Agent", UA); c.setRequestProperty("Content-Type", type)
        c.connectTimeout = 15000; c.readTimeout = timeout
        c.outputStream.use { it.write(body.toByteArray()) }
        // Apps Script risponde con un rinvio: la risposta vera si legge con GET
        val code = c.responseCode
        return try {
            if (code in 300..399) { val loc = c.getHeaderField("Location"); c.disconnect(); get(loc, timeout) }
            else c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    /* ---- archivio ---- */
    suspend fun carica(): Boolean = withContext(Dispatchers.IO) {
        try {
            val j = JsonParser.parseString(get("$API?t=${System.currentTimeMillis()}", 30000)).asJsonObject
            if (j.get("ok")?.asBoolean != true) return@withContext false
            val l = gson.fromJson(j.getAsJsonArray("items"), Array<Segn>::class.java).toList()
            withContext(Dispatchers.Main) { Store.items = l; Store.offline = false }
            Store.salvaArchivio(); withContext(Dispatchers.Main) { Store.novita()?.let { Ui.toast(it) } }; true
        } catch (e: Exception) { Log.w("Casteggio", "carica: $e"); withContext(Dispatchers.Main) { Store.offline = true }; false }
    }

    /* azione sul server: add, vote, comment, admin. Torna la segnalazione aggiornata o l'errore */
    suspend fun azione(b: JsonObject): Pair<Segn?, String?> = withContext(Dispatchers.IO) {
        try {
            val j = JsonParser.parseString(post(API, b.toString())).asJsonObject
            if (j.get("ok")?.asBoolean != true) return@withContext null to (j.get("error")?.asString ?: "Errore del server")
            val it = j.get("item")?.let { gson.fromJson(it, Segn::class.java) }
            it to null
        } catch (e: Exception) { Log.w("Casteggio", "azione: $e"); null to "Connessione assente, riprova" }
    }

    /* il PIN è giusto? lo dice il server: si manda un'azione di gestione che non cambia niente. null = giusto */
    suspend fun provaPin(p: String): String? {
        val s = Store.items.firstOrNull() ?: run { carica(); Store.items.firstOrNull() } ?: return "Non riesco a controllarlo adesso: serve internet"
        return azione(JsonObject().apply { addProperty("action", "admin"); addProperty("pin", p); addProperty("id", s.id) }).second
    }

    /* ---- indirizzi ---- */
    suspend fun via(lat: Double, lon: Double): String? = withContext(Dispatchers.IO) {
        try {
            val a = JsonParser.parseString(get("https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=18&accept-language=it&lat=$lat&lon=$lon")).asJsonObject.getAsJsonObject("address")
            val s = a?.let { x ->
                val v = listOf("road", "pedestrian", "square", "footway").map { x.get(it)?.asString }.firstOrNull { !it.isNullOrBlank() }
                val c = x.get("house_number")?.asString
                val z = listOf("hamlet", "suburb", "village", "town", "city").map { x.get(it)?.asString }.firstOrNull { !it.isNullOrBlank() }
                listOfNotNull(listOfNotNull(v, c).joinToString(" ").ifBlank { null }, z).joinToString(", ")
            }
            s?.ifBlank { null }
        } catch (_: Exception) { null }
    }

    /* cerca vie, frazioni, negozi: prima vicino a Casteggio, poi ovunque */
    suspend fun cercaLuoghi(q: String, lat: Double, lon: Double): List<Luogo> = withContext(Dispatchers.IO) {
        val out = mutableListOf<Luogo>()
        try {
            val j = JsonParser.parseString(get("https://photon.komoot.io/api/?q=${enc(q)}&limit=15&lat=$lat&lon=$lon&location_bias_scale=0.6")).asJsonObject
            j.getAsJsonArray("features")?.forEach { f ->
                val o = f.asJsonObject; val p = o.getAsJsonObject("properties"); val c = o.getAsJsonObject("geometry").getAsJsonArray("coordinates")
                fun s(k: String) = p.get(k)?.asString
                val nome = s("name") ?: listOfNotNull(s("street"), s("housenumber")).joinToString(" ")
                if (nome.isBlank()) return@forEach
                val dett = listOfNotNull(if (s("name") != null) s("street")?.let { it + (s("housenumber")?.let { n -> " $n" } ?: "") } else null, s("city") ?: s("town") ?: s("village"), s("county")).distinct().joinToString(", ")
                out.add(Luogo(nome, dett, c[1].asDouble, c[0].asDouble, emojiTipo(s("osm_value"))))
            }
        } catch (e: Exception) { Log.w("Casteggio", "photon: $e") }
        try {
            val j = JsonParser.parseString(get("https://nominatim.openstreetmap.org/search?format=jsonv2&limit=10&accept-language=it&countrycodes=it&viewbox=${lon - 0.3},${lat + 0.25},${lon + 0.3},${lat - 0.25}&bounded=1&q=${enc(q)}")).asJsonArray
            j.forEach { e -> val o = e.asJsonObject
                val dn = o.get("display_name").asString
                out.add(Luogo(dn.substringBefore(","), dn.substringAfter(", ").take(80), o.get("lat").asDouble, o.get("lon").asDouble, emojiTipo(o.get("type")?.asString)))
            }
        } catch (e: Exception) { Log.w("Casteggio", "nominatim: $e") }
        val qui = doubleArrayOf(lat, lon)
        val ord = out.distinctBy { "%.4f,%.4f".format(it.lat, it.lon) }.sortedBy { dist(qui, doubleArrayOf(it.lat, it.lon)) }
        val vicini = ord.filter { dist(qui, doubleArrayOf(it.lat, it.lon)) < 80 }
        if (vicini.isNotEmpty()) vicini else ord.take(8)
    }

    private fun emojiTipo(t: String?) = when (t) {
        "pharmacy" -> "💊"; "supermarket", "convenience" -> "🛒"; "cafe", "bar" -> "☕"; "restaurant", "fast_food", "pizza" -> "🍕"
        "fuel" -> "⛽"; "station", "halt" -> "🚉"; "hospital", "clinic", "doctors" -> "🏥"; "school" -> "🏫"; "church", "place_of_worship" -> "⛪"
        "recycling", "waste_disposal" -> "♻️"; "parking" -> "🅿️"; "town", "village", "hamlet", "city", "suburb" -> "🏘️"
        "residential", "primary", "secondary", "tertiary", "unclassified", "service" -> "🛣️"; else -> "📍"
    }

    /* luoghi di un tipo intorno a un punto (Overpass) */
    suspend fun luoghi(t: Tipo, lat: Double, lon: Double, raggio: Int = 4000): List<Luogo>? = withContext(Dispatchers.IO) {
        val q = "[out:json][timeout:25];${t.filtro}(around:$raggio,$lat,$lon);out center tags 150;"
        val j = overpass(q) ?: return@withContext null
        j.getAsJsonArray("elements").mapNotNull { e ->
            val o = e.asJsonObject
            val la = o.get("lat")?.asDouble ?: o.getAsJsonObject("center")?.get("lat")?.asDouble ?: return@mapNotNull null
            val lo = o.get("lon")?.asDouble ?: o.getAsJsonObject("center")?.get("lon")?.asDouble ?: return@mapNotNull null
            val tg = o.getAsJsonObject("tags") ?: JsonObject()
            fun s(k: String) = tg.get(k)?.asString
            val mat = tg.keySet().filter { it.startsWith("recycling:") && s(it) == "yes" }.joinToString(", ") { it.removePrefix("recycling:").replace('_', ' ') }
            val nome = s("name") ?: when {
                s("recycling_type") == "centre" -> "Centro di raccolta"
                s("amenity") == "recycling" -> "Cassonetti differenziata"
                s("amenity") == "waste_disposal" -> "Cassonetto"
                else -> t.t.dropLast(1).ifBlank { t.t }
            }
            val dett = listOfNotNull(mat.ifBlank { null }, listOfNotNull(s("addr:street"), s("addr:housenumber")).joinToString(" ").ifBlank { null }, s("brand")).joinToString(" · ")
            Luogo(nome, dett, la, lo, if (s("recycling_type") == "centre") "🏭" else t.e, s("phone") ?: s("contact:phone"), s("opening_hours"), s("website") ?: s("contact:website"))
        }.sortedBy { dist(doubleArrayOf(lat, lon), doubleArrayOf(it.lat, it.lon)) }
    }

    private suspend fun overpass(q: String): JsonObject? = coroutineScope {
        val srv = listOf("https://overpass-api.de/api/interpreter", "https://overpass.private.coffee/api/interpreter", "https://overpass.kumi.systems/api/interpreter", "https://maps.mail.ru/osm/tools/overpass/api/interpreter")
        for (u in srv) {
            val r = withTimeoutOrNull(30000) {
                async(Dispatchers.IO) {
                    try { JsonParser.parseString(post(u, "data=" + enc(q), "application/x-www-form-urlencoded", 30000)).asJsonObject.takeIf { it.has("elements") } } catch (e: Exception) { Log.w("Casteggio", "overpass $u: $e"); null }
                }.await()
            }
            if (r != null) return@coroutineScope r
        }
        null
    }

    /* cassonetti di Casteggio, salvati per 7 giorni */
    suspend fun cassonetti(la: Double = 45.0128, lo: Double = 9.1253): List<Luogo>? {
        val casteggio = dist(doubleArrayOf(la, lo), doubleArrayOf(45.0128, 9.1253)) < 4
        val f: File = Store.file(if (casteggio) "cassonetti.json" else "cassonetti_%.2f_%.2f.json".format(java.util.Locale.US, la, lo))
        try {
            if (f.exists() && System.currentTimeMillis() - f.lastModified() < 7 * 86400000L)
                return gson.fromJson(f.readText(), Array<Luogo>::class.java).toList()
        } catch (_: Exception) {}
        val l = (if (casteggio) luoghi(TIPI[0], 45.0128, 9.1253, 5500) else luoghi(TIPI[0], la, lo, 5500)) ?: return null
        try { f.writeText(gson.toJson(l)) } catch (_: Exception) {}
        return l
    }

    /* ricerca su internet (dal server dell'app): risultati web e notizie */
    suspend fun cercaOnline(q: String): Pair<List<Risultato>, List<Risultato>>? = withContext(Dispatchers.IO) {
        try {
            val j = JsonParser.parseString(get("$API?cerca=${enc(q)}", 40000)).asJsonObject
            if (j.get("ok")?.asBoolean != true) return@withContext null
            fun l(k: String, s: String) = j.getAsJsonArray(k)?.map { e -> val o = e.asJsonObject
                Risultato(o.get("t")?.asString ?: "", o.get("u")?.asString ?: "", o.get(s)?.asString ?: "") } ?: emptyList()
            l("web", "s") to l("news", "f")
        } catch (e: Exception) { Log.w("Casteggio", "cerca online: $e"); null }
    }
}
