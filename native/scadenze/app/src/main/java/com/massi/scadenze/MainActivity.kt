package com.massi.scadenze

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.CalendarContract
import android.speech.RecognizerIntent
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.json.JSONTokener
import java.io.File
import java.time.ZoneId

class MainActivity : ComponentActivity() {
    private var dopoFoto: ((Uri?) -> Unit)? = null
    private var dopoVoce: ((String?) -> Unit)? = null
    private var fotoUri: Uri? = null

    private val scatta = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok -> dopoFoto?.invoke(if (ok) fotoUri else null) }
    private val galleria = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> dopoFoto?.invoke(u) }
    private val voce = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        dopoVoce?.invoke(r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull())
    }
    private val notif = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) { Avvisi.programma(); Ui.toast("🔔 Promemoria attivi: ti avviso ogni giorno alle ${Store.d.ora ?: 9}:00") }
        else Ui.toast("Senza permesso non posso avvisarti")
        Ui.permessoNotifiche = Avvisi.permesso()
    }
    private val salvaCopia = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u ->
        if (u != null) try {
            contentResolver.openOutputStream(u)?.use { it.write(Store.copia().toByteArray()) }; Ui.toast("Copia salvata")
        } catch (_: Exception) { Ui.toast("Non riesco a salvare") }
    }
    private val apriCopia = registerForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) {
            val t = try { contentResolver.openInputStream(u)?.bufferedReader()?.use { it.readText() } } catch (_: Exception) { null }
            val n = t?.let { Store.carica(it) }
            Ui.toast(if (n == null) "File non valido" else "Caricate $n scadenze")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        Ui.permessoNotifiche = Avvisi.permesso()
        setContent { Tema { App(this) } }
        if (Store.d.migrato != true) recuperaVecchia()
        Avvisi.programma()
        Widget.aggiorna(this)
        apriDa(intent)
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); apriDa(intent) }
    override fun onResume() { super.onResume(); Store.ver.intValue++; Ui.permessoNotifiche = Avvisi.permesso() }

    private fun apriDa(i: Intent?) {
        val id = i?.getStringExtra("apri") ?: return
        i.removeExtra("apri")
        Store.d.v.find { it.id == id }?.let { Store.scheda = it.copy() }
    }

    /* Le scadenze della vecchia app (pagina web dentro l'APK) restano nella memoria del browser interno:
       le leggo una volta sola e le porto qui, così Massi non perde niente. */
    @SuppressLint("SetJavaScriptEnabled")
    private fun recuperaVecchia() {
        try {
            val w = WebView(this)
            w.settings.javaScriptEnabled = true
            w.settings.domStorageEnabled = true
            w.webViewClient = object : android.webkit.WebViewClient() {
                override fun onPageFinished(v: WebView, url: String?) {
                    v.evaluateJavascript("localStorage.getItem('scadenze-v1')") { r ->
                        try {
                            val s = JSONTokener(r).nextValue() as? String
                            if (!s.isNullOrBlank() && Store.d.v.isEmpty()) {
                                val n = Store.carica(s)
                                if (n != null && n > 0) Ui.toast("📥 Recuperate $n scadenze dalla vecchia app")
                            }
                        } catch (_: Exception) {}
                        Store.d.migrato = true; Store.salva()
                        v.destroy()
                    }
                }
            }
            w.loadDataWithBaseURL("https://massimoganz-commits.github.io/massi-ai/scadenze/", "<html></html>", "text/html", "utf-8", null)
        } catch (_: Exception) { Store.d.migrato = true; Store.salva() }
    }

    fun chiediNotifiche() {
        if (Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS)
        else { Avvisi.programma(); Ui.toast("🔔 Promemoria attivi") }
    }

    fun fotoBolletta(camera: Boolean, fn: (Uri?) -> Unit) {
        dopoFoto = fn
        if (camera) {
            val f = File(cacheDir, "bolletta.jpg")
            fotoUri = FileProvider.getUriForFile(this, "$packageName.files", f)
            try { scatta.launch(fotoUri!!) } catch (_: ActivityNotFoundException) { Ui.toast("Fotocamera non trovata") }
        } else galleria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun ascolta(fn: (String?) -> Unit) {
        dopoVoce = fn
        try {
            voce.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT")
                .putExtra(RecognizerIntent.EXTRA_PROMPT, "Es. «Bollo auto 180 euro il 31 gennaio, ogni anno»"))
        } catch (_: ActivityNotFoundException) { Ui.toast("Dettatura non disponibile su questo telefono") }
    }

    fun salvaCopia() = salvaCopia.launch("scadenze-${oggi()}.json")
    fun caricaCopia() = apriCopia.launch(arrayOf("application/json", "text/plain", "*/*"))

    fun condividiCopia() {
        try {
            val f = File(cacheDir, "scadenze-${oggi()}.json"); f.writeText(Store.copia())
            val u = FileProvider.getUriForFile(this, "$packageName.files", f)
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM, u)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Manda la copia"))
        } catch (_: Exception) { Ui.toast("Non riesco a condividere") }
    }

    fun condividiTesto(t: String) {
        try { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Condividi")) } catch (_: Exception) {}
    }

    /* evento nel calendario del telefono (Google Calendar), con la ripetizione */
    fun calendario(v: Voce) {
        val ini = dd(v.data).atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val rr = when (v.rip) { "m" -> "FREQ=MONTHLY"; "2m" -> "FREQ=MONTHLY;INTERVAL=2"; "3m" -> "FREQ=MONTHLY;INTERVAL=3"; "6m" -> "FREQ=MONTHLY;INTERVAL=6"; "a" -> "FREQ=YEARLY"; "2a" -> "FREQ=YEARLY;INTERVAL=2"; else -> null }
        val i = Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, "Scade: ${v.nome}${if (v.imp > 0) " (" + euro(v.imp) + ")" else ""}")
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, ini)
            .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
            .putExtra(CalendarContract.Events.DESCRIPTION, v.note ?: "")
        if (rr != null) i.putExtra(CalendarContract.Events.RRULE, rr)
        try { startActivity(i) } catch (_: ActivityNotFoundException) { Ui.toast("Nessun calendario sul telefono") }
    }

    fun inBackground(fn: suspend () -> Unit) { lifecycleScope.launch { fn() } }
}
