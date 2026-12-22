package com.massi.agente

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    companion object { /** l'app quando è davanti: da qui il telefono lascia sempre aprire le altre app */ var davanti: MainActivity? = null }
    val scheda = mutableIntStateOf(0)
    val risposta = mutableStateOf(if (BuildConfig.PROFILO == "francy") "Tocca il microfono e parla, oppure scrivi un comando." else "Toccami e parla, oppure scrivi un comando.")
    val sentito = mutableStateOf("")
    val pensa = mutableStateOf(false)

    val PERMESSI = arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE,
        Manifest.permission.SEND_SMS, Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR) +
        (if (android.os.Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.POST_NOTIFICATIONS) else emptyArray())

    private val perm = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { Store.ver.intValue++ }
    private val detta = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { comando(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this); Parla.init(this); Avvisi.canali(this)
        setContent { Tema { App(this) } }
        leggi(intent)
        if (savedInstanceState == null && PERMESSI.any { !Azioni.ok(this, it) }) perm.launch(PERMESSI)
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); leggi(intent) }
    override fun onResume() { super.onResume(); davanti = this; Store.ver.intValue++; guarda?.cancel(); guarda = lifecycleScope.launch { tieniDOcchio() } }
    override fun onPause() { if (davanti === this) davanti = null; guarda?.cancel(); smetti(); super.onPause() }

    /** 0 spento, 1 acceso, 2 acceso nelle impostazioni ma Android non ha ancora collegato il servizio */
    val statoMani = mutableIntStateOf(0)
    private var guarda: kotlinx.coroutines.Job? = null
    /** Finché l'app è davanti ricontrolla i permessi ogni secondo: appena ne accendi uno la schermata cambia da sola. */
    private suspend fun tieniDOcchio() {
        var prima = ""; var attesa = 0; var giro = 0; var vivo = false
        while (true) {
            val on = maniAttive()
            attesa = if (on && Mani.istanza == null) attesa + 1 else 0
            statoMani.intValue = if (!on) 0 else if (attesa > 4) 2 else 1
            if (giro++ % 5 == 0) vivo = mancaVivo()
            if (Guida.attiva && attesa == 3) Nascosto.ricollega(this)   // una volta sola: se non va, la schermata dice cosa fare
            val ora = "$on ${statoMani.intValue} ${leggeNotifiche()} ${batteriaLibera()} ${permessiOk()} $vivo"
            if (ora != prima) { prima = ora; Store.ver.intValue++ }
            kotlinx.coroutines.delay(2000)
        }
    }

    private fun leggi(i: Intent?) {
        if (i == null) return
        if (i.hasExtra("scheda")) scheda.intValue = i.getIntExtra("scheda", 0)
        if (i.getBooleanExtra("ascolta", false) || i.action == Intent.ACTION_ASSIST) { scheda.intValue = 0; ascolta() }
    }

    fun permessi() = perm.launch(PERMESSI)

    fun ascolta() {
        Parla.zitto()
        if (Vivo.ascolta.value) { smetti(); return }
        // ascolto dentro l'app, con l'onda che segue la voce; se non si può, resta la finestra di Google come prima
        if (Azioni.ok(this, Manifest.permission.RECORD_AUDIO) && !Registratore.attivo.value && android.speech.SpeechRecognizer.isRecognitionAvailable(this)) { ascoltaQui(); return }
        ascoltaGoogle()
    }

    private var orecchio: android.speech.SpeechRecognizer? = null
    private fun smetti() { orecchio?.destroy(); orecchio = null; Vivo.ascolta.value = false; Vivo.livello.floatValue = 0f }
    private fun ascoltaQui() {
        val s = try { android.speech.SpeechRecognizer.createSpeechRecognizer(this) } catch (_: Exception) { return ascoltaGoogle() }
        orecchio = s; Vivo.ascolta.value = true; sentito.value = ""; var ultimo = ""; var pronto = false
        fun fine(t: String) { if (orecchio !== s) return; smetti(); if (t.isNotBlank()) comando(t) else risposta.value = "Non ho sentito niente. Tocca e riprova." }
        s.setRecognitionListener(object : android.speech.RecognitionListener {
            override fun onResults(b: Bundle?) = fine(b?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()?.ifBlank { ultimo } ?: ultimo)
            override fun onPartialResults(b: Bundle?) { b?.getStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let { ultimo = it; sentito.value = it } }
            override fun onError(e: Int) { if (orecchio !== s) return
                when {
                    ultimo.isNotBlank() -> fine(ultimo)
                    e == android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> { smetti(); risposta.value = "Mi serve il permesso del microfono: lo trovi in Preparazione." }
                    e == android.speech.SpeechRecognizer.ERROR_RECOGNIZER_BUSY || e == android.speech.SpeechRecognizer.ERROR_CLIENT -> { smetti(); risposta.value = "Un attimo: sto già ascoltando. Tocca e riprova." }
                    pronto && e in listOf(android.speech.SpeechRecognizer.ERROR_NO_MATCH, android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT) -> fine(ultimo)
                    else -> { smetti(); ascoltaGoogle() }
                } }
            override fun onRmsChanged(v: Float) { Vivo.livello.floatValue = ((v + 2) / 12).coerceIn(0f, 1f) }
            override fun onReadyForSpeech(b: Bundle?) { pronto = true }
            override fun onBeginningOfSpeech() {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(t: Int, b: Bundle?) {}
        })
        s.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true).putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName))
        lifecycleScope.launch { kotlinx.coroutines.delay(20_000); if (orecchio === s) fine(ultimo) }
    }

    private fun ascoltaGoogle() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT").putExtra(RecognizerIntent.EXTRA_PROMPT, "Dimmi cosa devo fare")
        try { detta.launch(i) } catch (_: Exception) { risposta.value = "Il riconoscimento vocale non è disponibile: scrivi il comando." }
    }

    private var rubricaCache: List<String> = emptyList()
    private var appCache: List<String> = emptyList()
    private var cacheQuando = 0L
    fun comando(frase: String) {
        if (frase.isBlank()) return
        if (pensa.value) { risposta.value = "Sto già pensando al comando di prima: un attimo."; return }
        sentito.value = frase; pensa.value = true; risposta.value = "Ci penso…"
        Store.d.comandi.add(0, frase); while (Store.d.comandi.size > 12) Store.d.comandi.removeAt(Store.d.comandi.size - 1); Store.salva()
        lifecycleScope.launch {
            try {
                if (System.currentTimeMillis() - cacheQuando > 60_000 || rubricaCache.isEmpty()) {
                    val (r, a) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        Azioni.contatti(this@MainActivity).map { it.first }.distinct() to Azioni.app(this@MainActivity).map { it.first }
                    }
                    rubricaCache = r; appCache = a; cacheQuando = System.currentTimeMillis()
                }
                val rubrica = rubricaCache; val installate = appCache
                if (Guida.attiva && maniAttive() && Mani.istanza == null) Nascosto.ricollega(this@MainActivity)
                val subito = Veloce.capisci(frase, rubrica, installate) ?: if (Guida.attiva && maniAttive() && Veloce.dentroApp(frase, installate)) Veloce.Ordine("guida", testo = frase) else null
                android.util.Log.i("Guida", "COMANDO ${if (subito != null) "subito: ${subito.azione}" else "all'AI"}")
                val j = if (subito != null) org.json.JSONObject().put("azione", subito.azione).put("chi", subito.chi).put("testo", subito.testo).put("app", subito.app).put("dire", subito.dire)
                    else Cervello.comando(frase, Store.profilo(), rubrica, installate)
                val r = if (j == null) "Non riesco a collegarmi all'intelligenza artificiale (${Cervello.ultimoErrore}). Riprova tra poco." else Azioni.esegui(this@MainActivity, j)
                android.util.Log.i("Guida", "RISPOSTA: ${r.length} caratteri"); if (j != null) Cervello.ricorda(frase, r)
                risposta.value = r; Parla.di(r)
            } catch (e: Exception) {
                android.util.Log.w("Guida", "comando: $e")
                risposta.value = "Qualcosa è andato storto (${e.javaClass.simpleName}): riprova."
            } finally { pensa.value = false; Store.ver.intValue++ }
        }
    }

    /** Va dritto a "Usa il telefono", senza far decidere all'AI quale azione serve. */
    fun usaTelefono(frase: String) { sentito.value = frase; val r = Guida.avvia(this, frase); risposta.value = r; if (!Guida.lavora.value) Parla.di(r) }

    fun leggeNotifiche() = NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
    fun maniAttive() = (Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: "").contains("$packageName/")
    fun batteriaLibera() = getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
    fun permessiOk() = PERMESSI.all { Azioni.ok(this, it) }

    /** Sui vivo c'è un permesso in più per aprire le altre app dal sottofondo: vero se manca, null se non si può sapere. */
    fun vivoBloccato(): Boolean? { if (!android.os.Build.MANUFACTURER.equals("vivo", true)) return null
        return try { contentResolver.query(Uri.parse("content://com.vivo.permissionmanager.provider.permission/start_bg_activity"), null, "pkgname = ?", arrayOf(packageName), null)?.use { c -> if (c.moveToFirst()) { val k = c.getColumnIndex("currentstate"); if (k >= 0) c.getInt(k) == 1 else null } else null } } catch (_: Exception) { null } }
    fun mancaVivo() = vivoBloccato() ?: Guida.bloccoVisto.value
    private fun apriVivo() { for (i in listOf(Intent().setClassName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.SoftPermissionDetailActivity").putExtra("packagename", packageName), Intent("secure.intent.action.softPermissionDetail").putExtra("packagename", packageName), Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))) try { startActivity(i); Guida.bloccoVisto.value = false; return } catch (_: Exception) {} }

    fun apri(azione: String) {
        if (azione == "vivo") return apriVivo()
        val i = when (azione) {
            "notifiche" -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            "mani" -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            "batteria" -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
            "app" -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            else -> Intent(Intent.ACTION_VIEW, Uri.parse(azione))
        }
        try { startActivity(i) } catch (_: Exception) { try { startActivity(Intent(Settings.ACTION_SETTINGS)) } catch (_: Exception) {} }
    }
}
