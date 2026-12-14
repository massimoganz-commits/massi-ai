package com.massi.scatto

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    val tab = mutableIntStateOf(0)
    val aperta = mutableStateOf<String?>(null) // id della foto aperta nello studio

    private val scegli = registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(200)) { l -> if (l.isNotEmpty()) aggiungi(l) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        setContent { Tema { BackHandler(aperta.value != null) { aperta.value = null }; App(this) } }
        ricevi(intent)
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); ricevi(intent) }
    override fun onResume() { super.onResume(); Store.ver.intValue++ }

    /* foto condivise da Galleria / Google Foto verso Scatto */
    private fun ricevi(i: Intent?) {
        i ?: return
        val l: List<Uri> = when (i.action) {
            Intent.ACTION_SEND -> listOfNotNull(if (android.os.Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else @Suppress("DEPRECATION") i.getParcelableExtra(Intent.EXTRA_STREAM))
            Intent.ACTION_SEND_MULTIPLE -> (if (android.os.Build.VERSION.SDK_INT >= 33) i.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java) else @Suppress("DEPRECATION") i.getParcelableArrayListExtra(Intent.EXTRA_STREAM)) ?: emptyList()
            else -> emptyList()
        }
        android.util.Log.w("Scatto", "ricevute ${l.size} foto da ${i.action}")
        if (l.isNotEmpty()) aggiungi(l)
    }

    fun scegliFoto() {
        try { scegli.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } catch (_: Exception) { Ui.toast("Galleria non disponibile") }
    }

    private fun nome(u: Uri): String = try {
        contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    } catch (_: Exception) { null } ?: "foto.jpg"

    /* analisi tecnica sul telefono, poi giudizio AI sulle prime 40 */
    private val coda = ArrayList<Uri>()
    private var analizzando = false

    fun aggiungi(nuoveUri: List<Uri>) {
        coda.addAll(nuoveUri.filter { it !in coda })
        if (analizzando) return
        analizzando = true; Lavoro.attivo.value = true; Lavoro.ferma = false
        lifecycleScope.launch {
            val nuove = ArrayList<Foto>()
            while (coda.isNotEmpty() && !Lavoro.ferma) {
            val lista = coda.toList(); coda.clear()
            withContext(Dispatchers.Default) {
                lista.forEachIndexed { n, u ->
                    if (Lavoro.ferma) return@forEachIndexed
                    Lavoro.testo.value = "Analizzo ${n + 1} di ${lista.size}"; Lavoro.pct.value = n.toFloat() / lista.size
                    try { contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                    if (Store.d.foto.any { it.uri == u.toString() }) return@forEachIndexed
                    android.util.Log.w("Scatto", "analizzo $u")
                    val b = Img.carica(this@MainActivity, u, 640) ?: return@forEachIndexed
                    val (w, h) = try { Img.dimensioni(this@MainActivity, u) } catch (_: Exception) { b.width to b.height }
                    val m = Tecnica.misure(b); val v = Tecnica.volti(b); val (sc, cat, mot) = Tecnica.giudica(m, v, w, h)
                    val f = Foto(System.currentTimeMillis().toString(36) + (1000..9999).random(), u.toString(), nome(u), dataFoto(u), System.currentTimeMillis(),
                        w, h, sc, cat, cat, mot, Tecnica.dhash(b), volto = v.box)
                    Img.jpeg(if (maxOf(b.width, b.height) > 360) android.graphics.Bitmap.createScaledBitmap(b, if (b.width >= b.height) 360 else 360 * b.width / b.height, if (b.height > b.width) 360 else 360 * b.height / b.width, true) else b, Store.miniatura(f), 78)
                    withContext(Dispatchers.Main) { Store.d.foto.add(0, f); Store.ver.intValue++ }
                    android.util.Log.w("Scatto", "fatta ${f.nome}: ${f.score}")
                    nuove.add(f)
                }
            }
            }
            coda.clear()
            Store.doppioni(); Store.salva()
            analizzando = false; Lavoro.attivo.value = aiInCorso
            if (nuove.isEmpty()) { Ui.toast("Nessuna foto nuova"); return@launch }
            Ui.toast("${nuove.size} foto controllate")
            if (Store.d.aiAuto) giudizioAi(nuove.take(40), auto = true)
        }
    }

    private fun dataFoto(u: Uri): Long = try {
        contentResolver.openInputStream(u)?.use { s ->
            val e = androidx.exifinterface.media.ExifInterface(s)
            e.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_DATETIME_ORIGINAL)?.let { java.text.SimpleDateFormat("yyyy:MM:dd HH:mm:ss", java.util.Locale.US).parse(it)?.time }
        } ?: System.currentTimeMillis()
    } catch (_: Exception) { System.currentTimeMillis() }

    private var aiInCorso = false

    fun giudizioAi(lista: List<Foto>, auto: Boolean = false) {
        val l = lista.filter { it.ai == null }
        if (l.isEmpty()) { if (!auto) Ui.toast("Hanno già tutte il giudizio AI"); return }
        if (aiInCorso) return
        aiInCorso = true; Lavoro.attivo.value = true; Lavoro.ferma = false
        lifecycleScope.launch {
            var ok = 0; var ko = 0
            for ((n, f) in l.withIndex()) {
                if (Lavoro.ferma) break
                Lavoro.testo.value = "Giudizio da esperto (AI) ${n + 1} di ${l.size}"; Lavoro.pct.value = n.toFloat() / l.size
                val b = withContext(Dispatchers.IO) { Img.carica(this@MainActivity, Uri.parse(f.uri), 1024) }
                val a = b?.let { Gemini.analizza(it) }
                if (a != null) { f.ai = a; Store.catDaAi(f); ok++; Store.salva() } else { ko++; if (ko >= 3 && ok == 0) { Ui.toast("AI non disponibile adesso: resta il giudizio tecnico"); break } }
            }
            aiInCorso = false; Lavoro.attivo.value = analizzando; Store.salva()
            if (!auto || ok > 0) Ui.toast("Giudizio AI fatto su $ok foto")
        }
    }

    fun lancia(fn: suspend () -> Unit) { lifecycleScope.launch { fn() } }
}
