package com.massi.soraya

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    companion object {
        var suonata: ((String) -> Unit)? = null
        val YT = Regex("https?://(?:www\\.|m\\.)?(?:youtube\\.com/(?:watch\\?v=|shorts/|live/)|youtu\\.be/)[\\w-]{6,}[^\\s]*", RegexOption.IGNORE_CASE)
    }

    val live = mutableStateOf(false)
    val pensa = mutableStateOf<String?>(null)     // "Sto pensando…" / "Cerco su internet…"
    val ascolta = mutableStateOf(false)
    val sentito = mutableStateOf("")              // testo che sta dettando
    val liveTesto = mutableStateOf("")
    val pannello = mutableStateOf(false)
    var occupata = false
    private var rec: SpeechRecognizer? = null
    private var tentativi = 0

    private var dopoFoto: ((Uri) -> Unit)? = null
    private var dopoPerm: (() -> Unit)? = null
    private val foto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) dopoFoto?.invoke(u) }
    private val perm = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r -> if (r.values.all { it }) dopoPerm?.invoke(); dopoPerm = null }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this); Parla.init(this); Allarmi.canale(this)
        setContent {
            Tema {
                BackHandler(live.value || pannello.value) { if (live.value) fineLive() else pannello.value = false }
                App(this)
            }
        }
        if (Store.d.migrato != true) recuperaVecchia() else primiPermessi()
        suonata = { msg -> runOnUiThread { Store.aggiungi(Msg("model", "⏰ $msg")); Parla.dici(msg) } }
        lifecycleScope.launch { while (true) { delay(1000); controllaTimer() } }
        condiviso(intent)
    }

    override fun onResume() { super.onResume(); Store.ver.intValue++; Cervello.scalda() }
    /* prima si fermava appena l'app perdeva il primo piano (tendina, schermo spento): Soraya si interrompeva di continuo. Ora finisce la frase. */
    override fun onDestroy() { super.onDestroy(); suonata = null; if (live.value) LiveServizio.ferma(this); LiveServizio.chiudi = null; try { rec?.destroy() } catch (_: Exception) {} }

    /* i promemoria scaduti mentre l'app era chiusa li ha già suonati la notifica */
    private fun controllaTimer() {
        val now = System.currentTimeMillis()
        val vecchi = Store.d.timers.filter { it.at < now - 5000 }
        if (vecchi.isNotEmpty()) { Store.d.timers.removeAll(vecchi); Store.salva() }
    }

    private fun primiPermessi() {
        if (Store.d.permessi == true) return
        Store.d.permessi = true; Store.salva()
        val p = mutableListOf(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) p.add(Manifest.permission.POST_NOTIFICATIONS)
        val mancano = p.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (mancano.isNotEmpty()) try { perm.launch(mancano.toTypedArray()) } catch (_: Exception) {}
    }

    fun permessoNotifiche() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            try { perm.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS)) } catch (_: Exception) {}
    }
    fun permessoContatti() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED)
            try { perm.launch(arrayOf(Manifest.permission.READ_CONTACTS)) } catch (_: Exception) {}
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun recuperaVecchia() {
        try {
            val w = WebView(this)
            w.settings.javaScriptEnabled = true; w.settings.domStorageEnabled = true
            w.webViewClient = object : WebViewClient() {
                override fun onPageFinished(v: WebView, url: String?) {
                    v.evaluateJavascript("(function(){var o={};for(var i=0;i<localStorage.length;i++){var k=localStorage.key(i);if(k.indexOf('soraya.')==0)o[k.slice(7)]=localStorage.getItem(k);if(k=='ganz_key')o.ganz_key=localStorage.getItem(k)}return JSON.stringify(o)})()") { r ->
                        lifecycleScope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                try { (JSONTokener(r).nextValue() as? String)?.let { Store.caricaVecchia(JSONObject(it)) } ?: false } catch (_: Exception) { false }
                            }
                            Store.d.migrato = true; Store.salva(); v.destroy()
                            if (ok) Ui.toast("📥 Recuperate chat, note e compiti della vecchia Soraya")
                            primiPermessi()
                        }
                    }
                }
            }
            w.loadDataWithBaseURL("https://massimoganz-commits.github.io/massi-ai/soraya/", "<html></html>", "text/html", "utf-8", null)
        } catch (_: Exception) { Store.d.migrato = true; Store.salva(); primiPermessi() }
    }

    fun apri(u: String) { if (!Abilita.apriUri(this, u)) Ui.toast("Non riesco ad aprirlo") }

    /* ---------- PDF e file ---------- */
    private var dopoDoc: ((Uri) -> Unit)? = null
    private val doc = registerForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) dopoDoc?.invoke(u) }
    fun scegliDoc(fn: (Uri) -> Unit) {
        dopoDoc = fn
        try { doc.launch(arrayOf("application/pdf", "text/*", "image/*")) } catch (_: Exception) { Ui.toast("Non riesco ad aprire i file") }
    }

    fun apriDoc(n: String, mime: String) {
        try {
            val u = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.files", Store.f(n))
            startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(u, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (_: Exception) { Ui.toast("Non ho un'app per aprire questo file") }
    }

    fun conDoc(u: Uri, domanda: String) {
        if (occupata) { Ui.toast("Aspetta che finisca di rispondere"); return }
        val tipo = try { contentResolver.getType(u) ?: "" } catch (_: Exception) { "" }
        if (tipo.startsWith("image/")) { conFoto(u, domanda); return }
        occupata = true; pensa.value = "Apro il file…"
        lifecycleScope.launch { try {
            val d = withContext(Dispatchers.IO) { Store.daDoc(this@MainActivity, u) }
            Log.w("Soraya", "file: ${d?.fnome} ${d?.mime}")
            if (d == null) { Ui.toast("Non riesco ad aprire questo file (massimo 18 MB)"); return@launch }
            if (d.mime.startsWith("image/")) { occupata = false; pensa.value = null; conFoto(u, domanda); return@launch }
            val q = domanda.ifBlank { "Leggi questo file e dimmi in breve cosa c'è scritto e cosa è importante." }
            Parla.ferma(); Store.aggiungi(Msg("user", q, file = d.nome, fnome = d.fnome, mime = d.mime))
            pensa.value = "Sto leggendo ${d.fnome.take(30)}…"
            val t1 = System.currentTimeMillis(); val ris = rispondi(q)
            Log.w("Soraya", "risposta file (${(System.currentTimeMillis() - t1) / 1000} s): ${ris.take(160)}")
            Store.aggiungi(Msg("model", ris)); pensa.value = null; occupata = false
            if (Store.d.opt.voce || live.value) Parla.dici(ris)
        } catch (e: Exception) { Log.w("Soraya", "doc: $e") } finally { occupata = false; pensa.value = null } }
    }

    /* prime pagine di un PDF come foto jpeg (base64), per leggerlo senza chiave */
    private fun paginePdf(f: java.io.File, max: Int = 6): List<String> = try {
        android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            android.graphics.pdf.PdfRenderer(pfd).use { r ->
                (0 until minOf(max, r.pageCount)).mapNotNull { i ->
                    r.openPage(i).use { p ->
                        val w = 1100; val h = (w.toFloat() * p.height / maxOf(1, p.width)).toInt().coerceIn(200, 2200)
                        val bm = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
                        bm.eraseColor(android.graphics.Color.WHITE)
                        p.render(bm, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val o = java.io.ByteArrayOutputStream(); bm.compress(android.graphics.Bitmap.CompressFormat.JPEG, 75, o); bm.recycle()
                        android.util.Base64.encodeToString(o.toByteArray(), android.util.Base64.NO_WRAP)
                    }
                }
            }
        }
    } catch (e: Exception) { Log.w("Soraya", "pdf in foto: $e"); emptyList() }

    /* risposta a un messaggio con file o video YouTube (anche le domande dopo, finché il file è nella conversazione) */
    private suspend fun rispondi(q: String): String {
        val m = Store.chat()?.m?.filter { it.t.isNotBlank() && !it.t.startsWith("⏰") }?.takeLast(8) ?: emptyList()
        val f0 = m.lastOrNull { !it.file.isNullOrBlank() }; val y0 = m.lastOrNull { !it.yt.isNullOrBlank() }
        // conta solo l'allegato più recente: un vecchio video non deve bloccare il PDF appena mandato (e viceversa)
        val fileDopo = f0 != null && (y0 == null || m.indexOf(f0) > m.indexOf(y0))
        val ultimoFile = if (fileDopo) f0 else null; val ultimoYt = if (fileDopo) null else y0
        val a = JSONArray()
        for (x in m) {
            val o = JSONObject().put("role", x.r).put("text", x.t)
            if (x === ultimoFile) {
                val f = Store.f(x.file!!)
                if ((x.mime ?: "").startsWith("text/")) o.put("text", "[File ${x.fnome}]:\n" + withContext(Dispatchers.IO) { try { f.readText().take(60000) } catch (_: Exception) { "" } } + "\n\n" + x.t)
                else withContext(Dispatchers.IO) { Store.b64(x.file!!) }?.let { o.put("file", it).put("mime", x.mime ?: "application/pdf") }
            }
            if (x === ultimoYt) o.put("yt", x.yt)
            a.put(o)
        }
        val solotesto = ultimoYt == null && (ultimoFile == null || (ultimoFile.mime ?: "").startsWith("text/"))
        val sys = Cervello.persona() + " Massi ti può mandare PDF, documenti e video di YouTube: li leggi o li guardi davvero e rispondi su quello che contengono, in modo chiaro e breve; se ti chiede un riassunto fallo per punti semplici a voce."
        // senza chiave Gemini: il PDF diventa foto delle pagine (il server le sa leggere), così funziona lo stesso
        if (Store.d.opt.gkey.isBlank() && ultimoYt == null && ultimoFile != null && (ultimoFile.mime ?: "").contains("pdf")) {
            val pag = withContext(Dispatchers.IO) { paginePdf(Store.f(ultimoFile.file!!)) }
            if (pag.isNotEmpty()) {
                val b = JSONArray()
                pag.forEachIndexed { i, img -> b.put(JSONObject().put("role", "user").put("text", "[${ultimoFile.fnome ?: "PDF"}, pagina ${i + 1} di ${pag.size}]").put("img", img)) }
                b.put(JSONObject().put("role", "user").put("text", "Queste sono le pagine del PDF. " + q))
                Log.w("Soraya", "pdf senza chiave: ${pag.size} pagine, ${pag.sumOf { it.length } / 1024} KB")
                return Cervello.chiedi(sys, b, false, attesa = 45000)?.testo ?: "Scusa amore, non sono riuscita a leggerlo adesso. Riprova tra un attimo."
            }
        }
        return Cervello.chiedi(sys, a, false, pesante = !solotesto)?.testo ?: "Scusa amore, non sono riuscita a leggerlo adesso. Riprova tra un attimo."
    }

    /* foto, PDF o link condivisi a Soraya da altre app (galleria, YouTube, file) */
    private fun condiviso(i: Intent?) {
        if (i == null || i.action != Intent.ACTION_SEND) return
        val testo = i.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        @Suppress("DEPRECATION") val u = (if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else i.getParcelableExtra(Intent.EXTRA_STREAM)) as Uri?
        setIntent(Intent()); live.value = false; pannello.value = false
        lifecycleScope.launch {
            delay(600)
            when {
                u != null && (i.type ?: "").startsWith("image/") -> conFoto(u, "")
                u != null -> conDoc(u, "")
                testo.isNotBlank() -> chiedi(if (YT.containsMatchIn(testo)) "Guarda questo video e dimmi di cosa parla: $testo" else testo, false)
            }
        }
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); condiviso(intent) }

    fun scegliFoto(fn: (Uri) -> Unit) {
        dopoFoto = fn
        try { foto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } catch (_: Exception) { Ui.toast("Galleria non disponibile") }
    }

    /* ---------- domanda ---------- */
    private fun storia(): JSONArray {
        val a = JSONArray()
        Store.chat()?.m?.filter { it.t.isNotBlank() && !it.t.startsWith("⏰") }?.takeLast(8)?.forEach { a.put(JSONObject().put("role", it.r).put("text", it.t)) }
        return a
    }

    fun chiedi(t0: String, aVoce: Boolean, audio: String? = null) {
        val t = t0.trim(); if (t.isEmpty()) return
        if (occupata) { Ui.toast(if (pensa.value?.contains("video") == true) "Aspetta, sto ancora guardando il video…" else "Aspetta un attimo, sto ancora rispondendo…"); return }
        Log.w("Soraya", "domanda: $t")
        if (audio == null && Regex("(mandami|fammi vedere|mi mandi|manda(mi)?|voglio vedere|fatti vedere).{0,25}(selfie|foto tua|una tua foto|tua foto|come sei|vederti)|^selfie$|^fatti vedere", RegexOption.IGNORE_CASE).containsMatchIn(t)) {
            Parla.ferma(); Store.aggiungi(Msg("user", t)); selfieDiLei(t); return
        }
        val yt = YT.find(t)?.value
        Parla.ferma(); Store.aggiungi(Msg("user", t, audio = audio, yt = yt)); occupata = true
        lifecycleScope.launch { try {
            // video YouTube, o domande su un PDF/video appena mandato: Soraya lo guarda davvero
            val recente = Store.chat()?.m?.takeLast(7)?.any { !it.file.isNullOrBlank() || !it.yt.isNullOrBlank() } == true
            val pre = if (yt == null && recente) try { Abilita.locale(t) } catch (_: Exception) { null } else null
            // timer, meteo, chiamate ecc. funzionano anche dopo un PDF
            val preSmart = if (yt == null && recente && pre == null) try { Abilita.smart(this@MainActivity, t) } catch (_: Exception) { null } else null
            if (yt != null || (recente && pre == null && preSmart == null)) {
                pensa.value = if (yt != null) "Sto guardando il video…" else "Ci penso…"
                val t1 = System.currentTimeMillis(); val r = rispondi(t)
                Log.w("Soraya", "risposta file/video (${(System.currentTimeMillis() - t1) / 1000} s): ${r.take(160)}")
                pensa.value = null; Store.aggiungi(Msg("model", r)); occupata = false
                if (aVoce || Store.d.opt.voce || live.value) Parla.dici(r) { if (live.value) ascoltaDopo() }
                return@launch
            }
            var r: String? = pre ?: try { Abilita.locale(t) } catch (e: Exception) { Log.w("Soraya", "locale: $e"); null }; var az: List<Azione> = emptyList()
            if (r == null) try {
                (preSmart ?: if (recente) null else Abilita.smart(this@MainActivity, t))?.let { s ->
                    if (s.quiet) { Store.aggiungi(Msg("model", s.t)); occupata = false; if (live.value) ascoltaDopo(); return@launch }
                    r = s.t; az = s.a
                }
            } catch (e: Exception) { Log.w("Soraya", "smart: $e") }
            if (r == null) {
                pensa.value = "Sto pensando…"
                val h = storia()
                // Wikipedia e ricerca sul web insieme, non una dopo l'altra (si risparmiano secondi)
                val wkJ = async { Cervello.wiki(t) }
                val webJ = if (Abilita.serveWeb(t)) { pensa.value = "Cerco su internet…"; async { Cervello.cerca(t) } } else null
                val wk = wkJ.await()
                var web: Cervello.Web? = webJ?.await()
                val sys = (Cervello.persona() + if (wk.isNotBlank()) " Usa questi dati se servono, senza citarli parola per parola. $wk" else "").take(3400)
                fun conWeb(w: Cervello.Web): JSONArray {
                    val a = JSONArray(); for (i in 0 until h.length() - 1) a.put(h.get(i))
                    a.put(JSONObject().put("role", "user").put("text", t + "\n\nRISULTATI DI RICERCA DAL WEB (oggi " + SimpleDateFormat("d/M/yyyy", Locale.ITALY).format(Date()) + "):\n" + w.txt)); return a
                }
                // niente ricerca Google dentro Gemini: lenta (anche 25 s). Per i fatti di oggi c'è già Cerca su internet
                var ris = Cervello.chiedi(sys, if (web != null) conWeb(web) else h, false)
                if (ris != null && web == null && Abilita.NEGA.containsMatchIn(ris.testo)) {
                    pensa.value = "Cerco su internet…"; web = Cervello.cerca(t)
                    if (web != null) Cervello.chiedi(sys, conWeb(web), false)?.let { ris = it }
                }
                r = ris?.testo; az = ris?.fonti ?: emptyList()
                if (web != null && web.src.isNotEmpty()) az = web.src
                if (r != null && az.isEmpty() && Regex("\\b(oggi|ieri|stasera|ultim[aoei]|notizi[ae]|risultat[oi]|partita|classifica|prezzo|quotazione|elezioni|news)\\b", RegexOption.IGNORE_CASE).containsMatchIn(t))
                    az = listOf(Azione("🔎 Controlla su Google", "https://www.google.com/search?q=" + java.net.URLEncoder.encode(t, "UTF-8")))
                pensa.value = null
                if (r == null) r = "Scusa, adesso non riesco a collegarmi. Controlla la connessione e riprova tra un attimo."
            }
            val testo = r!!
            Log.w("Soraya", "risposta: ${testo.take(160)}")
            Store.aggiungi(Msg("model", testo, az.toMutableList().takeIf { it.isNotEmpty() }))
            occupata = false
            if (aVoce || Store.d.opt.voce || live.value) Parla.dici(testo) { if (live.value) ascoltaDopo() }
        } catch (e: Exception) {
            Log.w("Soraya", "chiedi: $e")
            if (e !is kotlinx.coroutines.CancellationException) Store.aggiungi(Msg("model", "Scusa, mi sono incantata un attimo. Riprova."))
        } finally { occupata = false; pensa.value = null } }
    }

    fun conFoto(u: Uri, domanda: String) {
        if (occupata) return
        lifecycleScope.launch {
            val nome = withContext(Dispatchers.IO) { Store.daUri(this@MainActivity, u, "f" + System.currentTimeMillis() + ".jpg") }
            if (nome == null) { Ui.toast("Non riesco ad aprire questa foto"); return@launch }
            conFotoSalvata(nome, domanda)
        }
    }

    fun conFotoSalvata(nome: String, domanda: String, selfie: Boolean = false) {
        if (occupata) return
        lifecycleScope.launch { try {
            val q = domanda.ifBlank { if (selfie) "Ti ho mandato un mio selfie 😊" else "Cosa vedi in questa foto? Dimmi qualcosa di utile." }
            Parla.ferma(); Store.aggiungi(Msg("user", q, img = nome)); occupata = true; pensa.value = "Sto guardando la foto…"
            val img = withContext(Dispatchers.IO) { Store.b64(nome) }
            val r = Cervello.chiedi(Cervello.persona(), JSONArray().put(JSONObject().put("role", "user").put("text", if (selfie) "[Massi ti ha mandato un suo selfie appena scattato] $q — rispondi con naturalezza e affetto, commentando la foto." else q).put("img", img)), false)?.testo
                ?: "Scusa, non sono riuscita a guardare la foto. Riprova tra un attimo."
            pensa.value = null; occupata = false
            Store.aggiungi(Msg("model", r))
            if (Store.d.opt.voce || live.value) Parla.dici(r)
        } catch (e: Exception) { Log.w("Soraya", "foto: $e") } finally { occupata = false; pensa.value = null } }
    }

    /* ---------- selfie, posizione, vocali ---------- */
    private var scattoFile: java.io.File? = null
    private var dopoScatto: ((String) -> Unit)? = null
    private val scatta = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val f = scattoFile
        if (r.resultCode == RESULT_OK && f != null && f.length() > 0) lifecycleScope.launch {
            val n = withContext(Dispatchers.IO) { Store.ruotaESalva(f) }
            if (n != null) dopoScatto?.invoke(n) else Ui.toast("Non riesco a leggere la foto")
        }
    }
    private var dopoVocale: ((String, String?) -> Unit)? = null
    private val vocale = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val testo = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
        val au = r.data?.data
        if (testo.isBlank()) return@registerForActivityResult
        lifecycleScope.launch {
            val nome = if (au != null) withContext(Dispatchers.IO) {
                try { val n = "v" + System.currentTimeMillis() + ".amr"; contentResolver.openInputStream(au)?.use { i -> Store.f(n).outputStream().use { i.copyTo(it) } }; if (Store.f(n).length() > 0) n else null } catch (_: Exception) { null }
            } else null
            dopoVocale?.invoke(testo, nome)
        }
    }

    /* foto con la fotocamera (frontale per il selfie) */
    fun fotocamera(frontale: Boolean, fn: (String) -> Unit) {
        try {
            val f = Store.f("c" + System.currentTimeMillis() + ".jpg"); scattoFile = f; dopoScatto = fn
            val u = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.files", f)
            val i = Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).putExtra(android.provider.MediaStore.EXTRA_OUTPUT, u)
                .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (frontale) i.putExtra("android.intent.extras.CAMERA_FACING", 1).putExtra("android.intent.extras.LENS_FACING_FRONT", 1).putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
            scatta.launch(i)
        } catch (_: Exception) { Ui.toast("Fotocamera non disponibile") }
    }

    /* messaggio vocale: registra la voce (se il telefono la restituisce) e la trascrive */
    fun registraVocale() {
        dopoVocale = { testo, audio -> chiedi(testo, true, audio) }
        try {
            vocale.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT").putExtra(RecognizerIntent.EXTRA_PROMPT, "Parla, registro il vocale per Soraya")
                .putExtra("android.speech.extra.GET_AUDIO_FORMAT", "audio/AMR").putExtra("android.speech.extra.GET_AUDIO", true))
        } catch (_: Exception) { Ui.toast("Registrazione vocale non disponibile") }
    }

    fun mandaPosizione() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            dopoPerm = { mandaPosizione() }; perm.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)); return
        }
        if (occupata) return
        occupata = true; pensa.value = "Cerco dove sei…"
        lifecycleScope.launch { try {
            val p = Posizione.adesso(this@MainActivity)
            if (p == null) { pensa.value = null; occupata = false; Ui.toast("Non trovo la posizione: accendi il GPS"); return@launch }
            val ind = withContext(Dispatchers.IO) { Posizione.indirizzo(this@MainActivity, p.first, p.second) }
            val map = "https://www.google.com/maps/search/?api=1&query=${p.first},${p.second}"
            Store.aggiungi(Msg("user", "📍 La mia posizione: $ind", mutableListOf(Azione("🗺️ Apri la mappa", map), Azione("🧭 OsmAnd", "geo:${p.first},${p.second}?q=${p.first},${p.second}"))))
            pensa.value = "Sto pensando…"
            val h = storia(); h.put(JSONObject().put("role", "user").put("text", "[Massi ti ha mandato la sua posizione dal telefono: $ind (coordinate ${"%.5f".format(Locale.US, p.first)}, ${"%.5f".format(Locale.US, p.second)})] Rispondi in modo naturale e breve: commenta dove si trova e, se utile, digli cosa c'è di comodo o di bello lì vicino."))
            val r = Cervello.chiedi(Cervello.persona(), h, true)?.testo ?: "Ricevuta la tua posizione: sei a $ind."
            pensa.value = null; occupata = false
            Store.aggiungi(Msg("model", r)); if (Store.d.opt.voce || live.value) Parla.dici(r)
        } catch (e: Exception) { Log.w("Soraya", "posizione: $e") } finally { occupata = false; pensa.value = null } }
    }

    /* Soraya manda un suo selfie (foto generata) */
    fun selfieDiLei(richiesta: String = "") {
        if (occupata) return
        occupata = true; pensa.value = "Si sta facendo un selfie…"
        lifecycleScope.launch { try {
            val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
            val scena = when {
                Regex("mare|spiaggia").containsMatchIn(richiesta) -> "on a sunny Italian beach"
                Regex("cucina|cucinando").containsMatchIn(richiesta) -> "in a cozy home kitchen while cooking"
                Regex("palestra").containsMatchIn(richiesta) -> "in a gym with sportswear"
                h < 10 -> listOf("at home in the morning with a cup of coffee", "near a bright window in the morning light").random()
                h < 18 -> listOf("in a cafe in an Italian old town", "walking in a park in winter with a coat and scarf", "at a desk with a laptop").random()
                else -> listOf("on a sofa at home with soft warm lamp light", "in a restaurant at dinner, elegant", "under city lights at night with a coat").random()
            }
            val cap = Cervello.chiedi(Cervello.persona(), storia().put(JSONObject().put("role", "user").put("text",
                "(Gli stai mandando un tuo selfie${if (richiesta.isNotBlank()) " perché te l'ha chiesto: \"$richiesta\"" else ""}. Scrivi SOLO la didascalia, breve e dolce, massimo 15 parole, con un'emoji.)")), false)?.testo?.lines()?.first()?.take(160) ?: "Eccomi 😊"
            val prompt = "casual smartphone selfie photo of a beautiful Italian woman about 30 years old, long dark brown wavy hair, warm brown eyes, soft natural makeup, gentle smile, $scena, fully clothed, natural light, realistic, candid, tasteful"
            val nome = Cervello.immagine(prompt, "sel" + System.currentTimeMillis() + ".jpg")
            pensa.value = null; occupata = false
            if (nome != null) Store.aggiungi(Msg("model", cap, img = nome)) else Store.aggiungi(Msg("model", "Uffa, la fotocamera non collabora 😅 riprova tra un attimo."))
            if (Store.d.opt.voce || live.value) Parla.dici(cap)
        } catch (e: Exception) { Log.w("Soraya", "selfie: $e") } finally { occupata = false; pensa.value = null } }
    }

    /* ---------- microfono ---------- */
    fun microfono() {
        if (ascolta.value) { rec?.stopListening(); return }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            dopoPerm = { ascolta() }; perm.launch(arrayOf(Manifest.permission.RECORD_AUDIO)); return
        }
        ascolta()
    }

    private fun ascoltaDopo() { lifecycleScope.launch { delay(350); if (live.value && !Parla.parla.value && !occupata) ascolta() } }

    fun ascolta() {
        Cervello.scalda()
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { Ui.toast("Il riconoscimento vocale non è disponibile su questo telefono"); return }
        Parla.ferma()
        try { rec?.destroy() } catch (_: Exception) {}
        rec = SpeechRecognizer.createSpeechRecognizer(this)
        var fin = ""
        rec?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) { ascolta.value = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(e: Int) { ascolta.value = false; fine(fin) }
            override fun onResults(r: Bundle?) {
                ascolta.value = false
                fin = r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty(); fine(fin)
            }
            override fun onPartialResults(r: Bundle?) {
                r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let { sentito.value = it; if (live.value) liveTesto.value = it }
            }
            override fun onEvent(t: Int, b: Bundle?) {}
        })
        sentito.value = ""; ascolta.value = true
        try {
            rec?.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true))
        } catch (_: Exception) { ascolta.value = false }
    }

    private fun fine(fin: String) {
        val t = fin.trim(); sentito.value = ""
        if (t.isNotBlank()) {
            tentativi = 0
            if (live.value && Regex("^(chiudi( il)? live|fine|ciao soraya|arrivederci)$", RegexOption.IGNORE_CASE).matches(t)) { Parla.dici("A dopo, Massi."); fineLive(false); return }
            chiedi(t, true)
        } else if (live.value && tentativi < 2) { tentativi++; lifecycleScope.launch { delay(300); if (live.value) ascolta() } }
        else if (live.value) { tentativi = 0; liveTesto.value = "Tocca il mio volto o \"Parla\" quando vuoi" }
    }

    fun iniziaLive() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            dopoPerm = { iniziaLive() }; perm.launch(arrayOf(Manifest.permission.RECORD_AUDIO)); return
        }
        live.value = true; pannello.value = false
        LiveServizio.chiudi = { runOnUiThread { fineLive() } }; LiveServizio.avvia(this)
        val s = if (Store.d.opt.fid) "Ciao amore, dimmi pure." else "Ciao Massi, dimmi pure."
        liveTesto.value = s
        Parla.dici(s) { if (live.value) ascolta() }
    }

    fun fineLive(zitta: Boolean = true) {
        live.value = false; try { rec?.cancel() } catch (_: Exception) {}; ascolta.value = false
        LiveServizio.ferma(this)
        if (zitta) Parla.ferma()
    }
}
