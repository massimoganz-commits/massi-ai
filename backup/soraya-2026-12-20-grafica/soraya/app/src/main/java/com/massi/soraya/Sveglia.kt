package com.massi.soraya

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat

/* promemoria e timer che suonano anche ad app chiusa */
object Allarmi {
    const val CANALE = "promemoria2"

    fun canale(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CANALE) != null) return
        val ch = NotificationChannel(CANALE, "Promemoria e timer", NotificationManager.IMPORTANCE_HIGH)
        ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        ch.enableVibration(true); ch.vibrationPattern = longArrayOf(0, 400, 150, 400)
        nm.createNotificationChannel(ch)
    }

    private fun pi(c: Context, p: Promemoria): PendingIntent =
        PendingIntent.getBroadcast(c, p.id.hashCode(), Intent(c, Sveglia::class.java).putExtra("id", p.id).putExtra("t", p.t),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun programma(c: Context, p: Promemoria) {
        val am = c.getSystemService(AlarmManager::class.java)
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
                val apri = PendingIntent.getActivity(c, 7, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
                am.setAlarmClock(AlarmManager.AlarmClockInfo(p.at, apri), pi(c, p))
            } else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, p.at, pi(c, p))
        } catch (_: Exception) { try { am.set(AlarmManager.RTC_WAKEUP, p.at, pi(c, p)) } catch (_: Exception) {} }
    }

    fun annulla(c: Context, p: Promemoria) { try { c.getSystemService(AlarmManager::class.java).cancel(pi(c, p)) } catch (_: Exception) {} }

    fun notifica(c: Context, testo: String) {
        canale(c)
        val apri = PendingIntent.getActivity(c, 8, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(c, CANALE).setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("⏰ Soraya")
            .setContentText(testo).setStyle(NotificationCompat.BigTextStyle().bigText(testo)).setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM).setAutoCancel(true).setContentIntent(apri).build()
        try { c.getSystemService(NotificationManager::class.java).notify(System.currentTimeMillis().toInt(), n) } catch (_: SecurityException) {}
    }
}

class Sveglia : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val t = i.getStringExtra("t").orEmpty()
        Allarmi.notifica(c, if (t.isNotBlank()) "Massi, è ora: $t" else "Massi, il timer è finito.")
        Store.init(c)
        val id = i.getStringExtra("id")
        if (Store.d.timers.removeAll { it.id == id }) Store.salva()
        MainActivity.suonata?.invoke(if (t.isNotBlank()) "Massi, è ora: $t" else "Massi, il timer è finito.")
    }
}

class Riavvio : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != Intent.ACTION_BOOT_COMPLETED) return
        Store.init(c)
        val now = System.currentTimeMillis()
        Store.d.timers.removeAll { it.at < now - 60000 }; Store.salva()
        Store.d.timers.forEach { Allarmi.programma(c, it) }
    }
}
