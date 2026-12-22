package com.massi.agente

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import com.massi.agente.Diario as Log
import androidx.compose.runtime.mutableStateOf
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** "Apri il registratore": registra subito, anche a schermo spento, finché non dici o tocchi Ferma. L'audio va in Musica/Registrazioni. */
class Registratore : Service() {
    private var r: MediaRecorder? = null; private var pfd: ParcelFileDescriptor? = null; private var uri: Uri? = null; private var nome = ""
    override fun onBind(i: Intent?) = null
    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i?.action == "ferma") { finisci(); return START_NOT_STICKY }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("registra", "Registratore", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 9, Intent(this, Registratore::class.java).setAction("ferma"), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "registra").setSmallIcon(R.drawable.ic_stat).setContentTitle("Sto registrando").setContentText("Tocca Ferma per salvare").setOngoing(true)
            .setUsesChronometer(true).addAction(Notification.Action.Builder(null, "Ferma", stop).build()).build()
        try {
            if (Build.VERSION.SDK_INT >= 30) startForeground(777003, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) else startForeground(777003, n)
            if (r != null) return START_NOT_STICKY   // gia registrando: la notifica resta, non riparto
            nome = "Registrazione " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MM HH.mm.ss")) + ".m4a"
            val v = ContentValues().apply { put(MediaStore.Audio.Media.DISPLAY_NAME, nome); put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4"); if (Build.VERSION.SDK_INT >= 29) { put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/Registrazioni"); put(MediaStore.Audio.Media.IS_PENDING, 1) } }
            uri = contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, v)
            pfd = contentResolver.openFileDescriptor(uri!!, "w")
            @Suppress("DEPRECATION")
            r = (if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else MediaRecorder()).apply {
                setAudioSource(MediaRecorder.AudioSource.MIC); setOutputFormat(MediaRecorder.OutputFormat.MPEG_4); setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128000); setAudioSamplingRate(44100); setOutputFile(pfd!!.fileDescriptor)
                setMaxDuration(2 * 60 * 60 * 1000)   // tetto di 2 ore: niente registrazioni infinite dimenticate
                setOnInfoListener { _, what, _ -> if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) finisci() }
                prepare(); start()
            }
            attivo.value = true; Log.i("Guida", "REGISTRA $nome")
        } catch (e: Exception) { Log.w("Guida", "registratore: $e"); butta(); ultimo.value = "Non riesco a registrare: forse un'altra app sta usando il microfono."; stopSelf() }
        return START_NOT_STICKY
    }
    private fun butta() { try { r?.release() } catch (_: Exception) {}; r = null; try { pfd?.close() } catch (_: Exception) {}; pfd = null; uri?.let { try { contentResolver.delete(it, null, null) } catch (_: Exception) {} }; uri = null; attivo.value = false }
    private fun finisci() {
        val x = r
        if (x != null) try { x.stop(); x.release(); r = null; pfd?.close(); pfd = null
            if (Build.VERSION.SDK_INT >= 29) uri?.let { contentResolver.update(it, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null) }
            uri = null; attivo.value = false; ultimo.value = "Salvata in Musica, cartella Registrazioni: $nome"; Log.i("Guida", "REGISTRATO $nome") } catch (_: Exception) { butta(); ultimo.value = "Registrazione troppo corta: non l'ho salvata." }
        stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
    }
    override fun onDestroy() { if (r != null) finisci(); super.onDestroy() }
    companion object {
        val attivo = mutableStateOf(false); val ultimo = mutableStateOf("")
        fun parti(c: Context): String {
            if (!Azioni.ok(c, Manifest.permission.RECORD_AUDIO)) return "Mi serve il permesso del microfono: toccalo in fondo alla scheda Agente."
            if (attivo.value) return "Sto già registrando."
            ultimo.value = ""
            return try { c.startForegroundService(Intent(c, Registratore::class.java)); "Registro. Per fermare dimmi: ferma la registrazione, o tocca Ferma." } catch (_: Exception) { "Non riesco a far partire la registrazione da qui: apri Agente Massi e ridimmelo." }
        }
        fun ferma(c: Context): String {
            if (!attivo.value) return "Non sto registrando."
            return try { c.startService(Intent(c, Registratore::class.java).setAction("ferma")); "Fermo e salvo la registrazione: la trovi in Musica, cartella Registrazioni." }
            catch (_: Exception) { "Non riesco a fermarla da qui: tocca Ferma nella notifica." }
        }
    }
}
