package com.massi.miao

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableIntStateOf
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.json.JSONTokener
import java.io.File

class MainActivity : ComponentActivity() {
    val tab = mutableIntStateOf(0)
    private var dopoFoto: ((Uri?) -> Unit)? = null
    private var dopoMic: ((Boolean) -> Unit)? = null
    private var fotoUri: Uri? = null

    private val scatta = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok -> dopoFoto?.invoke(if (ok) fotoUri else null) }
    private val galleria = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> dopoFoto?.invoke(u) }
    private val mic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> dopoMic?.invoke(ok) }
    private val notif = registerForActivityResult(ActivityResultContracts.RequestPermission()) { Avvisi.programma() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        Voce.init(this)
        intent?.getIntExtra("tab", -1)?.takeIf { it >= 0 }?.let { tab.intValue = it }
        setContent { Tema { App(this) } }
        if (Store.d.migrato != true) recuperaVecchia()
        Avvisi.programma()
        if (Build.VERSION.SDK_INT >= 33 && !Avvisi.permesso()) notif.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getIntExtra("tab", -1).takeIf { it >= 0 }?.let { tab.intValue = it }
    }

    override fun onResume() { super.onResume(); Store.ver.intValue++ }
    override fun onPause() { super.onPause(); Ascolto.ferma = true; Voce.zitto() }

    /* la vecchia app (pagina web nell'APK) teneva i dati nella memoria del browser: li porto qui una volta */
    @SuppressLint("SetJavaScriptEnabled")
    private fun recuperaVecchia() {
        try {
            val w = WebView(this)
            w.settings.javaScriptEnabled = true; w.settings.domStorageEnabled = true
            w.webViewClient = object : android.webkit.WebViewClient() {
                override fun onPageFinished(v: WebView, url: String?) {
                    v.evaluateJavascript("localStorage.getItem('miao-v1')") { r ->
                        try {
                            val s = JSONTokener(r).nextValue() as? String
                            if (!s.isNullOrBlank() && Store.carica(s)) Ui.toast("📥 Recuperati i dati della vecchia Miao")
                        } catch (_: Exception) {}
                        Store.d.migrato = true; Store.salva(); v.destroy()
                    }
                }
            }
            w.loadDataWithBaseURL("https://massimoganz-commits.github.io/massi-ai/miao/", "<html></html>", "text/html", "utf-8", null)
        } catch (_: Exception) { Store.d.migrato = true; Store.salva() }
    }

    fun conMicrofono(fn: () -> Unit) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) fn()
        else { dopoMic = { ok -> if (ok) fn() else Ui.toast("Mi serve il microfono per sentire il miagolio") }; mic.launch(Manifest.permission.RECORD_AUDIO) }
    }

    fun foto(camera: Boolean, fn: (Uri?) -> Unit) {
        dopoFoto = fn
        if (camera) {
            fotoUri = FileProvider.getUriForFile(this, "$packageName.files", File(cacheDir, "gatto.jpg"))
            try { scatta.launch(fotoUri!!) } catch (_: ActivityNotFoundException) { Ui.toast("Fotocamera non trovata") }
        } else galleria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun condividi(t: String) {
        try { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Condividi")) } catch (_: Exception) {}
    }

    fun lancia(fn: suspend () -> Unit) { lifecycleScope.launch { fn() } }
}
