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
