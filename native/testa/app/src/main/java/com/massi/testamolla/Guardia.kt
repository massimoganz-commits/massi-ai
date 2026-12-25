package com.massi.testamolla

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.webkit.WebViewAssetLoader
import java.lang.ref.WeakReference

/* Amici collegati anche ad app chiusa. Finche' il servizio e' acceso Android non ferma l'app: la pagina nascosta resta nella stanza e chiama Nativo.notifica.
   Se l'app viene proprio chiusa, il servizio tiene la stessa pagina senza schermo (window.Guardiano). Lo stesso file nelle quattro app a molla: cambia solo il package. */
class Guardia : Service() {
    companion object {
        private const val COLLEGATO = "collegato"; private const val MESSAGGI = "messaggi"; private const val FISSA = 1
        private var io: Guardia? = null
        private var pagina: WeakReference<WebView>? = null
        private fun prefs(c: Context) = c.getSharedPreferences("guardia", Context.MODE_PRIVATE)
        fun accesa(c: Context) = prefs(c).getBoolean("on", false)
        fun imposta(c: Context, on: Boolean, casa: String) {
            prefs(c).edit().putBoolean("on", on).putString("casa", casa).apply()
            if (on) parti(c) else { io?.basta(); c.stopService(Intent(c, Guardia::class.java)) }
        }
        fun parti(c: Context) { if (accesa(c)) try { ContextCompat.startForegroundService(c, Intent(c, Guardia::class.java)) } catch (e: Exception) { Log.w("Molla", "guardia: ${e.javaClass.simpleName}") } }
        /* l'app si apre: la pagina vera prende il posto di quella senza schermo */
        fun aperta(w: WebView) { pagina = WeakReference(w); io?.viaPagina(); parti(w.context) }
        fun chiusa(w: WebView) { if (pagina?.get() === w) { pagina = null; io?.let { g -> Handler(Looper.getMainLooper()).postDelayed({ g.mettiPagina() }, 400) } } }
        fun leggi(c: Context) { val m = c.getSystemService(NotificationManager::class.java); m.activeNotifications.filter { it.id != FISSA }.forEach { m.cancel(it.tag, it.id) } }

        private fun canali(c: Context) {
            val m = c.getSystemService(NotificationManager::class.java)
            m.createNotificationChannel(NotificationChannel(COLLEGATO, "Collegato con gli amici", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
            m.createNotificationChannel(NotificationChannel(MESSAGGI, "Messaggi e gesti degli amici", NotificationManager.IMPORTANCE_HIGH))
        }
        private fun apri(c: Context, chat: Boolean): PendingIntent = PendingIntent.getActivity(c, if (chat) 2 else 1,
            Intent(c, MainActivity::class.java).setAction(Intent.ACTION_MAIN).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("chat", chat),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        fun notifica(c: Context, t: String, x: String) {
            canali(c)
            val n = NotificationCompat.Builder(c, MESSAGGI).setSmallIcon(android.R.drawable.stat_notify_chat).setContentTitle(t.take(60)).setContentText(x.take(300))
                .setStyle(NotificationCompat.BigTextStyle().bigText(x.take(600))).setAutoCancel(true).setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(NotificationCompat.PRIORITY_HIGH).setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setContentIntent(apri(c, true)).build()
            try { c.getSystemService(NotificationManager::class.java).notify("amico", 100 + (t.hashCode() and 0xffff), n) } catch (e: Exception) { Log.w("Molla", "notifica: ${e.javaClass.simpleName}") }
        }
    }

    private var web: WebView? = null
    private var sveglia: PowerManager.WakeLock? = null
    override fun onBind(i: Intent?): IBinder? = null
    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        io = this; canali(this)
        val n: Notification = NotificationCompat.Builder(this, COLLEGATO).setSmallIcon(android.R.drawable.stat_notify_chat).setContentTitle("Collegato con gli amici")
            .setContentText("Ti avviso se ti scrivono o ti vengono a trovare").setOngoing(true).setShowWhen(false).setPriority(NotificationCompat.PRIORITY_LOW).setContentIntent(apri(this, false)).build()
        try { ServiceCompat.startForeground(this, FISSA, n, if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING else 0) }
        catch (e: Exception) { Log.w("Molla", "guardia ferma: ${e.javaClass.simpleName}"); stopSelf(); return START_NOT_STICKY }
        if (!accesa(this)) { basta(); stopSelf(); return START_NOT_STICKY }
        if (i?.action == "batti") batti()
        if (pagina?.get() == null) mettiPagina()
        prossimo(); return START_STICKY
    }
    /* ogni nove minuti il telefono si sveglia un attimo e controlla che la linea sia viva */
    private fun battito() = PendingIntent.getForegroundService(this, 3, Intent(this, Guardia::class.java).setAction("batti"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    private fun prossimo() { try { getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + 540_000, battito()) } catch (e: Exception) { Log.w("Molla", "battito: ${e.javaClass.simpleName}") } }
    private fun batti() {
        try { val s = sveglia ?: getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "molla:amici").also { it.setReferenceCounted(false); sveglia = it }; s.acquire(12_000) } catch (_: Exception) {}
        (pagina?.get() ?: web)?.evaluateJavascript("window.Amici&&Amici.batti()", null)
    }

    inner class Guardiano { @JavascriptInterface fun notifica(t: String, x: String) = Guardia.notifica(applicationContext, t, x) }
    @SuppressLint("SetJavaScriptEnabled")
    private fun mettiPagina() {
        if (web != null || pagina?.get() != null || io !== this || !accesa(this)) return
        val casa = prefs(this).getString("casa", null) ?: return; val u = Uri.parse(casa)
        try {
            val dentro = WebViewAssetLoader.Builder().setDomain(u.host!!).addPathHandler(u.path!!, WebViewAssetLoader.AssetsPathHandler(applicationContext)).build()
            web = WebView(applicationContext).apply {
                settings.apply { javaScriptEnabled = true; domStorageEnabled = true }
                addJavascriptInterface(Guardiano(), "Guardiano")
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? = dentro.shouldInterceptRequest(r.url)
                    override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = true
                    override fun onRenderProcessGone(v: WebView, d: android.webkit.RenderProcessGoneDetail): Boolean { viaPagina(); return true }
                }
                loadUrl(casa + "index.html")
            }
            Log.w("Molla", "guardia: pagina senza schermo accesa")
        } catch (e: Exception) { Log.w("Molla", "guardia: ${e.javaClass.simpleName}"); web = null }
    }
    private fun viaPagina() { web?.let { it.stopLoading(); it.destroy() }; web = null }
    private fun basta() { viaPagina(); try { getSystemService(AlarmManager::class.java).cancel(battito()) } catch (_: Exception) {} }
    override fun onDestroy() { viaPagina(); if (io === this) io = null; super.onDestroy() }
}

/* il telefono si riaccende o l'app si aggiorna: si ricollega da sola */
class Riaccendi : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { if (i.action == Intent.ACTION_BOOT_COMPLETED || i.action == Intent.ACTION_MY_PACKAGE_REPLACED) Guardia.parti(c) } }
