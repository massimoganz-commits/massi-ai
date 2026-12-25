package com.massi.ricette

import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf

class MainActivity : ComponentActivity() {
    val scheda = mutableIntStateOf(0)
    val aperta = mutableStateOf<Int?>(null)
    val cucina = mutableStateOf(false)
    val impostazioni = mutableStateOf(false)
    private var dopoDetta: ((String) -> Unit)? = null
    private val detta = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { dopoDetta?.invoke(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this); Voce.init(this); Aspetto.init(this)
        if (Store.s.settimana.isEmpty()) Store.nuovaSettimana()
        setContent {
            Tema {
                BackHandler(aperta.value == null && !impostazioni.value && scheda.intValue != 0) { scheda.intValue = 0 }   // indietro da una scheda torna alla prima, non chiude l'app
                BackHandler(aperta.value != null || impostazioni.value) { if (cucina.value) schermoAcceso(false) else if (aperta.value != null) aperta.value = null else impostazioni.value = false }
                App(this)
            }
        }
    }

    override fun onPause() { super.onPause(); Voce.zitto() }

    fun schermoAcceso(si: Boolean) {
        cucina.value = si
        if (si && Store.s.schermoAcceso) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else if (!si) { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); Voce.zitto() }
    }

    fun parla(fn: (String) -> Unit) {
        dopoDetta = fn
        try {
            detta.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT").putExtra(RecognizerIntent.EXTRA_PROMPT, "Cosa hai in casa?"))
        } catch (_: Exception) {}
    }

    fun video(nome: String) = videoRicerca("$nome ricetta")
    fun videoRicerca(q: String) {
        val u = android.net.Uri.parse("https://www.youtube.com/results?search_query=" + android.net.Uri.encode(q))
        try { startActivity(Intent(Intent.ACTION_VIEW, u)) } catch (_: Exception) {}
    }

    fun condividi(testo: String) {
        try { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, testo), "Condividi")) } catch (_: Exception) {}
    }
}
