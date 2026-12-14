package com.massi.melodia

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/* Il lettore: una canzone alla volta, avanti/indietro, ripeti. */
object Lettore {
    private var mp: MediaPlayer? = null
    var cur by mutableStateOf<String?>(null)
    var suona by mutableStateOf(false)
    var pos by mutableIntStateOf(0)
    var durata by mutableIntStateOf(0)
    lateinit var app: Context

    fun play(s: Song) {
        if (cur == s.id && mp != null) { if (suona) pausa() else riprendi(); return }
        ferma()
        try {
            val m = MediaPlayer()
            m.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            m.setWakeMode(app, PowerManager.PARTIAL_WAKE_LOCK)
            m.setDataSource(Store.f(s.file).absolutePath)
            m.setOnPreparedListener { it.start(); durata = it.duration; suona = true }
            m.setOnCompletionListener { fine() }
            m.setOnErrorListener { _, w, x -> Log.w("Melodia", "player $w $x"); Ui.toast("Non riesco a suonare questa canzone"); suona = false; true }
            m.prepareAsync(); mp = m; cur = s.id; pos = 0
        } catch (e: Exception) { Log.w("Melodia", "play: $e"); Ui.toast("Non riesco a suonare questa canzone") }
    }
    fun pausa() { try { mp?.pause() } catch (_: Exception) {}; suona = false }
    fun riprendi() { try { mp?.start(); suona = true } catch (_: Exception) {} }
    fun vai(ms: Int) { try { mp?.seekTo(ms); pos = ms } catch (_: Exception) {} }
    fun ferma() { try { mp?.release() } catch (_: Exception) {}; mp = null; suona = false; pos = 0 }
    fun chiudi() { ferma(); cur = null }
    fun aggiorna() { try { mp?.let { if (it.isPlaying) pos = it.currentPosition } } catch (_: Exception) {} }

    private fun fine() {
        if (Store.rep) { vai(0); riprendi(); return }
        val L = Store.songs; val i = L.indexOfFirst { it.id == cur }
        if (i >= 0 && i < L.size - 1) play(L[i + 1]) else { suona = false; vai(0) }
    }
    fun salta(d: Int) {
        val L = Store.songs; if (L.isEmpty()) return
        val i = L.indexOfFirst { it.id == cur }; if (i < 0) return
        val n = L[(i + d + L.size) % L.size]
        if (n.id != cur) play(n) else { vai(0); riprendi() }
    }
    fun precedente() { if (pos > 3000) vai(0) else salta(-1) }
}

fun fmt(ms: Int): String { val s = ms / 1000; return "${s / 60}:" + (s % 60).toString().padStart(2, '0') }

/* Creazione delle canzoni: va avanti anche se l'app va in secondo piano. */
object Crea {
    val scope = MainScope()
    var lavoro by mutableStateOf(false)
    var passo by mutableIntStateOf(0)          // 0 niente, 1 testo, 2 musica, 3 preparo, 4 fatto
    var scritta2 by mutableStateOf("Compongo e canto la musica")
    var barra by mutableFloatStateOf(0f)
    var errore by mutableStateOf("")
    var aperto by mutableStateOf<String?>(null)
    var soloTesto by mutableStateOf(false)
    var pendTitle = ""
    private var job: Job? = null

    private fun tags(g: Gen, voce: String, extra: String) =
        g.tags + ", " + (VOC.firstOrNull { it.first == voce }?.second ?: VOC[0].second) + (if (extra.isNotBlank()) ", $extra" else "") + ", " + Store.lingua().en + " lyrics, high quality"

    private suspend fun musica(tags: String, lyrics: String, d: Int) =
        if (Store.eng == "pro") Rete.pro(tags, lyrics, d).also { Store.ver.intValue++ }
        else Rete.musica(tags, lyrics, d) { s -> scritta2 = if (s == "start") "Compongo e canto la musica" else "Compongo la musica — $s" }

    fun nuova(desc: String, own: Boolean, ownT: String, extra: String, onTesto: (String) -> Unit) {
        if (lavoro) return
        val g = Store.gen(); val v = VOC[Store.vi].first; val d = DUR[Store.di].second
        if (desc.isBlank() && !(own && ownT.isNotBlank())) { errore = "Scrivi di cosa parla la canzone."; return }
        if (own && ownT.isBlank() && v != "Strumentale") { errore = "Incolla il tuo testo, oppure togli \"Ho già il testo\"."; return }
        if (Store.eng == "pro" && Store.pcode.isBlank()) { errore = "Per la qualità Pro serve un pacchetto o un codice Pro."; Ui.pro = true; return }
        errore = ""; lavoro = true; passo = 1; barra = 0.04f; scritta2 = "Compongo e canto la musica"
        job = scope.launch {
            var ti: Job? = null
            try {
                val title: String; val lyrics: String
                if (v == "Strumentale") { lyrics = "[instrumental]"; title = if (desc.isNotBlank()) desc.split(Regex("\\s+")).take(4).joinToString(" ") else "Strumentale" }
                else if (own) {
                    lyrics = ownT; val pt = pendTitle; pendTitle = ""
                    title = pt.ifBlank { if (desc.isNotBlank()) desc.split(Regex("\\s+")).take(5).joinToString(" ") else ownT.replace(Regex("\\[.*?]"), "").trim().lines().first().take(40) }
                } else { val r = Rete.scriviTesto(desc, g, v, d); title = r.first; lyrics = r.second; onTesto(lyrics) }
                val t2 = title.replaceFirstChar { it.uppercase() }
                passo = 2; barra = 0.25f
                ti = launch { while (true) { delay(1000); barra = minOf(0.9f, barra + 0.022f) } }
                val (b, mime) = musica(tags(g, v, extra), lyrics, d)
                ti.cancel(); passo = 3; barra = 0.96f
                val id = Store.uid()
                val file = withContext(Dispatchers.IO) { Store.salvaAudio(id, b, mime) }
                val s = Song(id, System.currentTimeMillis(), t2, lyrics, g.n, v, Store.lingua().n, d, desc, file, mime)
                Store.aggiungi(s); aperto = id; passo = 4; barra = 1f
                Lettore.play(s); avvisa("🎵 \"$t2\" è pronta", "Tocca per ascoltarla")
                delay(1500); passo = 0
            } catch (e: Exception) {
                Log.w("Melodia", "crea: $e"); errore = (e as? Errore)?.message ?: "Qualcosa è andato storto. Riprova."; passo = 0
                avvisa("Melodia: la canzone non è riuscita", errore)
            } finally { ti?.cancel(); lavoro = false }
        }
    }

    fun nuovaVersione(s: Song) {
        if (lavoro) { Ui.toast("Aspetta, sto già creando una canzone"); return }
        if (Store.eng == "pro" && Store.pcode.isBlank()) { Ui.pro = true; return }
        val g = GEN.firstOrNull { it.n == s.genre } ?: GEN[0]; val d = if (s.dur > 0) s.dur else 60
        errore = ""; lavoro = true; passo = 2; barra = 0.25f; scritta2 = "Nuova versione: compongo la musica"; Ui.suInCima++
        job = scope.launch {
            val ti = launch { while (true) { delay(1000); barra = minOf(0.9f, barra + 0.022f) } }
            try {
                val (b, mime) = if (Store.eng == "pro") Rete.pro(tags(g, s.voice, ""), s.lyrics, d)
                    else Rete.musica(tags(g, s.voice, ""), s.lyrics, d) { m -> if (m != "start") scritta2 = "Nuova versione — $m" }
                ti.cancel(); passo = 3; barra = 0.96f
                val n = Regex("\\(v(\\d+)\\)$").find(s.title)?.groupValues?.get(1)?.toIntOrNull() ?: 1
                val id = Store.uid()
                val file = withContext(Dispatchers.IO) { Store.salvaAudio(id, b, mime) }
                val nu = s.copy(id = id, t = System.currentTimeMillis(), title = s.title.replace(Regex(" \\(v\\d+\\)$"), "") + " (v${n + 1})", file = file, mime = mime, voc = null, bgm = null)
                Store.aggiungi(nu); aperto = id; passo = 4; barra = 1f; Lettore.play(nu)
                avvisa("🎵 \"${nu.title}\" è pronta", "Tocca per ascoltarla")
                delay(1500); passo = 0
            } catch (e: Exception) { errore = (e as? Errore)?.message ?: "Qualcosa è andato storto. Riprova."; passo = 0 }
            finally { ti.cancel(); lavoro = false }
        }
    }

    fun scriviSolo(desc: String, fatto: (String, String) -> Unit) {
        if (lavoro || soloTesto) return
        if (desc.isBlank()) { errore = "Scrivi di cosa parla la canzone."; return }
        val v = VOC[Store.vi].first
        if (v == "Strumentale") { errore = "Per un brano strumentale non serve il testo."; return }
        errore = ""; soloTesto = true
        scope.launch {
            try { val r = Rete.scriviTesto(desc, Store.gen(), v, DUR[Store.di].second); pendTitle = r.first; fatto(r.first, r.second); Ui.toast("Testo pronto: correggilo e premi Crea") }
            catch (e: Exception) { errore = e.message ?: "Errore" } finally { soloTesto = false }
        }
    }

    /* notifica quando la canzone è pronta (utile se intanto si usa il telefono) */
    fun avvisa(titolo: String, testo: String) {
        val c = Lettore.app
        try {
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
            val nm = c.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("pronte", "Canzoni pronte", NotificationManager.IMPORTANCE_DEFAULT))
            val pi = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
            nm.notify(7, NotificationCompat.Builder(c, "pronte").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(titolo).setContentText(testo).setContentIntent(pi).setAutoCancel(true).build())
        } catch (e: Exception) { Log.w("Melodia", "notifica: $e") }
    }
}

/* File: condividi, scarica nella cartella Download, importa dal telefono. */
object FileAudio {
    fun nome(s: Song) = s.title.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().ifBlank { "canzone" }

    fun testo(s: Song) = s.title + "\n\n" + (if (s.lyrics.isNotBlank()) pretty(s.lyrics) else "(testo non disponibile)") +
        "\n\nGenere: " + s.genre + " · Voce: " + s.voice + "\nCreata con Melodia il " + SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ITALY).format(Date(s.t)) + "\n"

    fun condividi(c: Context, s: Song) {
        try {
            val u = FileProvider.getUriForFile(c, c.packageName + ".files", Store.f(s.file))
            val i = Intent(Intent.ACTION_SEND).setType(s.mime).putExtra(Intent.EXTRA_STREAM, u)
                .putExtra(Intent.EXTRA_TEXT, s.title + "\n\n" + pretty(s.lyrics) + "\n\n🎵 Creata con Melodia").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            i.clipData = ClipData.newRawUri("", u)
            c.startActivity(Intent.createChooser(i, "Condividi \"${s.title}\""))
        } catch (e: Exception) { Log.w("Melodia", "condividi: $e"); Ui.toast("Condivisione non disponibile") }
    }

    fun copia(c: Context, s: Song) {
        (c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("testo", s.title + "\n\n" + pretty(s.lyrics)))
        Ui.toast("Testo copiato")
    }

    /* salva in Download (Android 10+ senza permessi) */
    fun scarica(c: Context, dati: File?, bytes: ByteArray?, nome: String, mime: String): Boolean = try {
        if (Build.VERSION.SDK_INT >= 29) {
            val v = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, nome); put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Melodia")
            }
            val u = c.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) ?: throw Exception("insert")
            c.contentResolver.openOutputStream(u)!!.use { o -> if (dati != null) dati.inputStream().use { it.copyTo(o) } else o.write(bytes!!) }
        } else {
            val d = File(c.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "Melodia").apply { mkdirs() }
            val f = File(d, nome); if (dati != null) dati.copyTo(f, true) else f.writeBytes(bytes!!)
        }
        Log.w("Melodia", "scaricato: $nome"); true
    } catch (e: Exception) { Log.w("Melodia", "scarica: $e"); false }

    fun importa(c: Context, uris: List<Uri>) {
        Crea.scope.launch {
            var n = 0
            withContext(Dispatchers.IO) {
                for (u in uris) try {
                    var nome = "Canzone"
                    c.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) nome = it.getString(0) ?: nome }
                    val mime = c.contentResolver.getType(u) ?: "audio/mpeg"
                    val id = Store.uid() + n
                    val b = c.contentResolver.openInputStream(u)!!.use { it.readBytes() }
                    val file = Store.salvaAudio(id, b, mime)
                    val s = Song(id, System.currentTimeMillis() + n, nome.substringBeforeLast('.').take(60).ifBlank { "Canzone" }, "", "Importata", "—", "", 0, "", file, mime)
                    withContext(Dispatchers.Main) { Store.aggiungi(s) }; n++
                } catch (e: Exception) { Log.w("Melodia", "importa: $e") }
            }
            Ui.toast(if (n == 1) "1 canzone aggiunta" else "$n canzoni aggiunte")
        }
    }
}
