package com.massi.soraya

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

/** Tiene viva la chiamata Live quando Soraya va in background o lo schermo si spegne. */
class LiveServizio : Service() {
    companion object {
        const val CANALE = "live"
        const val CHIUDI = "com.massi.soraya.CHIUDI_LIVE"
        var chiudi: (() -> Unit)? = null

        fun avvia(c: Context) {
            try {
                val i = Intent(c, LiveServizio::class.java)
                if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
            } catch (_: Exception) {}
        }
        fun ferma(c: Context) { try { c.stopService(Intent(c, LiveServizio::class.java)) } catch (_: Exception) {} }
    }

    private var lock: PowerManager.WakeLock? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        if (i?.action == CHIUDI) { chiudi?.invoke(); stopSelf(); return START_NOT_STICKY }
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CANALE) == null)
            nm.createNotificationChannel(NotificationChannel(CANALE, "Chiamata Live", NotificationManager.IMPORTANCE_LOW))
        val apri = PendingIntent.getActivity(this, 1,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop = PendingIntent.getService(this, 2, Intent(this, LiveServizio::class.java).setAction(CHIUDI),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n: Notification = NotificationCompat.Builder(this, CANALE)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Soraya è in chiamata")
            .setContentText("Parla pure, ti ascolto anche a schermo spento")
            .setOngoing(true).setContentIntent(apri)
            .addAction(0, "Chiudi Live", stop)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .build()
        try {
            val tipo = if (Build.VERSION.SDK_INT >= 30)
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
            ServiceCompat.startForeground(this, 7, n, tipo)
        } catch (_: Exception) { stopSelf(); return START_NOT_STICKY }
        if (lock == null) {
            lock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Soraya:live").apply { acquire(3 * 60 * 60 * 1000L) }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        try { lock?.let { if (it.isHeld) it.release() } } catch (_: Exception) {}
        lock = null
        super.onDestroy()
    }
}
