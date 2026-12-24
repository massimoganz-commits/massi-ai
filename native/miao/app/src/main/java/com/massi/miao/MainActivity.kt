package com.massi.miao

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Base64
import android.util.Log
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebViewAssetLoader
import org.json.JSONObject
import java.io.File

/* Miao: la stessa pagina del sito, tutta dentro l'APK (funziona senza internet), più quello che sa fare solo il telefono:
   avvisi, voce, scrittura dei vocali, condivisione, schermo intero. L'indirizzo è quello del sito, così i dati di prima restano. */
class MainActivity : ComponentActivity() {
    private lateinit var web: WebView
    private lateinit var fondo: FrameLayout
    private var pieno = false
    private var dopoFoto: ValueCallback<Array<Uri>>? = null
    private var dopoMic: ((Boolean) -> Unit)? = null
    private var fotoUri: Uri? = null
    private val casa = "https://massimoganz-commits.github.io/massi-ai/miao/"

    private fun foto(u: Uri?) { dopoFoto?.onReceiveValue(if (u == null) null else arrayOf(u)); dopoFoto = null }
    private val scatta = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok -> foto(if (ok) fotoUri else null) }
    private val galleria = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> foto(u) }
    private val mic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> dopoMic?.invoke(ok); dopoMic = null }
    private val notif = registerForActivityResult(ActivityResultContracts.RequestPermission()) { Avvisi.programma() }
    private val dettatura = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> testo(r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: "") }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this); Voce.init(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WebView.setWebContentsDebuggingEnabled(Build.HARDWARE in listOf("ranchu", "goldfish"))   // solo sul telefono virtuale delle prove
        web = WebView(this)
        fondo = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#1D1A3D")); addView(web, FrameLayout.LayoutParams(-1, -1)) }
        setContentView(fondo)
        ViewCompat.setOnApplyWindowInsetsListener(fondo) { v, i ->
            val b = i.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()); val k = i.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(b.left, b.top, b.right, maxOf(b.bottom, k.bottom)); WindowInsetsCompat.CONSUMED
        }
        val dentro = WebViewAssetLoader.Builder().setDomain("massimoganz-commits.github.io").addPathHandler("/massi-ai/miao/", WebViewAssetLoader.AssetsPathHandler(this)).build()
        web.setBackgroundColor(Color.parseColor("#1D1A3D"))
        web.settings.apply { javaScriptEnabled = true; domStorageEnabled = true; mediaPlaybackRequiresUserGesture = false; textZoom = 100 }
        web.addJavascriptInterface(Ponte(), "Nativo")
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? = dentro.shouldInterceptRequest(r.url)
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                if (r.url.toString().startsWith(casa)) return false
                try { startActivity(Intent(Intent.ACTION_VIEW, r.url)) } catch (_: Exception) {}
                return true
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(r: PermissionRequest) { runOnUiThread {
                if (r.origin.host != "massimoganz-commits.github.io" || PermissionRequest.RESOURCE_AUDIO_CAPTURE !in r.resources) { r.deny(); return@runOnUiThread }
                conMicrofono { ok -> if (ok) r.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) else r.deny() }
            } }
            override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
                dopoFoto?.onReceiveValue(null); dopoFoto = cb
                if (p.isCaptureEnabled) {
                    val u = FileProvider.getUriForFile(this@MainActivity, "$packageName.files", File(cacheDir, "gatto.jpg")); fotoUri = u
                    try { scatta.launch(u) } catch (_: ActivityNotFoundException) { galleria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                } else galleria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                return true
            }
            override fun onConsoleMessage(m: android.webkit.ConsoleMessage): Boolean { if (m.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.ERROR) Log.w("Miao", "pagina: ${m.message()} (${m.sourceId()}:${m.lineNumber()})"); return true }
        }
        onBackPressedDispatcher.addCallback(this) { web.evaluateJavascript("!!(window.miaoIndietro&&miaoIndietro())") { r -> if (r != "true") finish() } }   // chiude il gioco aperto, altrimenti esce
        web.loadUrl(casa + "index.html")
        Avvisi.programma()
        if (Build.VERSION.SDK_INT >= 33 && !Avvisi.permesso()) notif.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onPause() { super.onPause(); Voce.zitto(); web.onPause() }
    override fun onResume() { super.onResume(); web.onResume() }
    override fun onDestroy() { ascoltatore?.destroy(); fondo.removeView(web); web.destroy(); super.onDestroy() }

    private fun conMicrofono(fn: (Boolean) -> Unit) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) fn(true)
        else { dopoMic = fn; mic.launch(Manifest.permission.RECORD_AUDIO) }
    }

    private fun testo(t: String) = runOnUiThread { Log.w("Miao", "scritto: ${t.length} lettere"); web.evaluateJavascript("window.miaoTesto&&miaoTesto(${JSONObject.quote(t)})", null) }

    /* il vocale già registrato passa al riconoscitore del telefono, così microfono e scrittura non si danno fastidio (Android 13+) */
    private var ascoltatore: SpeechRecognizer? = null
    private fun trascrivi(pcm: ByteArray) {
        if (Build.VERSION.SDK_INT < 33 || !SpeechRecognizer.isRecognitionAvailable(this)) { testo(""); return }
        ascoltatore?.destroy()
        val pezzi = StringBuilder(); var finito = false; var ultimo = ""
        fun fine(perche: String) { if (finito) return; finito = true; Log.w("Miao", "vocale: $perche"); testo(pezzi.toString().trim().ifBlank { ultimo }) }
        fun leggi(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
        val tubo = ParcelFileDescriptor.createPipe()
        val r = SpeechRecognizer.createSpeechRecognizer(this); ascoltatore = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(b: Bundle?) { leggi(b).let { if (it.isNotBlank() && it !in pezzi) pezzi.append(it).append(' ') }; fine("finito") }
            override fun onSegmentResults(b: Bundle) { leggi(b).let { if (it.isNotBlank()) pezzi.append(it).append(' ') }; ultimo = "" }
            override fun onEndOfSegmentedSession() = fine("finito a pezzi")
            override fun onPartialResults(b: Bundle?) { leggi(b).let { if (it.isNotBlank()) ultimo = it } }
            override fun onError(e: Int) = fine("errore $e")
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(t: Int, p: Bundle?) {}
        })
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, tubo[0]).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
            .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, android.media.AudioFormat.ENCODING_PCM_16BIT).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, 16000)
            .putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_AUDIO_SOURCE))
        Thread { try { ParcelFileDescriptor.AutoCloseOutputStream(tubo[1]).use { it.write(pcm) } } catch (e: Exception) { Log.w("Miao", "vocale: $e") } }.start()
        web.postDelayed({ fine("tempo scaduto") }, 27000)
    }

    inner class Ponte {
        @JavascriptInterface fun dati(): String = Store.testo()
        @JavascriptInterface fun salva(s: String) { runOnUiThread { if (Store.carica(s)) Avvisi.programma() } }
        @JavascriptInterface fun parla(t: String) { runOnUiThread { Voce.parla(t) } }
        @JavascriptInterface fun condividi(t: String) { runOnUiThread { try { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Condividi")) } catch (_: Exception) {} } }
        @JavascriptInterface fun trascrivi(b64: String) { val b = Base64.decode(b64, Base64.DEFAULT); runOnUiThread { try { this@MainActivity.trascrivi(b) } catch (e: Exception) { Log.w("Miao", "vocale: $e"); testo("") } } }
        @JavascriptInterface fun detta() { runOnUiThread { try { dettatura.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT").putExtra(RecognizerIntent.EXTRA_PROMPT, "Racconta com'è andata")) } catch (_: Exception) { testo("") } } }
        /* giochi per i gatti: niente barre e schermo sempre acceso */
        @JavascriptInterface fun pieno(si: Boolean) { runOnUiThread {
            if (pieno == si) return@runOnUiThread; pieno = si
            val c = WindowInsetsControllerCompat(window, web); c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (si) { c.hide(WindowInsetsCompat.Type.systemBars()); window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) } else { c.show(WindowInsetsCompat.Type.systemBars()); window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
        } }
    }
}
