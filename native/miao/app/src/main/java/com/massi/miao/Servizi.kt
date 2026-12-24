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
import android.os.Build
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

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
            s.pulci?.takeIf { it.isNotBlank() }?.let {
                try {
                    val gg = ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(it))
                    if (gg in -30L..3L) l.add("🪲 $g: antipulci ${if (gg < 0L) "da mettere, era il ${LocalDate.parse(it).dayOfMonth}" else if (gg == 0L) "oggi" else if (gg == 1L) "domani" else "tra $gg giorni"}")
                } catch (_: Exception) {}
            }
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
