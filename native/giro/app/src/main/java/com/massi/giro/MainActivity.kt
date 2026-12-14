package com.massi.giro

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
import org.osmdroid.config.Configuration
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        Configuration.getInstance().apply {
            load(this@MainActivity, getSharedPreferences("osm", MODE_PRIVATE))
            userAgentValue = "Giro-Massi/2.0"
            osmdroidBasePath = File(filesDir, "osmdroid")
            osmdroidTileCache = File(filesDir, "osmdroid/tiles")
            tileFileSystemCacheMaxBytes = 300L * 1024 * 1024
        }
        setContent { GiroTheme { App(this) } }
        if (Store.d.cur != null) avviaServizio()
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
