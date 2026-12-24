package com.massi.giro

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Geo {
    private const val UA = "Giro-Massi/2.0 (Android; massimoganz-commits.github.io)"

    fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.setRequestProperty("User-Agent", UA)
        c.connectTimeout = 10000
        c.readTimeout = 15000
        return try { c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
    }

    fun post(url: String, body: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.doOutput = true
        c.instanceFollowRedirects = true
        c.connectTimeout = 15000
        c.readTimeout = 40000
        c.setRequestProperty("Content-Type", "text/plain;charset=utf-8")
        c.outputStream.use { it.write(body.toByteArray()) }
        return try { c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
    }

    /* via e civico da coordinate: prima Nominatim, poi Photon */
    suspend fun via(lat: Double, lon: Double): Pair<String, String>? = withContext(Dispatchers.IO) {
        try {
            val j = JSONObject(get("https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=18&accept-language=it&lat=$lat&lon=$lon"))
            val a = j.optJSONObject("address")
            if (a != null) {
                val v = listOf("road", "pedestrian", "square", "footway", "residential").map { a.optString(it) }.firstOrNull { it.isNotBlank() }
                if (v != null) return@withContext v to a.optString("house_number")
            }
        } catch (_: Exception) {}
        try {
            val j = JSONObject(get("https://photon.komoot.io/reverse?lat=$lat&lon=$lon&lang=it"))
            val p = j.optJSONArray("features")?.optJSONObject(0)?.optJSONObject("properties")
            if (p != null) {
                val v = p.optString("street").ifBlank { if (p.optString("type") == "street") p.optString("name") else "" }
                if (v.isNotBlank()) return@withContext v to p.optString("housenumber")
            }
        } catch (_: Exception) {}
        null
    }

    private const val API = "https://script.google.com/macros/s/AKfycbzNr8BLuo6R9ZnzbLGjiKsYBriw5ErPTgHVBBRxpXmL2ogCh-hPzUisDchDRVBD9XAS/exec"
    private const val SYS = "Sei un operatore ecologico italiano. Trasforma il resoconto del giro di raccolta in una email breve, chiara e cortese per l'ufficio dell'azienda di igiene urbana. Prima riga: Oggetto. Poi saluto, elenco puntato delle segnalazioni con via e cosa serve fare (es. mandare ingombranti, sostituire contenitore, avvisare il comune), chiusura. Niente invenzioni: usa solo i dati dati. Italiano semplice."

    suspend fun emailAI(testo: String): String? = withContext(Dispatchers.IO) {
        try {
            val msg = JSONObject().put("role", "user").put("text", testo.replace(Regex("\n   https:\\S+"), ""))
            val body = JSONObject().put("messages", JSONArray().put(msg)).put("system", SYS).toString()
            JSONObject(post(API, body)).optString("text").trim().ifBlank { null }
        } catch (_: Exception) { null }
    }
}
