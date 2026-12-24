package com.massi.nav

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

/* Registra il percorso e guida con la voce anche a schermo spento. */
class NavService : Service(), LocationListener {
    companion object { const val PAUSA = "com.massi.nav.PAUSA"; const val RIPRENDI = "com.massi.nav.RIPRENDI"; const val FERMA = "com.massi.nav.FERMA" }
    private var lm: LocationManager? = null
    private var attivo = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() { super.onCreate(); Store.init(this); lm = getSystemService(LOCATION_SERVICE) as LocationManager }

    private fun azione(a: String, t: String) = NotificationCompat.Action(0, t,
        PendingIntent.getService(this, a.hashCode(), Intent(this, NavService::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))

    /* notifica con lo stato chiaro: registro / in pausa, distanza e tempo, e i tasti Pausa · Riprendi · Ferma */
    private fun notifica(): android.app.Notification {
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val c = Store.d.cur
        val dati = c?.let { " · ${km(it.km() * 1000)} · ${tempo(it.durata())}" } ?: ""
        val tit = when {
            c?.inPausa == true -> "⏸ Registrazione in pausa$dati"
            c != null -> "⏺ Sto registrando$dati"
            else -> "Massi Nav"
        }
        val txt = when {
            Guida.attiva && c != null -> "Ti guido e registro il percorso"
            Guida.attiva -> "Ti guido verso ${Guida.meta?.nome ?: "la meta"}"
            c?.inPausa == true -> "Non registro punti, distanza e tempo finché non riprendi"
            else -> "Anche a schermo spento"
        }
        val b = NotificationCompat.Builder(this, "nav_stato").setSmallIcon(R.drawable.ic_stat).setContentTitle(tit)
            .setContentText(txt).setOngoing(true).setSilent(true).setOnlyAlertOnce(true).setContentIntent(pi)
        if (c != null) {
            if (c.inPausa) b.addAction(azione(RIPRENDI, "▶️ Riprendi")) else b.addAction(azione(PAUSA, "⏸ Pausa"))
            b.addAction(azione(FERMA, "⏹ Ferma"))
        }
        return b.build()
    }

    private var ultimaNotifica = 0L
    private fun aggiornaNotifica() {
        ultimaNotifica = System.currentTimeMillis()
        try { getSystemService(NotificationManager::class.java).notify(1, notifica()) } catch (_: Exception) {}
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            PAUSA -> Azioni.pausa()
            RIPRENDI -> Azioni.riprendi()
            FERMA -> Azioni.ferma()?.let { Ui.toast("✅ Salvato: ${km(it.km() * 1000)} in ${tempo(it.durata())}") }
        }
        if (Store.d.cur == null && !Guida.attiva) { stopSelf(); return START_NOT_STICKY }
        val nm = getSystemService(NotificationManager::class.java)
        // 20/12: il Vivo nasconde le notifiche a importanza bassa dei servizi: canale nuovo a importanza normale, ma muto
        nm.deleteNotificationChannel("nav")
        nm.createNotificationChannel(NotificationChannel("nav_stato", "Registrazione e navigazione", NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null); enableVibration(false); setShowBadge(false) })
        try {
            ServiceCompat.startForeground(this, 1, notifica(), if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0)
        } catch (_: Exception) { Store.gpsTxt = "GPS negato"; stopSelf(); return START_NOT_STICKY }
        if (!attivo) {
            attivo = true
            try { lm?.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 2f, this, Looper.getMainLooper()) } catch (_: Exception) {}
            try { if (lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true) lm?.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5000L, 10f, this, Looper.getMainLooper()) } catch (_: Exception) {}
        }
        return START_STICKY
    }

    override fun onLocationChanged(location: Location) {
        if (Store.d.cur == null && !Guida.attiva) { stopSelf(); return }
        Store.onPos(location)
        if (System.currentTimeMillis() - ultimaNotifica > 15000) aggiornaNotifica()   // distanza e tempo nella notifica
    }

    override fun onProviderDisabled(provider: String) { if (provider == LocationManager.GPS_PROVIDER) Store.gpsTxt = "GPS spento" }
    override fun onProviderEnabled(provider: String) {}
    @Deprecated("vecchie versioni") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

    override fun onDestroy() { try { lm?.removeUpdates(this) } catch (_: Exception) {}; attivo = false; super.onDestroy() }
}
