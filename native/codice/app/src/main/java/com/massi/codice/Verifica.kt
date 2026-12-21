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

    @SuppressLint("SetJavaScriptEnabled")
    @Suppress("DEPRECATION")
    suspend fun prova(c: Context, p: File): List<String> = withContext(Dispatchers.Main) {
        val idx = File(p, "index.html")
        if (!idx.exists()) return@withContext listOf("manca il file index.html (l'anteprima e l'APK partono da lì)")
        val err = mutableListOf<String>()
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
                override fun onPageFinished(v: WebView, u: String) { caricata.complete(Unit) }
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
        err.distinct().take(15)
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
