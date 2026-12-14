package com.massi.scadenze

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
import java.time.LocalDateTime
import java.time.ZoneId

/* Promemoria veri del telefono: ogni giorno all'ora scelta controlla cosa scade, anche ad app chiusa. */
object Avvisi {
    private const val CH = "scadenze"
    private val ctx get() = Store.app
    private fun nm() = ctx.getSystemService(NotificationManager::class.java)
    private fun am() = ctx.getSystemService(AlarmManager::class.java)

    fun permesso(): Boolean = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun canale() {
        nm().createNotificationChannel(NotificationChannel(CH, "Promemoria scadenze", NotificationManager.IMPORTANCE_HIGH))
    }

    private fun pi(azione: String, id: String = "", code: Int = 1): PendingIntent = PendingIntent.getBroadcast(
        ctx, code, Intent(ctx, AvvisiReceiver::class.java).setAction(azione).putExtra("id", id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun programma() {
        val p = pi("CONTROLLA")
        am().cancel(p)
        val ora = Store.d.ora ?: 9
        var t = LocalDateTime.now().withHour(ora).withMinute(0).withSecond(0).withNano(0)
        if (!t.isAfter(LocalDateTime.now())) t = t.plusDays(1)
        try { am().setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), p) } catch (_: Exception) {}
    }

    /* una notifica per ogni scadenza vicina, con il tasto "Pagato" */
    fun controlla(): Int {
        if (!permesso()) return 0
        canale()
        val l = Store.daAvvisare()
        for (v in l) {
            val g = giorni(v.data)
            val quando = when { g < 0 -> "scaduta da ${-g} ${if (g == -1L) "giorno" else "giorni"}"; g == 0L -> "scade oggi"; g == 1L -> "scade domani"; else -> "scade tra $g giorni (${dataBella(v.data)})" }
            val apri = PendingIntent.getActivity(
                ctx, v.id.hashCode(), Intent(ctx, MainActivity::class.java).putExtra("apri", v.id).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val n = NotificationCompat.Builder(ctx, CH).setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("${CAT[v.cat]?.first ?: "📌"} ${v.nome}${if (v.imp > 0) " · " + euro(v.imp) else ""}")
                .setContentText(quando.replaceFirstChar { it.uppercase() })
                .setColor(0xFF1F7A5C.toInt()).setContentIntent(apri).setAutoCancel(true).setGroup("scad")
                .addAction(0, "✅ Pagato", pi("PAGA", v.id, v.id.hashCode() + 7))
                .build()
            try { nm().notify(v.id.hashCode(), n) } catch (_: SecurityException) {}
        }
        return l.size
    }

    fun togli(id: String) { try { nm().cancel(id.hashCode()) } catch (_: Exception) {} }
}

class AvvisiReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Store.init(c)
        when (i.action) {
            "CONTROLLA" -> { Avvisi.controlla(); Avvisi.programma(); Widget.aggiorna(c) }
            "PAGA" -> { i.getStringExtra("id")?.let { Store.paga(it) } }
            else -> { Avvisi.programma(); Widget.aggiorna(c) }
        }
    }
}
