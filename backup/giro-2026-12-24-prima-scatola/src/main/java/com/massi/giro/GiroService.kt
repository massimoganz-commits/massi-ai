package com.massi.giro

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

/* Registra il percorso anche a schermo spento o con l'app chiusa. */
class GiroService : Service(), LocationListener {
    private var lm: LocationManager? = null
    private var attivo = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        lm = getSystemService(LOCATION_SERVICE) as LocationManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val g = Store.d.cur
        if (g == null) { stopSelf(); return START_NOT_STICKY }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("giro", "Giro in corso", NotificationManager.IMPORTANCE_LOW))
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(this, "giro")
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("Giro in corso")
            .setContentText("${g.mat} · ${g.com} — registro il percorso")
            .setOngoing(true).setSilent(true).setContentIntent(pi).build()
        try {
            ServiceCompat.startForeground(
                this, 1, n,
                if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0,
            )
        } catch (_: Exception) {
            Store.gpsTxt = "GPS negato"
            Store.gpsOk = false
            stopSelf()
            return START_NOT_STICKY
        }
        if (!attivo) {
            attivo = true
            try {
                lm?.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 3f, this, Looper.getMainLooper())
            } catch (_: SecurityException) {
                Store.gpsTxt = "GPS negato"; Store.gpsOk = false
            } catch (_: Exception) {}
            try {
                if (lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true)
                    lm?.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5000L, 10f, this, Looper.getMainLooper())
            } catch (_: Exception) {}
            if (lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == false) { Store.gpsTxt = "GPS spento"; Store.gpsOk = false }
        }
        return START_STICKY
    }

    override fun onLocationChanged(location: Location) {
        if (Store.d.cur == null) { stopSelf(); return }
        Store.onPos(location)
    }

    override fun onProviderEnabled(provider: String) { if (provider == LocationManager.GPS_PROVIDER) Store.gpsTxt = "GPS…" }
    override fun onProviderDisabled(provider: String) {
        if (provider == LocationManager.GPS_PROVIDER) { Store.gpsTxt = "GPS spento"; Store.gpsOk = false }
    }

    @Deprecated("vecchie versioni di Android")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

    override fun onDestroy() {
        try { lm?.removeUpdates(this) } catch (_: Exception) {}
        attivo = false
        super.onDestroy()
    }
}
