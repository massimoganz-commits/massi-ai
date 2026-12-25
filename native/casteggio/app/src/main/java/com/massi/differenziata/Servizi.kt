package com.massi.differenziata

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import android.util.Base64
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Calendar

/* Registra il percorso anche a schermo spento o con l'app in secondo piano. */
class GiroService : Service(), LocationListener {
    private var lm: LocationManager? = null
    private var attivo = false
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() { super.onCreate(); Store.init(this); lm = getSystemService(LOCATION_SERVICE) as LocationManager }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val g = Store.d.cur
        if (g == null) { stopSelf(); return START_NOT_STICKY }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("giro", "Registrazione percorso", NotificationManager.IMPORTANCE_LOW))
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(this, "giro").setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("Sto registrando il percorso").setContentText(g.nome)
            .setOngoing(true).setSilent(true).setContentIntent(pi).build()
        try {
            ServiceCompat.startForeground(this, 1, n, if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0)
        } catch (_: Exception) { Store.gpsTxt = "Permesso posizione negato"; stopSelf(); return START_NOT_STICKY }
        if (!attivo) {
            attivo = true
            try { lm?.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 3f, this, Looper.getMainLooper()) }
            catch (_: SecurityException) { Store.gpsTxt = "Permesso posizione negato" } catch (_: Exception) {}
            try { if (lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true) lm?.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5000L, 10f, this, Looper.getMainLooper()) } catch (_: Exception) {}
            if (lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == false) Store.gpsTxt = "GPS spento: accendilo"
        }
        return START_STICKY
    }

    override fun onLocationChanged(location: Location) { if (Store.d.cur == null) { stopSelf(); return }; Store.onPos(location) }
    override fun onProviderEnabled(provider: String) { if (provider == LocationManager.GPS_PROVIDER) Store.gpsTxt = "Cerco il GPS…" }
    override fun onProviderDisabled(provider: String) { if (provider == LocationManager.GPS_PROVIDER) Store.gpsTxt = "GPS spento: accendilo" }
    @Deprecated("vecchie versioni di Android") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    override fun onDestroy() { try { lm?.removeUpdates(this) } catch (_: Exception) {}; attivo = false; super.onDestroy() }
}

/* Promemoria la sera: cosa esporre domani (porta a porta, centro di Casteggio). */
class Promemoria : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        Store.init(ctx)
        if (i.action == Intent.ACTION_BOOT_COMPLETED) { programma(ctx); return }
        if (!Store.d.promemoria) return
        val dom = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }.get(Calendar.DAY_OF_WEEK)
        RACCOLTA[dom]?.let { cosa ->
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("sera", "Promemoria raccolta", NotificationManager.IMPORTANCE_DEFAULT))
            val pi = PendingIntent.getActivity(ctx, 2, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            nm.notify(7, NotificationCompat.Builder(ctx, "sera").setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("Stasera esponi: $cosa").setContentText("Dalle 20 alle 6 del mattino – Casteggio centro")
                .setAutoCancel(true).setContentIntent(pi).build())
        }
        programma(ctx)
    }

    companion object {
        fun programma(ctx: Context) {
            val am = ctx.getSystemService(AlarmManager::class.java)
            val pi = PendingIntent.getBroadcast(ctx, 1, Intent(ctx, Promemoria::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            am.cancel(pi)
            if (!Store.d.promemoria) return
            val c = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 19); set(Calendar.MINUTE, 30); set(Calendar.SECOND, 0) }
            if (c.timeInMillis <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_YEAR, 1)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.timeInMillis, pi)
        }
    }
}

object Azioni {
    fun uri(ctx: Context, f: File): Uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)

    /* foto della strada: Street View se c'è Google Maps vero, se no il satellite nella mappa di quest'app. Mai la pagina web: sul Vivo finiva su Maps Go (25/12) */
    fun strada(ctx: Context, lat: Double, lon: Double) {
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("google.streetview:cbll=$lat,$lon")).setPackage("com.google.android.apps.maps").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (_: Exception) { Mappa.satellite = true; Store.vaiA = doubleArrayOf(lat, lon, 18.5); Ui.tab = 0; Ui.toast("🛰️ Ti mostro il posto dal satellite") }
    }

    fun apri(ctx: Context, u: String) {
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (_: ActivityNotFoundException) { Ui.toast("Nessuna app per aprirlo") }
    }

    fun chiama(ctx: Context, n: String) = try { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + n.replace(" ", "")))) } catch (_: Exception) { Ui.toast("Nessuna app per telefonare") }

    fun condividi(ctx: Context, testo: String, file: File? = null, tipo: String = "text/plain") {
        val i = Intent(Intent.ACTION_SEND).setType(if (file != null) tipo else "text/plain").putExtra(Intent.EXTRA_TEXT, testo)
        if (file != null) { i.putExtra(Intent.EXTRA_STREAM, uri(ctx, file)); i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        try { ctx.startActivity(Intent.createChooser(i, "Invia con…")) } catch (_: Exception) { Ui.toast("Non riesco a inviare") }
    }

    fun copia(ctx: Context, t: String) { ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Casteggio Pulita", t)); Ui.toast("Copiato") }

    fun email(ctx: Context, a: String, oggetto: String, corpo: String) {
        val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$a")).putExtra(Intent.EXTRA_SUBJECT, oggetto).putExtra(Intent.EXTRA_TEXT, corpo)
        try { ctx.startActivity(i) } catch (_: Exception) { condividi(ctx, "$oggetto\n\n$corpo") }
    }

    /* navigazione: OsmAnd se c'è, altrimenti qualunque app di mappe */
    fun naviga(ctx: Context, lat: Double, lon: Double, nome: String = "") {
        val g = "geo:$lat,$lon?q=$lat,$lon(" + Uri.encode(nome.ifBlank { "Destinazione" }) + ")"
        for (p in listOf("net.osmand.plus", "net.osmand")) try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(g)).setPackage(p)); return
        } catch (_: Exception) {}
        apri(ctx, g)
    }

    fun gpx(g: Giro): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<gpx version=\"1.1\" creator=\"Casteggio Pulita\" xmlns=\"http://www.topografix.com/GPX/1/1\"><trk><name>")
        append(g.nome.replace("&", "&amp;").replace("<", "&lt;")).append("</name><trkseg>")
        g.pt.forEach { append("<trkpt lat=\"${it[0]}\" lon=\"${it[1]}\"/>") }
        append("</trkseg></trk></gpx>")
    }

    private fun fileGpx(ctx: Context, g: Giro): File {
        val d = File(ctx.cacheDir, "gpx").apply { mkdirs() }
        val f = File(d, g.nome.replace(Regex("[^\\w\\- ]+"), "").trim().replace(Regex(" +"), "_").ifBlank { "giro" } + ".gpx")
        f.writeText(gpx(g)); return f
    }

    fun condividiGpx(ctx: Context, g: Giro) = condividi(ctx, "${g.nome} – ${kmTxt(g.km)} km", fileGpx(ctx, g), "application/gpx+xml")

    fun apriInOsmand(ctx: Context, g: Giro) {
        val u = uri(ctx, fileGpx(ctx, g))
        for (p in listOf("net.osmand.plus", "net.osmand", null)) try {
            val i = Intent(Intent.ACTION_VIEW).setDataAndType(u, "application/gpx+xml").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (p != null) i.setPackage(p)
            ctx.startActivity(i); return
        } catch (_: Exception) {}
        Ui.toast("OsmAnd non trovato: uso Condividi")
        condividiGpx(ctx, g)
    }

    /* foto ridotta a 1280 px, raddrizzata, in formato che il server accetta */
    fun fotoDataUrl(ctx: Context, u: Uri): Pair<String, Bitmap>? = try {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, o) }
        var s = 1; while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= 1280) s *= 2
        var b = ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) } ?: throw Exception("foto")
        val rot = try { ctx.contentResolver.openInputStream(u)?.use { ExifInterface(it).rotationDegrees } ?: 0 } catch (_: Exception) { 0 }
        val k = minOf(1f, 1280f / maxOf(b.width, b.height))
        if (k < 1f || rot != 0) {
            val m = Matrix().apply { postScale(k, k); postRotate(rot.toFloat()) }
            b = Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
        }
        val bo = ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.JPEG, 72, bo)
        ("data:image/jpeg;base64," + Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP)) to b
    } catch (_: Exception) { null }
}
