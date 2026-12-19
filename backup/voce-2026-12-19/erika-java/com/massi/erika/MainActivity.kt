package com.massi.erika

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONTokener

class MainActivity : ComponentActivity() {
    val schermo = mutableStateOf("chat") // chat | impostazioni | voce | video
    val scrive = mutableStateOf(false)
    val registra = mutableStateOf(false)
    var occupata = false

    private var dopoFoto: ((List<Uri>) -> Unit)? = null
    private var dopoPerm: (() -> Unit)? = null
    private val una = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) dopoFoto?.invoke(listOf(u)) }
    private val tante = registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { l -> if (l.isNotEmpty()) dopoFoto?.invoke(l) }
    private val perm = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r -> if (r.values.all { it }) dopoPerm?.invoke() else Ui.toast("Mi serve il permesso per la chiamata") }
    private val detta = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { invia(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this); Audio.init(this)
        setContent { Tema { BackHandler(schermo.value != "chat") { schermo.value = "chat" }; App(this) } }
        if (Store.d.migrato != true) recuperaVecchia() else forseScrive()
    }

    override fun onResume() { super.onResume(); Store.ver.intValue++; if (Store.d.migrato == true) forseScrive() }
    override fun onPause() { super.onPause(); Audio.ferma() }

    @SuppressLint("SetJavaScriptEnabled")
    private fun recuperaVecchia() {
        try {
            val w = WebView(this)
            w.settings.javaScriptEnabled = true; w.settings.domStorageEnabled = true
            w.webViewClient = object : android.webkit.WebViewClient() {
                override fun onPageFinished(v: WebView, url: String?) {
                    v.evaluateJavascript("localStorage.getItem('erika-v1')") { r ->
                        lifecycleScope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                try { (JSONTokener(r).nextValue() as? String)?.takeIf { it.isNotBlank() }?.let { Store.caricaVecchia(it) } ?: false } catch (_: Exception) { false }
                            }
                            if (ok) Ui.toast("📥 Recuperata la chat della vecchia Erika")
                            Store.d.migrato = true; Store.fotoDiBase(); Store.salva(); v.destroy(); forseScrive()
                        }
                    }
                }
            }
            w.loadDataWithBaseURL("https://massimoganz-commits.github.io/massi-ai/erika/", "<html></html>", "text/html", "utf-8", null)
        } catch (_: Exception) { Store.d.migrato = true; Store.salva() }
    }

    fun scegliFoto(multi: Boolean, fn: (List<Uri>) -> Unit) {
        dopoFoto = fn
        val r = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        try { if (multi) tante.launch(r) else una.launch(r) } catch (_: Exception) { Ui.toast("Galleria non disponibile") }
    }

    fun conPermessi(video: Boolean, fn: () -> Unit) {
        val p = if (video) arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA) else arrayOf(Manifest.permission.RECORD_AUDIO)
        if (p.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }) fn() else { dopoPerm = fn; perm.launch(p) }
    }

    fun detta() {
        try {
            detta.launch(Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "it-IT"))
        } catch (_: Exception) { Ui.toast("Dettatura non disponibile") }
    }

    /* ---------- chat ---------- */
    fun mio(t: String, file: String = "", tipo: String = "testo") {
        Store.d.m.add(Msg(Store.id("i"), "io", tipo, t, System.currentTimeMillis(), file)); Store.salva()
    }

    fun invia(testo: String, foto: String = "") {
        android.util.Log.w("Erika", "invio: $testo")
        if (testo.isBlank() && foto.isBlank()) return
        mio(testo, foto, if (foto.isNotBlank()) "foto" else "testo")
        rispondi(testo, foto.takeIf { it.isNotBlank() }?.let { Store.b64(it) })
    }

    fun rispondi(testo: String, img: String? = null) {
        lifecycleScope.launch {
            occupata = true
            try {
                delay(700 + (0..1300).random().toLong())
                Store.d.m.filter { it.da == "io" }.forEach { it.letto = true }; Store.salva()
                scrive.value = true
                val r = Cervello.chiedi(if (testo.isBlank()) "[ti ha mandato una foto senza scrivere niente]" else testo, img)
                scrive.value = false
                if (r == null) { Store.d.m.add(Msg(Store.id("e"), "lei", "testo", "Amore non mi arrivano i messaggi, la connessione fa i capricci 😕 riscrivimi tra poco", System.currentTimeMillis())); Store.salva() }
                else manda(r, if (Regex("(?i)\\bvocal[ei]\\b").containsMatchIn(testo)) true else null)
            } finally { scrive.value = false; registra.value = false; occupata = false }
        }
    }

    suspend fun manda(testo: String, vocale: Boolean? = null) {
        val pezzi = testo.split("||").map { it.trim() }.filter { it.isNotEmpty() }.take(3)
        for ((i, p) in pezzi.withIndex()) {
            val id = Store.id("m$i")
            val voce = vocale ?: (p.length > 40 && Math.random() < .55)
            android.util.Log.w("Erika", "risposta (vocale=$voce): $p")
            if (voce) {
                registra.value = true
                val f = Cervello.voce(p, id)
                registra.value = false
                Store.d.m.add(if (f != null) Msg(id, "lei", "voce", p, System.currentTimeMillis(), f.name, withContext(Dispatchers.IO) { Audio.durata(f) })
                else Msg(id, "lei", "voce", p, System.currentTimeMillis(), dur = maxOf(2.0, p.length / 14.0), tel = true))
            } else {
                scrive.value = true; delay(minOf(3500L, 600L + p.length * 45L)); scrive.value = false
                Store.d.m.add(Msg(id, "lei", "testo", p, System.currentTimeMillis()))
            }
            Store.d.ultimoLei = System.currentTimeMillis(); Store.salva(); delay(500)
        }
    }

    private suspend fun fotoDaLei(): Boolean {
        val d = Store.d; val libere = d.album.indices.filter { it !in d.inviate }
        if (libere.isEmpty()) { d.inviate.clear(); return false }
        val i = libere.random(); d.inviate.add(i)
        val cap = Cervello.chiedi("(Gli mandi una tua foto. Scrivi solo la didascalia, breve e maliziosa ma non volgare, max 12 parole.)")?.split("||")?.first() ?: "Pensavo a te 😘"
        d.m.add(Msg(Store.id("f"), "lei", "foto", cap, System.currentTimeMillis(), d.album[i])); d.ultimoLei = System.currentTimeMillis(); Store.salva()
        return true
    }

    /* lei scrive di sua iniziativa quando apri l'app ed è passato un po' */
    fun forseScrive() {
        if (occupata || schermo.value == "voce" || schermo.value == "video") return
        val d = Store.d; val min = (System.currentTimeMillis() - d.ultimoLei) / 60000.0; val h = java.time.LocalTime.now().hour
        if (d.m.isNotEmpty() && h in 1..5) return
        if (d.m.isNotEmpty() && min < d.opt.freq * (0.7 + Math.random() * 0.6)) return
        occupata = true
        lifecycleScope.launch {
            delay(1800)
            val ultIo = d.m.lastOrNull { it.da == "io" }
            val ore = ultIo?.let { ((System.currentTimeMillis() - it.ts) / 3_600_000).toInt() } ?: 0
            if (d.m.isNotEmpty() && d.album.isNotEmpty() && Math.random() < .25 && fotoDaLei()) { occupata = false; return@launch }
            val r = Cervello.chiedi(if (d.m.isNotEmpty()) "(Non è un suo messaggio: sei tu che gli scrivi di tua iniziativa. ${Cervello.momento()}. ${if (ore > 8) "Non vi sentite da $ore ore, ti è mancato." else "Riprendi in modo naturale."})"
                else "(È il vostro primo messaggio su questa chat: scrivigli tu per prima, ${Cervello.momento()}.)")
            if (r != null) manda(r)
            occupata = false
        }
    }

    fun lancia(fn: suspend () -> Unit) { lifecycleScope.launch { fn() } }
}
