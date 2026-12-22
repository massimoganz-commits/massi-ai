package com.massi.codice.guscio

import android.app.Activity
import android.app.ActivityManager
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient

class Guscio : Activity() {
    private lateinit var w: WebView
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
        w.webViewClient = WebViewClient()
        setContentView(w)
        w.loadUrl("file:///android_asset/www/index.html")
    }
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (w.canGoBack()) w.goBack() else super.onBackPressed() }
}
