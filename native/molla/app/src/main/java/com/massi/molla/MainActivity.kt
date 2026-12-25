package com.massi.molla

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import android.webkit.ConsoleMessage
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
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.webkit.WebViewAssetLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/* Massi a molla: la pagina di massi-ai/molla tutta dentro l'APK (va senza internet), con la voce e il microfono del telefono */
class MainActivity : ComponentActivity() {
    private lateinit var web: WebView
    private lateinit var fondo: FrameLayout
    private var tts: TextToSpeech? = null
    private var pronto = false
    private val rete = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var dopoCam: ((Boolean) -> Unit)? = null
    private val cam = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> val f = dopoCam; dopoCam = null; f?.invoke(ok) }
    private fun conCamera(fn: (Boolean) -> Unit) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) fn(true)
        else { dopoCam = fn; cam.launch(Manifest.permission.CAMERA) }
    }
    /* chiamata in corso: schermo acceso, voce in vivavoce o all'orecchio, e la pagina non si ferma se si cambia app */
    private var inChiamata = false
    private fun chiamata(on: Boolean, viva: Boolean) {
        inChiamata = on; val f = android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        if (on) window.addFlags(f) else window.clearFlags(f)
        try {
            val a = getSystemService(android.media.AudioManager::class.java)
            a.mode = if (on) android.media.AudioManager.MODE_IN_COMMUNICATION else android.media.AudioManager.MODE_NORMAL
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                val cerca = if (viva) android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER else android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                val d = a.availableCommunicationDevices; val fuori = d.firstOrNull { it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO || it.type == android.media.AudioDeviceInfo.TYPE_BLE_HEADSET || it.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == android.media.AudioDeviceInfo.TYPE_USB_HEADSET }
                if (on) (fuori ?: d.firstOrNull { it.type == cerca })?.let { a.setCommunicationDevice(it) } else a.clearCommunicationDevice()
            } else @Suppress("DEPRECATION") { a.isSpeakerphoneOn = on && viva }
        } catch (e: Exception) { Log.w("Molla", "chiamata: ${e.javaClass.simpleName}") }
    }
    private fun scatta() {
        try {
            val d = java.io.File(cacheDir, "selfie"); d.deleteRecursively(); d.mkdirs()
            selfie = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.foto", java.io.File(d, "s${System.currentTimeMillis()}.jpg"))
            scatto.launch(selfie!!)
        } catch (e: Exception) { Log.w("Molla", "selfie: ${e.javaClass.simpleName}"); galleria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }
    }
    private var dopoMic: ((Boolean) -> Unit)? = null
    private val mic = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> dopoMic?.invoke(ok); dopoMic = null }
    /* posizione (chat) e notifiche degli amici */
    private var dopoPosto: ((Boolean) -> Unit)? = null
    private val posto = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { m -> dopoPosto?.invoke(m.values.any { it }); dopoPosto = null }
    private val avvisi = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> Log.w("Molla", "notifiche: $ok"); Guardia.imposta(applicationContext, true, casa) }
    private var daNotifica = false
    private fun chat(i: Intent?) { if (i?.getBooleanExtra("chat", false) == true) { i.removeExtra("chat"); daNotifica = true }; if (daNotifica && caricata) { daNotifica = false; web.evaluateJavascript("window.Chat&&Chat.daAvviso()", null) } }
    private var caricata = false
    private var dopoFoto: ValueCallback<Array<Uri>>? = null
    private val galleria = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> dopoFoto?.onReceiveValue(if (u == null) null else arrayOf(u)); dopoFoto = null }
    private var selfie: Uri? = null
    private val scatto = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok -> dopoFoto?.onReceiveValue(if (ok) selfie?.let { arrayOf(it) } else null); dopoFoto = null }
    private val casa = "https://massimoganz-commits.github.io/massi-ai/molla/"

    /* "Condividi" da YouTube o YouTube Music: la canzone arriva qui */
    private fun canzone(i: Intent?) {
        if (i?.action != Intent.ACTION_SEND) return
        val t = i.getStringExtra(Intent.EXTRA_TEXT) ?: return
        i.action = Intent.ACTION_MAIN
        web.postDelayed({ if (!isDestroyed) web.evaluateJavascript("window.mollaCanzone&&mollaCanzone(${JSONObject.quote(t.take(2000))})", null) }, 1500)
    }
    /** Schermo intero, se scelto nelle Opzioni. */
    override fun onWindowFocusChanged(si: Boolean) { super.onWindowFocusChanged(si); if (si) Pieno.applica(this) }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); canzone(intent); chat(intent) }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(applicationContext) { s -> runOnUiThread {
            pronto = s == TextToSpeech.SUCCESS
            Log.w("Molla", "voce del telefono pronta: $pronto")
            if (pronto) tts?.language = Locale.ITALY
        } }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = stato(id, "inizio")
            override fun onDone(id: String?) { if (id?.startsWith("f") == true) fileVoce(id, true) else stato(id, "fine") }
            @Deprecated("Deprecated in Java") override fun onError(id: String?) { if (id?.startsWith("f") == true) fileVoce(id, false) else stato(id, "fine") }
            override fun onError(id: String?, e: Int) { Log.w("Molla", "voce: errore $e"); if (id?.startsWith("f") == true) fileVoce(id, false) else stato(id, "fine") }
        })
        WindowCompat.setDecorFitsSystemWindows(window, false)
        web = WebView(this)
        fondo = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#F7B733")); addView(web, FrameLayout.LayoutParams(-1, -1)) }
        setContentView(fondo)
        ViewCompat.setOnApplyWindowInsetsListener(fondo) { v, i ->
            val b = i.getInsets(if (Pieno.acceso(this)) WindowInsetsCompat.Type.systemBars() else WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()); val k = i.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(b.left, b.top, b.right, maxOf(b.bottom, k.bottom)); WindowInsetsCompat.CONSUMED
        }
        val dentro = WebViewAssetLoader.Builder().setDomain("massimoganz-commits.github.io").addPathHandler("/massi-ai/molla/", WebViewAssetLoader.AssetsPathHandler(this)).build()
        web.setBackgroundColor(Color.parseColor("#F7B733"))
        web.settings.apply { javaScriptEnabled = true; domStorageEnabled = true; mediaPlaybackRequiresUserGesture = false; textZoom = 100 }
        web.addJavascriptInterface(Ponte(), "Nativo")
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? = dentro.shouldInterceptRequest(r.url)
            override fun onPageFinished(v: WebView, u: String) {
                canzone(intent); caricata = true; chat(intent)
                // solo sul telefono virtuale delle prove: entra in una stanza
                val sta = intent?.getStringExtra("provastanza")
                if (android.os.Build.HARDWARE == "ranchu" && sta != null && Regex("[A-Z0-9]{12}").matches(sta)) { intent?.removeExtra("provastanza"); v.evaluateJavascript("P.nomeA='Virtuale';Amici.entra('$sta')", null) }
                // solo per le prove: mette la faccia dell'icona, così si vede se il riconoscimento gira anche dentro l'app
                if (intent?.getBooleanExtra("provafoto", false) == true) { intent?.removeExtra("provafoto")
                    v.evaluateJavascript("(async()=>{const c=await apriFoto(await(await fetch('icon-512.png')).blob()),p=await trovaViso(c);if(!p)throw new Error('viso non trovato');await usa(c,p);const z=await sagoma(c,{x:0,y:0,l:512});console.error('PROVA FOTO ok '+z.width+' '+img.testa.naturalWidth+' '+await provaTesta())})().catch(e=>console.error('PROVA FOTO KO '+e.message))", null) }
            }
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                if (!r.isForMainFrame || r.url.toString().startsWith(casa)) return false   // il lettore di YouTube sta in un riquadro
                if (r.url.scheme == "https") try { startActivity(Intent(Intent.ACTION_VIEW, r.url)) } catch (_: Exception) {}
                return true
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(r: PermissionRequest) { runOnUiThread {
                if (r.origin.host != "massimoganz-commits.github.io" || (PermissionRequest.RESOURCE_AUDIO_CAPTURE !in r.resources && PermissionRequest.RESOURCE_VIDEO_CAPTURE !in r.resources)) { r.deny(); return@runOnUiThread }
                // videochiamata (chiamata.js): la telecamera si chiede solo quando serve
                if (PermissionRequest.RESOURCE_VIDEO_CAPTURE in r.resources) {
                    conCamera { ok -> if (!ok) r.deny() else if (PermissionRequest.RESOURCE_AUDIO_CAPTURE in r.resources) conMicrofono { m -> r.grant(if (m) arrayOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE, PermissionRequest.RESOURCE_AUDIO_CAPTURE) else arrayOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) } else r.grant(arrayOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) }
                    return@runOnUiThread
                }
                val poi = { ok: Boolean -> if (ok) r.grant(arrayOf(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) else r.deny() }
                if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) poi(true)
                else { dopoMic = poi; mic.launch(Manifest.permission.RECORD_AUDIO) }
            } }
            override fun onGeolocationPermissionsShowPrompt(o: String, cb: android.webkit.GeolocationPermissions.Callback) { runOnUiThread {
                if (Uri.parse(o).host != "massimoganz-commits.github.io") { cb.invoke(o, false, false); return@runOnUiThread }
                if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) cb.invoke(o, true, false)
                else { dopoPosto = { ok -> cb.invoke(o, ok, false) }; posto.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) }
            } }
            override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
                dopoFoto?.onReceiveValue(null); dopoFoto = cb
                // col permesso della telecamera nel manifesto, lo scatto lo vuole gia' concesso
                if (p.isCaptureEnabled) { conCamera { ok -> if (ok) scatta() else { dopoFoto?.onReceiveValue(null); dopoFoto = null } }; return true }
                galleria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)); return true
            }
            override fun onConsoleMessage(m: ConsoleMessage): Boolean { if (m.messageLevel() == ConsoleMessage.MessageLevel.ERROR) Log.w("Molla", "ERRORE pagina: ${m.message()} (${m.sourceId()}:${m.lineNumber()})"); return true }
        }
        onBackPressedDispatcher.addCallback(this) { web.evaluateJavascript("window.mollaIndietro?mollaIndietro():false") { if (it != "true") finish() } }
        Guardia.aperta(web)
        web.loadUrl(casa + "index.html")
    }

    /* live: un riconoscitore nuovo a ogni ascolto (riusarlo dà "occupato" dopo due o tre frasi) */
    private var orecchio: SpeechRecognizer? = null
    private fun sentito(t: String, err: String) { Log.w("Molla", "sentito: ${t.length} lettere $err"); if (!isDestroyed) web.evaluateJavascript("window.mollaSentito&&mollaSentito(${JSONObject.quote(t)},'$err')", null) }
    private fun viaOrecchio() { orecchio?.let { try { it.cancel(); it.destroy() } catch (_: Exception) {} }; orecchio = null }
    private fun conMicrofono(fn: (Boolean) -> Unit) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) fn(true)
        else { dopoMic = fn; mic.launch(Manifest.permission.RECORD_AUDIO) }
    }
    private fun ascolta() = conMicrofono { ok ->
        // solo per le prove: una frase passata da fuori, detta una volta sola al posto del microfono
        val prova = intent?.getStringExtra("prova")
        if (prova != null) { intent?.removeExtra("prova"); sentito(prova, ""); return@conMicrofono }
        if (!ok) { sentito("", "permesso"); return@conMicrofono }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { sentito("", "manca"); return@conMicrofono }
        viaOrecchio(); var finito = false
        val r = SpeechRecognizer.createSpeechRecognizer(this); orecchio = r
        fun fine(t: String, e: String) { if (finito || orecchio !== r) return; finito = true; web.post { if (orecchio === r) viaOrecchio(); sentito(t, e) } }
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(b: Bundle?) = fine(b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty(), "")
            override fun onError(e: Int) = fine("", when (e) { SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "no-speech"; SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "permesso"; else -> "errore$e" })
            override fun onPartialResults(b: Bundle?) {}
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(t: Int, p: Bundle?) {}
        })
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT"))
        web.postDelayed({ fine("", "no-speech") }, 25000)
    }

    /* in finestrella o a schermo diviso il pupazzo resta vivo anche quando si tocca l altra app */
    override fun onPause() { super.onPause(); giro++; tts?.stop(); viaOrecchio(); if (!isInMultiWindowMode && !inChiamata) web.onPause() }
    override fun onStop() { super.onStop(); if (!inChiamata) web.onPause() }
    override fun onStart() { super.onStart(); web.onResume(); Guardia.leggi(this) }
    override fun onResume() { super.onResume(); web.onResume() }
    override fun onDestroy() { Guardia.chiusa(web); rete.cancel(); viaOrecchio(); tts?.shutdown(); fondo.removeView(web); web.destroy(); super.onDestroy() }

    private var giro = 0
    private fun stato(id: String?, q: String) = runOnUiThread { if (id == "m$giro" && !isDestroyed) web.evaluateJavascript("window.mollaVoce&&mollaVoce('$q')", null) }
    private fun elenco(): List<Voice> = try { tts?.voices.orEmpty().filter { it.locale.language == "it" && !it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }.sortedBy { it.name } } catch (_: Exception) { emptyList() }

    inner class Ponte {
        @JavascriptInterface fun voci(): String = JSONArray(this@MainActivity.elenco().map { it.name }).toString()
        /* voci da scegliere (Microsoft, senza chiave): la pagina riceve l'mp3, o niente se non arriva */
        @JavascriptInterface fun voceNet(n: Int, t: String, voce: String, vel: String, tono: String) {
            if (!Regex("[A-Za-z-]{5,60}").matches(voce) || !Regex("[+-]\\d{1,2}%").matches(vel) || !Regex("[+-]\\d{1,2}Hz").matches(tono)) return
            rete.launch {
                val b = try { VoceEdge.mp3(t, voce, vel, tono) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { null }
                Log.w("Molla", "voce da internet: $voce ${b?.size ?: "niente " + VoceEdge.ultimoErrore}")
                val a = b?.let { android.util.Base64.encodeToString(it, android.util.Base64.NO_WRAP) }.orEmpty()
                runOnUiThread { if (!isDestroyed) web.evaluateJavascript("window.mollaNet&&mollaNet($n,'$a')", null) }
            }
        }
        @JavascriptInterface fun condividi(t: String) { runOnUiThread { try { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Condividi")) } catch (_: Exception) {} } }
        /* amici: restare collegati ad app chiusa, notifiche, file della chat */
        @JavascriptInterface fun chiamata(on: Boolean, viva: Boolean) { runOnUiThread { this@MainActivity.chiamata(on, viva) } }
        @JavascriptInterface fun notifica(t: String, x: String) = Guardia.notifica(applicationContext, t, x)
        @JavascriptInterface fun guardia(on: Boolean) { runOnUiThread {
            if (on && android.os.Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) { Guardia.imposta(applicationContext, true, casa); avvisi.launch(Manifest.permission.POST_NOTIFICATIONS) }
            else Guardia.imposta(applicationContext, on, casa)
        } }
        @JavascriptInterface fun batteria() { runOnUiThread { try { startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } catch (_: Exception) {} } }
        @JavascriptInterface fun salvaFile(nome: String, tipo: String, a: String): Boolean {
            if (!nomeBuono(nome) || android.os.Build.VERSION.SDK_INT < 29) return false
            return try {
                val u = contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, android.content.ContentValues().apply { put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, nome); put(android.provider.MediaStore.MediaColumns.MIME_TYPE, tipo) }) ?: return false
                contentResolver.openOutputStream(u)?.use { it.write(android.util.Base64.decode(a, android.util.Base64.NO_WRAP)) } != null
            } catch (e: Exception) { Log.w("Molla", "file: ${e.javaClass.simpleName}"); false }
        }
        @JavascriptInterface fun condividiFile(nome: String, tipo: String, a: String) {
            if (!nomeBuono(nome)) return
            try {
                val d = java.io.File(cacheDir, "selfie"); d.mkdirs(); val f = java.io.File(d, nome); f.writeBytes(android.util.Base64.decode(a, android.util.Base64.NO_WRAP))
                val u = androidx.core.content.FileProvider.getUriForFile(this@MainActivity, "$packageName.foto", f)
                val i = Intent(Intent.ACTION_SEND).setType(tipo).putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); i.clipData = android.content.ClipData.newRawUri(null, u)
                runOnUiThread { try { startActivity(Intent.createChooser(i, "Condividi")) } catch (_: Exception) {} }
            } catch (e: Exception) { Log.w("Molla", "file: ${e.javaClass.simpleName}") }
        }
        private fun nomeBuono(n: String) = Regex("[A-Za-z0-9_-]{1,60}\\.(jpg|webm|m4a|ogg|aac|bin)").matches(n)
        /* conversazione salvata come testo nella cartella Download */
        @JavascriptInterface fun pienoSu(): Boolean = Pieno.acceso(this@MainActivity)
        @JavascriptInterface fun pieno(si: Boolean) = runOnUiThread { Pieno.metti(this@MainActivity, si) }
        @JavascriptInterface fun salvaTesto(nome: String, t: String): Boolean {
            if (!Regex("[A-Za-z0-9_-]{1,60}\\.txt").matches(nome) || android.os.Build.VERSION.SDK_INT < 29) return false
            return try {
                val u = contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, android.content.ContentValues().apply { put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, nome); put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "text/plain") }) ?: return false
                contentResolver.openOutputStream(u)?.use { it.write(t.toByteArray()) } != null
            } catch (e: Exception) { Log.w("Molla", "testo: ${e.javaClass.simpleName}"); false }
        }
        @JavascriptInterface fun ascolta() { runOnUiThread { this@MainActivity.ascolta() } }
        @JavascriptInterface fun nonAscoltare() { runOnUiThread { viaOrecchio() } }
        @JavascriptInterface fun zitto() { runOnUiThread { giro++; tts?.stop() } }
        @JavascriptInterface fun parla(t: String, tono: Float, vel: Float, vol: Float, nome: String) { runOnUiThread {
            giro++
            val v = elenco(); val m = tts
            if (!pronto || m == null) { stato("m$giro", "fine"); return@runOnUiThread }
            impostaVoce(m, v, tono, vel, nome)
            m.speak(t, TextToSpeech.QUEUE_FLUSH, Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, vol) }, "m$giro")
        } }
        /* mentre si registra: la voce del telefono in un file, così la pagina la suona e finisce nel video */
        @JavascriptInterface fun voceFile(n: Int, t: String, tono: Float, vel: Float, nome: String) { runOnUiThread {
            giro++
            val v = elenco(); val m = tts
            if (!pronto || m == null) { rispondiFile(n, ""); return@runOnUiThread }
            impostaVoce(m, v, tono, vel, nome)
            val f = java.io.File(cacheDir, "voce$n.wav")
            if (m.synthesizeToFile(t, Bundle(), f, "f$n") != TextToSpeech.SUCCESS) rispondiFile(n, "")
        } }
        /* il video registrato arriva a pezzi */
        @JavascriptInterface fun filmPezzo(primo: Boolean, a: String): Boolean = try {
            val d = java.io.File(cacheDir, "video"); if (primo) { d.deleteRecursively(); d.mkdirs() }
            java.io.FileOutputStream(java.io.File(d, "grezzo"), !primo).use { it.write(android.util.Base64.decode(a, android.util.Base64.NO_WRAP)) }; true
        } catch (e: Exception) { Log.w("Molla", "video: ${e.javaClass.simpleName}"); false }
        @JavascriptInterface fun filmFatto(nome: String, che: String) {
            if (!Regex("[A-Za-z0-9_-]{1,60}\\.(mp4|webm)").matches(nome)) return
            rete.launch {
                try {
                    val f = Filmato.pronto(java.io.File(cacheDir, "video"), nome)
                    if (che == "condividi" || android.os.Build.VERSION.SDK_INT < 29) runOnUiThread { if (!isDestroyed) mandaFilm(f) }
                    else { Filmato.inGalleria(this@MainActivity, f); Log.w("Molla", "video in galleria: ${f.length()}"); film("Scaricato: lo trovi in Galleria, cartella Massi a molla") }
                } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { Log.w("Molla", "video: $e"); film("Non riesco a salvarlo. Controlla lo spazio libero sul telefono.") }
            }
        }
    }
    private fun film(t: String) = runOnUiThread { if (!isDestroyed) web.evaluateJavascript("window.mollaFilm&&mollaFilm(${JSONObject.quote(t)})", null) }
    private fun mandaFilm(f: java.io.File) {
        val u = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.foto", f)
        val i = Intent(Intent.ACTION_SEND).setType(if (f.extension == "mp4") "video/mp4" else "video/webm").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        i.clipData = android.content.ClipData.newRawUri(null, u)
        try { startActivity(Intent.createChooser(i, "Condividi")) } catch (_: Exception) {}
    }
    private fun rispondiFile(n: Int, a: String) = runOnUiThread { if (!isDestroyed) web.evaluateJavascript("window.mollaFile&&mollaFile($n,'$a')", null) }
    private fun fileVoce(id: String, ok: Boolean) {
        val n = id.drop(1).toIntOrNull() ?: return; val f = java.io.File(cacheDir, "voce$n.wav")
        val a = try { if (ok) android.util.Base64.encodeToString(f.readBytes(), android.util.Base64.NO_WRAP) else "" } catch (_: Exception) { "" }
        f.delete(); rispondiFile(n, a)
    }
    private fun impostaVoce(m: TextToSpeech, v: List<Voice>, tono: Float, vel: Float, nome: String) {
            /* senza scelta: la prima voce da uomo (itc, itd), poi quella che c'è */
            val buone = listOf("-itc", "-itd")
            (v.find { it.name == nome } ?: buone.firstNotNullOfOrNull { b -> v.find { b in it.name } } ?: v.firstOrNull())?.let { m.voice = it }
            m.setPitch(tono); m.setSpeechRate(vel)
    }
}
