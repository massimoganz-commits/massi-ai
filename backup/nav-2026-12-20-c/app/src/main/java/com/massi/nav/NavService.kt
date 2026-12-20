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
    private var lm: LocationManager? = null
    private var attivo = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() { super.onCreate(); Store.init(this); lm = getSystemService(LOCATION_SERVICE) as LocationManager }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Store.d.cur == null && !Guida.attiva) { stopSelf(); return START_NOT_STICKY }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("nav", "Navigazione e registrazione", NotificationManager.IMPORTANCE_LOW))
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val txt = when {
            Guida.attiva && Store.d.cur != null -> "Ti guido e registro il percorso"
            Guida.attiva -> "Ti guido verso ${Guida.meta?.nome ?: "la meta"}"
            else -> "Registro il percorso"
        }
        val n = NotificationCompat.Builder(this, "nav").setSmallIcon(R.drawable.ic_stat).setContentTitle("Massi Nav")
            .setContentText(txt).setOngoing(true).setSilent(true).setContentIntent(pi).build()
        try {
            ServiceCompat.startForeground(this, 1, n, if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0)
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
    }

    override fun onProviderDisabled(provider: String) { if (provider == LocationManager.GPS_PROVIDER) Store.gpsTxt = "GPS spento" }
    override fun onProviderEnabled(provider: String) {}
    @Deprecated("vecchie versioni") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

    override fun onDestroy() { try { lm?.removeUpdates(this) } catch (_: Exception) {}; attivo = false; super.onDestroy() }
}
