package com.massi.nav

import android.location.Address
import android.location.Geocoder
import android.util.Log
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale

/* 24/12: ricerca indirizzi rifatta (Massi: "Viale della Repubblica 2 Voghera" non lo trovava, Maps sì).
   Prima c'era solo Nominatim: pochi civici in Italia, e se non rispondeva usciva lo stesso "non ho trovato niente".
   Ora tre fonti insieme: il cercatore di Android (sui telefoni con Google conosce i civici), Photon e Nominatim.
   Il tipo di strada sbagliato (corso al posto di viale) non blocca la ricerca; se il civico manca si mostra la via e lo si dice. */
data class Esito(val lista: List<Luogo>, val errore: Boolean)

object Indirizzi {
    private val VIE = setOf("via", "viale", "corso", "piazza", "piazzale", "largo", "vicolo", "strada", "localita", "frazione", "vle", "cso", "pza", "str", "fraz", "loc")
    private val PICCOLE = setOf("di", "della", "del", "dei", "delle", "degli", "dell", "dello", "d", "la", "il", "lo", "le", "l", "e", "a", "n", "nr", "numero", "civico")
    private const val MESI = "gennaio|febbraio|marzo|aprile|maggio|giugno|luglio|agosto|settembre|ottobre|novembre|dicembre"
    private val CIVICO = Regex("""(?<![\p{L}\d/])(\d{1,4}(?:\s?/\s?[a-z0-9]{1,2}|\s?[a-z])?)(?![\p{L}\d])(?!\s+(?:$MESI))""", RegexOption.IGNORE_CASE)
    // le chiamate lente continuano per conto loro: chi aspetta smette quando vuole
    private val fuori = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun norma(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("""\p{M}"""), "").lowercase(Locale.ITALIAN)
        .replace(Regex("""[^a-z0-9/]+"""), " ").trim()
    private fun pulito(c: String?) = c?.lowercase(Locale.ITALIAN)?.replace(" ", "")

    /* il numero civico scritto da Massi: l'ultimo numero, ma non "4 novembre" né il CAP */
    fun civico(q: String): String? = CIVICO.findAll(q).filter { it.range.first > 0 }.lastOrNull()?.groupValues?.get(1)?.let { pulito(it) }
    fun senzaCivico(q: String): String {
        val m = CIVICO.findAll(q).filter { it.range.first > 0 }.lastOrNull() ?: return q
        return (q.substring(0, m.range.first) + " " + q.substring(m.range.last + 1)).replace(Regex("""\s*,\s*,?\s*"""), ", ").replace(Regex("""\s+"""), " ").trim().trim(',').trim()
    }
    /* "IV Novembre", "Quattro Novembre" e "4 Novembre" sono la stessa via */
    private val NUMERI = mapOf("iv" to "4", "quattro" to "4", "xx" to "20", "venti" to "20", "xxv" to "25", "venticinque" to "25", "xxiv" to "24", "ventiquattro" to "24", "xi" to "11", "undici" to "11", "ii" to "2", "due" to "2", "i" to "1", "primo" to "1", "1o" to "1", "viii" to "8", "otto" to "8", "xxvii" to "27", "xxviii" to "28", "iii" to "3", "tre" to "3")
    private fun parti(s: String) = norma(s).split(" ").filter { it.isNotBlank() }.map { NUMERI[it] ?: it }
    private fun soloNomi(q: String) = norma(q).split(" ").filter { it.isNotBlank() && it !in VIE && it !in PICCOLE }.joinToString(" ")

    fun voto(l: Luogo, q: String, lat: Double, lon: Double): Double {
        val nome = (parti(l.nome) + if (l.e == "🚉") listOf("stazione") else emptyList()).toSet()
        val parole = nome + parti(l.dett)
        val civ = civico(q)
        var v = 0.0
        for (t in parti(senzaCivico(q))) {
            if (t in PICCOLE) continue
            v += when {
                t in VIE -> if (t in parole) 0.5 else 0.0
                t in nome -> 3.0
                t in parole -> 2.0
                t.length >= 3 && parole.any { it.startsWith(t) } -> 1.5
                else -> -4.0   // il paese o la via sbagliati pesano più del civico giusto
            }
        }
        if (civ != null && pulito(l.civico) == civ) v += 3.0
        if (Regex("""\bex\b""").containsMatchIn(norma(l.nome)) && !Regex("""\bex\b""").containsMatchIn(norma(q))) v -= 3.0   // stazioni e negozi che non ci sono più
        return v - minOf(metri(lat, lon, l.lat, l.lon) / 60000.0, 1.5)
    }

    private fun ordina(l: List<Luogo>, q: String, lat: Double, lon: Double): List<Luogo> {
        val o = l.map { it to voto(it, q, lat, lon) }.sortedByDescending { it.second }
        val su = o.firstOrNull()?.second ?: return emptyList()
        return o.filter { it.second > su - 4.5 }.map { it.first }.take(15)   // via i risultati che non c'entrano
    }

    private fun aggiungi(out: MutableList<Luogo>, nuovi: List<Luogo>) {
        for (n in nuovi) {
            val c = pulito(n.civico)
            val gia = out.any { val d = metri(it.lat, it.lon, n.lat, n.lon); val k = pulito(it.civico)
                (d < 400 && k == c && norma(it.nome) == norma(n.nome)) || (d < 40 && k == c && c != null) || (d < 25 && c == null && k == null) }
            if (!gia) out.add(n)
        }
    }

    /* ---- le tre fonti: null = non risponde, lista vuota = non c'è ---- */
    private fun daAndroid(a: Address): Luogo? {
        if (!a.hasLatitude() || !a.hasLongitude()) return null
        val via = a.thoroughfare?.ifBlank { null }; val num = a.subThoroughfare?.ifBlank { null }
        val paese = a.locality ?: a.subLocality ?: a.subAdminArea
        val f = a.featureName?.ifBlank { null }
        val nomePosto = f?.takeIf { x -> x != num && x != via && x != paese && x.any { it.isLetter() } && x.length > 3 }
        val strada = via?.let { if (num != null) "$it, $num" else it }
        val nome = nomePosto ?: strada ?: paese ?: a.getAddressLine(0)?.substringBefore(",") ?: return null
        val zona = listOfNotNull(a.postalCode, paese).joinToString(" ")
        val dett = listOfNotNull(if (nomePosto != null) strada else null, zona.ifBlank { null }?.takeIf { it != nome }, a.subAdminArea?.takeIf { it != paese }).joinToString(", ")
        val e = when { nomePosto != null -> if (nomePosto.startsWith("Stazione", true)) "🚉" else "📍"; num != null -> "🏠"; via != null -> "🛣️"; else -> "🏘️" }
        return Luogo(nome, dett, a.latitude, a.longitude, e, civico = num)
    }

    /* i servizi di Google a volte si riavviano: una seconda volta di solito rispondono */
    private fun telefono(q: String, lat: Double, lon: Double): List<Luogo>? = telefonoUna(q, lat, lon) ?: run { Thread.sleep(700); telefonoUna(q, lat, lon) }

    @Suppress("DEPRECATION")
    private fun telefonoUna(q: String, lat: Double, lon: Double): List<Luogo>? {
        val ctx = Ui.ctx ?: return null
        if (!Geocoder.isPresent()) { Log.w("Nav", "cerca telefono: non presente"); return null }
        val g = Geocoder(ctx, Locale.ITALY)
        var ok = false; val out = mutableListOf<Luogo>()
        try { g.getFromLocationName(q, 6, lat - 0.35, lon - 0.45, lat + 0.35, lon + 0.45)?.let { r -> ok = true; aggiungi(out, r.mapNotNull { daAndroid(it) }) } } catch (e: Exception) { Log.w("Nav", "cerca telefono vicino: $e") }
        try { g.getFromLocationName(q, 6)?.let { r -> ok = true; aggiungi(out, r.mapNotNull { daAndroid(it) }) } } catch (e: Exception) { Log.w("Nav", "cerca telefono: $e") }
        Log.w("Nav", "cerca telefono «$q»: ${if (ok) out.size.toString() else "non risponde"}")
        return if (ok) out else null
    }

    private fun JsonObject.s(k: String): String? = get(k)?.takeIf { !it.isJsonNull }?.asString?.ifBlank { null }

    private fun photon(q: String, lat: Double, lon: Double): List<Luogo>? = try {
        val j = JsonParser.parseString(Rete.get("https://photon.komoot.io/api/?limit=8&lat=$lat&lon=$lon&q=${URLEncoder.encode(q, "UTF-8")}", 7000)).asJsonObject
        val l = j.getAsJsonArray("features").mapNotNull { f ->
            val p = f.asJsonObject.getAsJsonObject("properties"); val c = f.asJsonObject.getAsJsonObject("geometry").getAsJsonArray("coordinates")
            val num = p.s("housenumber"); val nomeP = p.s("name"); val via = p.s("street")
            val strada = via?.let { if (num != null) "$it, $num" else it }
            val nome = nomeP ?: strada ?: return@mapNotNull null
            val dett = listOfNotNull(if (nomeP != null) strada else null, listOfNotNull(p.s("postcode"), p.s("city") ?: p.s("district")).joinToString(" ").ifBlank { null }?.takeIf { it != nome }, p.s("county")).joinToString(", ")
            Luogo(nome, dett, c[1].asDouble, c[0].asDouble, if (num != null && nomeP == null) "🏠" else Rete.emoji(p.s("osm_key"), p.s("osm_value")), civico = num)
        }
        Log.w("Nav", "cerca photon «$q»: ${l.size}"); l
    } catch (e: Exception) { Log.w("Nav", "cerca photon: $e"); null }

    private fun nominatim(q: String, lat: Double, lon: Double, vicino: Boolean): List<Luogo>? = try {
        val zona = "&viewbox=${lon - 0.35},${lat + 0.3},${lon + 0.35},${lat - 0.3}" + if (vicino) "&bounded=1" else ""
        val a = JsonParser.parseString(Rete.get("https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&limit=10&accept-language=it$zona&q=${URLEncoder.encode(q, "UTF-8")}", 7000)).asJsonArray
        val l = a.map { x ->
            val o = x.asJsonObject; val ad = o.getAsJsonObject("address"); val num = ad?.s("house_number")
            val via = ad?.s("road") ?: ad?.s("pedestrian"); val strada = via?.let { if (num != null) "$it, $num" else it }
            val paese = ad?.let { it.s("village") ?: it.s("town") ?: it.s("city") ?: it.s("hamlet") ?: it.s("municipality") }
            val nome = o.s("name") ?: strada ?: o.get("display_name").asString.substringBefore(",")
            val dett = listOfNotNull(strada?.takeIf { it != nome && it != "$nome, $num" }, listOfNotNull(ad?.s("postcode"), paese).joinToString(" ").ifBlank { null }?.takeIf { it != nome }, ad?.s("county")).joinToString(", ")
            Luogo(nome, dett, o.get("lat").asDouble, o.get("lon").asDouble, if (num != null && o.s("name") == null) "🏠" else Rete.emoji(o.s("category"), o.s("type")), civico = num)
        }
        Log.w("Nav", "cerca nominatim «$q»: ${l.size}"); l
    } catch (e: Exception) { Log.w("Nav", "cerca nominatim: $e"); null }

    private suspend fun gara(q: String, lat: Double, lon: Double, out: MutableList<Luogo>, fonti: List<() -> List<Luogo>?>, attesa: Long, dai: (List<Luogo>) -> Unit): Int {
        val ch = Channel<List<Luogo>?>(fonti.size)
        val l: List<Deferred<Unit>> = fonti.map { f -> fuori.async { ch.send(try { f() } catch (e: Exception) { null }) } }
        var ok = 0
        withTimeoutOrNull(attesa) { repeat(l.size) { ch.receive()?.let { r -> ok++; aggiungi(out, r); if (out.isNotEmpty()) dai(ordina(out, q, lat, lon)) } } }
        return ok
    }

    /* mentre scrivi: solo telefono e Photon (Nominatim non vuole ricerche a ogni lettera) */
    suspend fun suggerisci(q: String, lat: Double, lon: Double, dai: (List<Luogo>) -> Unit) {
        gara(q, lat, lon, mutableListOf(), listOf({ telefono(q, lat, lon) }, { photon(q, lat, lon) }), 6000, dai)
    }

    suspend fun cerca(q: String, lat: Double, lon: Double, dai: (List<Luogo>) -> Unit): Esito {
        val out = mutableListOf<Luogo>(); val t0 = System.currentTimeMillis(); val civ = civico(q)
        var ok = gara(q, lat, lon, out, listOf({ telefono(q, lat, lon) }, { photon(q, lat, lon) }, { nominatim(q, lat, lon, false) }), 9000, dai)
        // "corso repubblica 2 Voghera" quando a Voghera è un viale: chiedo il civico col nome giusto della via trovata
        if (civ != null && out.none { pulito(it.civico) == civ && parti(soloNomi(senzaCivico(q))).all { p -> p in parti(it.nome + " " + it.dett) } }) {
            val via = ordina(out, q, lat, lon).firstOrNull { it.civico == null && it.nome.substringBefore(" ").lowercase(Locale.ITALIAN) in VIE }
            if (via != null) ok += gara(q, lat, lon, out, listOf({ telefono("${via.nome.substringBefore("(").trim()} $civ, ${via.dett}", lat, lon) }), 5000, dai)
        }
        val trovato = { ordina(out, q, lat, lon).any { val v = voto(it, q, lat, lon); v > 1.0 } }
        if (civ != null && out.none { pulito(it.civico) == civ && voto(it, q, lat, lon) > 3 } || !trovato()) {
            val s = senzaCivico(q); delay(1000)   // Nominatim: una richiesta al secondo
            ok += gara(q, lat, lon, out, listOf({ photon(s, lat, lon) }, { nominatim(s, lat, lon, false) }), 7000, dai)
        }
        if (!trovato()) {
            val s = soloNomi(senzaCivico(q)); if (s.isNotBlank()) { delay(1000)
                ok += gara(q, lat, lon, out, listOf({ telefono(s, lat, lon) }, { photon(s, lat, lon) }, { nominatim(s, lat, lon, true) }), 7000, dai) }
        }
        val r = ordina(out, q, lat, lon)
        Log.w("Nav", "cerca finita «$q»: ${r.size} posti, primo «${r.firstOrNull()?.nome}» (${r.firstOrNull()?.dett}), civico ${r.firstOrNull()?.civico} su $civ, ${System.currentTimeMillis() - t0} ms, risposte $ok")
        return Esito(r, ok == 0)
    }

    /* il civico chiesto non c'è in nessun risultato */
    fun mancaCivico(q: String, l: List<Luogo>): String? = civico(q)?.takeIf { c -> l.isNotEmpty() && l.none { pulito(it.civico) == c } }
}
