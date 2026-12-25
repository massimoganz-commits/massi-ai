package com.massi.giro

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
import org.osmdroid.config.Configuration
import java.io.File

class MainActivity : ComponentActivity() {
    companion object {
        fun puoPosizione(c: android.content.Context) = listOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)
            .any { ContextCompat.checkSelfPermission(c, it) == android.content.pm.PackageManager.PERMISSION_GRANTED }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        Turni.init(this)
        Configuration.getInstance().apply {
            load(this@MainActivity, getSharedPreferences("osm", MODE_PRIVATE))
            userAgentValue = "Giro-Massi/2.0"
            osmdroidBasePath = File(filesDir, "osmdroid")
            osmdroidTileCache = File(filesDir, "osmdroid/tiles")
            tileFileSystemCacheMaxBytes = 300L * 1024 * 1024
        }
        setContent { GiroTheme { App(this) } }
        if (Store.d.cur != null) avviaServizio()
        Avvisi.controlla(null)
        apriFile(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        apriFile(intent)
    }

    /* un giro ricevuto (file .gpx) aperto con questa app */
    private fun apriFile(i: Intent?) {
        val u: android.net.Uri = when (i?.action) {
            Intent.ACTION_VIEW -> i.data
            Intent.ACTION_SEND -> @Suppress("DEPRECATION") (i.getParcelableExtra(Intent.EXTRA_STREAM) as? android.net.Uri)
            else -> null
        } ?: return
        i?.action = null
        lifecycleScope.launch {
            val g = Azioni.importaGpx(this@MainActivity, u)
            if (g == null) Ui.toast("Questo file non contiene un percorso")
            else { Store.navGiro = g; Ui.toast("📥 Giro ricevuto: «${g.mat}», ${f1(g.km())} km. Lo trovi nei giri passati e sulla mappa.") }
        }
    }

    /* posizione viva mentre la mappa è aperta, anche senza un giro in corso (25/12: "non vedi dove sei") */
    private var dopoPermesso: (() -> Unit)? = null
    private val permPos = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) dopoPermesso?.invoke() else Ui.toast("Senza il permesso della posizione non posso mostrarti dove sei")
        dopoPermesso = null
    }
    private var ascolto: android.location.LocationListener? = null
    @android.annotation.SuppressLint("MissingPermission")
    fun seguiPosizione(fn: (Pos) -> Unit) {
        val ok = listOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)
            .any { ContextCompat.checkSelfPermission(this, it) == android.content.pm.PackageManager.PERMISSION_GRANTED }
        if (!ok) {
            dopoPermesso = { seguiPosizione(fn) }
            permPos.launch(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)); return
        }
        fermaPosizione()
        val lm = getSystemService(android.location.LocationManager::class.java)
        val fonti = listOf(android.location.LocationManager.GPS_PROVIDER, android.location.LocationManager.NETWORK_PROVIDER)
        fonti.mapNotNull { p -> try { lm.getLastKnownLocation(p) } catch (_: Exception) { null } }.maxByOrNull { it.time }?.let { val p = Pos(it.latitude, it.longitude, it.accuracy.toInt()); Store.libera = p; fn(p) }
        val li = android.location.LocationListener { x -> val p = Pos(x.latitude, x.longitude, x.accuracy.toInt()); Store.libera = p; fn(p) }
        ascolto = li
        for (p in fonti) try { if (lm.isProviderEnabled(p)) lm.requestLocationUpdates(p, 3000L, 3f, li, mainLooper) } catch (_: Exception) {}
    }
    fun fermaPosizione() { ascolto?.let { try { getSystemService(android.location.LocationManager::class.java).removeUpdates(it) } catch (_: Exception) {} }; ascolto = null }

    fun avviaServizio() {
        try { ContextCompat.startForegroundService(this, Intent(this, GiroService::class.java)) } catch (_: Exception) {}
    }

    fun fermaServizio() {
        stopService(Intent(this, GiroService::class.java))
    }

    override fun onResume() {
        super.onResume()
        if (Store.d.cur != null) { avviaServizio(); Store.riprovaIndirizzi() }
    }
}
