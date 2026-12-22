package com.massi.codice

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/**
 * Prova automatica dell'app scritta dall'agente: la apre in una WebView nascosta,
 * preme ogni tasto e raccoglie errori JavaScript e file mancanti.
 * I dati salvati (localStorage) tornano com'erano, alert/confirm non bloccano, i moduli non partono.
 */
object Verifica {
    private const val PROVA_TASTI = """(function(){
var e=[],ls={};
try{for(var i=0;i<localStorage.length;i++){var k=localStorage.key(i);ls[k]=localStorage.getItem(k);}}catch(x){}
window.alert=function(){};window.confirm=function(){return false};window.prompt=function(){return null};
document.addEventListener('submit',function(ev){ev.preventDefault()},true);
var bs=document.querySelectorAll('button,[onclick],input[type=button],input[type=submit]');
for(var i=0;i<bs.length&&i<40;i++){try{bs[i].click()}catch(x){e.push('tasto "'+((bs[i].innerText||bs[i].value||bs[i].id||'')+'').trim().slice(0,30)+'": '+x.message)}}
setTimeout(function(){try{localStorage.clear();for(var k in ls)localStorage.setItem(k,ls[k]);}catch(x){}},1200);
return JSON.stringify({tasti:bs.length,errori:e});})()"""

    /** Nella prova nascosta fotocamera, microfono e posizione sono finti: i tasti si provano lo stesso, senza chiedere permessi. */
    private const val FINTI = """(function(){if(window.__finti)return;window.__finti=1;
var md=navigator.mediaDevices;if(!md){md={};try{Object.defineProperty(navigator,'mediaDevices',{value:md})}catch(x){}}
md.getUserMedia=async function(q){var t=[];q=q||{};
if(q.video){var c=document.createElement('canvas');c.width=640;c.height=480;var g=c.getContext('2d'),n=0;var f=function(){g.fillStyle='hsl('+(n++*9%360)+',60%,50%)';g.fillRect(0,0,640,480)};f();setInterval(f,200);t=t.concat(c.captureStream(5).getTracks())}
if(q.audio){var a=new AudioContext(),d=a.createMediaStreamDestination(),o=a.createOscillator();o.connect(d);o.start();t=t.concat(d.stream.getTracks())}
return new MediaStream(t)};
var p=function(){return{coords:{latitude:41.8902,longitude:12.4922,accuracy:12,altitude:null,altitudeAccuracy:null,heading:null,speed:null},timestamp:Date.now()}};
if(navigator.geolocation){navigator.geolocation.getCurrentPosition=function(s){setTimeout(function(){s(p())},50)};navigator.geolocation.watchPosition=function(s){setTimeout(function(){s(p())},50);return 1};navigator.geolocation.clearWatch=function(){}}
})()"""
    // errori che dipendono dalla prova (permesso negato, niente fotocamera), non dal codice dell'app
    private val DELLA_PROVA = Regex("NotAllowedError|PermissionDenied|Permission denied|NotFoundError: Requested device|NotReadableError|AudioContext was not allowed", RegexOption.IGNORE_CASE)

    @SuppressLint("SetJavaScriptEnabled")
    @Suppress("DEPRECATION")
    suspend fun prova(c: Context, p: File): List<String> = withContext(Dispatchers.Main) {
        val idx = File(p, "index.html")
        if (!idx.exists()) return@withContext listOf("manca il file index.html (l'anteprima e l'APK partono da lì)")
        val err = mutableListOf<String>()
        val file = p.walkTopDown().onEnter { !it.name.startsWith(".") || it == p }.filter { it.isFile && !it.name.startsWith(".") && it.length() < 400_000 }.toList()
        file.filter { it.extension.lowercase() in setOf("html", "htm", "css", "js", "mjs", "json") }.forEach { f ->
            Controllo.rotto(f.name, f.readText())?.let { err += "${f.name}: $it" }
        }
        // file scritti ma mai collegati alla pagina: i tasti non farebbero niente
        val pagina = idx.readText()
        for (n in listOf("script.js", "style.css")) if (File(p, n).isFile && n !in pagina && file.none { it.extension == "js" && n in it.readText() }) err += "index.html non usa $n: va collegato"
        val caricata = CompletableDeferred<Unit>()
        val w = WebView(c)
        try {
            w.settings.javaScriptEnabled = true; w.settings.domStorageEnabled = true
            w.settings.allowFileAccess = true; w.settings.allowFileAccessFromFileURLs = true
            w.layout(0, 0, 1080, 2000)   // misure di un telefono: anche i giochi su canvas partono
            w.webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(m: ConsoleMessage): Boolean {
                    if (m.messageLevel() == ConsoleMessage.MessageLevel.ERROR) err += "${m.sourceId().substringAfterLast('/')} riga ${m.lineNumber()}: ${m.message()}"
                    return true
                }
            }
            w.webViewClient = object : WebViewClient() {
                override fun onPageStarted(v: WebView, u: String?, f: android.graphics.Bitmap?) { v.evaluateJavascript(FINTI, null) }
                override fun onPageFinished(v: WebView, u: String) { v.evaluateJavascript(FINTI, null); caricata.complete(Unit) }
                // se il motore web si chiude (memoria) non deve chiudere anche Codice
                override fun onRenderProcessGone(v: WebView, d: android.webkit.RenderProcessGoneDetail): Boolean {
                    err += "il motore web si è chiuso durante la prova (memoria piena?)"; caricata.complete(Unit); return true
                }
                override fun onReceivedError(v: WebView, r: WebResourceRequest, e: WebResourceError) {
                    if (r.url.scheme == "file") err += "file non trovato: ${r.url.lastPathSegment}"
                }
            }
            w.loadUrl("file://" + idx.path)
            withTimeoutOrNull(10000) { caricata.await() } ?: err.add("la pagina non finisce di caricarsi")
            delay(1500)
            // sintassi di ogni file JavaScript (anche se la pagina non lo carica)
            for (f in file.filter { it.extension.lowercase() == "js" }) {
                val t = f.readText()
                if (Regex("(?m)^\\s*(import|export)\\b").containsMatchIn(t) || "await" in t) continue
                val s = CompletableDeferred<String>()
                w.evaluateJavascript("(function(){try{new Function(" + org.json.JSONObject.quote(t) + ");return ''}catch(e){return e instanceof SyntaxError?e.message:''}})()") { s.complete(it ?: "") }
                val m = withTimeoutOrNull(4000) { s.await() }?.trim('"') ?: ""
                if (m.isNotBlank() && m != "null" && err.none { f.name in it && "SyntaxError" in it }) err += "${f.name}: errore di sintassi: $m"
            }
            val vuota = CompletableDeferred<String>()
            w.evaluateJavascript("(function(){var b=document.body;return !b||(!b.innerText.trim()&&!b.querySelector('canvas,svg,img,video,button,input,textarea,select'))})()") { vuota.complete(it ?: "") }
            if (withTimeoutOrNull(4000) { vuota.await() } == "true") err += "la pagina è vuota: non si vede niente"
            val esito = CompletableDeferred<String>()
            w.evaluateJavascript(PROVA_TASTI) { esito.complete(it ?: "") }
            val r = withTimeoutOrNull(6000) { esito.await() }
            if (r == null) err += "premendo i tasti la pagina si blocca (ciclo infinito?)"
            else try {
                val j = org.json.JSONObject(org.json.JSONTokener(r).nextValue() as String)
                j.optJSONArray("errori")?.let { a -> for (i in 0 until a.length()) err += a.getString(i) }
            } catch (_: Exception) {}
            delay(1500)   // errori che arrivano dopo un tocco (timer, animazioni)
        } finally { w.destroy() }
        err.filterNot { DELLA_PROVA.containsMatchIn(it) }.distinct().take(15)
    }

    /** Tasti, id e funzioni di un file: servono a vedere se una modifica ha tolto qualcosa. */
    fun elementi(t: String): Set<String> {
        val s = mutableSetOf<String>()
        Regex("""\bid\s*=\s*["']([\w-]+)["']""").findAll(t).forEach { s += "id \"${it.groupValues[1]}\"" }
        Regex("""function\s+([A-Za-z_$][\w$]*)""").findAll(t).forEach { s += "funzione ${it.groupValues[1]}" }
        Regex("""<button[^>]*>([^<]{1,40})<""").findAll(t).forEach { b -> b.groupValues[1].trim().takeIf { it.isNotBlank() }?.let { s += "tasto \"$it\"" } }
        return s
    }
}
