package com.massi.melodia

import android.Manifest
import android.annotation.SuppressLint
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    val importa = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { l -> if (l.isNotEmpty()) FileAudio.importa(this, l) }
    private val permesso = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this); Lettore.app = applicationContext
        setContent { Tema { App(this) } }
        if (!Store.migrato) recuperaVecchia()
        if (Build.VERSION.SDK_INT >= 33 && !Store.p.getBoolean("chiesto", false)) {
            Store.p.edit().putBoolean("chiesto", true).apply(); permesso.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onResume() { super.onResume(); Store.ver.intValue++ }

    /* Le canzoni della vecchia Melodia (pagina web dentro l'APK) sono nella memoria del browser interno:
       le leggo una volta sola, una per una, e le porto qui insieme alle impostazioni. */
    private var web: WebView? = null
    private var recuperate = 0

    inner class Ponte {
        @JavascriptInterface fun prefs(j: String) {
            try {
                val o = JSONObject(j)
                fun s(k: String) = o.optString(k).takeIf { it.isNotBlank() && it != "null" }
                fun js(k: String): Any? = s(k)?.let { try { org.json.JSONTokener(it).nextValue() } catch (_: Exception) { null } }
                (js("tok") as? String)?.let { if (it.isNotBlank()) Store.tok = it }
                (js("pcode") as? String)?.let { if (it.isNotBlank()) Store.pcode = it }
                (js("pcred") as? Number)?.let { Store.pcred = it.toInt() }
                (js("eng") as? String)?.let { Store.eng = it }
                (js("rep") as? Boolean)?.let { Store.rep = it }
                (js("lang") as? Number)?.let { Store.li = it.toInt() }
                (js("sel") as? JSONObject)?.let { sl -> sl.optString("gn").takeIf { it.isNotBlank() }?.let { Store.gn = it }; if (sl.has("v")) Store.vi = sl.optInt("v"); if (sl.has("d")) Store.di = sl.optInt("d") }
                (js("grec") as? org.json.JSONArray)?.let { a -> Store.grec = (0 until a.length()).map { a.optString(it) } }
            } catch (e: Exception) { Log.w("Melodia", "recupero prefs: $e") }
        }
        @JavascriptInterface fun song(meta: String, dataUrl: String) {
            try {
                val o = JSONObject(meta)
                val id = o.optString("id"); if (id.isBlank() || Store.trova(id) != null) return
                val mime = dataUrl.substringAfter("data:").substringBefore(";").ifBlank { "audio/wav" }
                val b = Base64.decode(dataUrl.substringAfter(","), Base64.DEFAULT); if (b.size < 1000) return
                val file = Store.salvaAudio(id, b, mime)
                val s = Song(id, o.optLong("t"), o.optString("title", "Canzone"), o.optString("lyrics"), o.optString("genre"), o.optString("voice"),
                    o.optString("lang"), o.optInt("dur"), o.optString("desc"), file, mime)
                Handler(Looper.getMainLooper()).post { Store.aggiungi(s) }
                recuperate++
            } catch (e: Exception) { Log.w("Melodia", "recupero canzone: $e") }
        }
        @JavascriptInterface fun fine(n: Int) {
            Handler(Looper.getMainLooper()).post {
                Log.w("Melodia", "recupero finito: $recuperate di $n")
                if (recuperate > 0) Ui.toast("📥 Recuperate $recuperate canzoni della vecchia Melodia")
                Store.migrato = true; Store.ver.intValue++
                try { web?.destroy() } catch (_: Exception) {}; web = null
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    private fun recuperaVecchia() {
        try {
            val w = WebView(this); web = w
            w.settings.javaScriptEnabled = true; w.settings.domStorageEnabled = true
            w.addJavascriptInterface(Ponte(), "M")
            w.webViewClient = object : WebViewClient() {
                override fun onPageFinished(v: WebView, url: String?) { v.evaluateJavascript(JS, null) }
            }
            w.loadDataWithBaseURL("https://massimoganz-commits.github.io/massi-ai/melodia/", "<html></html>", "text/html", "utf-8", null)
        } catch (e: Exception) { Log.w("Melodia", "recupero: $e"); Store.migrato = true }
    }

    companion object {
        const val JS = """(async()=>{let n=0;try{const P={};for(const k of ['tok','sel','lang','pcode','pcred','eng','rep','grec'])P[k]=localStorage.getItem('melodia.'+k);M.prefs(JSON.stringify(P));
const db=await new Promise(r=>{try{const q=indexedDB.open('melodia');q.onupgradeneeded=()=>{try{q.result.createObjectStore('songs',{keyPath:'id'})}catch(e){}};q.onsuccess=()=>r(q.result);q.onerror=()=>r(null)}catch(e){r(null)}});
if(db&&db.objectStoreNames.contains('songs')){const keys=await new Promise(r=>{const q=db.transaction('songs','readonly').objectStore('songs').getAllKeys();q.onsuccess=()=>r(q.result||[]);q.onerror=()=>r([])});n=keys.length;
for(const k of keys){try{const s=await new Promise(r=>{const q=db.transaction('songs','readonly').objectStore('songs').get(k);q.onsuccess=()=>r(q.result);q.onerror=()=>r(null)});if(!s||!s.blob)continue;
const du=await new Promise(r=>{const f=new FileReader();f.onload=()=>r(f.result);f.onerror=()=>r('');f.readAsDataURL(s.blob)});if(!du)continue;
M.song(JSON.stringify({id:s.id,t:s.t,title:s.title,lyrics:s.lyrics||'',genre:s.genre||'',voice:s.voice||'',lang:s.lang||'',dur:s.dur||0,desc:s.desc||''}),du)}catch(e){}}}}catch(e){}M.fine(n)})()"""
    }
}
