package com.massi.agente

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/** Legge le notifiche dei messaggi e risponde con le regole del profilo */
class Ascolto : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    // una chat alla volta: senza, venti messaggi insieme passano tutti il limite orario
    private val code = ConcurrentHashMap<String, Mutex>()

    override fun onCreate() { super.onCreate(); Store.init(this); Avvisi.canali(this) }
    override fun onListenerConnected() { attivo = true; Store.ver.intValue++ }
    override fun onListenerDisconnected() { attivo = false; Store.ver.intValue++ }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        try { gestisci(sbn) } catch (_: Exception) {}
    }

    private fun gestisci(sbn: StatusBarNotification) {
        val pkg = sbn.packageName
        if (pkg == packageName) return
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val ex = n.extras
        if (pkg in Store.DIALER) { chiamata(ex); return }
        val app = Store.APPS[pkg] ?: return
        if (Store.d.appOn[pkg] == false) return

        val gruppo = ex.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION)
        val conv = ex.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
        var chi = (conv ?: ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: "").trim()
        var msg = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        @Suppress("DEPRECATION")
        val msgs = ex.getParcelableArray(Notification.EXTRA_MESSAGES)
        if (msgs != null && msgs.isNotEmpty()) {
            var b: Bundle? = null
            for (i in msgs.indices.reversed()) {
                val x = msgs[i] as? Bundle ?: continue
                @Suppress("DEPRECATION")
                val mio = x.getCharSequence("sender") == null && x.get("sender_person") == null && pkg != "com.android.shell"
                if (!mio) { b = x; break }
            }
            if (b == null) return // sono tutti messaggi miei
            b.getCharSequence("text")?.toString()?.let { msg = it }
            if (conv == null) b.getCharSequence("sender")?.toString()?.let { if (it.isNotBlank()) chi = it }
        }
        if (pkg == "com.google.android.gm") ex.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.let { msg = it.take(800) }
        chi = chi.replace(Regex("\\s*\\(\\d+ (messaggi|messages)\\)$"), "").trim()
        if (chi.isBlank() || msg.isBlank()) return
        synchronized(inviati) { if (inviati.any { msg.trim() == it }) return }
        if (chi.equals(app, true) || chi == "WhatsApp" || Regex("^\\d+ (nuovi )?messaggi").containsMatchIn(msg)) return
        if (msg.startsWith("📷") && msg.length < 4) return
        if (gruppo && !Store.d.gruppi) return

        val chiave = "$pkg|$chi|$msg|${sbn.postTime}"
        synchronized(visti) { if (chiave in visti) return; visti.add(chiave); if (visti.size > 80) visti.removeAt(0) }

        val azioni = n.actions?.filter { a -> a.remoteInputs?.any { it.allowFreeFormInput } == true } ?: emptyList()
        val azione = azioni.firstOrNull { Regex("rispondi|reply", RegexOption.IGNORE_CASE).containsMatchIn(it.title?.toString() ?: "") } ?: azioni.firstOrNull()
        val k = "$pkg|$chi"
        val p = Store.profiloPer(pkg)
        val v = Store.aggiungi(Voce(app = app, pkg = pkg, chi = chi, testo = msg, stato = "arrivato", profilo = p.nome))
        if (azione != null) risposte[v.id] = azione

        val pers = Store.persona(chi)
        v.tipo = pers.tipo
        when {
            Store.d.modo == "spento" -> { v.stato = "letto"; risposte.remove(v.id); Store.salva(); return }
            pers.invio == "mai" -> { v.stato = "escluso"; v.motivo = "non rispondere a questa persona"; risposte.remove(v.id); Store.salva(); return }
            Store.escluso(chi) -> { v.stato = "escluso"; risposte.remove(v.id); Store.salva(); return }
            Store.inSilenzio() -> { v.stato = "silenzio"; risposte.remove(v.id); Store.salva(); return }
            !Store.puoRispondere(k) -> { v.stato = "pausa"; risposte.remove(v.id); v.motivo = "già 6 risposte in un'ora"; Store.salva(); return }
        }
        v.stato = "penso"; Store.salva()
        val st = Store.d.storie[k]?.toList() ?: emptyList()
        Store.storia(k, "$chi: $msg")
        scope.launch {
          code.getOrPut(k) { Mutex() }.withLock {
            // ricontrollo dentro la coda: nel frattempo Massi può aver spento o escluso
            when {
                Store.d.modo == "spento" -> { v.stato = "letto"; risposte.remove(v.id); Store.salva(); return@withLock }
                pers.invio == "mai" || Store.escluso(chi) -> { v.stato = "escluso"; risposte.remove(v.id); Store.salva(); return@withLock }
                Store.inSilenzio() -> { v.stato = "silenzio"; risposte.remove(v.id); Store.salva(); return@withLock }
                !Store.puoRispondere(k) -> { v.stato = "pausa"; v.motivo = "già 6 risposte in un'ora"; risposte.remove(v.id); Store.salva(); return@withLock }
            }
            val dec = Cervello.rispondi(p, app, chi, st, msg, gruppo, pers)
            if (dec == null) { v.stato = "errore"; v.motivo = Cervello.ultimoErrore; risposte.remove(v.id); Store.salva(); return@withLock }
            v.risposta = dec.testo; v.motivo = dec.motivo
            // impara chi è (se Massi non l'ha già deciso lui)
            if (!pers.deciso && dec.tipo in Store.TIPI.keys) pers.tipo = dec.tipo
            v.tipo = pers.tipo
            // da solo: se Massi l'ha deciso per questa persona, oppure modo automatico e la risposta è sicura
            var daSolo = when (pers.invio) { "auto" -> true; "chiedi" -> false; else -> Store.d.modo == "auto" && dec.sicuro }
            if (daSolo && (Store.d.modo == "spento" || pers.invio == "mai" || Store.escluso(chi) || Store.inSilenzio() || !Store.puoRispondere(k))) daSolo = false
            if (!daSolo && Store.d.modo == "auto" && pers.invio.isBlank()) v.motivo = dec.motivo + " · serve la tua conferma"
            when (dec.azione) {
                "ignora" -> { v.stato = "ignorato"; risposte.remove(v.id); Store.salva() }
                "passa" -> {
                    v.stato = "passato"; Store.salva()
                    Avvisi.passa(this@Ascolto, v)
                    if (daSolo && dec.testo.isNotBlank() && azione != null) manda(this@Ascolto, v, dec.testo, false)
                }
                else -> {
                    if (dec.testo.isBlank()) { v.stato = "ignorato"; risposte.remove(v.id); Store.salva(); return@withLock }
                    if (daSolo && azione != null) manda(this@Ascolto, v, dec.testo, true)
                    else { v.stato = "proposta"; Store.salva(); Avvisi.proposta(this@Ascolto, v, azione != null) }
                }
            }
          }
        }
    }

    /* chiamata persa: SMS con il messaggio dell'agente */
    private fun chiamata(ex: Bundle) {
        if (!Store.d.perse || Store.d.modo == "spento") return
        val tit = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: return
        val txt = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        if (!Regex("persa|perse|missed", RegexOption.IGNORE_CASE).containsMatchIn("$tit $txt")) return
        val chi = listOf(txt, tit).firstOrNull { Regex("[+\\d][\\d\\s]{6,}").containsMatchIn(it) } ?: txt.ifBlank { tit }
        val nome = chi.replace(Regex("(?i)chiamata persa( da)?|missed call( from)?"), "").trim()
        val chiave = "perse|$nome|${System.currentTimeMillis() / 600_000}"
        synchronized(visti) { if (chiave in visti) return; visti.add(chiave); while (visti.size > 160) visti.removeAt(0) }
        val pers = Store.persona(nome)
        if (pers.invio == "mai" || Store.escluso(nome) || Store.inSilenzio() || !Store.puoRispondere("tel|$nome")) {
            Store.aggiungi(Voce(app = "Telefono", pkg = "tel", chi = nome, testo = "Chiamata persa", stato = "escluso", motivo = "non rispondere a questa persona o orario di silenzio")); return
        }
        val num = Azioni.numero(this, nome) ?: run {
            Store.aggiungi(Voce(app = "Telefono", pkg = "tel", chi = nome, testo = "Chiamata persa", stato = "letto", motivo = "numero non trovato")); return
        }
        val v = Store.aggiungi(Voce(app = "Telefono", pkg = "tel", chi = nome, testo = "Chiamata persa", stato = "penso", profilo = Store.profilo().nome))
        scope.launch {
            val t = Cervello.chiamataPersa(Store.profilo(), nome)
            if (t == null) { v.stato = "errore"; v.motivo = Cervello.ultimoErrore; Store.salva(); return@launch }
            v.risposta = t; v.motivo = "SMS a $num"
            if (Store.d.modo == "auto" && pers.invio != "mai" && !Store.escluso(nome) && !Store.inSilenzio() && Store.puoRispondere("tel|$nome") && manda(this@Ascolto, v, t)) { /* stato gia aggiornato da manda */ }
            else { v.stato = "proposta"; Store.salva(); Avvisi.proposta(this@Ascolto, v, true) }
        }
    }

    companion object {
        var attivo = false
        val visti = mutableListOf<String>()
        val risposte = HashMap<Long, Notification.Action>()
        val inviati = mutableListOf<String>()

        /** manda la risposta dentro la chat (WhatsApp, Telegram, SMS…) */
        @Synchronized fun manda(c: Context, v: Voce, testo: String, cambiaStato: Boolean = true): Boolean {
            if (testo.isBlank() || v.stato in listOf("inviato", "lasciato", "ignorato", "escluso", "invio")) return false
            if (cambiaStato) v.stato = "invio"
            val firma = Store.profilo(Store.d.profili.firstOrNull { it.nome == v.profilo }?.id).firma
            val primo = (Store.d.storie["${v.pkg}|${v.chi}"]?.count { it.startsWith("Tu: ") } ?: 0) == 0
            val finale = if (primo && firma.isNotBlank()) "$testo\n$firma" else testo
            val ok = if (v.pkg == "tel") {
                val num = Regex("[+\\d][\\d\\s]{6,}").find(v.motivo)?.value ?: Azioni.numero(c, v.chi)
                num != null && Azioni.smsDiretto(c, num, finale)
            } else {
                val a = risposte[v.id]
                if (a == null) false else try {
                    val intent = Intent(); val b = Bundle()
                    a.remoteInputs.forEach { b.putCharSequence(it.resultKey, finale) }
                    RemoteInput.addResultsToIntent(a.remoteInputs, intent, b)
                    a.actionIntent.send(c, 0, intent); true
                } catch (_: Exception) { false }
            }
            if (ok) {
                synchronized(inviati) { inviati.add(finale.trim()); inviati.add(testo.trim()); while (inviati.size > 40) inviati.removeAt(0) }
                Store.storia("${v.pkg}|${v.chi}", "Tu: $testo"); Store.contaRisposta("${v.pkg}|${v.chi}")
                if (cambiaStato) v.stato = "inviato"
                v.risposta = testo; risposte.remove(v.id)
            } else if (cambiaStato) { v.stato = "proposta"; if (v.pkg != "tel") v.motivo = "non riesco a mandarla da qui: apri la chat" }
            Store.salva(); return ok
        }
    }
}

/** notifiche dell'agente a Massi */
object Avvisi {
    fun canali(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("passa", "Ti cercano", NotificationManager.IMPORTANCE_HIGH))
        nm.deleteNotificationChannel("proposte")
        // conferme: con suono e vibrazione, così te ne accorgi subito
        nm.createNotificationChannel(NotificationChannel("conferma", "Risposte da confermare (con suono)", NotificationManager.IMPORTANCE_HIGH).apply {
            enableVibration(true); vibrationPattern = longArrayOf(0, 300, 150, 300)
            setSound(android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION),
                android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION).build())
        })
    }

    /** Avviso che apre un'app: lo tocca l'agente quando il telefono non lascia aprire le app dal sottofondo. */
    fun apriApp(c: Context, titolo: String, i: Intent): Boolean {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (!nm.areNotificationsEnabled()) return false
        nm.createNotificationChannel(NotificationChannel("apri", "Apertura delle app", NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null) })
        val n = Notification.Builder(c, "apri").setSmallIcon(R.drawable.ic_stat).setContentTitle(titolo).setContentText("Un attimo…").setAutoCancel(true).setGroup("apri").setTimeoutAfter(30000)
            .setContentIntent(PendingIntent.getActivity(c, titolo.hashCode(), i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build()
        return try { nm.notify(titolo, 777002, n); true } catch (_: Exception) { false }
    }
    fun via(c: Context, titolo: String) { try { c.getSystemService(NotificationManager::class.java).cancel(titolo, 777002) } catch (_: Exception) {} }

    /** Com'è finito un compito di "Usa il telefono". */
    fun guida(c: Context, obiettivo: String, esito: String) {
        val n = Notification.Builder(c, "passa").setSmallIcon(R.drawable.ic_stat).setContentTitle("🤖 ${obiettivo.take(60)}").setContentText(esito)
            .setStyle(Notification.BigTextStyle().bigText(esito)).setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(c, 2, Intent(c, MainActivity::class.java).putExtra("scheda", 0).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build()
        try { c.getSystemService(NotificationManager::class.java).notify(777001, n) } catch (_: Exception) {}
    }

    private fun apri(c: Context): PendingIntent = PendingIntent.getActivity(c, 1,
        Intent(c, MainActivity::class.java).putExtra("scheda", 1).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun idNotifica(id: Long) = (id xor (id ushr 32)).toInt()
    private fun br(c: Context, cosa: String, id: Long, mutabile: Boolean = false): PendingIntent =
        PendingIntent.getBroadcast(c, idNotifica(id) * 3 + cosa.length,
            Intent(c, Ricevitore::class.java).setAction(cosa).setData(android.net.Uri.parse("agente://voce/$id/$cosa")).putExtra("id", id),
            (if (mutabile) PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_IMMUTABLE) or PendingIntent.FLAG_UPDATE_CURRENT)

    fun passa(c: Context, v: Voce) {
        val n = Notification.Builder(c, "passa").setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("📞 ${v.chi} ha bisogno di te (${v.app})")
            .setContentText(v.testo).setStyle(Notification.BigTextStyle().bigText("${v.testo}\n\nPerché: ${v.motivo}"))
            .setContentIntent(apri(c)).setAutoCancel(true).build()
        try { c.getSystemService(NotificationManager::class.java).notify((v.id % 100000).toInt(), n) } catch (_: Exception) {}
    }

    fun proposta(c: Context, v: Voce, puoInviare: Boolean) {
        val tipo = Store.TIPI[v.tipo]?.let { " · $it" } ?: ""
        val b = Notification.Builder(c, "conferma").setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("🔔 Confermi la risposta a ${v.chi}?$tipo")
            .setContentText(v.risposta)
            .setStyle(Notification.BigTextStyle().bigText("${v.app} · ha scritto: ${v.testo}\n\nRisposta pronta: ${v.risposta}"))
            .setContentIntent(apri(c)).setAutoCancel(true)
        if (puoInviare) {
            b.addAction(Notification.Action.Builder(null, "✅ Invia", br(c, "invia", v.id)).build())
            val ri = RemoteInput.Builder("testo").setLabel("Scrivi la tua risposta").build()
            b.addAction(Notification.Action.Builder(null, "✏️ Scrivo io", br(c, "mia", v.id, true)).addRemoteInput(ri).build())
        }
        b.addAction(Notification.Action.Builder(null, "✖ Lascia", br(c, "scarta", v.id)).build())
        try { c.getSystemService(NotificationManager::class.java).notify((v.id % 100000).toInt(), b.build()) } catch (_: Exception) {}
    }

    fun togli(c: Context, id: Long) = c.getSystemService(NotificationManager::class.java).cancel(idNotifica(id))
}

class Ricevitore : android.content.BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Store.init(c)
        val id = i.getLongExtra("id", 0); val v = Store.voce(id) ?: return
        when (i.action) {
            "invia" -> Ascolto.manda(c, v, v.risposta)
            "mia" -> RemoteInput.getResultsFromIntent(i)?.getCharSequence("testo")?.toString()?.let { if (it.isNotBlank()) Ascolto.manda(c, v, it) }
            "scarta" -> { v.stato = "lasciato"; Ascolto.risposte.remove(id); Store.salva() }
        }
        Avvisi.togli(c, id)
    }
}
