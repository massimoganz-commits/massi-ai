package com.massi.anima

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebChromeClient
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.zip.ZipInputStream

class MainActivity : Activity() {
    private lateinit var web: WebView
    private val main = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var mp: MediaPlayer? = null
    private var labbra: Job? = null
    private var lavoro: Job? = null
    private var seq = 0
    private var rec: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private val modello get() = File(filesDir, "model.glb")
    private var sceltaFile: android.webkit.ValueCallback<Array<Uri>>? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Cervello.app = applicationContext
        Cervello.scalda()
        web = WebView(this)
        setContentView(web)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.mediaPlaybackRequiresUserGesture = false
        web.settings.setGeolocationEnabled(true)
        web.setBackgroundColor(0xFF2A1A17.toInt())
        web.webChromeClient = object : WebChromeClient() {
            override fun onGeolocationPermissionsShowPrompt(origin: String, cb: android.webkit.GeolocationPermissions.Callback) {
                if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), 4)
                cb.invoke(origin, true, true)
            }
            override fun onShowFileChooser(v: WebView, cb: android.webkit.ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
                sceltaFile?.onReceiveValue(null); sceltaFile = cb
                return try { startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "image/*" }, 8); true } catch (e: Exception) { sceltaFile = null; false }
            }
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? {
                val u = r.url; if (u.host != "anima.app") return null
                val p = u.path?.trimStart('/') ?: ""
                return try {
                    if (p == "model.glb") {
                        if (!modello.exists()) WebResourceResponse("text/plain", "utf-8", 404, "Not found", mapOf("Access-Control-Allow-Origin" to "*"), "".byteInputStream())
                        else WebResourceResponse("model/gltf-binary", null, 200, "OK", mapOf("Access-Control-Allow-Origin" to "*"), modello.inputStream())
                    } else {
                        val mime = when { p.endsWith(".js") -> "application/javascript"; p.endsWith(".html") -> "text/html"; p.endsWith(".css") -> "text/css"; else -> "application/octet-stream" }
                        WebResourceResponse(mime, "utf-8", assets.open("www/" + (p.ifBlank { "index.html" })))
                    }
                } catch (e: Exception) { null }
            }
        }
        web.addJavascriptInterface(Ponte(), "Anima")
        web.loadUrl("https://anima.app/index.html")
        tts = TextToSpeech(applicationContext) { s -> if (s == TextToSpeech.SUCCESS) tts?.language = Locale.ITALY }
    }

    private fun js(s: String) = runOnUiThread { try { web.evaluateJavascript(s, null) } catch (_: Exception) {} }
    private fun q(s: String) = JSONObject.quote(s)

    inner class Ponte {
        @JavascriptInterface fun haAvatar() = modello.exists() && modello.length() > 1000
        @JavascriptInterface fun scegliAvatar() = runOnUiThread {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "*/*" }, 7)
        }
        @JavascriptInterface fun invia(t: String) = runOnUiThread { domanda(t) }
        @JavascriptInterface fun dici(t: String) = runOnUiThread { parla(t, ++seq) }
        @JavascriptInterface fun ferma() = runOnUiThread { stop(); js("fine()") }
        @JavascriptInterface fun ascolta() = runOnUiThread { microfono() }
        @JavascriptInterface fun storico() = Cervello.storico().toString()
        @JavascriptInterface fun cancellaStorico() = Cervello.setOpt("storico", "[]")
        @JavascriptInterface fun opt(k: String) = Cervello.opt(k, if (k == "voce") "gemini" else "")
        @JavascriptInterface fun setOpt(k: String, v: String) = Cervello.setOpt(k, v)
        @JavascriptInterface fun fonte() = Cervello.ultimaFonte
        @JavascriptInterface fun salvaFoto(url: String) { main.launch { val ok = withContext(Dispatchers.IO) { salva(url) }; js("avviso(" + q(if (ok) "Foto salvata nella Galleria, cartella Anima" else "Non riesco a salvare la foto") + ")") } }
    }

    private fun salva(url: String): Boolean = try {
        val by = java.net.URL(url).openStream().use { it.readBytes() }
        val v = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "anima_" + System.currentTimeMillis() + ".jpg")
            put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (android.os.Build.VERSION.SDK_INT >= 29) put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Anima")
        }
        val u = contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v)!!
        contentResolver.openOutputStream(u)!!.use { it.write(by) }; true
    } catch (e: Exception) { android.util.Log.w("Anima", "salva foto: $e"); false }

    private fun domanda(t: String) {
        val testo = t.trim(); if (testo.isBlank()) return
        stop(); val my = ++seq
        js("stato('pensa')")
        lavoro = main.launch {
            val r = Cervello.chiedi(testo)
            if (my != seq) return@launch
            if (r == null) { js("risposta(${q("Scusa, adesso non riesco a pensare: controlla internet e riprova.")})"); js("fine()"); return@launch }
            Cervello.aggiungi("u", testo); Cervello.aggiungi("a", r)
            js("risposta(${q(r)})")
            parla(r, my)
        }
    }

    private fun parla(testo: String, my: Int) {
        if (my != seq) return
        js("stato('voce')")
        lavoro = main.launch {
            val f = withTimeoutOrNull(30000) { Cervello.voce(testo) }
            android.util.Log.w("Anima", "VOCE: " + (if (f == null) "NESSUNA" else Cervello.ultimaFonte))
            if (my != seq) return@launch
            if (f == null || !suona(f, my)) telefono(testo, my)
        }
    }

    private fun suona(f: File, my: Int): Boolean = try {
        val env = Cervello.inviluppo(f)
        try { mp?.release() } catch (_: Exception) {}
        val p = MediaPlayer().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            setDataSource(f.path); setOnCompletionListener { if (my == seq) { labbra?.cancel(); js("bocca(0)"); js("fine()"); dopoParlato() } }; prepare()
        }
        mp = p; p.start(); js("stato('parla')")
        labbra = main.launch {
            var sm = 0f
            while (isActive && mp === p) {
                val pos = try { p.currentPosition } catch (_: Exception) { break }
                val v = env.getOrElse(pos / 40) { 0f }; sm = sm * .45f + v * .55f
                js("bocca(" + "%.3f".format(Locale.US, if (sm > .05f) sm else 0f) + ")")
                delay(40)
            }
        }
        true
    } catch (e: Exception) { android.util.Log.w("Anima", "suona: $e"); false }

    /* solo se manca internet: voce del telefono */
    private fun telefono(testo: String, my: Int) {
        val t = tts
        if (t == null) { js("fine()"); return }
        js("stato('parla'); finta(true)")
        t.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) { if (my == seq) { js("finta(false); fine()"); runOnUiThread { dopoParlato() } } }
            @Deprecated("") override fun onError(id: String?) { js("finta(false); fine()") }
        })
        t.speak(Cervello.pulito(testo), TextToSpeech.QUEUE_FLUSH, null, "a$my")
    }

    private fun dopoParlato() { if (Cervello.opt("maniLibere") == "1") main.launch { delay(400); microfono() } }

    private fun stop() {
        seq++; lavoro?.cancel(); labbra?.cancel()
        try { mp?.stop() } catch (_: Exception) {}; try { mp?.release() } catch (_: Exception) {}; mp = null
        try { tts?.stop() } catch (_: Exception) {}
        js("bocca(0); finta(false)")
    }

    private fun microfono() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 3); return }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { js("avviso('Il riconoscimento vocale non è disponibile su questo telefono')"); return }
        stop()
        try { rec?.destroy() } catch (_: Exception) {}
        rec = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(p: Bundle?) { js("stato('ascolta')") }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(v: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(e: Int) { js("fine()"); if (e != SpeechRecognizer.ERROR_NO_MATCH && e != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) js("avviso('Non ti ho sentito bene, riprova')") }
                override fun onResults(r: Bundle?) {
                    val t = r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (t.isNullOrBlank()) { js("fine()"); return }
                    js("sentito(${q(t)})"); domanda(t)
                }
                override fun onPartialResults(r: Bundle?) { r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { js("parziale(${q(it)})") } }
                override fun onEvent(t: Int, p: Bundle?) {}
            })
            startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT"); putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            })
        }
    }

    override fun onRequestPermissionsResult(c: Int, p: Array<out String>, r: IntArray) {
        super.onRequestPermissionsResult(c, p, r)
        if (c == 3 && r.firstOrNull() == PackageManager.PERMISSION_GRANTED) microfono()
        if (c == 4 && r.firstOrNull() == PackageManager.PERMISSION_GRANTED) js("meteo()")
    }

    @Deprecated("") override fun onActivityResult(c: Int, res: Int, d: Intent?) {
        super.onActivityResult(c, res, d)
        if (c == 8) { sceltaFile?.onReceiveValue(if (res == RESULT_OK && d?.data != null) arrayOf(d.data!!) else null); sceltaFile = null; return }
        val u: Uri = d?.data ?: return
        if (c != 7 || res != RESULT_OK) return
        js("caricamento('Preparo Anima…')")
        main.launch {
            val ok = withContext(Dispatchers.IO) { importa(u) }
            if (ok) js("location.reload()") else js("avviso('Questo file non è l\\'avatar: scegli model.glb o avatar.zip')")
        }
    }

    /* accetta il .glb o lo .zip con dentro il .glb */
    private fun importa(u: Uri): Boolean = try {
        val tmp = File(filesDir, "nuovo.tmp")
        contentResolver.openInputStream(u)!!.use { inp ->
            val head = ByteArray(4); val bi = java.io.BufferedInputStream(inp); bi.mark(8); bi.read(head); bi.reset()
            if (head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()) {
                val z = ZipInputStream(bi); var ok = false
                while (true) { val e = z.nextEntry ?: break; if (e.name.lowercase().endsWith(".glb")) { tmp.outputStream().use { z.copyTo(it) }; ok = true; break } }
                if (!ok) throw Exception("niente glb nello zip")
            } else tmp.outputStream().use { bi.copyTo(it) }
        }
        val h = tmp.inputStream().use { val x = ByteArray(4); it.read(x); String(x) }
        if (h != "glTF" || tmp.length() < 10000) { tmp.delete(); false } else { tmp.renameTo(modello); true }
    } catch (e: Exception) { android.util.Log.w("Anima", "importa: $e"); false }

    override fun onPause() { super.onPause(); stop(); js("fine()") }
    override fun onDestroy() { super.onDestroy(); stop(); try { rec?.destroy() } catch (_: Exception) {}; tts?.shutdown() }
    @Deprecated("") override fun onBackPressed() { web.evaluateJavascript("indietro()") { if (it != "true") super.onBackPressed() } }
}
