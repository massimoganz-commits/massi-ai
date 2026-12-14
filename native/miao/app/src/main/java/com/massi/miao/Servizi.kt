package com.massi.miao

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.speech.tts.TextToSpeech
import android.util.Base64
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

/* Gemini tramite il server di Massi (Apps Script) */
object Gemini {
    private const val PONTE = "https://script.google.com/macros/s/AKfycbzNr8BLuo6R9ZnzbLGjiKsYBriw5ErPTgHVBBRxpXmL2ogCh-hPzUisDchDRVBD9XAS/exec"

    suspend fun chiedi(testo: String, system: String, img: String? = null): JSONObject? = withContext(Dispatchers.IO) {
        try {
            val m = JSONObject().put("role", "user").put("text", testo)
            if (img != null) m.put("img", img)
            val body = JSONObject().put("json", true).put("system", system).put("messages", JSONArray().put(m)).toString()
            val c = URL(PONTE).openConnection() as HttpURLConnection
            c.requestMethod = "POST"; c.doOutput = true; c.instanceFollowRedirects = true
            c.connectTimeout = 15000; c.readTimeout = 45000
            c.setRequestProperty("Content-Type", "text/plain;charset=utf-8")
            c.outputStream.use { it.write(body.toByteArray()) }
            val r = try { c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
            val t = JSONObject(r).optString("text").replace("```json", "").replace("```", "").trim()
            val a = t.indexOf('{'); val b = t.lastIndexOf('}')
            if (a < 0 || b <= a) null else JSONObject(t.substring(a, b + 1))
        } catch (_: Exception) { null }
    }

    fun base64(ctx: Context, u: Uri, max: Int = 1024): String? = try {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, o) }
        var s = 1; while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= max) s *= 2
        val b = ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) }
        if (b == null) null else {
            val rot = try { ctx.contentResolver.openInputStream(u)?.use { ExifInterface(it).rotationDegrees } ?: 0 } catch (_: Exception) { 0 }
            val sc = minOf(1f, max.toFloat() / maxOf(b.width, b.height))
            val bb = if (rot == 0 && sc >= 1f) b else Bitmap.createBitmap(b, 0, 0, b.width, b.height, Matrix().apply { postScale(sc, sc); postRotate(rot.toFloat()) }, true)
            val out = ByteArrayOutputStream(); bb.compress(Bitmap.CompressFormat.JPEG, 85, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }
    } catch (_: Exception) { null }
}

/* voce del telefono che legge cosa dice il gatto */
object Voce {
    private var tts: TextToSpeech? = null
    private var pronto = false
    var muto = false

    fun init(c: Context) {
        if (tts != null) return
        tts = TextToSpeech(c.applicationContext) { s ->
            pronto = s == TextToSpeech.SUCCESS
            if (pronto) { tts?.language = Locale.ITALY; tts?.setPitch(1.25f); tts?.setSpeechRate(1.0f) }
        }
    }

    fun parla(t: String) { if (!muto && pronto) tts?.speak(t, TextToSpeech.QUEUE_FLUSH, null, "miao") }
    fun zitto() { tts?.stop() }
}

/* promemoria: lettiera da pulire e vaccino/controllo vicino, ogni giorno alle 10 */
object Avvisi {
    private const val CH = "gatti"
    private val ctx get() = Store.app
    fun permesso(): Boolean = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun pi(): PendingIntent = PendingIntent.getBroadcast(ctx, 1, Intent(ctx, AvvisiReceiver::class.java).setAction("CONTROLLA"),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun programma() {
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.cancel(pi())
        if (Store.d.avvisi == false) return
        var t = LocalDateTime.now().withHour(10).withMinute(0).withSecond(0).withNano(0)
        if (!t.isAfter(LocalDateTime.now())) t = t.plusDays(1)
        try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pi()) } catch (_: Exception) {}
    }

    fun cosaAvvisare(): List<String> {
        val l = ArrayList<String>()
        for (g in Store.d.gatti) {
            val s = Store.scheda(g)
            val (gl, lim) = Store.giorniLettiera(g)
            if (gl != null && gl >= lim) l.add("🧺 Lettiera di $g: pulita ${Store.fa(s.ultLet)}, è ora di pulirla")
            s.vacc?.takeIf { it.isNotBlank() }?.let {
                try {
                    val gg = ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(it))
                    if (gg in 0L..7L) l.add("💉 $g: vaccino o controllo ${if (gg == 0L) "oggi" else if (gg == 1L) "domani" else "tra $gg giorni"}")
                } catch (_: Exception) {}
            }
        }
        return l
    }

    fun controlla(): Int {
        if (!permesso()) return 0
        val l = cosaAvvisare()
        if (l.isEmpty()) return 0
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Gatti", NotificationManager.IMPORTANCE_DEFAULT))
        val apri = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).putExtra("tab", 2), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, CH).setSmallIcon(R.drawable.ic_stat).setContentTitle("🐱 Miao")
            .setContentText(l.first()).setStyle(NotificationCompat.BigTextStyle().bigText(l.joinToString("\n")))
            .setColor(0xFFFFD23F.toInt()).setContentIntent(apri).setAutoCancel(true).build()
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
