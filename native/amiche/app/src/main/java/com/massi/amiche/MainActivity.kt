package com.massi.amiche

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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONTokener
import java.net.URLEncoder

class MainActivity : ComponentActivity() {
    val schermo = mutableStateOf("elenco") // elenco | chat | scheda | profilo | rubrica | voce | video
    val attiva = mutableStateOf("")
    val stato = mutableStateMapOf<String, String>() // id -> "scrive" | "registra"
    val creando = mutableStateOf<String?>(null)
    private val occupate = HashSet<String>()

    private var dopoFoto: ((List<Uri>) -> Unit)? = null
    private var dopoPerm: (() -> Unit)? = null
    private var dopoDetta: ((String) -> Unit)? = null
    private val una = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) dopoFoto?.invoke(listOf(u)) }
    private val tante = registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { l -> if (l.isNotEmpty()) dopoFoto?.invoke(l) }
    private val perm = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r -> if (r.values.all { it }) dopoPerm?.invoke() else Ui.toast("Mi serve il permesso per la chiamata") }
    private val detta = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { dopoDetta?.invoke(it) }
    }

    fun c(): Contatto? = Store.contatto(attiva.value)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this); Audio.init(this)
        setContent {
            Tema {
                BackHandler(schermo.value != "elenco") {
                    schermo.value = when (schermo.value) { "scheda", "voce", "video" -> if (attiva.value.isNotBlank()) "chat" else "elenco"; else -> "elenco" }
                    if (schermo.value == "elenco") attiva.value = ""
                }
                App(this)
            }
        }
        if (Store.g.migrato != true) recuperaVecchia() else giro()
    }

    override fun onResume() { super.onResume(); Store.ver.intValue++; if (Store.g.migrato == true) giro() }
    override fun onPause() { super.onPause(); Audio.ferma() }

    @SuppressLint("SetJavaScriptEnabled")
    private fun recuperaVecchia() {
        try {
            val w = WebView(this)
            w.settings.javaScriptEnabled = true; w.settings.domStorageEnabled = true
            w.webViewClient = object : android.webkit.WebViewClient() {
                override fun onPageFinished(v: WebView, url: String?) {
                    v.evaluateJavascript("(function(){var o={};for(var i=0;i<localStorage.length;i++){var k=localStorage.key(i);if(k.indexOf('amiche-')==0)o[k]=localStorage.getItem(k)}return JSON.stringify(o)})()") { r ->
                        lifecycleScope.launch {
                            val n = withContext(Dispatchers.IO) {
                                try { (JSONTokener(r).nextValue() as? String)?.let { Store.caricaVecchia(JSONObject(it)) } ?: 0 } catch (_: Exception) { 0 }
                            }
                            if (n > 0) Ui.toast("📥 Recuperate $n chat dalla vecchia Amiche")
                            Store.g.migrato = true; Store.salvaG(); v.destroy(); giro()
                        }
                    }
                }
            }
            w.loadDataWithBaseURL("https://massimoganz-commits.github.io/massi-ai/amiche/", "<html></html>", "text/html", "utf-8", null)
        } catch (_: Exception) { Store.g.migrato = true; Store.salvaG() }
    }

    fun apri(id: String) {
        attiva.value = id; schermo.value = "chat"
        val ch = Store.chat(id); if (ch.nonLetti > 0) { ch.nonLetti = 0; Store.salvaChat(ch) }
        if (ch.m.isEmpty()) Store.contatto(id)?.let { scriveLei(it, true) }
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

    fun detta(fn: (String) -> Unit) {
        dopoDetta = fn
        try {
            detta.launch(Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "it-IT"))
        } catch (_: Exception) { Ui.toast("Dettatura non disponibile") }
    }

    fun lancia(fn: suspend () -> Unit) = lifecycleScope.launch { fn() }

    /* ---------- messaggi ---------- */
    fun invia(c: Contatto, testo: String, foto: String = "", re: String = "", daVoce: Boolean = false) {
        if (testo.isBlank() && foto.isBlank()) return
        val ch = Store.chat(c.id)
        ch.m.add(Msg(Store.id("i"), "io", if (foto.isNotBlank()) "foto" else "testo", testo, System.currentTimeMillis(), foto, re = re)); Store.salvaChat(ch)
        rispondi(c, testo, foto.takeIf { it.isNotBlank() }?.let { Store.b64(it) }, daVoce)
    }

    /* risposta a una storia: si apre la chat e lei sa a quale storia rispondi */
    fun rispondiStoria(c: Contatto, storia: String, testo: String) {
        attiva.value = c.id; schermo.value = "chat"
        val ch = Store.chat(c.id)
        ch.m.add(Msg(Store.id("i"), "io", "testo", testo, System.currentTimeMillis(), re = "📷 Storia: $storia")); Store.salvaChat(ch)
        rispondi(c, "(Risponde alla tua storia \"$storia\") $testo")
    }

    fun sticker(c: Contatto, e: String) {
        val ch = Store.chat(c.id); ch.m.add(Msg(Store.id("s"), "io", "sticker", e, System.currentTimeMillis())); Store.salvaChat(ch)
        rispondi(c, "[ti ha mandato lo sticker $e]")
    }

    private fun aggiungi(c: Contatto, m: Msg) {
        val ch = Store.chat(c.id)
        m.da = "lei"; m.ts = System.currentTimeMillis(); if (m.id.isBlank()) m.id = Store.id("l")
        ch.m.add(m); ch.ultimoLei = m.ts
        if (!(schermo.value == "chat" && attiva.value == c.id)) ch.nonLetti++
        Store.salvaChat(ch)
    }

    fun rispondi(c: Contatto, testo: String, img: String? = null, daVoce: Boolean = false) {
        if (!occupate.add(c.id)) return
        lifecycleScope.launch {
            try {
                delay(900 + (0..1500).random().toLong())
                val ch = Store.chat(c.id); ch.m.filter { it.da == "io" }.forEach { it.letto = true }; Store.salvaChat(ch)
                stato[c.id] = "scrive"
                val r = Cervello.chiedi(c, if (testo.isBlank()) "[ti ha mandato una foto senza scrivere niente]" else testo, img)
                stato.remove(c.id)
                if (r == null) { aggiungi(c, Msg(tipo = "testo", t = "${Store.g.io} non mi arrivano i messaggi, la connessione fa i capricci 😕 riscrivimi tra poco")); return@launch }
                manda(c, r, if (daVoce) true else null)
                if (Math.random() < .35) ch.m.lastOrNull { it.da == "io" && it.reazLei.isBlank() }?.let { it.reazLei = listOf("❤️", "😍", "🥰", "😂", "🔥", "😘").random(); Store.salvaChat(ch) }
                if (Math.random() < .1) { delay(700); aggiungi(c, Msg(tipo = "sticker", t = STK.random())) }
                val vuole = if (img != null) null else richiesta(testo)
                if (vuole != null) { if (!media(c, vuole, true) && vuole == "foto") manda(c, "Uff, la foto non parte adesso… te la mando dopo 😘", false) }
                else if (Math.random() < .1) media(c, tipoCaso(), false)
            } finally { stato.remove(c.id); occupate.remove(c.id) }
        }
    }

    suspend fun manda(c: Contatto, testo: String, vocale: Boolean? = null) {
        val pezzi = testo.split("||").map { it.trim() }.filter { it.isNotEmpty() }.take(3)
        for ((i, p) in pezzi.withIndex()) {
            val id = Store.id("m$i")
            val voce = vocale ?: (p.length > 40 && Math.random() < .45)
            if (voce) {
                stato[c.id] = "registra"
                val f = Cervello.voce(c, p, id)
                stato.remove(c.id)
                aggiungi(c, if (f != null) Msg(id, tipo = "voce", t = p, file = f.name, dur = withContext(Dispatchers.IO) { Audio.durata(f) })
                    else Msg(id, tipo = "voce", t = p, dur = maxOf(2.0, p.length / 14.0), tel = true))
            } else {
                stato[c.id] = "scrive"; delay(minOf(3500L, 600L + p.length * 45L)); stato.remove(c.id)
                aggiungi(c, Msg(id, tipo = "testo", t = p))
            }
            delay(500)
        }
    }

    /* ---------- foto, posizione, email, canzoni che manda lei ---------- */
    private fun perche(r: Boolean) = if (r) "Te l'ha chiesto lui." else "Lo fai di tua iniziativa."
    private fun tipoCaso(): String { val x = Math.random(); return if (x < .4) "foto" else if (x < .6) "pos" else if (x < .8) "mail" else "canz" }
    private fun richiesta(t: String): String? = when {
        Regex("\\b(foto|selfie|vederti|fatti vedere|come sei vestita)\\b", RegexOption.IGNORE_CASE).containsMatchIn(t) -> "foto"
        Regex("dove sei|posizione|dove ti trovi", RegexOption.IGNORE_CASE).containsMatchIn(t) -> "pos"
        Regex("\\b(e-?mail|mail|lettera)\\b", RegexOption.IGNORE_CASE).containsMatchIn(t) -> "mail"
        Regex("canzone|dedica|musica", RegexOption.IGNORE_CASE).containsMatchIn(t) -> "canz"
        else -> null
    }

    suspend fun media(c: Contatto, tipo: String, chiesto: Boolean): Boolean {
        stato[c.id] = if (tipo == "foto") "foto" else "scrive"
        try {
            val ch = Store.chat(c.id)
            return when (tipo) {
                "foto" -> {
                    val libere = ch.album.indices.filter { it !in ch.inviate }
                    if (ch.album.isNotEmpty() && libere.isEmpty()) ch.inviate.clear()
                    if (libere.isNotEmpty() && (!chiesto || Math.random() < .5)) {
                        val i = libere.random(); ch.inviate.add(i)
                        val cap = Cervello.chiedi(c, "(Gli mandi una tua foto. Scrivi solo la didascalia, breve e maliziosa ma non volgare, max 12 parole.)")?.split("||")?.first() ?: "Pensavo a te 😘"
                        aggiungi(c, Msg(tipo = "foto", t = cap, file = ch.album[i])); true
                    } else {
                        val p = Cervello.json(c, "(Gli mandi un tuo selfie. ${perche(chiesto)} ${Cervello.momento()}. Rispondi con JSON {\"look\":\"in English: your face and hair as described (${c.aspetto}), Italian woman, ${c.eta} years old, max 20 words\",\"scena\":\"in English: where you are now and your everyday clothes, fully dressed, max 20 words\",\"didascalia\":\"in italiano, breve, dolce o maliziosa ma mai volgare, max 12 parole\"})")
                            ?: return false
                        if (ch.look.isBlank()) ch.look = p.optString("look").ifBlank { "Italian woman, ${c.eta} years old, ${c.aspetto}" }
                        val prompt = "casual smartphone selfie photo of ${ch.look}, ${p.optString("scena")}, fully clothed, natural light, realistic, candid, tasteful"
                        val url = "https://image.pollinations.ai/prompt/" + URLEncoder.encode(prompt, "UTF-8").replace("+", "%20") + "?width=720&height=960&nologo=true&safe=true&model=flux&seed=${(0..999999).random()}"
                        val n = withContext(Dispatchers.IO) { Store.daUrl(url, Store.id("sf") + ".jpg") } ?: return false
                        aggiungi(c, Msg(tipo = "foto", t = p.optString("didascalia").ifBlank { "Pensavo a te 😘" }, file = n)); true
                    }
                }
                "pos" -> {
                    val l = LUOGHI.random()
                    val p = Cervello.json(c, "(Gli mandi la tua posizione su WhatsApp: sei a ${l.first}, ${l.second}. ${perche(chiesto)} ${Cervello.momento()}. JSON {\"testo\":\"messaggio breve che accompagna la posizione, max 15 parole\"})")
                    aggiungi(c, Msg(tipo = "pos", luogo = l.first, citta = l.second, lat = l.third.first, lon = l.third.second, t = p?.optString("testo")?.ifBlank { null } ?: "Sono qui… vieni a trovarmi? 😘")); true
                }
                "mail" -> {
                    val p = Cervello.json(c, "(Gli mandi una email: una vera lettera, più lunga e sentita di un messaggio. ${perche(chiesto)} ${Cervello.momento()}. JSON {\"oggetto\":\"max 8 parole\",\"testo\":\"lettera in italiano di 80-160 parole, con gli a capo, firmata col tuo nome, romantica ma mai esplicita\"})")
                    if (p == null || p.optString("testo").isBlank()) false else { aggiungi(c, Msg(tipo = "mail", ogg = p.optString("oggetto").ifBlank { "Per te" }, t = p.optString("testo"))); true }
                }
                else -> {
                    val p = Cervello.json(c, "(Gli dedichi una canzone. ${perche(chiesto)} Scegli una canzone vera e conosciuta, italiana o internazionale, adatta a voi e al momento. JSON {\"titolo\":\"...\",\"artista\":\"...\",\"testo\":\"dedica breve, max 15 parole\"})")
                    if (p == null || p.optString("titolo").isBlank()) false else { aggiungi(c, Msg(tipo = "canz", titolo = p.optString("titolo"), artista = p.optString("artista"), t = p.optString("testo"))); true }
                }
            }
        } catch (_: Exception) { return false } finally { stato.remove(c.id) }
    }

    /* ---------- scrivono da sole quando apri l'app (al massimo 2 alla volta) ---------- */
    fun giro() {
        val h = java.time.LocalTime.now().hour
        if (h in 1..5) return
        val ora = System.currentTimeMillis()
        val pronte = Store.elenco().mapNotNull { Store.contatto(it) }.filter { c ->
            val ch = Store.chat(c.id)
            c.id !in occupate && ch.m.isNotEmpty() && (ora - maxOf(ch.ultimoLei, ch.m.last().ts)) / 60000.0 > ch.freq * (0.7 + Math.random() * 0.6)
        }.shuffled().take(2)
        pronte.forEachIndexed { i, c -> lifecycleScope.launch { delay(2500L + i * 6000L); scriveLei(c, false) } }
    }

    fun scriveLei(c: Contatto, prima: Boolean) {
        if (!occupate.add(c.id)) return
        lifecycleScope.launch {
            try {
                delay(1500)
                val ch = Store.chat(c.id)
                if (!prima && Math.random() < .2 && media(c, tipoCaso(), false)) return@launch
                val ultIo = ch.m.lastOrNull { it.da == "io" }
                val ore = ultIo?.let { ((System.currentTimeMillis() - it.ts) / 3_600_000).toInt() } ?: 0
                stato[c.id] = "scrive"
                val r = Cervello.chiedi(c, if (!prima) "(Non è un suo messaggio: sei tu che gli scrivi di tua iniziativa. ${Cervello.momento()}. ${if (ore > 8) "Non vi sentite da $ore ore, ti è mancato." else "Riprendi in modo naturale."})"
                    else "(È il vostro primo messaggio su questa chat: scrivigli tu per prima, ${Cervello.momento()}.)")
                stato.remove(c.id)
                if (r != null) manda(c, r)
            } finally { stato.remove(c.id); occupate.remove(c.id) }
        }
    }

    /* ---------- crea una ragazza nuova con Gemini ---------- */
    fun crea(testo: String) {
        val parole = testo.trim().split(Regex("\\s+")); if (parole.first().isBlank()) return
        val nome = parole.first().lowercase().replaceFirstChar { it.uppercase() }; val extra = parole.drop(1).joinToString(" ")
        creando.value = nome
        lifecycleScope.launch {
            val p = Cervello.json(null, "Inventa una donna italiana di nome $nome per un'app di chat. ${if (extra.isNotBlank()) "Indicazioni: $extra." else ""} Età tra 30 e 55 anni. Rispondi con JSON: {\"eta\":numero,\"tono\":uno tra ${Cervello.TONI.keys.joinToString(", ")},\"aspetto\":\"capelli, occhi, tratti in italiano, max 12 parole\",\"bio\":\"lavoro e passioni in italiano, max 16 parole\",\"foto\":\"English prompt for a realistic portrait photo of her: age, hair, eyes, clothing, setting, max 35 words\"}")
            val usate = Store.tutti().map { Store.voce(it) }.toSet()
            val voce = Cervello.VOCI.keys.firstOrNull { it !in usate } ?: Cervello.VOCI.keys.random()
            val eta = (p?.optInt("eta", 35) ?: 35).coerceIn(30, 55)
            val c = Contatto("x" + System.currentTimeMillis(), nome, eta, p?.optString("tono")?.takeIf { it in Cervello.TONI } ?: "dolce", voce,
                if (Regex("\\bex\\b", RegexOption.IGNORE_CASE).containsMatchIn(extra)) "ex" else if (Regex("amica", RegexOption.IGNORE_CASE).containsMatchIn(extra)) "amica" else "fidanzata",
                p?.optString("aspetto") ?: "", p?.optString("bio") ?: "",
                p?.optString("foto")?.ifBlank { null } ?: "realistic portrait photo of an Italian woman, $eta years old, warm smile", (1..999999).random())
            Store.g.extra.add(0, c); Store.g.attive.add(c.id); Store.salvaG()
            creando.value = null
            Ui.toast(if (p == null) "Creata $nome (senza internet: dettagli base)" else "Creata $nome ✨")
            apri(c.id)
        }
    }

    companion object {
        val STK = listOf("❤️", "😘", "🥰", "😍", "😂", "🔥", "🌹", "💋", "🙈", "😏", "🤗", "😴", "☕", "🍕", "🐱", "👋", "🥂", "💐", "🌙", "☀️", "🫶", "😇", "🤭", "💌")
        val LUOGHI = listOf(
            Triple("Centro di Casteggio", "Casteggio (PV)", 45.0133 to 9.1287), Triple("Duomo di Voghera", "Voghera (PV)", 44.9920 to 9.0098),
            Triple("Ponte Coperto", "Pavia", 45.1818 to 9.1561), Triple("Piazza della Vittoria", "Pavia", 45.1857 to 9.1567),
            Triple("Terme di Salice", "Salice Terme (PV)", 44.9155 to 9.0205), Triple("Certosa di Pavia", "Certosa di Pavia (PV)", 45.2568 to 9.1372),
            Triple("Centro di Varzi", "Varzi (PV)", 44.8226 to 9.1972), Triple("Castello di Zavattarello", "Zavattarello (PV)", 44.8686 to 9.2656),
            Triple("Piazza del Duomo", "Milano", 45.4641 to 9.1900), Triple("Navigli", "Milano", 45.4521 to 9.1730),
            Triple("Boccadasse", "Genova", 44.3926 to 8.9737), Triple("Lungolago di Stresa", "Stresa (VB)", 45.8838 to 8.5367))
    }
}
