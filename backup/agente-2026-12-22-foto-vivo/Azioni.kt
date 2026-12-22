package com.massi.agente

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.speech.tts.TextToSpeech
import android.telephony.SmsManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Azioni {
    fun ok(c: Context, p: String) = ContextCompat.checkSelfPermission(c, p) == PackageManager.PERMISSION_GRANTED

    /* ---------- rubrica ---------- */
    fun contatti(c: Context): List<Pair<String, String>> {
        if (!ok(c, Manifest.permission.READ_CONTACTS)) return emptyList()
        val out = ArrayList<Pair<String, String>>()
        try {
            c.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use { cur ->
                while (cur.moveToNext()) { val n = cur.getString(0) ?: continue; val t = cur.getString(1) ?: continue; out.add(n to t) }
            }
        } catch (_: Exception) {}
        return out.distinctBy { it.first.lowercase() to it.second.replace(Regex("[^+\\d]"), "") }.sortedBy { it.first.lowercase() }
    }

    /**
     * Il numero di una persona, solo se è una sola e chiara: nome vuoto, omonimi o più
     * numeri diversi per lo stesso nome danno null. Mai il primo contatto a caso:
     * chiamare o scrivere alla persona sbagliata è peggio che chiedere.
     */
    fun numero(c: Context, chi: String): String? {
        if (chi.isBlank()) return null
        val pulito = chi.replace(Regex("[^+\\d]"), "")
        if (pulito.length >= 7 && Regex("^[+\\d][\\d\\s./-]+$").matches(chi.trim())) return pulito
        val l = contatti(c); val q = chi.trim().lowercase()
        fun unico(candidati: List<Pair<String, String>>): String? {
            // una persona sola con più numeri (cellulare e casa, o lo stesso con +39): va bene il primo, come prima
            return if (candidati.map { it.first.trim().lowercase() }.distinct().size == 1) candidati.first().second.replace(Regex("[^+\\d]"), "") else null
        }
        val esatti = l.filter { it.first.lowercase() == q }
        if (esatti.isNotEmpty()) return unico(esatti)
        val inizio = l.filter { it.first.lowercase().startsWith("$q ") }
        if (inizio.isNotEmpty()) return unico(inizio)
        return unico(l.filter { q in it.first.lowercase() })
    }

    private fun internazionale(n: String): String { var x = n.replace(Regex("[^+\\d]"), ""); if (x.startsWith("00")) x = "+" + x.drop(2); if (!x.startsWith("+")) x = "+39$x"; return x.drop(1) }

    fun smsDiretto(c: Context, num: String, testo: String): Boolean {
        if (num.isBlank() || testo.isBlank() || !ok(c, Manifest.permission.SEND_SMS)) return false
        return try {
            @Suppress("DEPRECATION")
            val sm = if (android.os.Build.VERSION.SDK_INT >= 31) c.getSystemService(SmsManager::class.java) else SmsManager.getDefault()
            sm.sendMultipartTextMessage(num, null, sm.divideMessage(testo), null, null); true
        } catch (_: Exception) { false }
    }

    /* ---------- app installate ---------- */
    fun app(c: Context): List<Pair<String, String>> {
        val pm = c.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return try { pm.queryIntentActivities(i, 0).map { it.loadLabel(pm).toString() to it.activityInfo.packageName }.distinctBy { it.second }.sortedBy { it.first } } catch (_: Exception) { emptyList() }
    }

    private fun avvia(c: Context, i: Intent): Boolean = try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (_: Exception) { false }
    private fun installata(c: Context, pkg: String) = try { c.packageManager.getPackageInfo(pkg, 0); true } catch (_: Exception) { false }

    private fun ora(s: String): LocalDateTime? = try { LocalDateTime.parse(s.take(16), DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")) } catch (_: Exception) { null }
    private fun ms(t: LocalDateTime) = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** esegue l'azione decisa da Gemini; ritorna la frase da dire */
    fun esegui(c: Context, j: JSONObject): String {
        val az = j.optString("azione"); val chi = j.optString("chi"); val testo = j.optString("testo")
        var dire = j.optString("dire")
        when (az) {
            "whatsapp" -> {
                if (testo.isBlank()) return "Dimmi cosa devo scrivere su WhatsApp."
                val pkg = if (installata(c, "com.whatsapp")) "com.whatsapp" else "com.whatsapp.w4b"
                val num = numero(c, chi)
                if (num != null) {
                    if (!avvia(c, Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=${internazionale(num)}&text=${Uri.encode(testo)}")).setPackage(pkg))) {
                        Mani.disarmaInvio(); return "WhatsApp non è installato."
                    }
                    Mani.attendiInvio(pkg, testo)
                    if (!Mani.acceso) dire += " Premi tu Invia: per farlo da solo attiva 'Agente - preme Invia' nelle impostazioni."
                } else {
                    Mani.disarmaInvio()
                    if (!avvia(c, Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, testo).setPackage(pkg)))
                        return "WhatsApp non è installato."
                    dire = "Non trovo $chi in rubrica, o ce n'è più di uno: scegli tu la chat, il messaggio è già scritto."
                }
            }
            "telegram" -> {
                if (testo.isBlank()) return "Dimmi cosa devo scrivere su Telegram."
                if (!avvia(c, Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, testo).setPackage("org.telegram.messenger")))
                    return "Telegram non è installato."
                dire = dire.ifBlank { "Scegli la chat su Telegram." }
            }
            "sms" -> {
                if (testo.isBlank()) return "Dimmi cosa devo scrivere nell'SMS."
                val num = numero(c, chi)
                if (num != null && smsDiretto(c, num, testo)) dire = dire.ifBlank { "SMS mandato a $chi." }
                else if (!avvia(c, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${num ?: ""}")).putExtra("sms_body", testo)))
                    return "Non riesco ad aprire i messaggi."
                else if (num == null) dire = "Non trovo $chi in rubrica, o ce n'è più di uno: scegli tu a chi mandarlo."
            }
            "chiama" -> {
                val num = numero(c, chi) ?: return "Non trovo $chi in rubrica, o ce n'è più di uno: dimmi nome e cognome."
                val aperto = if (ok(c, Manifest.permission.CALL_PHONE)) avvia(c, Intent(Intent.ACTION_CALL, Uri.parse("tel:$num")))
                    else avvia(c, Intent(Intent.ACTION_DIAL, Uri.parse("tel:$num")))
                if (!aperto) return "Non riesco a far partire la chiamata."
            }
            "email" -> {
                val indirizzo = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}").find(chi)?.value ?: ""
                if (!avvia(c, Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(indirizzo)}"))
                        .putExtra(Intent.EXTRA_SUBJECT, j.optString("oggetto")).putExtra(Intent.EXTRA_TEXT, testo)))
                    return "Non riesco ad aprire la posta."
            }
            "apri" -> {
                val nome = j.optString("app").ifBlank { testo }.trim().lowercase()
                if (nome.length < 2) return "Quale app devo aprire?"
                if (nome in listOf("fotocamera", "camera") && avvia(c, Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))) return "Apro la fotocamera."
                val l = app(c)
                val hit = l.firstOrNull { it.first.lowercase() == nome }
                    ?: l.filter { it.first.lowercase().startsWith(nome) }.singleOrNull()
                    ?: l.filter { nome in it.first.lowercase() }.singleOrNull()
                    ?: return "Non trovo l'app $nome, o ce n'è più di una con quel nome."
                val i = c.packageManager.getLaunchIntentForPackage(hit.second) ?: return "Non riesco ad aprire ${hit.first}."
                if (!avvia(c, i)) return "Non riesco ad aprire ${hit.first}."
                dire = dire.ifBlank { "Apro ${hit.first}." }
            }
            "evento" -> {
                val t = ora(j.optString("inizio")) ?: return "Non ho capito quando."
                val fine = t.plusMinutes(j.optLong("minuti", 60).coerceIn(1, 7 * 24 * 60))
                if (ok(c, Manifest.permission.WRITE_CALENDAR) && scriviEvento(c, testo.ifBlank { j.optString("oggetto") }, j.optString("dove"), t, fine)) dire = dire.ifBlank { "Fatto, l'ho messo in calendario." }
                else avvia(c, Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)
                    .putExtra(CalendarContract.Events.TITLE, testo).putExtra(CalendarContract.Events.EVENT_LOCATION, j.optString("dove"))
                    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, ms(t)).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, ms(fine)))
            }
            "agenda" -> return agenda(c, ora(j.optString("inizio"))?.toLocalDate() ?: LocalDate.now())
            "sveglia" -> {
                val t = ora(j.optString("inizio")) ?: return "A che ora?"
                if (!avvia(c, Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, t.hour).putExtra(AlarmClock.EXTRA_MINUTES, t.minute)
                        .putExtra(AlarmClock.EXTRA_MESSAGE, testo.ifBlank { "Agente" }).putExtra(AlarmClock.EXTRA_SKIP_UI, true)))
                    return "Non riesco a mettere la sveglia."
                dire = dire.ifBlank { "Sveglia alle ${"%02d:%02d".format(t.hour, t.minute)}." }
            }
            "timer" -> {
                val minuti = j.optInt("minuti", 1).coerceIn(1, 24 * 60)
                if (!avvia(c, Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, minuti * 60)
                        .putExtra(AlarmClock.EXTRA_MESSAGE, testo.ifBlank { "Agente" }).putExtra(AlarmClock.EXTRA_SKIP_UI, true)))
                    return "Non riesco a far partire il timer."
                dire = dire.ifBlank { "Timer di $minuti minuti partito." }
            }
            "naviga" -> {
                val dove = j.optString("dove").ifBlank { testo }
                if (dove.isBlank()) return "Dove devo portarti?"
                if (!avvia(c, Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${Uri.encode(dove)}"))) &&
                    !avvia(c, Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(dove)}"))))
                    return "Non riesco ad aprire le mappe."
            }
            "cerca" -> {
                if (testo.isBlank()) return "Cosa devo cercare?"
                if (!avvia(c, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(testo)}")))) return "Non riesco ad aprire il browser."
            }
            "youtube" -> {
                if (testo.isBlank()) return "Cosa devo cercare su YouTube?"
                if (!avvia(c, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(testo)}")))) return "Non riesco ad aprire YouTube."
            }
            "modo" -> { val m = testo.lowercase(); if (m in listOf("auto", "chiedi", "spento")) { Store.d.modo = m; Store.salva() } }
            "profilo" -> { Store.d.profili.firstOrNull { it.id == testo.lowercase() || it.nome.equals(testo, true) }?.let { Store.d.attivo = it.id; Store.salva(); dire = dire.ifBlank { "Profilo ${it.nome}." } } }
            "pdf" -> {
                if (testo.isBlank()) return "Dimmi cosa ci devo scrivere nel PDF."
                val titolo = j.optString("oggetto").ifBlank { "Documento" }
                val u = Documento.crea(c, titolo, testo) ?: return "Non sono riuscito a salvare il PDF."
                val dove = j.optString("dove").lowercase()
                val manda = when { "whats" in dove -> "com.whatsapp"; "mail" in dove -> "com.google.android.gm"; else -> null }
                val aperto = if (manda != null && installata(c, manda))
                    avvia(c, Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, u).putExtra(Intent.EXTRA_SUBJECT, titolo).setPackage(manda)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply { clipData = android.content.ClipData.newUri(c.contentResolver, titolo, u) })
                else avvia(c, Intent(Intent.ACTION_VIEW).setDataAndType(u, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                android.util.Log.i("Guida", "PDF creato aperto=$aperto")
                return "Fatto: ho creato il PDF «$titolo», lo trovi nei Download." + if (manda != null && aperto) " Scegli tu a chi mandarlo." else ""
            }
            "foto" -> return Guida.scatto(c, "selfie" in testo.lowercase() || "front" in testo.lowercase(), "video" in testo.lowercase())
            "registra" -> return if (testo.trim().lowercase() in listOf("ferma", "stop", "basta", "salva", "fermati")) Registratore.ferma(c) else Registratore.parti(c)
            "torcia" -> return try {
                val cm = c.getSystemService(android.hardware.camera2.CameraManager::class.java)
                val su = when { testo.lowercase().contains("spent") || testo.trim().lowercase() in listOf("off", "no") -> false
                    testo.lowercase().contains("acces") || testo.trim().lowercase() in listOf("on", "si", "sì") -> true
                    else -> return "La torcia la accendo o la spengo?" }
                val id = cm.cameraIdList.first { cm.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
                cm.setTorchMode(id, su); if (su) "Torcia accesa." else "Torcia spenta."
            } catch (_: Exception) { "Non riesco a usare la torcia." }
            "rispondi" -> return testo.takeIf { it.length > dire.length }?.replace("**", "")?.replace("\\n", "\n") ?: dire.ifBlank { "Non ho capito, me lo ridici?" }
            "vicino" -> {
                val cosa = testo.ifBlank { chi }; if (cosa.isBlank()) return "Cosa cerco qui in zona?"
                val dove = j.optString("dove").lowercase()
                val i = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(cosa)}"))
                if (!avvia(c, if (installata(c, "com.google.android.apps.maps")) i.setPackage("com.google.android.apps.maps") else i))
                    return if (avvia(c, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode("$cosa vicino a me")}")))) "Te lo cerco su internet." else "Non riesco ad aprire le mappe."
                val base = "In Google Maps ho già cercato «$cosa» e i risultati dovrebbero essere sullo schermo (se non ci sono, scrivi «$cosa» nella ricerca di Maps). "
                return Guida.avvia(c, base + when {
                    "chiam" in dove -> "Apri il primo risultato giusto e tocca Chiama."
                    "port" in dove -> "Apri il primo risultato giusto e tocca Indicazioni."
                    else -> "Leggi i risultati e finisci dicendomi i primi tre: nome, via o distanza, voto, e se è aperto adesso. Non toccare altro."
                }, 5000)
            }
            "guida" -> {
                val obiettivo = testo.ifBlank { j.optString("oggetto") }
                if (obiettivo.isBlank()) return "Cosa devo fare sul telefono?"
                return Guida.avvia(c, obiettivo)
            }
            "leggi" -> {
                val l = Store.d.registro.filter { it.pkg != "tel" }.takeLast(5).reversed()
                return if (l.isEmpty()) "Non è arrivato niente." else l.joinToString(". ") { "${it.chi} su ${it.app}: ${it.testo.take(120)}" }
            }
        }
        return dire.ifBlank { "Fatto." }
    }

    private fun scriviEvento(c: Context, titolo: String, dove: String, da: LocalDateTime, a: LocalDateTime): Boolean = try {
        val cal = c.contentResolver.query(CalendarContract.Calendars.CONTENT_URI, arrayOf(CalendarContract.Calendars._ID, CalendarContract.Calendars.IS_PRIMARY, CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL), null, null, null)?.use { cur ->
            var id = -1L; var primo = -1L
            while (cur.moveToNext()) {
                if (cur.getInt(2) < CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR) continue
                if (primo < 0) primo = cur.getLong(0)
                if (cur.getInt(1) == 1) { id = cur.getLong(0); break }
            }
            if (id >= 0) id else primo
        } ?: -1L
        if (cal < 0) false else {
            val v = ContentValues().apply {
                put(CalendarContract.Events.CALENDAR_ID, cal); put(CalendarContract.Events.TITLE, titolo); put(CalendarContract.Events.EVENT_LOCATION, dove)
                put(CalendarContract.Events.DTSTART, ms(da)); put(CalendarContract.Events.DTEND, ms(a)); put(CalendarContract.Events.EVENT_TIMEZONE, ZoneId.systemDefault().id)
            }
            c.contentResolver.insert(CalendarContract.Events.CONTENT_URI, v) != null
        }
    } catch (_: Exception) { false }

    fun agenda(c: Context, giorno: LocalDate): String {
        val nomeG = if (giorno == LocalDate.now()) "oggi" else if (giorno == LocalDate.now().plusDays(1)) "domani" else giorno.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ITALIAN))
        if (!ok(c, Manifest.permission.READ_CALENDAR)) return "Mi serve il permesso del calendario."
        val da = ms(giorno.atStartOfDay()); val a = ms(giorno.plusDays(1).atStartOfDay())
        val l = ArrayList<String>()
        try {
            val u = CalendarContract.Instances.CONTENT_URI.buildUpon().also { android.content.ContentUris.appendId(it, da); android.content.ContentUris.appendId(it, a) }.build()
            c.contentResolver.query(u, arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.ALL_DAY), null, null, CalendarContract.Instances.BEGIN)?.use { cur ->
                while (cur.moveToNext()) {
                    val t = java.time.Instant.ofEpochMilli(cur.getLong(1)).atZone(ZoneId.systemDefault())
                    l.add(if (cur.getInt(2) == 1) cur.getString(0) ?: "" else "alle ${"%02d:%02d".format(t.hour, t.minute)} ${cur.getString(0) ?: ""}")
                }
            }
        } catch (_: Exception) {}
        return if (l.isEmpty()) "Per $nomeG non hai impegni in calendario." else "Per $nomeG hai: " + l.joinToString("; ") + "."
    }
}

/** voce dell'agente */
object Parla {
    private var tts: TextToSpeech? = null
    private var pronto = false
    private var inAttesa: String? = null
    private var ultimoId = ""
    private var contatore = 0
    fun init(c: Context) {
        if (tts != null) return
        tts = TextToSpeech(c.applicationContext) { esito ->
            if (esito == TextToSpeech.SUCCESS) {
                pronto = true; tts?.language = Locale.ITALIAN; tts?.setOnUtteranceProgressListener(voce)
                inAttesa?.let { inAttesa = null; di(it) }
            } else { pronto = false; tts?.shutdown(); tts = null }   // la prossima init riprova
        }
    }
    // accende l'animazione mentre parla
    private val voce = object : android.speech.tts.UtteranceProgressListener() {
        override fun onStart(i: String?) { Vivo.parla.value = true }
        override fun onDone(i: String?) { if (i == ultimoId) Vivo.parla.value = false }
        @Deprecated("vecchio") override fun onError(i: String?) { if (i == ultimoId) Vivo.parla.value = false }
        override fun onError(i: String?, e: Int) { if (i == ultimoId) Vivo.parla.value = false }
        override fun onStop(i: String?, x: Boolean) { if (i == ultimoId) Vivo.parla.value = false }
    }
    fun di(t: String) {
        if (t.isBlank()) return
        if (!pronto || tts == null) { inAttesa = t; return }   // detto appena la voce è pronta, non perso
        ultimoId = "a${++contatore}"
        tts?.speak(t, TextToSpeech.QUEUE_FLUSH, null, ultimoId)
    }
    fun zitto() { inAttesa = null; tts?.stop(); Vivo.parla.value = false }
}

/**
 * Preme "Invia" su WhatsApp solo subito dopo un comando vocale, e solo se sullo schermo
 * c'è davvero quel messaggio scritto in quella app: se Massi intanto cambia chat o c'è
 * una bozza diversa, non parte niente. In Agente Massi è anche le mani di Guida.
 */
class Mani : AccessibilityService() {
    override fun onServiceConnected() { acceso = true; istanza = this; Store.init(this); Parla.init(this); Avvisi.canali(this); Store.ver.intValue++ }
    override fun onUnbind(i: Intent?): Boolean { spegni(); return super.onUnbind(i) }
    override fun onDestroy() { spegni(); super.onDestroy() }
    private fun spegni() { if (istanza === this) { if (Guida.lavora.value) Guida.ferma(); istanza = null; acceso = false } }
    override fun onInterrupt() {}
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        ultimoEvento = System.currentTimeMillis()
        val pkgAtteso = invioPkg ?: return
        if (System.currentTimeMillis() > invioScadenza) { disarmaInvio(); return }
        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString() ?: return
        if (pkg != pkgAtteso) return
        val testo = invioTesto.trim()
        // il campo di scrittura deve contenere proprio il messaggio del comando
        val campo = trova(root) { n -> n.isEditable && (n.text?.toString()?.trim() == testo) } ?: return
        val btn = root.findAccessibilityNodeInfosByViewId("$pkg:id/send").firstOrNull()
            ?: trova(root) { n -> val d = n.contentDescription?.toString()?.lowercase() ?: ""; n.isClickable && (d == "invia" || d == "send") }
        if (btn != null && btn.isEnabled) { disarmaInvio(); btn.performAction(AccessibilityNodeInfo.ACTION_CLICK) }
    }
    private fun trova(n: AccessibilityNodeInfo, f: Int = 0, condizione: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        if (f > 50) return null
        if (condizione(n)) return n
        for (i in 0 until n.childCount) { val ch = n.getChild(i) ?: continue; trova(ch, f + 1, condizione)?.let { return it } }
        return null
    }
    companion object {
        var acceso = false
        @Volatile var ultimoEvento = 0L
        var istanza: Mani? = null
        @Volatile private var invioPkg: String? = null
        @Volatile private var invioTesto = ""
        @Volatile private var invioScadenza = 0L
        fun attendiInvio(pkg: String, testo: String) { invioPkg = pkg; invioTesto = testo; invioScadenza = System.currentTimeMillis() + 25_000 }
        fun disarmaInvio() { invioPkg = null; invioTesto = ""; invioScadenza = 0L }
    }
}

/** tessera nelle impostazioni rapide: tocchi e parli */
class Tessera : android.service.quicksettings.TileService() {
    override fun onClick() {
        val i = Intent(this, MainActivity::class.java).putExtra("ascolta", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (android.os.Build.VERSION.SDK_INT >= 34)
            startActivityAndCollapse(android.app.PendingIntent.getActivity(this, 7, i, android.app.PendingIntent.FLAG_IMMUTABLE))
        else @Suppress("DEPRECATION") startActivityAndCollapse(i)
    }
}
