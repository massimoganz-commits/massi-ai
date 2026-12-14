package com.massi.ristorante

import android.annotation.SuppressLint
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Log
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import org.json.JSONTokener
import java.io.File
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private var webStampa: WebView? = null

    private val salvaJson = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u ->
        if (u != null) try { contentResolver.openOutputStream(u)?.use { it.write(Store.copia().toByteArray()) }; Ui.toast("Backup salvato") } catch (_: Exception) { Ui.toast("Non riesco a salvare") }
    }
    private val salvaCsvL = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { u ->
        if (u != null) try { contentResolver.openOutputStream(u)?.use { it.write(Store.csv().toByteArray()) }; Ui.toast("File per Excel salvato") } catch (_: Exception) { Ui.toast("Non riesco a salvare") }
    }
    private val apriJson = registerForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) {
            val t = try { contentResolver.openInputStream(u)?.bufferedReader()?.use { it.readText() } } catch (_: Exception) { null }
            if (t != null && Store.carica(t)) { Ui.impostazioni = false; Ui.toast("Backup caricato") } else Ui.toast("File non valido")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        setContent { Tema { App(this) } }
        if (Store.d.migrato != true) recuperaVecchia()
    }

    override fun onResume() { super.onResume(); Store.ver.intValue++ }

    /* I dati della vecchia Tavola (pagina web dentro l'APK) restano nella memoria del browser interno:
       li leggo una volta sola e li porto qui, così non si perde niente. */
    @SuppressLint("SetJavaScriptEnabled")
    private fun recuperaVecchia() {
        try {
            val w = WebView(this)
            w.settings.javaScriptEnabled = true
            w.settings.domStorageEnabled = true
            w.webViewClient = object : WebViewClient() {
                override fun onPageFinished(v: WebView, url: String?) {
                    v.evaluateJavascript("localStorage.getItem('tavola-ristorante-v1')") { r ->
                        try {
                            val s = JSONTokener(r).nextValue() as? String
                            if (!s.isNullOrBlank() && Store.nuovo && Store.carica(s)) Ui.toast("📥 Recuperati menu, tavoli e incassi della vecchia app")
                        } catch (e: Exception) { Log.w("Tavola", "recupero: $e") }
                        Store.d.migrato = true; Store.salva()
                        v.destroy()
                    }
                }
            }
            w.loadDataWithBaseURL("https://massimoganz-commits.github.io/massi-ai/ristorante/", "<html></html>", "text/html", "utf-8", null)
        } catch (e: Exception) { Log.w("Tavola", "recupero: $e"); Store.d.migrato = true; Store.salva() }
    }

    fun scegliData(attuale: String, fn: (String) -> Unit) {
        val d = try { LocalDate.parse(attuale) } catch (_: Exception) { LocalDate.now() }
        DatePickerDialog(this, { _, y, m, g -> fn(LocalDate.of(y, m + 1, g).toString()) }, d.year, d.monthValue - 1, d.dayOfMonth).show()
    }

    fun scegliOra(attuale: String, fn: (String) -> Unit) {
        val p = attuale.split(":")
        val h = p.getOrNull(0)?.toIntOrNull() ?: 20
        val m = p.getOrNull(1)?.toIntOrNull() ?: 0
        TimePickerDialog(this, { _, hh, mm -> fn("%02d:%02d".format(hh, mm)) }, h, m, true).show()
    }

    fun whatsapp(numero: String, testo: String) {
        val n = numero.filter { it.isDigit() }.let { if (it.length == 10 && it.startsWith("3")) "39$it" else it }
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$n?text=" + Uri.encode(testo)))) }
        catch (_: ActivityNotFoundException) { condividi(testo) }
    }

    fun condividi(testo: String) {
        try { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, testo), "Manda il conto")) } catch (_: Exception) {}
    }

    fun stampa(html: String) {
        try {
            val w = WebView(this)
            w.webViewClient = object : WebViewClient() {
                override fun onPageFinished(v: WebView, url: String?) {
                    try {
                        val pm = getSystemService(PRINT_SERVICE) as PrintManager
                        pm.print("Preconto", v.createPrintDocumentAdapter("Preconto"), PrintAttributes.Builder().build())
                    } catch (e: Exception) { Ui.toast("Stampa non disponibile") }
                }
            }
            w.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
            webStampa = w
        } catch (_: Exception) { Ui.toast("Stampa non disponibile") }
    }

    @Suppress("DEPRECATION")
    fun vibra() {
        try { (getSystemService(VIBRATOR_SERVICE) as? Vibrator)?.vibrate(VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE)) } catch (_: Exception) {}
    }

    fun salvaBackup() = salvaJson.launch("ristorante-backup-${LocalDate.now()}.json")
    fun salvaCsv() = salvaCsvL.launch("incassi-${LocalDate.now()}.csv")
    fun caricaBackup() = apriJson.launch(arrayOf("application/json", "text/plain", "*/*"))

    fun mandaBackup() {
        try {
            val f = File(cacheDir, "ristorante-backup-${LocalDate.now()}.json"); f.writeText(Store.copia())
            val u = FileProvider.getUriForFile(this, "$packageName.files", f)
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM, u)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Manda il backup"))
        } catch (_: Exception) { Ui.toast("Non riesco a mandarlo") }
    }
}
