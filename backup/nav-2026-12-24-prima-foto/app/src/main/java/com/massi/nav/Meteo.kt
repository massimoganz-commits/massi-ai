package com.massi.nav

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/* tempo e aria dove sei (open-meteo.com, gratis e senza chiave) */
data class Ora(val h: String, val gradi: Int, val pioggia: Int, val e: String, val t: String)
data class Tempo(val gradi: Int, val e: String, val t: String, val vento: Int, val aria: Int?, val ore: List<Ora>, val lat: Double, val lon: Double, val quando: Long)

object Meteo {
    var ora by mutableStateOf<Tempo?>(null)
    var errore by mutableStateOf(false)
    private var inCorso = false

    private fun cielo(c: Int, giorno: Boolean): Pair<String, String> = when (c) {
        0 -> (if (giorno) "☀️" else "🌙") to "Sereno"
        1 -> (if (giorno) "🌤️" else "🌙") to "Quasi sereno"
        2 -> (if (giorno) "⛅" else "☁️") to "Poco nuvoloso"
        3 -> "☁️" to "Nuvoloso"
        45, 48 -> "🌫️" to "Nebbia"
        51, 53, 55 -> "🌦️" to "Pioviggine"
        56, 57, 66, 67 -> "🧊" to "Pioggia che gela"
        61, 63 -> "🌧️" to "Pioggia"
        65, 80, 81, 82 -> "🌧️" to "Pioggia forte"
        71, 73, 75, 77, 85, 86 -> "🌨️" to "Neve"
        95, 96, 99 -> "⛈️" to "Temporale"
        else -> "🌡️" to "Tempo"
    }
    /* scala europea EAQI */
    fun aria(v: Int): Pair<String, Long> = when { v <= 20 -> "Aria buona" to 0xFF22C55E; v <= 40 -> "Aria discreta" to 0xFF84CC16; v <= 60 -> "Aria così così" to 0xFFEAB308; v <= 80 -> "Aria scarsa" to 0xFFF97316; else -> "Aria pessima" to 0xFFDC2626 }

    suspend fun carica(lat: Double, lon: Double, forza: Boolean = false) {
        val v = ora
        if (inCorso || (!forza && v != null && System.currentTimeMillis() - v.quando < 20 * 60000 && metri(v.lat, v.lon, lat, lon) < 5000)) return
        inCorso = true
        try {
            val t = withContext(Dispatchers.IO) {
                val j = JsonParser.parseString(Rete.get("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code,is_day,wind_speed_10m&hourly=temperature_2m,precipitation_probability,weather_code,is_day&forecast_hours=13&timezone=auto", 9000)).asJsonObject
                val c = j.getAsJsonObject("current"); val h = j.getAsJsonObject("hourly")
                val aria = try { JsonParser.parseString(Rete.get("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$lat&longitude=$lon&current=european_aqi", 6000)).asJsonObject.getAsJsonObject("current").get("european_aqi").asDouble.roundToInt() } catch (_: Exception) { null }
                fun n(k: String, i: Int) = h.getAsJsonArray(k)[i].let { if (it.isJsonNull) 0 else it.asDouble.roundToInt() }
                val ore = (0 until h.getAsJsonArray("time").size()).map { i ->
                    val (e, s) = cielo(n("weather_code", i), n("is_day", i) == 1)
                    Ora(h.getAsJsonArray("time")[i].asString.substringAfter("T"), n("temperature_2m", i), n("precipitation_probability", i), e, s)
                }
                val (e, s) = cielo(c.get("weather_code").asInt, c.get("is_day").asInt == 1)
                Tempo(c.get("temperature_2m").asDouble.roundToInt(), e, s, c.get("wind_speed_10m").asDouble.roundToInt(), aria, ore, lat, lon, System.currentTimeMillis())
            }
            ora = t; errore = false
            Log.w("Nav", "meteo: ${t.gradi} gradi ${t.t}, aria ${t.aria}")
        } catch (e: Exception) { errore = true; Log.w("Nav", "meteo: $e") } finally { inCorso = false }
    }
}
