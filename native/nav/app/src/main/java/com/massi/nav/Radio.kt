package com.massi.nav

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder

data class Stazione(val id: String = "", val nome: String = "", val url: String = "", val tag: String = "", val luogo: String = "")

/* Radio internet: stazioni italiane dalla Radio Browser API (gratis, senza chiave), lettore del telefono (MediaPlayer).
   Pausa = mi stacco dalla diretta, Play = mi ricollego (una radio in diretta non si "riprende" da dove era).
   Quando parla la voce della guida il volume si abbassa da solo (vedi Voce.kt). */
object Radio {
    var stazione by mutableStateOf<Stazione?>(null)
    var acceso by mutableStateOf(false)      // sta suonando (o si sta collegando)
    var carica by mutableStateOf(false)      // mi sto collegando
    private var lista: List<Stazione> = emptyList()   // da qui prendo la prossima/precedente
    private var mp: MediaPlayer? = null
    private var app: Context? = null
    private var focus: AudioFocusRequest? = null
    private var bassa = false       // abbassata per la voce o per un'altra app
    private var parla = false       // la voce della guida sta parlando
    private var riprendiDopo = false
    private val main = Handler(Looper.getMainLooper())

    private val SERVER = listOf("https://de1.api.radio-browser.info", "https://fi1.api.radio-browser.info", "https://all.api.radio-browser.info")

    /* radio italiane: senza nome le più ascoltate, con un nome quelle che lo contengono. null = servizio non raggiungibile */
    suspend fun cerca(nome: String): List<Stazione>? = withContext(Dispatchers.IO) {
        val q = "/json/stations/search?countrycode=IT&hidebroken=true&order=clickcount&reverse=true&limit=80" +
            (nome.trim().takeIf { it.isNotEmpty() }?.let { "&name=" + URLEncoder.encode(it, "UTF-8") } ?: "")
        for (s in SERVER) {
            try {
                return@withContext JsonParser.parseString(Rete.get(s + q, 8000)).asJsonArray.mapNotNull { e ->
                    val o = e.asJsonObject
                    val u = o.get("url_resolved")?.asString?.ifBlank { null } ?: o.get("url")?.asString?.ifBlank { null } ?: return@mapNotNull null
                    Stazione(o.get("stationuuid")?.asString ?: u, o.get("name")?.asString?.trim().orEmpty().ifBlank { "Radio" }, u,
                        o.get("tags")?.asString.orEmpty().split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(3).joinToString(", "),
                        o.get("state")?.asString.orEmpty())
                }.distinctBy { it.nome.lowercase() }
            } catch (e: Exception) { Log.w("Nav", "radio $s: $e") }
        }
        null
    }

    private val ascolta = AudioManager.OnAudioFocusChangeListener { f ->
        main.post {
            when (f) {
                AudioManager.AUDIOFOCUS_LOSS -> pausa()                                   // un'altra app di musica
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> if (parla) volume(true) else { riprendiDopo = acceso; mp?.let { try { it.pause() } catch (_: Exception) {} } }   // telefonata
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> volume(true)
                AudioManager.AUDIOFOCUS_GAIN -> { volume(parla); if (riprendiDopo) { riprendiDopo = false; mp?.let { try { it.start() } catch (_: Exception) {} } } }
            }
        }
    }

    private fun chiediFocus(c: Context): Boolean {
        val am = c.getSystemService(AudioManager::class.java)
        val r = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setWillPauseWhenDucked(false).setOnAudioFocusChangeListener(ascolta, main).build()
        focus = r
        return am.requestAudioFocus(r) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun lasciaFocus() { val c = app ?: return; focus?.let { c.getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) }; focus = null }

    private fun volume(giu: Boolean) {
        if (giu != bassa && mp != null) Log.w("Nav", "radio volume: " + if (giu) "abbassato" else "normale")
        bassa = giu; val v = if (giu) 0.15f else 1f; try { mp?.setVolume(v, v) } catch (_: Exception) {}
    }

    /* controlli multimediali di Android (tendina, blocco schermo, cuffie Bluetooth) */
    var sessione: android.media.session.MediaSession? = null
    private fun aggiornaSessione() {
        val c = app ?: return
        val ses = sessione ?: android.media.session.MediaSession(c, "MassiNavRadio").also { sessione = it
            it.setCallback(object : android.media.session.MediaSession.Callback() {
                override fun onPlay() { riprendi(c) }
                override fun onPause() { pausa() }
                override fun onStop() { chiudi() }
                override fun onSkipToNext() { prossima(c, 1) }
                override fun onSkipToPrevious() { prossima(c, -1) }
            }, main)
        }
        ses.setMetadata(android.media.MediaMetadata.Builder()
            .putString(android.media.MediaMetadata.METADATA_KEY_TITLE, stazione?.nome ?: "Radio")
            .putString(android.media.MediaMetadata.METADATA_KEY_ARTIST, when { carica -> "Mi collego…"; acceso -> "In onda · Massi Nav"; else -> "In pausa · Massi Nav" }).build())
        ses.setPlaybackState(android.media.session.PlaybackState.Builder()
            .setActions(android.media.session.PlaybackState.ACTION_PLAY or android.media.session.PlaybackState.ACTION_PAUSE or android.media.session.PlaybackState.ACTION_PLAY_PAUSE or
                android.media.session.PlaybackState.ACTION_STOP or android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT or android.media.session.PlaybackState.ACTION_SKIP_TO_PREVIOUS)
            .setState(when { carica -> android.media.session.PlaybackState.STATE_BUFFERING; acceso -> android.media.session.PlaybackState.STATE_PLAYING; else -> android.media.session.PlaybackState.STATE_PAUSED }, 0L, 1f).build())
        ses.isActive = true
    }

    /* la voce della guida inizia/finisce di parlare (chiamata da Voce, da un thread qualsiasi) */
    fun voce(inizia: Boolean) {
        main.post {
            parla = inizia; volume(inizia)
            main.removeCallbacks(rialza)
            if (inizia) main.postDelayed(rialza, 15000)   // se la fine della frase non arriva, rialzo comunque
        }
    }
    private val rialza = Runnable { parla = false; volume(false) }

    fun suona(c: Context, s: Stazione, da: List<Stazione> = lista) {
        app = c.applicationContext
        lista = da; stazione = s; acceso = true; carica = true
        stacca()
        if (focus == null && !chiediFocus(app!!)) Log.w("Nav", "radio: focus negato")
        val m = MediaPlayer(); mp = m
        m.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
        m.setWakeMode(app, PowerManager.PARTIAL_WAKE_LOCK)   // continua a schermo spento
        m.setOnPreparedListener { p -> if (mp === p) { carica = false; volume(bassa); p.start(); servizio(); Log.w("Nav", "radio: in onda ${s.nome}") } }
        m.setOnErrorListener { p, w, x ->
            if (mp === p) { Log.w("Nav", "radio errore $w/$x: ${s.nome} ${s.url}"); stacca(); acceso = false; carica = false; Ui.toast("📻 «${s.nome}» non si sente, prova un'altra radio"); servizio() }
            true
        }
        try { m.setDataSource(s.url); m.prepareAsync() } catch (e: Exception) {
            Log.w("Nav", "radio: $e"); stacca(); acceso = false; carica = false; Ui.toast("📻 «${s.nome}» non si sente, prova un'altra radio")
        }
        servizio()
    }

    private fun stacca() { val m = mp; mp = null; try { m?.reset(); m?.release() } catch (_: Exception) {} }

    fun pausa() { stacca(); acceso = false; carica = false; riprendiDopo = false; servizio() }

    fun riprendi(c: Context) { stazione?.let { suona(c, it) } }

    /* stazione dopo (+1) o prima (-1) nella lista da cui l'ho scelta, se no fra le preferite */
    fun prossima(c: Context, d: Int) {
        val l = lista.ifEmpty { Store.d.radioPref.toList() }
        if (l.isEmpty()) { Ui.toast("Scegli prima qualche radio nelle preferite"); return }
        val i = l.indexOfFirst { it.id == stazione?.id }
        suona(c, l[Math.floorMod(i + d, l.size)], l)
    }

    fun chiudi() {
        stacca(); acceso = false; carica = false; stazione = null; lasciaFocus()
        sessione?.let { it.isActive = false; it.release() }; sessione = null
        app?.let { it.stopService(Intent(it, RadioService::class.java)) }
    }

    /* servizio in primo piano: la radio continua in background, con la notifica Play/Pausa · Prossima · Chiudi */
    private fun servizio() {
        val c = app ?: return
        if (stazione == null) return
        aggiornaSessione()
        try { ContextCompat.startForegroundService(c, Intent(c, RadioService::class.java)) } catch (e: Exception) { Log.w("Nav", "radio servizio: $e") }
    }
}

class RadioService : Service() {
    companion object { const val PLAY = "com.massi.nav.RADIO_PLAY"; const val PAUSA = "com.massi.nav.RADIO_PAUSA"; const val PROSSIMA = "com.massi.nav.RADIO_PROSSIMA"; const val CHIUDI = "com.massi.nav.RADIO_CHIUDI" }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun azione(a: String, t: String, icona: Int) = android.app.Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this, icona), t,
        PendingIntent.getService(this, a.hashCode(), Intent(this, RadioService::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Store.init(this)
        when (intent?.action) {
            PLAY -> Radio.riprendi(this)
            PAUSA -> Radio.pausa()
            PROSSIMA -> Radio.prossima(this, 1)
            PROSSIMA + "_PREC" -> Radio.prossima(this, -1)
            CHIUDI -> Radio.chiudi()
        }
        val s = Radio.stazione
        val nm = getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel("radio")
        nm.createNotificationChannel(NotificationChannel("radio_stato", "Radio", NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null); enableVibration(false); setShowBadge(false) })
        val pi = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        // notifica "multimediale": il telefono la mette coi controlli della musica (si vede anche sul Vivo e a schermo bloccato)
        val b = android.app.Notification.Builder(this, "radio_stato").setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("📻 ${s?.nome ?: "Radio"}")
            .setContentText(when { Radio.carica -> "Mi collego…"; Radio.acceso -> "In onda"; else -> "In pausa" })
            .setOngoing(Radio.acceso).setOnlyAlertOnce(true).setContentIntent(pi).setVisibility(android.app.Notification.VISIBILITY_PUBLIC)
            .addAction(azione(PROSSIMA + "_PREC", "Precedente", android.R.drawable.ic_media_previous))
        b.addAction(if (Radio.acceso) azione(PAUSA, "Pausa", android.R.drawable.ic_media_pause) else azione(PLAY, "Play", android.R.drawable.ic_media_play))
        b.addAction(azione(PROSSIMA, "Prossima", android.R.drawable.ic_media_next)).addAction(azione(CHIUDI, "Chiudi", android.R.drawable.ic_menu_close_clear_cancel))
        Radio.sessione?.let { b.setStyle(android.app.Notification.MediaStyle().setMediaSession(it.sessionToken).setShowActionsInCompactView(0, 1, 2)) }
        try {
            ServiceCompat.startForeground(this, 2, b.build(), if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0)
        } catch (e: Exception) { Log.w("Nav", "radio primo piano: $e") }
        if (s == null) { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE); stopSelf() }
        return START_NOT_STICKY
    }
}
