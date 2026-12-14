package com.massi.scanner

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.json.JSONTokener

sealed class Vista {
    object Nessuna : Vista()
    object Carico : Vista()
    class Risultato(val p: Prodotto, val a: Analisi, val offline: Boolean = false) : Vista()
    class NonTrovato(val code: String) : Vista()
    class Offline(val code: String) : Vista()
    class Confronto(val a: Prodotto, val b: Prodotto) : Vista()
}

class MainActivity : ComponentActivity() {
    val tab = mutableIntStateOf(0)
    val vista = mutableStateOf<Vista>(Vista.Nessuna)
    val scansiona = mutableStateOf(false)
    val manuale = mutableStateOf(false)
    var daConfrontare = mutableStateOf<Prodotto?>(null)
    val pila = ArrayList<Vista>()

    private var dopoCam: (() -> Unit)? = null
    private var dopoVoce: ((String) -> Unit)? = null
    private val cam = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) dopoCam?.invoke() else { Ui.toast("Senza fotocamera puoi scrivere il codice a mano"); manuale.value = true }
    }
    private val notif = registerForActivityResult(ActivityResultContracts.RequestPermission()) { Avvisi.programma() }
    private val voce = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { dopoVoce?.invoke(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        Parla.init(this)
        intent?.getIntExtra("tab", -1)?.takeIf { it >= 0 }?.let { tab.intValue = it }
        setContent { Tema { BackHandler(vista.value !is Vista.Nessuna || scansiona.value) { indietro() }; App(this) } }
        if (Store.d.migrato != true) recuperaVecchia()
        Avvisi.programma()
        if (Build.VERSION.SDK_INT >= 33 && !Avvisi.permesso() && Store.d.dispensa.isNotEmpty()) notif.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getIntExtra("tab", -1).takeIf { it >= 0 }?.let { tab.intValue = it; vista.value = Vista.Nessuna }
    }

    override fun onResume() { super.onResume(); Store.ver.intValue++ }
    override fun onPause() { super.onPause(); Parla.zitto() }

    fun indietro() {
        when {
            scansiona.value -> scansiona.value = false
            pila.isNotEmpty() -> vista.value = pila.removeAt(pila.size - 1)
            else -> vista.value = Vista.Nessuna
        }
    }

    fun mostra(v: Vista) { val c = vista.value; if (c is Vista.Risultato || c is Vista.Confronto) pila.add(c); vista.value = v }

    /* la vecchia Etichetta Chiara (pagina web nell'APK) teneva i dati nella memoria del browser: li porto qui una volta */
    @SuppressLint("SetJavaScriptEnabled")
    private fun recuperaVecchia() {
        try {
            val w = WebView(this)
            w.settings.javaScriptEnabled = true; w.settings.domStorageEnabled = true
            w.webViewClient = object : android.webkit.WebViewClient() {
                override fun onPageFinished(v: WebView, url: String?) {
                    val js = "JSON.stringify(Object.fromEntries(['ec_prefs','ec_hist','ec_list','ec_pant','ec_prices','ec_custom'].map(k=>[k,localStorage.getItem(k)])))"
                    v.evaluateJavascript(js) { r ->
                        try {
                            val s = JSONTokener(r).nextValue() as? String
                            if (!s.isNullOrBlank()) {
                                val o = JSONObject(s); val m = HashMap<String, String?>()
                                o.keys().forEach { k -> m[k] = if (o.isNull(k)) null else o.optString(k) }
                                if (Store.caricaVecchia(m) > 0) Ui.toast("📥 Recuperati i dati della vecchia Etichetta Chiara")
                            }
                        } catch (_: Exception) {}
                        Store.d.migrato = true; Store.salva(); Avvisi.programma(); v.destroy()
                    }
                }
            }
            w.loadDataWithBaseURL("https://massimoganz-commits.github.io/massi-ai/scanner/", "<html></html>", "text/html", "utf-8", null)
        } catch (_: Exception) { Store.d.migrato = true; Store.salva() }
    }

    fun apriScanner() {
        val f = { scansiona.value = true }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) f()
        else { dopoCam = f; cam.launch(Manifest.permission.CAMERA) }
    }

    fun cerca(codice: String) {
        val code = codice.filter { it.isDigit() }
        if (code.length < 6) { Ui.toast("Codice non valido"); return }
        scansiona.value = false; manuale.value = false
        val prima = daConfrontare.value
        mostra(Vista.Carico)
        lifecycleScope.launch {
            when (val e = Banca.cerca(code)) {
                is Banca.Esito.Ok -> {
                    val a = analizza(e.p)
                    if (!e.offline && e.p.src != "custom") Store.salvaStorico(e.p, a)
                    if (prima != null && prima.code != e.p.code) { daConfrontare.value = null; vista.value = Vista.Confronto(prima, e.p) }
                    else vista.value = Vista.Risultato(e.p, a, e.offline)
                    if (prima == null) Parla.zitto()
                }
                Banca.Esito.NonTrovato -> vista.value = Vista.NonTrovato(code)
                Banca.Esito.Offline -> vista.value = Vista.Offline(code)
            }
        }
    }

    fun apriProdotto(p: Prodotto) { mostra(Vista.Risultato(p, analizza(p))) }

    fun ascolta(fn: (String) -> Unit) {
        dopoVoce = fn
        try {
            voce.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT").putExtra(RecognizerIntent.EXTRA_PROMPT, "Parla pure"))
        } catch (_: Exception) { Ui.toast("Dettatura non disponibile su questo telefono") }
    }

    fun condividi(t: String) {
        try { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Invia")) } catch (_: Exception) {}
    }

    fun apri(url: String) { try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) { Ui.toast("Nessuna app per aprirlo") } }

    fun lancia(fn: suspend () -> Unit) { lifecycleScope.launch { fn() } }
}
