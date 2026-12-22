package com.massi.codice.guscio

import android.app.Activity
import android.app.ActivityManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import com.massi.codice.ponte.Ponte
import com.massi.codice.ponte.PonteChrome

class Guscio : Activity() {
    private lateinit var w: WebView
    private lateinit var ponte: Ponte
    private lateinit var fondo: FrameLayout

    @Suppress("DEPRECATION")
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        // il nome sul telefono resta "La mia app" (sta nel manifest compilato); qui almeno il titolo nelle app recenti
        runCatching { assets.open("www/nome.txt").bufferedReader().readText().trim() }.getOrNull()?.takeIf { it.isNotBlank() }?.let {
            title = it; setTaskDescription(ActivityManager.TaskDescription(it))
        }
        w = WebView(this)
        w.settings.javaScriptEnabled = true
        w.settings.domStorageEnabled = true
        w.settings.allowFileAccess = true
        w.settings.allowFileAccessFromFileURLs = true   // come nell'anteprima: la pagina legge i suoi file (es. dati.json)
        ponte = Ponte(this, w)
        w.webChromeClient = PonteChrome(ponte)
        w.webViewClient = object : WebViewClient() {
            override fun onPageStarted(v: WebView, u: String?, f: Bitmap?) = ponte.pagina(u)
            override fun onPageFinished(v: WebView, u: String?) { ponte.pagina(u); colori() }
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = ponte.link(r.url)
            // il motore web si è chiuso (memoria): l'app riparte invece di chiudersi
            override fun onRenderProcessGone(v: WebView, d: RenderProcessGoneDetail): Boolean { recreate(); return true }
        }
        fondo = FrameLayout(this)
        fondo.addView(w, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        // da Android 15 le app arrivano sotto l'orologio e sotto la tastiera: la pagina resta nella parte libera
        if (Build.VERSION.SDK_INT >= 35) fondo.setOnApplyWindowInsetsListener { v, i ->
            val b = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
            v.setPadding(b.left, b.top, b.right, b.bottom); WindowInsets.CONSUMED
        }
        setContentView(fondo)
        w.loadUrl("file:///android_asset/www/index.html")
    }

    /** Le barre del telefono prendono il colore della pagina, con l'orologio sempre leggibile. */
    @Suppress("DEPRECATION")
    private fun colori() = w.evaluateJavascript("(function(){function c(e){return e?getComputedStyle(e).backgroundColor:''}var a=c(document.body);return /^rgba?\\(.*, 0\\)$/.test(a)||!a?c(document.documentElement):a})()") { r ->
        val n = Regex("[\\d.]+").findAll(r ?: "").map { it.value.toFloat() }.toList()
        if (n.size < 3) return@evaluateJavascript
        val c = if (n.size > 3 && n[3] == 0f) Color.WHITE else Color.rgb(n[0].toInt(), n[1].toInt(), n[2].toInt())
        val chiaro = Color.luminance(c) > 0.4f
        fondo.setBackgroundColor(c); window.statusBarColor = c; window.navigationBarColor = c
        val f = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        window.decorView.systemUiVisibility = window.decorView.systemUiVisibility.let { if (chiaro) it or f else it and f.inv() }
    }

    override fun onRequestPermissionsResult(n: Int, p: Array<out String>, g: IntArray) { if (!Ponte.suPermessi(n)) super.onRequestPermissionsResult(n, p, g) }
    @Deprecated("Deprecated in Java")
    override fun onActivityResult(n: Int, esito: Int, dati: Intent?) { if (!Ponte.suRisultato(n, esito, dati)) super.onActivityResult(n, esito, dati) }
    override fun onDestroy() { Ponte.dimentica(this); ponte.chiudi(); fondo.removeAllViews(); w.destroy(); super.onDestroy() }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (w.canGoBack()) w.goBack() else super.onBackPressed() }
}
