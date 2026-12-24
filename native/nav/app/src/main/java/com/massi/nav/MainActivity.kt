package com.massi.nav

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import org.osmdroid.config.Configuration
import org.osmdroid.util.GeoPoint
import java.io.File

class MainActivity : ComponentActivity(), LocationListener {
    private var dopo: (() -> Unit)? = null
    private var lm: LocationManager? = null

    private val perm = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r[Manifest.permission.ACCESS_FINE_LOCATION] == true || r[Manifest.permission.ACCESS_COARSE_LOCATION] == true) { ascolta(); dopo?.invoke() }
        else Ui.toast("Senza il permesso della posizione non posso guidarti")
        dopo = null
    }

    /* cerca a voce: la finestra di dettatura del telefono */
    private var dettato: ((String) -> Unit)? = null
    private val voce = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let { dettato?.invoke(it) }
        dettato = null
    }
    fun detta(poi: (String) -> Unit) {
        dettato = poi
        try { voce.launch(Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "it-IT").putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Dove vuoi andare?")) } catch (_: Exception) { Ui.toast("Questo telefono non ha la dettatura") }
    }

    /* foto del punto dove sei: usa la fotocamera del telefono, senza chiedere altri permessi */
    private val scatto = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> Foto.scattata(applicationContext, r.resultCode == RESULT_OK) }
    fun fotografa(tipo: String?) {
        val i = Foto.intento(applicationContext, tipo) ?: return
        try { scatto.launch(i) } catch (e: Exception) { android.util.Log.w("Nav", "fotocamera: $e"); Ui.toast("Non trovo la fotocamera") }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Ui.ctx = applicationContext
        Store.init(this)
        Foto.init(applicationContext)
        Configuration.getInstance().apply {
            load(this@MainActivity, getSharedPreferences("osm", MODE_PRIVATE))
            userAgentValue = "MassiNav/2.0 (com.massi.nav)"
            osmdroidBasePath = File(filesDir, "osmdroid")
            osmdroidTileCache = File(filesDir, "osmdroid/tiles")
            tileFileSystemCacheMaxBytes = 500L * 1024 * 1024
        }
        lm = getSystemService(LOCATION_SERVICE) as LocationManager
        Guida.onCambio = { servizio() }
        setContent { Tema { App(this) } }
        chiediPermessi {}
        if (Store.d.cur != null) servizio()
        apri(intent)
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); apri(intent) }

    /* geo:lat,lon (da altre app) o file .gpx */
    private fun apri(i: Intent?) {
        val u = i?.data ?: return
        i.data = null
        if (u.scheme == "geo") {
            val s = u.schemeSpecificPart.substringBefore("?")
            val q = u.schemeSpecificPart.substringAfter("?", "").split("&").firstOrNull { it.startsWith("q=") }?.removePrefix("q=")?.let { android.net.Uri.decode(it) }
            val c = (if (s.startsWith("0,0") && q != null) q else s).split(",")
            val la = c.getOrNull(0)?.trim()?.toDoubleOrNull(); val lo = c.getOrNull(1)?.trim()?.substringBefore("(")?.toDoubleOrNull()
            if (la != null && lo != null && !(la == 0.0 && lo == 0.0)) scegli(Luogo("Posto ricevuto", "", la, lo, "📍"))
            else if (q != null) { Vista.daCercare = q; Vista.pannello = "cerca" }
            return
        }
        val t = Azioni.importa(this, u)
        if (t == null) Ui.toast("Questo file non contiene un percorso")
        else { Vista.traccia = t; Vista.segui = false; Vista.inquadraPts = t.pts.map { GeoPoint(it.lat, it.lon) }; Ui.toast("📥 Percorso ricevuto: ${km(t.km() * 1000)}") }
    }

    fun chiediPermessi(poi: () -> Unit) {
        val ok = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (ok) { ascolta(); poi(); return }
        dopo = poi
        val l = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) l.add(Manifest.permission.POST_NOTIFICATIONS)
        perm.launch(l.toTypedArray())
    }

    private var ascolto = false
    private fun ascolta() {
        if (ascolto) return
        try {
            lm?.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 1f, this, Looper.getMainLooper())
            if (lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true) lm?.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 4000L, 5f, this, Looper.getMainLooper())
            (lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER) ?: lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER))?.let {
                if (Store.pos == null) { Store.pos = GeoPoint(it.latitude, it.longitude); Store.gpsTxt = "GPS…" }
            }
            if (lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == false) Store.gpsTxt = "GPS spento"
            ascolto = true
        } catch (_: SecurityException) {} catch (_: Exception) {}
    }

    override fun onLocationChanged(location: Location) {
        // con il servizio acceso è lui a registrare: qui solo il punto blu
        if (Guida.demo) return
        if (Store.d.cur != null || Guida.attiva) { Store.pos = GeoPoint(location.latitude, location.longitude); return }
        Store.onPos(location)
    }
    override fun onProviderDisabled(provider: String) { if (provider == LocationManager.GPS_PROVIDER) Store.gpsTxt = "GPS spento" }
    override fun onProviderEnabled(provider: String) {}
    @Deprecated("vecchie versioni") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

    /* acceso se registro o guido, spento altrimenti; schermo sempre acceso mentre guido */
    fun servizio() {
        val serve = Store.d.cur != null || Guida.attiva
        if (serve) try { ContextCompat.startForegroundService(this, Intent(this, NavService::class.java)) } catch (_: Exception) {}
        else stopService(Intent(this, NavService::class.java))
        if (Guida.attiva) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onResume() { super.onResume(); ascolto = false; if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) ascolta() }
    override fun onPause() { super.onPause(); try { lm?.removeUpdates(this) } catch (_: Exception) {}; ascolto = false; Store.salva() }
}
