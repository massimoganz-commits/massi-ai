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
        return out.distinctBy { it.first }
    }

    fun numero(c: Context, chi: String): String? {
        val pulito = chi.replace(Regex("[^+\\d]"), "")
        if (pulito.length >= 7 && Regex("^[+\\d][\\d\\s./-]+$").matches(chi.trim())) return pulito
        val l = contatti(c); val q = chi.trim().lowercase()
        return (l.firstOrNull { it.first.lowercase() == q } ?: l.firstOrNull { it.first.lowercase().startsWith(q) } ?: l.firstOrNull { it.first.lowercase().contains(q) })
            ?.second?.replace(Regex("[^+\\d]"), "")
    }

    private fun internazionale(n: String): String { var x = n.replace(Regex("[^+\\d]"), ""); if (x.startsWith("00")) x = "+" + x.drop(2); if (!x.startsWith("+")) x = "+39$x"; return x.drop(1) }

    fun smsDiretto(c: Context, num: String, testo: String): Boolean {
        if (!ok(c, Manifest.permission.SEND_SMS)) return false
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
                val pkg = if (installata(c, "com.whatsapp")) "com.whatsapp" else "com.whatsapp.w4b"
                val num = numero(c, chi)
                if (num != null) {
                    Mani.premiInvio = System.currentTimeMillis() + 25_000
                    if (!avvia(c, Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com/send?phone=${internazionale(num)}&text=${Uri.encode(testo)}")).setPackage(pkg)))
                        return "WhatsApp non è installato."
                    if (!Mani.acceso) dire += " Premi tu Invia: per farlo da solo attiva 'Agente - preme Invia' nelle impostazioni."
                } else {
                    avvia(c, Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, testo).setPackage(pkg))
                    dire = "Non trovo $chi in rubrica: scegli tu la chat, il messaggio è già scritto."
                }
            }
            "telegram" -> { avvia(c, Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, testo).setPackage("org.telegram.messenger")); dire = dire.ifBlank { "Scegli la chat su Telegram." } }
            "sms" -> {
                val num = numero(c, chi)
                if (num != null && smsDiretto(c, num, testo)) dire = dire.ifBlank { "SMS mandato a $chi." }
                else avvia(c, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${num ?: ""}")).putExtra("sms_body", testo))
            }
            "chiama" -> {
                val num = numero(c, chi) ?: return "Non trovo $chi in rubrica."
                if (ok(c, Manifest.permission.CALL_PHONE)) avvia(c, Intent(Intent.ACTION_CALL, Uri.parse("tel:$num")))
                else avvia(c, Intent(Intent.ACTION_DIAL, Uri.parse("tel:$num")))
            }
            "email" -> avvia(c, Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${if (chi.contains("@")) chi else ""}"))
                .putExtra(Intent.EXTRA_SUBJECT, j.optString("oggetto")).putExtra(Intent.EXTRA_TEXT, testo))
            "apri" -> {
                val nome = j.optString("app").ifBlank { testo }.lowercase()
                if (Regex("fotocamera|camera").containsMatchIn(nome) && avvia(c, Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))) return "Apro la fotocamera."
                val l = app(c)
                val hit = l.firstOrNull { it.first.lowercase() == nome } ?: l.firstOrNull { it.first.lowercase().contains(nome) } ?: l.firstOrNull { nome.contains(it.first.lowercase()) }
                    ?: return "Non trovo l'app $nome."
                c.packageManager.getLaunchIntentForPackage(hit.second)?.let { avvia(c, it) }
                dire = dire.ifBlank { "Apro ${hit.first}." }
            }
            "evento" -> {
                val t = ora(j.optString("inizio")) ?: return "Non ho capito quando."
                val fine = t.plusMinutes(j.optLong("minuti", 60).takeIf { it > 0 } ?: 60)
                if (ok(c, Manifest.permission.WRITE_CALENDAR) && scriviEvento(c, testo.ifBlank { j.optString("oggetto") }, j.optString("dove"), t, fine)) dire = dire.ifBlank { "Fatto, l'ho messo in calendario." }
                else avvia(c, Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)
                    .putExtra(CalendarContract.Events.TITLE, testo).putExtra(CalendarContract.Events.EVENT_LOCATION, j.optString("dove"))
                    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, ms(t)).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, ms(fine)))
            }
            "agenda" -> return agenda(c, ora(j.optString("inizio"))?.toLocalDate() ?: LocalDate.now())
            "sveglia" -> {
                val t = ora(j.optString("inizio")) ?: return "A che ora?"
                avvia(c, Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, t.hour).putExtra(AlarmClock.EXTRA_MINUTES, t.minute)
                    .putExtra(AlarmClock.EXTRA_MESSAGE, testo.ifBlank { "Agente" }).putExtra(AlarmClock.EXTRA_SKIP_UI, true))
                dire = dire.ifBlank { "Sveglia alle ${"%02d:%02d".format(t.hour, t.minute)}." }
            }
            "timer" -> avvia(c, Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, (j.optInt("minuti", 1).coerceAtLeast(1)) * 60)
                .putExtra(AlarmClock.EXTRA_MESSAGE, testo.ifBlank { "Agente" }).putExtra(AlarmClock.EXTRA_SKIP_UI, true))
            "naviga" -> {
                val dove = j.optString("dove").ifBlank { testo }
                if (!avvia(c, Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${Uri.encode(dove)}"))))
                    avvia(c, Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(dove)}")))
            }
            "cerca" -> avvia(c, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(testo)}")))
            "youtube" -> avvia(c, Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(testo)}")))
            "modo" -> { val m = testo.lowercase(); if (m in listOf("auto", "chiedi", "spento")) { Store.d.modo = m; Store.salva() } }
            "profilo" -> { Store.d.profili.firstOrNull { it.id == testo.lowercase() || it.nome.equals(testo, true) }?.let { Store.d.attivo = it.id; Store.salva(); dire = dire.ifBlank { "Profilo ${it.nome}." } } }
            "pdf" -> {
                if (testo.isBlank()) return "Dimmi cosa ci devo scrivere nel PDF."
                val titolo = j.optString("oggetto").ifBlank { "Documento" }
                val u = Documento.crea(c, titolo, testo) ?: return "Non sono riuscito a salvare il PDF."
                val dove = j.optString("dove").lowercase()
                val manda = when { "whats" in dove -> "com.whatsapp"; "mail" in dove -> "com.google.android.gm"; else -> null }
                val aperto = if (manda != null && installata(c, manda))
                    avvia(c, Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, u).putExtra(Intent.EXTRA_SUBJECT, titolo).setPackage(manda).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                else avvia(c, Intent(Intent.ACTION_VIEW).setDataAndType(u, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                android.util.Log.i("Guida", "PDF $u aperto=$aperto")
                return "Fatto: ho creato il PDF «$titolo», lo trovi nei Download." + if (manda != null && aperto) " Scegli tu a chi mandarlo." else ""
            }
            "foto" -> return Guida.scatto(c, "selfie" in testo.lowercase() || "front" in testo.lowercase(), "video" in testo.lowercase())
            "registra" -> return if (Regex("ferm|stop|basta|salva").containsMatchIn(testo.lowercase())) Registratore.ferma(c) else Registratore.parti(c)
            "torcia" -> return try {
                val cm = c.getSystemService(android.hardware.camera2.CameraManager::class.java); val su = !testo.lowercase().contains("sp")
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
            "guida" -> return Guida.avvia(c, testo.ifBlank { j.optString("oggetto") })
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
    fun init(c: Context) { if (tts == null) tts = TextToSpeech(c.applicationContext) { if (it == TextToSpeech.SUCCESS) { tts?.language = Locale.ITALIAN; tts?.setOnUtteranceProgressListener(voce) } } }
    // accende l'animazione mentre parla
    private val voce = object : android.speech.tts.UtteranceProgressListener() { override fun onStart(i: String?) { Vivo.parla.value = true }; override fun onDone(i: String?) { Vivo.parla.value = false }; @Deprecated("vecchio") override fun onError(i: String?) { Vivo.parla.value = false }; override fun onError(i: String?, e: Int) { Vivo.parla.value = false }; override fun onStop(i: String?, x: Boolean) { Vivo.parla.value = false } }
    fun di(t: String) { tts?.speak(t, TextToSpeech.QUEUE_FLUSH, null, "a") }
    fun zitto() { tts?.stop(); Vivo.parla.value = false }
}

/** preme "Invia" su WhatsApp solo subito dopo un comando vocale; in Agente Massi è anche le mani di Guida (usa le app al posto suo) */
class Mani : AccessibilityService() {
    override fun onServiceConnected() { acceso = true; istanza = this; Store.init(this); Parla.init(this); Avvisi.canali(this); Store.ver.intValue++ }
    override fun onUnbind(i: Intent?): Boolean { spegni(); return super.onUnbind(i) }
    override fun onDestroy() { spegni(); super.onDestroy() }
    private fun spegni() { if (istanza === this) { if (Guida.lavora.value) Guida.ferma(); istanza = null; acceso = false } }
    override fun onInterrupt() {}
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        ultimoEvento = System.currentTimeMillis()
        if (System.currentTimeMillis() > premiInvio) return
        val root = rootInActiveWindow ?: return
        val pkg = root.packageName?.toString() ?: return
        if (pkg !in MESSAGGI) return
        val btn = root.findAccessibilityNodeInfosByViewId("$pkg:id/send").firstOrNull()
            ?: trova(root) { n -> val d = n.contentDescription?.toString()?.lowercase() ?: ""; n.isClickable && (d == "invia" || d == "send") }
        if (btn != null && btn.isEnabled) { btn.performAction(AccessibilityNodeInfo.ACTION_CLICK); premiInvio = 0 }
    }
    private fun trova(n: AccessibilityNodeInfo, f: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        if (f(n)) return n
        for (i in 0 until n.childCount) { val ch = n.getChild(i) ?: continue; trova(ch, f)?.let { return it } }
        return null
    }
    companion object {
        @Volatile var premiInvio = 0L; var acceso = false
        @Volatile var ultimoEvento = 0L
        var istanza: Mani? = null
        private val MESSAGGI = setOf("com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger")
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
