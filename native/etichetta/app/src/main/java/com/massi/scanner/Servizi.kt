package com.massi.scanner

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

/* assistente: Gemini tramite il server di Massi (Apps Script) */
object Gemini {
    private const val PONTE = "https://script.google.com/macros/s/AKfycbzNr8BLuo6R9ZnzbLGjiKsYBriw5ErPTgHVBBRxpXmL2ogCh-hPzUisDchDRVBD9XAS/exec"
    const val SYS = "Sei l'assistente di Etichetta Chiara, un'app italiana che legge le etichette dei prodotti. Rispondi in italiano semplice, breve e pratico, " +
        "senza markdown pesante. Parli di alimentazione, ingredienti, additivi (codici E), allergeni, insetti negli alimenti, carne coltivata, etichette, " +
        "conservazione, spesa e risparmio, ma puoi rispondere anche ad altre domande. Basati su fonti ufficiali (EFSA, Ministero della Salute, IARC). " +
        "Non sei un medico: per problemi di salute consiglia il medico. "

    suspend fun chat(storia: List<Msg>, contesto: String): String? = server(storia, contesto) ?: withContext(Dispatchers.IO) {
        val msgs = JSONArray(); storia.takeLast(10).forEach { msgs.put(JSONObject().put("role", it.role).put("text", it.text)) }
        Riserve.chiedi(SYS + contesto, msgs)?.replace("**", "")
    }

    private suspend fun server(storia: List<Msg>, contesto: String): String? = withContext(Dispatchers.IO) {
        try {
            val msgs = JSONArray(); storia.takeLast(10).forEach { msgs.put(JSONObject().put("role", it.role).put("text", it.text)) }
            val body = JSONObject().put("system", SYS + contesto).put("messages", msgs).toString()
            val c = URL(PONTE).openConnection() as HttpURLConnection
            c.requestMethod = "POST"; c.doOutput = true; c.instanceFollowRedirects = true
            c.connectTimeout = 15000; c.readTimeout = 60000
            c.setRequestProperty("Content-Type", "text/plain;charset=utf-8")
            c.outputStream.use { it.write(body.toByteArray()) }
            val r = try { c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
            JSONObject(r).optString("text").trim().replace("**", "").takeIf { it.isNotBlank() }
        } catch (_: Exception) { null }
    }
}

/* voce del telefono */
object Parla {
    private var tts: TextToSpeech? = null
    private var pronto = false
    fun init(c: Context) {
        if (tts != null) return
        tts = TextToSpeech(c.applicationContext) { s -> pronto = s == TextToSpeech.SUCCESS; if (pronto) tts?.language = Locale.ITALY }
    }
    fun dici(t: String) { if (pronto) tts?.speak(t.replace(Regex("[\\p{So}\\p{Cn}]"), ""), TextToSpeech.QUEUE_FLUSH, null, "ec") }
    fun zitto() { tts?.stop() }
}

/* avviso ogni mattina alle 9 per i prodotti della dispensa in scadenza */
object Avvisi {
    private const val CH = "scadenze"
    private val ctx get() = Store.app
    fun permesso(): Boolean = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun pi(): PendingIntent = PendingIntent.getBroadcast(ctx, 1, Intent(ctx, AvvisiReceiver::class.java).setAction("CONTROLLA"),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun programma() {
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.cancel(pi())
        if (!Store.d.avvisi || Store.d.dispensa.none { it.exp.isNotBlank() }) return
        var t = LocalDateTime.now().withHour(9).withMinute(0).withSecond(0).withNano(0)
        if (!t.isAfter(LocalDateTime.now())) t = t.plusDays(1)
        try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pi()) } catch (_: Exception) {}
    }

    fun testo(d: Dispensa): String {
        val g = Store.giorni(d.exp) ?: return d.name
        return d.name + when { g < 0 -> ": scaduto da ${-g} giorn${if (g == -1L) "o" else "i"}"; g == 0L -> ": scade oggi"; g == 1L -> ": scade domani"; else -> ": scade tra $g giorni" }
    }

    fun controlla(): Int {
        if (!permesso() || !Store.d.avvisi) return 0
        val l = Store.inScadenza().sortedBy { it.exp }
        if (l.isEmpty()) return 0
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Scadenze dispensa", NotificationManager.IMPORTANCE_DEFAULT))
        val apri = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).putExtra("tab", 2), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, CH).setSmallIcon(R.drawable.ic_stat)
            .setContentTitle(if (l.size == 1) "⏰ 1 prodotto in scadenza" else "⏰ ${l.size} prodotti in scadenza")
            .setContentText(testo(l.first())).setStyle(NotificationCompat.BigTextStyle().bigText(l.joinToString("\n") { testo(it) }))
            .setColor(0xFF2FBF71.toInt()).setContentIntent(apri).setAutoCancel(true).build()
        try { nm.notify(1, n) } catch (_: SecurityException) {}
        return l.size
    }
}

class AvvisiReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Store.init(c)
        if (i.action == "CONTROLLA") Avvisi.controlla()
        Avvisi.programma()
    }
}
