package com.massi.differenziata

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import org.json.JSONTokener
import org.osmdroid.config.Configuration
import java.io.File

class MainActivity : ComponentActivity() {
    private var dopoPermesso: (() -> Unit)? = null
    private var dopoFoto: ((List<Uri>) -> Unit)? = null
    private var fotoUri: Uri? = null

    private val permPos = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.any { it }) dopoPermesso?.invoke() else Ui.toast("Serve il permesso della posizione")
        dopoPermesso = null
    }
    private val permNotif = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        Store.d.promemoria = ok; Store.salva(); Promemoria.programma(this)
        Ui.toast(if (ok) "🔔 Ogni sera alle 19:30 ti ricordo cosa esporre" else "Notifiche non permesse")
    }
    private val scatta = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = fotoUri; dopoFoto?.invoke(if (ok && u != null) listOf(u) else emptyList())
    }
    private val galleria = registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(4)) { l -> dopoFoto?.invoke(l) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        Configuration.getInstance().apply {
            load(this@MainActivity, getSharedPreferences("osm", MODE_PRIVATE))
            userAgentValue = "CasteggioPulita/2.0"
            osmdroidBasePath = File(filesDir, "osmdroid")
            osmdroidTileCache = File(filesDir, "osmdroid/tiles")
            tileFileSystemCacheMaxBytes = 300L * 1024 * 1024
        }
        setContent { Tema { App(this) } }
        if (Store.d.cur != null) avviaServizio()
        if (!Store.d.migrato) recuperaVecchia()
        apriLink(intent)
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); apriLink(intent) }

    /* link di una segnalazione (…/differenziata/?id=…) */
    private fun apriLink(i: Intent?) {
        val id = i?.data?.getQueryParameter("id") ?: return
        Store.aperta = id; Ui.tab = 1
    }

    fun posizione(fn: () -> Unit) {
        val ok = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (ok) fn() else { dopoPermesso = fn; permPos.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) }
    }

    /* ultima posizione nota (veloce), poi una fresca */
    @SuppressLint("MissingPermission")
    fun dovesono(fn: (Double, Double) -> Unit) = posizione {
        val lm = getSystemService(LocationManager::class.java)
        val l = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { p -> try { lm.getLastKnownLocation(p) } catch (_: Exception) { null } }.maxByOrNull { it.time }
        if (l != null) fn(l.latitude, l.longitude)
        val prov = if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) LocationManager.GPS_PROVIDER else LocationManager.NETWORK_PROVIDER
        try {
            if (Build.VERSION.SDK_INT >= 30) lm.getCurrentLocation(prov, null, mainExecutor) { x -> if (x != null) fn(x.latitude, x.longitude) else if (l == null) Ui.toast("Posizione non trovata: accendi il GPS") }
            else @Suppress("DEPRECATION") lm.requestSingleUpdate(prov, { x -> fn(x.latitude, x.longitude) }, mainLooper)
        } catch (_: Exception) { if (l == null) Ui.toast("Posizione non disponibile") }
    }

    /* posizione continua mentre la mappa è aperta: il punto blu si vede sempre */
    private var ascolto: android.location.LocationListener? = null
    @SuppressLint("MissingPermission")
    fun seguiPosizione(fn: (Double, Double) -> Unit) = posizione {
        fermaPosizione()
        val lm = getSystemService(LocationManager::class.java)
        val li = android.location.LocationListener { x -> fn(x.latitude, x.longitude) }
        ascolto = li
        for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) try {
            if (lm.isProviderEnabled(p)) lm.requestLocationUpdates(p, 3000L, 3f, li, mainLooper)
        } catch (_: Exception) {}
    }
    fun fermaPosizione() { ascolto?.let { try { getSystemService(LocationManager::class.java).removeUpdates(it) } catch (_: Exception) {} }; ascolto = null }

    fun iniziaGiro(nome: String) = posizione {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 9)
        Store.inizia(nome); avviaServizio()
        Ui.toast("▶ Registrazione partita: il percorso si disegna sulla mappa")
    }

    fun fermaGiro() {
        stopService(Intent(this, GiroService::class.java))
        val g = Store.ferma()
        if (g == null) Ui.toast("Percorso troppo corto, non salvato")
        else { Ui.toast("✅ Giro salvato: ${kmTxt(g.km)} km", "Vedi") { Store.mostraGiro = g; Ui.tab = 0 } }
    }

    fun avviaServizio() = try { ContextCompat.startForegroundService(this, Intent(this, GiroService::class.java)) } catch (_: Exception) {}

    fun foto(camera: Boolean, fn: (List<Uri>) -> Unit) {
        dopoFoto = fn
        try {
            if (camera) {
                val f = File(cacheDir, "foto-${System.currentTimeMillis()}.jpg")
                fotoUri = FileProvider.getUriForFile(this, "$packageName.files", f)
                scatta.launch(fotoUri!!)
            } else galleria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (_: Exception) { Ui.toast(if (camera) "Fotocamera non trovata" else "Galleria non disponibile") }
    }

    fun attivaPromemoria(on: Boolean) {
        if (!on) { Store.d.promemoria = false; Store.salva(); Promemoria.programma(this); Ui.toast("Promemoria spento"); return }
        if (Build.VERSION.SDK_INT >= 33) permNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
        else { Store.d.promemoria = true; Store.salva(); Promemoria.programma(this); Ui.toast("🔔 Ogni sera alle 19:30 ti ricordo cosa esporre") }
    }

    /* I giri della vecchia app (pagina web) sono nella memoria del browser interno: li porto qui una volta sola. */
    @SuppressLint("SetJavaScriptEnabled")
    private fun recuperaVecchia() {
        try {
            val w = WebView(this)
            w.settings.javaScriptEnabled = true
            w.settings.domStorageEnabled = true
            w.webViewClient = object : android.webkit.WebViewClient() {
                override fun onPageFinished(v: WebView, url: String?) {
                    v.evaluateJavascript("JSON.stringify([localStorage.getItem('cp-giri'),localStorage.getItem('cp-nome')])") { r ->
                        try {
                            val s = JSONTokener(r).nextValue() as? String
                            val a = org.json.JSONArray(s ?: "[]")
                            val n = Store.recupera(a.optString(0).takeIf { !a.isNull(0) }, a.optString(1).takeIf { !a.isNull(1) })
                            if (n > 0) Ui.toast("📥 Recuperati $n giri dalla vecchia app")
                        } catch (_: Exception) { Store.d.migrato = true; Store.salva() }
                        v.destroy()
                    }
                }
            }
            w.loadDataWithBaseURL(Rete.SITO, "<html></html>", "text/html", "utf-8", null)
        } catch (_: Exception) { Store.d.migrato = true; Store.salva() }
    }
}
