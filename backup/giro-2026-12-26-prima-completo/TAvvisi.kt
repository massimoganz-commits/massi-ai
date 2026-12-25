package com.massi.giro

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
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.Calendar

/* Avvisi: timer in corso, fine turno, promemoria del giorno da segnare. */
object Avvisi {
    private const val CH = "turni"
    const val TIMER = 1
    const val FINE = 2
    const val PROMEMORIA = 3

    private val ctx get() = Turni.app
    private fun nm() = ctx.getSystemService(NotificationManager::class.java)
    private fun am() = ctx.getSystemService(AlarmManager::class.java)

    fun permesso(): Boolean = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun canale() { nm().createNotificationChannel(NotificationChannel(CH, "Turni", NotificationManager.IMPORTANCE_DEFAULT)) }

    private fun apri(): PendingIntent = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun mostra(id: Int, titolo: String, testo: String, fisso: Boolean = false, da: Long? = null) {
        if (!permesso()) return
        canale()
        val b = NotificationCompat.Builder(ctx, CH).setSmallIcon(R.drawable.ic_stat).setContentTitle(titolo).setContentText(testo)
            .setStyle(NotificationCompat.BigTextStyle().bigText(testo)).setContentIntent(apri()).setAutoCancel(!fisso).setOngoing(fisso)
        if (da != null) b.setWhen(da).setUsesChronometer(true).setShowWhen(true).setSilent(true)
        try { nm().notify(id, b.build()) } catch (_: SecurityException) {}
    }

    private fun pi(azione: String, code: Int): PendingIntent = PendingIntent.getBroadcast(
        ctx, code, Intent(ctx, AvvisiReceiver::class.java).setAction(azione),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun allarme(t: Long, p: PendingIntent) {
        try { am().setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, p) } catch (_: Exception) {}
    }

    fun timerAcceso() {
        val tm = Turni.d.timer ?: return
        mostra(TIMER, "In turno dalle ${hhmm(tm.start)}", "Il timer è acceso. Quando hai finito apri Turni e premi Fine.", fisso = true, da = tm.start)
        allarme(tm.start + Turni.ore * 60_000L, pi("FINE", 10))
        allarme(tm.start + (Turni.ore + 60) * 60_000L, pi("ANCORA", 11))
    }

    fun timerSpento() {
        nm().cancel(TIMER); nm().cancel(FINE)
        am().cancel(pi("FINE", 10)); am().cancel(pi("ANCORA", 11))
    }

    /* ogni giorno all'ora scelta: se oggi o ieri non sono segnati, avvisa */
    fun aggiornaPromemoria() {
        val p = pi("PROMEMORIA", 12)
        am().cancel(p)
        if (Turni.d.conf.avvisi == false) return
        val c = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, Turni.d.conf.oraAvviso ?: 13); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_MONTH, 1)
        }
        allarme(c.timeInMillis, p)
    }

    fun daSegnare(): String? {
        val ieri = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, -1) }
        val k = keyDi(ieri)
        return if (Turni.g(k)?.t.isNullOrEmpty()) k else null
    }

    fun controlla(azione: String?) {
        when (azione) {
            "FINE" -> Turni.d.timer?.let { mostra(FINE, "Turno finito ✅", "Hai fatto ${hmm(Turni.ore)}. Da adesso è straordinario. Ricordati di premere Fine.") }
            "ANCORA" -> Turni.d.timer?.let {
                val min = ((System.currentTimeMillis() - it.start) / 60000).toInt()
                mostra(FINE, "Timer ancora acceso ⏱️", "Sei a ${hmm(min)}. Se hai finito, apri Turni e premi Fine.")
            }
            "PROMEMORIA" -> {
                val oggi = oggiK()
                when {
                    Turni.d.timer != null -> {}
                    Turni.g(oggi)?.t.isNullOrEmpty() -> mostra(PROMEMORIA, "Turno da segnare", "Oggi (${giornoLungo(oggi)}) non è ancora segnato. Tocca qui per segnarlo.")
                    daSegnare() != null -> mostra(PROMEMORIA, "Turno da segnare", "Ieri (${giornoLungo(daSegnare()!!)}) non è segnato. Tocca qui per segnarlo.")
                }
                aggiornaPromemoria()
            }
            else -> { aggiornaPromemoria(); if (Turni.d.timer != null) timerAcceso() }
        }
    }
}

class AvvisiReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Turni.init(c)
        Avvisi.controlla(i.action)
    }
}
