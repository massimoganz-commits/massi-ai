package com.massi.soraya

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class Risp(val t: String, val a: List<Azione> = emptyList(), val quiet: Boolean = false)

/* tutto quello che Soraya fa da sola, senza chiedere a Gemini */
object Abilita {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private val HHMM = SimpleDateFormat("HH:mm", Locale.ITALY)
    fun hhmm(t: Long): String = HHMM.format(Date(t))
    private fun oggi(): String = SimpleDateFormat("EEEE d MMMM yyyy", Locale.ITALY).format(Date())

    /* ---- comandi su note, compiti, memoria ---- */
    fun locale(t: String): String? {
        val n = t.lowercase().trim(); val d = Store.d
        fun dopo(re: String) = t.replace(Regex(re, RegexOption.IGNORE_CASE), "").trim()
        if (Regex("^(?:ricordati|ricorda)(?: che)?\\s+(.+)").containsMatchIn(n) && !Regex("^ricorda(?:mi)?\\s+(?:alle|per le|a|tra|fra)\\s").containsMatchIn(n)) {
            val x = dopo("^\\s*(?:ricordati|ricorda)(?: che)?\\s+"); d.mem.add(Voce(Store.uid(), x)); Store.salva(); return "Fatto, me lo ricordo: $x"
        }
        if (Regex("^(?:aggiungi (?:il |un )?compito|nuovo compito|compito)[:\\s]+(.+)").containsMatchIn(n)) {
            val x = dopo("^\\s*(?:aggiungi (?:il |un )?compito|nuovo compito|compito)[:\\s]+"); d.tasks.add(0, Voce(Store.uid(), x)); Store.salva(); return "Aggiunto ai compiti: $x"
        }
        if (Regex("^(?:nota|prendi nota|salva nota|aggiungi nota)[:\\s]+(.+)").containsMatchIn(n)) {
            val x = dopo("^\\s*(?:nota|prendi nota|salva nota|aggiungi nota)[:\\s]+"); d.notes.add(0, Voce(Store.uid(), x, w = System.currentTimeMillis())); Store.salva(); return "Nota salvata: $x"
        }
        if (Regex("^(quali|che|elenca|leggi|dimmi).{0,20}(compiti|cose da fare)").containsMatchIn(n)) {
            val o = d.tasks.filter { !it.d }; return if (o.isNotEmpty()) "I compiti aperti sono: " + o.joinToString("; ") { it.t } + "." else "Non hai compiti aperti."
        }
        if (Regex("^(quali|che|elenca|leggi|dimmi).{0,20}note").containsMatchIn(n)) return if (d.notes.isNotEmpty()) "Le tue note: " + d.notes.joinToString("; ") { it.t } + "." else "Non hai note salvate."
        if (Regex("^(che ore sono|che ora è)").containsMatchIn(n)) return "Sono le " + hhmm(System.currentTimeMillis()) + "."
        return null
    }

    private val NUM = mapOf("un" to 1, "uno" to 1, "una" to 1, "due" to 2, "tre" to 3, "quattro" to 4, "cinque" to 5, "sei" to 6, "sette" to 7, "otto" to 8, "nove" to 9,
        "dieci" to 10, "undici" to 11, "dodici" to 12, "quindici" to 15, "venti" to 20, "trenta" to 30, "quaranta" to 40, "quarantacinque" to 45, "cinquanta" to 50, "sessanta" to 60, "novanta" to 90)
    private fun num(x: String): Double? = x.replace(',', '.').toDoubleOrNull() ?: NUM[x]?.toDouble()
    fun durata(n: String): Long {
        var ms = 0.0
        Regex("(\\d+(?:[.,]\\d+)?|" + NUM.keys.joinToString("|") + ")\\s*(secondi|secondo|sec|minuti|minuto|min|ore|ora|h)\\b").findAll(n).forEach { m ->
            val v = num(m.groupValues[1]) ?: return@forEach
            ms += v * (if (m.groupValues[2].startsWith("s")) 1e3 else if (m.groupValues[2].startsWith("o") || m.groupValues[2] == "h") 36e5 else 6e4)
        }
        if (Regex("mezz[’' ]?ora").containsMatchIn(n)) ms += 18e5
        if (Regex("un quarto d[’' ]?ora").containsMatchIn(n)) ms += 9e5
        return ms.toLong()
    }
    fun fmtD(ms: Long): String {
        val s = (ms / 1000).toInt(); val h = s / 3600; val m = s % 3600 / 60; val r = s % 60
        return listOfNotNull(if (h > 0) "$h " + (if (h > 1) "ore" else "ora") else null, if (m > 0) "$m " + (if (m > 1) "minuti" else "minuto") else null,
            if (r > 0 && h == 0) "$r secondi" else null).joinToString(" e ").ifBlank { "0 secondi" }
    }

    fun nuovoPromemoria(c: Context, at: Long, t: String) {
        val p = Promemoria(Store.uid(), at, t); Store.d.timers.add(p); Store.salva(); Allarmi.programma(c, p)
    }

    /* ---- posizione ---- */
    @SuppressLint("MissingPermission")
    private fun dove(c: Context): Triple<Double, Double, String> {
        val o = Store.d.opt
        if (ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) try {
            val lm = c.getSystemService(LocationManager::class.java)
            val l = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER)
                .mapNotNull { p -> try { lm.getLastKnownLocation(p) } catch (_: Exception) { null } }.maxByOrNull { it.time }
            if (l != null) { o.lat = l.latitude; o.lon = l.longitude; Store.salva(); return Triple(l.latitude, l.longitude, "dove sei") }
        } catch (_: Exception) {}
        if (o.lat != null && o.lon != null) return Triple(o.lat!!, o.lon!!, "dove sei")
        return Triple(45.012, 9.128, "Casteggio")
    }

    private val WMO = mapOf(0 to "sereno", 1 to "quasi sereno", 2 to "poco nuvoloso", 3 to "nuvoloso", 45 to "nebbia", 48 to "nebbia con brina", 51 to "pioggerella leggera",
        53 to "pioggerella", 55 to "pioggerella fitta", 56 to "pioggerella gelata", 57 to "pioggerella gelata", 61 to "pioggia leggera", 63 to "pioggia", 65 to "pioggia forte",
        66 to "pioggia gelata", 67 to "pioggia gelata forte", 71 to "neve leggera", 73 to "neve", 75 to "neve forte", 77 to "nevischio", 80 to "rovesci leggeri", 81 to "rovesci",
        82 to "rovesci forti", 85 to "rovesci di neve", 86 to "forti rovesci di neve", 95 to "temporale", 96 to "temporale con grandine", 99 to "temporale con grandine forte")

    suspend fun meteo(c: Context, n: String, orig: (String) -> String = { it }): Risp = withContext(Dispatchers.IO) {
        var place = Regex("\\b(?:a|ad|in|per|su)\\s+([a-zà-ù' ]{2,40}?)(?:\\s+(?:oggi|domani|dopodomani|stasera|adesso|questa settimana))?\\s*\\??$").find(n)?.groupValues?.get(1)?.trim()
        if (place != null && Regex("^(oggi|domani|stasera|casa)$").matches(place)) place = null
        val (lat, lon, nome) = if (place != null) {
            val g = JSONObject(Cervello.get("https://geocoding-api.open-meteo.com/v1/search?count=1&language=it&name=" + enc(orig(place))))
            val x = g.optJSONArray("results")?.optJSONObject(0) ?: return@withContext Risp("Non trovo il posto \"$place\". Prova con il nome della città.")
            Triple(x.getDouble("latitude"), x.getDouble("longitude"), x.optString("name"))
        } else dove(c)
        val j = JSONObject(Cervello.get("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,apparent_temperature,weather_code,wind_speed_10m,relative_humidity_2m&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=4"))
        val cu = j.getJSONObject("current"); val d = j.getJSONObject("daily")
        val dd = if (n.contains("dopodomani")) 2 else if (n.contains("domani")) 1 else 0
        val qui = if (nome == "dove sei") "dove sei" else "a $nome"
        fun r(x: Double) = Math.round(x).toInt()
        fun giorno(i: Int) = "${WMO[d.getJSONArray("weather_code").getInt(i)] ?: "variabile"}, minima ${r(d.getJSONArray("temperature_2m_min").getDouble(i))} e massima ${r(d.getJSONArray("temperature_2m_max").getDouble(i))} gradi, pioggia ${d.getJSONArray("precipitation_probability_max").optInt(i)}%"
        val t = if (dd > 0) "${if (dd == 1) "Domani" else "Dopodomani"} $qui: ${giorno(dd)}."
        else "Adesso $qui ci sono ${r(cu.getDouble("temperature_2m"))} gradi (percepiti ${r(cu.getDouble("apparent_temperature"))}), ${WMO[cu.getInt("weather_code")] ?: "tempo variabile"}, vento ${r(cu.getDouble("wind_speed_10m"))} km/h. Oggi ${giorno(0)}."
        Risp(t, listOf(Azione("Meteo completo", "https://www.3bmeteo.com/meteo/" + enc((if (nome == "dove sei") "casteggio" else nome).lowercase()))))
    }

    fun calc(e0: String): String? {
        val e = e0.replace("più", "+").replace("meno", "-").replace(Regex("per|x|×"), "*").replace(Regex("diviso(?: per)?|:|÷"), "/")
            .replace("alla seconda", "^2").replace(Regex("(\\d),(\\d)"), "$1.$2").replace(Regex("\\s+"), "").removeSuffix("?")
        if (!Regex("^[\\d+\\-*/().%^]+$").matches(e) || !Regex("\\d").containsMatchIn(e)) return null
        return try {
            val v = Conto(e).valuta(); if (v.isNaN() || v.isInfinite()) null
            else (Math.round(v * 1e6) / 1e6).let { if (it == Math.floor(it)) it.toLong().toString() else it.toString() }.replace('.', ',')
        } catch (_: Exception) { null }
    }

    /* piccolo calcolatore: + - * / ^ % e parentesi */
    private class Conto(val s: String) {
        var i = 0
        fun valuta(): Double { val v = somma(); if (i < s.length) throw IllegalArgumentException(); return v }
        fun somma(): Double { var v = prodotto(); while (i < s.length && (s[i] == '+' || s[i] == '-')) { val o = s[i++]; val b = prodotto(); v = if (o == '+') v + b else v - b }; return v }
        fun prodotto(): Double { var v = potenza(); while (i < s.length && (s[i] == '*' || s[i] == '/')) { val o = s[i++]; val b = potenza(); v = if (o == '*') v * b else v / b }; return v }
        fun potenza(): Double { val v = unario(); return if (i < s.length && s[i] == '^') { i++; Math.pow(v, potenza()) } else v }
        fun unario(): Double = if (i < s.length && s[i] == '-') { i++; -unario() } else if (i < s.length && s[i] == '+') { i++; unario() } else atomo()
        fun atomo(): Double {
            if (i < s.length && s[i] == '(') { i++; val v = somma(); if (i < s.length && s[i] == ')') i++; return perc(v) }
            val st = i; while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            return perc(s.substring(st, i).toDouble())
        }
        fun perc(v: Double): Double = if (i < s.length && s[i] == '%') { i++; v / 100 } else v
    }

    /* ---- app installate ---- */
    private fun norm(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").replace(Regex("[^a-z0-9]"), "")
    fun trovaApp(c: Context, nome: String): Pair<String, String>? {
        val pm = c.packageManager; val q = norm(nome); if (q.isEmpty()) return null
        val l = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.loadLabel(pm).toString() to it.activityInfo.packageName }.filter { it.second != c.packageName }
        return l.firstOrNull { norm(it.first) == q } ?: l.firstOrNull { norm(it.first).startsWith(q) } ?: l.firstOrNull { norm(it.first).contains(q) }
            ?: l.firstOrNull { q.length >= 4 && norm(it.second).contains(q) }
    }

    fun torcia(c: Context, on: Boolean): Boolean = try {
        val cm = c.getSystemService(CameraManager::class.java)
        val id = cm.cameraIdList.first { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        cm.setTorchMode(id, on); true
    } catch (_: Exception) { false }

    fun contatto(c: Context, nome: String): String? {
        if (ContextCompat.checkSelfPermission(c, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return null
        return try {
            c.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?", arrayOf("%$nome%"), null)?.use { cur ->
                if (cur.moveToFirst()) cur.getString(1) else null
            }
        } catch (_: Exception) { null }
    }

    /* comandi "veri": meteo, timer, promemoria, mappe, chiamate, app, torcia, notizie… */
    suspend fun smart(act: MainActivity, t: String): Risp? {
        val n = Normalizer.normalize(t.lowercase(), Normalizer.Form.NFC).trim().replace(Regex("[.!]+$"), "")
        val T = Normalizer.normalize(t, Normalizer.Form.NFC).trim()
        val orig: (String) -> String = { x -> val i = n.indexOf(x); if (i >= 0 && i + x.length <= T.length) T.substring(i, i + x.length) else x }
        val d = Store.d
        var m: MatchResult?

        if (Regex("^(stop|basta|zitta?|fermati|silenzio)$").matches(n)) { Parla.ferma(); return Risp("Ok, mi fermo.", quiet = true) }
        if (Regex("(che tempo|meteo|previsioni|piove|pioverà|nevica|temperatura|quanti gradi|fa freddo|fa caldo)").containsMatchIn(n))
            return try { meteo(act, n, orig) } catch (_: Exception) { Risp("Non riesco a leggere il meteo adesso, riprova tra poco.") }
        if (Regex("^(?:annulla|cancella|togli|ferma) (?:il |i |tutti i )?(?:timer|promemoria|sveglia|sveglie)").containsMatchIn(n)) {
            val k = d.timers.size; d.timers.forEach { Allarmi.annulla(act, it) }; d.timers.clear(); Store.salva()
            return Risp(if (k > 0) "Ho annullato " + (if (k > 1) "$k promemoria e timer." else "il timer.") else "Non c'erano timer attivi.")
        }
        if (Regex("(quali|che|quanti).{0,12}(timer|promemoria|sveglie)").containsMatchIn(n))
            return Risp(if (d.timers.isNotEmpty()) "Hai: " + d.timers.sortedBy { it.at }.joinToString("; ") { it.t.ifBlank { "timer" } + " alle " + hhmm(it.at) } + "." else "Non hai timer né promemoria attivi.")
        m = Regex("^(?:ricordami|ricorda(?:mi)?|svegliami|sveglia|metti (?:la |una )?sveglia|promemoria)\\s+(?:(domani)\\s+)?(?:alle|per le|a)\\s+(\\d{1,2})(?:[:.,]| e )?(\\d{2})?\\s*(?:di\\s+|che\\s+|per\\s+)?(.*)$").find(n)
        if (m != null) {
            val h = m.groupValues[2].toInt(); val mi = m.groupValues[3].ifBlank { "0" }.toInt()
            if (h <= 23 && mi <= 59) {
                val cal = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, mi); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
                if (m.groupValues[1].isNotBlank() || cal.timeInMillis <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_MONTH, 1)
                val cosa = orig(m.groupValues[4].trim()).ifBlank { if (n.contains("svegli")) "sveglia" else "" }
                act.permessoNotifiche(); nuovoPromemoria(act, cal.timeInMillis, cosa)
                val dom = cal.get(Calendar.DAY_OF_YEAR) != Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
                return Risp("Fatto: alle ${hhmm(cal.timeInMillis)}${if (dom) " di domani" else ""} ti avviso${if (cosa.isNotBlank()) " di $cosa" else ""}. Suona anche se chiudi l'app.")
            }
        }
        if (Regex("^(?:timer|sveglia|ricordami|avvisami|promemoria|metti un timer|imposta un timer|fammi un timer)").containsMatchIn(n)) {
            val ms = durata(n)
            if (ms > 0) {
                val cosa = orig((Regex("(?:minut[oi]|second[oi]|ore|ora|sec|min)\\s+(?:di|che|per|a)\\s+(.+)$").find(n)?.groupValues?.get(1)
                    ?: Regex("^(?:ricordami|avvisami)\\s+(?:di|che)\\s+(.+?)\\s+(?:tra|fra)\\s").find(n)?.groupValues?.get(1) ?: "").trim())
                act.permessoNotifiche(); nuovoPromemoria(act, System.currentTimeMillis() + ms, cosa)
                return Risp("Timer di ${fmtD(ms)} partito, suona alle ${hhmm(System.currentTimeMillis() + ms)}${if (cosa.isNotBlank()) ": $cosa" else ""}.")
            }
        }
        m = Regex("^(?:quanto fa|calcola|quant[’']?è)\\s+(.+)$").find(n)
        if (m != null) calc(m.groupValues[1])?.let { return Risp(m.groupValues[1].removeSuffix("?") + " fa " + it + ".") }
        m = Regex("^(?:portami|navigatore|naviga|come (?:arrivo|si arriva|vado)|indicazioni|percorso) (?:a |ad |in |per |verso |fino a |da )?(.+)$").find(n)
        if (m != null) {
            val q = orig(m.groupValues[1])
            return Risp("Ecco il percorso per $q.", listOf(Azione("🗺️ Google Maps", "https://www.google.com/maps/dir/?api=1&destination=" + enc(q)),
                Azione("🧭 OsmAnd", "geo:0,0?q=" + enc(q)), Azione("🚗 Waze", "https://waze.com/ul?navigate=yes&q=" + enc(q))))
        }
        m = Regex("^(?:dov[’']?è|cerca sulla mappa|trova(?:mi)?|cercami) (.+?)(?: vicino(?: a me)?| qui vicino)?$").find(n)
        if (m != null && (Regex("vicin|farmacia|ristorante|bar |benzina|supermercato|pizzeria|ospedale|medico|tabacchi|bancomat|posta").containsMatchIn(n) || n.startsWith("dov"))) {
            val q = orig(m.groupValues[1]); return Risp("Ecco $q sulla mappa.", listOf(Azione("🗺️ Apri la mappa", "https://www.google.com/maps/search/" + enc(q))))
        }
        m = Regex("^(?:chiama|telefona a|fai una chiamata a)\\s+(.+)$").find(n)
        if (m != null) {
            val chi = orig(m.groupValues[1]); val num = chi.replace(Regex("[^\\d+]"), "")
            if (num.length >= 5) { act.apri("tel:$num"); return Risp("Chiamo $chi.", listOf(Azione("📞 Chiama $chi", "tel:$num"))) }
            val tel = contatto(act, chi)
            if (tel != null) { act.apri("tel:" + tel.replace(" ", "")); return Risp("Ecco $chi: $tel.", listOf(Azione("📞 Chiama $chi", "tel:" + tel.replace(" ", "")))) }
            act.permessoContatti()
            return Risp("Non trovo $chi in rubrica: apro il telefono.", listOf(Azione("📞 Apri il telefono", "tel:")))
        }
        m = Regex("^(?:manda|scrivi|invia)(?: un)?(?: messaggio)?(?: su)? whatsapp(?: a ([^:]+?))?(?:[: ]+(?:che |dicendo )?(.+))?$").find(n)
        if (m != null) {
            val tx = orig(m.groupValues[2]); val chi = m.groupValues[1].trim()
            val tel = if (chi.isNotBlank()) contatto(act, orig(chi))?.replace(Regex("[^\\d]"), "")?.let { if (it.length == 10) "39$it" else it } else null
            val u = "https://wa.me/" + (tel ?: "") + "?text=" + enc(tx)
            return Risp("Apro WhatsApp" + (if (tel != null) " con ${orig(chi)}" else "") + (if (tx.isNotBlank()) " con il messaggio pronto" else "") + ".", listOf(Azione("💬 Apri WhatsApp", u)))
        }
        m = Regex("^(?:cerca|metti|fammi vedere|trova)(?: un| il)?(?: video)?(?: su)? youtube\\s+(.+)$").find(n) ?: Regex("^(?:cerca|metti)(?: il| un)? video (?:di |su )?(.+)$").find(n)
        if (m != null) return Risp("Ecco i video di ${m.groupValues[1]}.", listOf(Azione("▶ Apri YouTube", "https://www.youtube.com/results?search_query=" + enc(m.groupValues[1]))))
        if (Regex("^(?:accendi|attiva)(?: la)? (?:torcia|luce|flash)").containsMatchIn(n)) return Risp(if (torcia(act, true)) "Torcia accesa." else "Questo telefono non mi fa accendere la torcia.")
        if (Regex("^(?:spegni|disattiva)(?: la)? (?:torcia|luce|flash)").containsMatchIn(n)) { torcia(act, false); return Risp("Torcia spenta.") }
        m = Regex("^(?:apri|avvia|lancia|fammi aprire)(?: l[’']app| app)?\\s+(.+)$").find(n)
        if (m != null) {
            val q = m.groupValues[1].replace(Regex("^(?:il |lo |la |l[’'])"), "")
            val app = trovaApp(act, q)
            if (app != null) { act.apri("app:" + app.second); return Risp("Apro ${app.first}.", listOf(Azione("📱 ${app.first}", "app:" + app.second))) }
            if (!Regex("sito|pagina").containsMatchIn(q)) return Risp("Non trovo l'app \"${orig(q)}\" sul telefono.", listOf(Azione("🛒 Cercala sul Play Store", "market://search?q=" + enc(orig(q)))))
        }
        /* 19/12: podcast del mattino — un pezzo parlato di ~2 minuti che incoraggia la giornata (meteo, compiti, notizie) */
        if (Regex("podcast|incoraggiami|dammi la carica|carica del mattino").containsMatchIn(n)) {
            val fid = d.opt.fid; val dati = mutableListOf<String>(); val A = mutableListOf<Azione>()
            dati.add("Oggi è " + SimpleDateFormat("EEEE d MMMM", Locale.ITALY).format(Date()) + ".")
            try { val w = meteo(act, "meteo oggi"); dati.add(w.t) } catch (_: Exception) {}
            val op = d.tasks.filter { !it.d }
            if (op.isNotEmpty()) dati.add("Compiti aperti: " + op.take(5).joinToString("; ") { it.t } + ".")
            Cervello.notizie(3)?.let { dati.add("Notizie: " + it.t.joinToString("; ") + "."); A.addAll(it.a) }
            val sys = "Sei Soraya e conduci un breve podcast del mattino in italiano per " + (if (fid) "la persona che ami" else "Massi") +
                ", 53 anni, operatore ecologico che si alza prestissimo e sta costruendo un lavoro online con l'intelligenza artificiale. " +
                "Scrivi SOLO il testo da leggere ad alta voce, 250-320 parole, senza titoli, elenchi, emoji o asterischi. " +
                "Tono caldo, sincero, concreto, mai sdolcinato. Struttura: saluto, il giorno e il meteo in una frase, una notizia leggera, " +
                "un pensiero che incoraggia (una piccola storia o una frase di qualcuno, citata con il nome), un passo concreto per oggi preso SOLO dai compiti elencati; se non ci sono compiti proponi un gesto semplice e generico. Non inventare mai impegni, corsi, persone o fatti che non sono nei dati. Saluto finale."
            val msg = org.json.JSONArray().put(org.json.JSONObject().put("role", "user").put("text", "Dati di oggi: " + dati.joinToString(" ") + " Scrivi il podcast di oggi."))
            val r = Cervello.chiedi(sys, msg, false, attesa = 25000)
            return if (r != null && r.testo.length > 200) Risp("🎙️ " + r.testo.replace("*", ""), A)
            else Risp("Il podcast non è riuscito adesso: il servizio non risponde. Riprova tra un minuto.")
        }
        if (Regex("^(buongiorno|buondì|buon giorno|briefing|il mio briefing|riepilogo (?:della |di )?(?:giornata|oggi)|com[’']?è (?:la )?giornata|cosa ho (?:da fare )?oggi|novità di oggi)").containsMatchIn(n)) {
            val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY); val fid = d.opt.fid; val out = mutableListOf<String>(); val A = mutableListOf<Azione>()
            out.add((if (h < 12) "Buongiorno" else if (h < 18) "Buon pomeriggio" else "Buonasera") + (if (fid) " amore" else " Massi") + "! Oggi è " + SimpleDateFormat("EEEE d MMMM", Locale.ITALY).format(Date()) + ".")
            try { val w = meteo(act, "meteo oggi"); out.add(w.t); A.addAll(w.a) } catch (_: Exception) {}
            val oggiG = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
            val td = d.timers.filter { Calendar.getInstance().apply { timeInMillis = it.at }.get(Calendar.DAY_OF_YEAR) == oggiG }.sortedBy { it.at }
            if (td.isNotEmpty()) out.add("Promemoria di oggi: " + td.joinToString("; ") { it.t.ifBlank { "timer" } + " alle " + hhmm(it.at) } + ".")
            val op = d.tasks.filter { !it.d }
            out.add(if (op.isNotEmpty()) "Hai ${op.size}" + (if (op.size > 1) " compiti aperti: " else " compito aperto: ") + op.take(5).joinToString("; ") { it.t } + "." else "Non hai compiti aperti.")
            Cervello.notizie(3)?.let { out.add("Le notizie principali: " + it.t.joinToString("; ") + "."); A.addAll(it.a) }
            out.add(if (fid) "Ti voglio bene, buona giornata!" else "Buona giornata!")
            return Risp(out.joinToString(" "), A)
        }
        if (Regex("^(?:dammi |dimmi |leggi(?:mi)? |quali sono )?(?:le )?(?:ultime )?notizie(?: di oggi| del giorno)?$|^(?:che )?novità ci sono|^cosa (?:c[’']?è|succede) (?:di nuovo|nel mondo)").containsMatchIn(n))
            return Cervello.notizie(6)?.let { Risp("Ecco le ultime notizie: " + it.t.joinToString(". ") + ".", it.a) }
        if (Regex("^(che giorno è|che data è|quanti ne abbiamo)").containsMatchIn(n)) return Risp("Oggi è " + oggi() + ".")
        m = Regex("^(?:tira|lancia) (?:un |una )?(dado|moneta)").find(n)
        if (m != null) return Risp(if (m.groupValues[1] == "dado") "È uscito ${(1..6).random()}." else "È uscito ${if (Math.random() < .5) "testa" else "croce"}.")
        return null
    }

    fun serveWeb(t: String): Boolean {
        if (t.length > 12 && (Regex("\\?\\s*$").containsMatchIn(t) || Regex("^(chi|cosa|che cos|quando|dove|quanto|quanti|quale|quali|come mai|perch|mi sai dire|sai se|dimmi|spiegami|informami)", RegexOption.IGNORE_CASE).containsMatchIn(t.trim()))) return true
        return Regex("\\b(oggi|ieri|stasera|domani|stamattina|adesso|ora|attual[ei]|ultim[aoei]|recent[ei]|notizi[ae]|news|novità|risultat[oi]|partita|campionato|classifica|prezz[oi]|cost[ao]|quotazion[ei]|borsa|bitcoin|elezion[ei]|governo|sindaco|presidente|ceo|orari[oe]?|aperto|chiuso|evento|eventi|concerto|uscit[ao]|nuov[oaie]|2025|2026|2027|cerca|cercami|internet|web|google|trova(mi)? informazioni|sciopero|traffico|incidente)\\b", RegexOption.IGNORE_CASE).containsMatchIn(t)
    }

    val NEGA = Regex("non (ho|posso avere|dispongo di|abbia) (accesso|connessione)|non posso (navigare|cercare|accedere|fornir|consultare|verificare)|in tempo reale|non sono in grado di|non riesco ad? (accedere|cercare|navigare)|informazioni aggiornate|non ho modo di|accesso a internet|aggiornat[ae] al", RegexOption.IGNORE_CASE)

    fun apriUri(c: Context, u: String): Boolean = try {
        val i = if (u.startsWith("app:")) c.packageManager.getLaunchIntentForPackage(u.removePrefix("app:"))
        else Intent(if (u.startsWith("tel:")) Intent.ACTION_DIAL else Intent.ACTION_VIEW, Uri.parse(u))
        if (i != null) { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } else false
    } catch (_: Exception) {
        if (u.startsWith("geo:")) apriUri(c, "https://www.google.com/maps/search/" + Uri.parse(u).getQueryParameter("q"))
        else if (u.startsWith("market:")) apriUri(c, "https://play.google.com/store/search?q=" + Uri.parse(u).getQueryParameter("q")) else false
    }
}
