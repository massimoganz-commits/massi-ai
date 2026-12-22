package com.massi.agente

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import com.google.gson.Gson

data class Profilo(
    var id: String = "", var nome: String = "", var chi: String = "", var regole: String = "",
    var passa: String = "", var firma: String = ""
)

data class Voce(
    var id: Long = 0, var t: Long = 0, var app: String = "", var pkg: String = "", var chi: String = "",
    var testo: String = "", var risposta: String = "", var stato: String = "", var motivo: String = "", var profilo: String = "",
    var tipo: String = ""
)

/** chi scrive: tipo (amico, famiglia, cliente, collega, sconosciuto) e se l'agente può rispondere da solo
 *  invio: "" = decide l'agente | "auto" = risponde sempre da solo | "chiedi" = chiede sempre a te | "mai" = non risponde */
data class Persona(var nome: String = "", var tipo: String = "", var invio: String = "", var nota: String = "", var deciso: Boolean = false)

data class Dati(
    var profili: MutableList<Profilo> = mutableListOf(),
    var attivo: String = "massi",
    var modo: String = "chiedi",            // auto | chiedi | spento
    var chiave: String = "",
    var chiaveGroq: String = "",          // riserva gratuita facoltativa: usata solo se Gemini non risponde
    var appOn: MutableMap<String, Boolean> = mutableMapOf(),
    var appProfilo: MutableMap<String, String> = mutableMapOf(),
    var gruppi: Boolean = false,
    var esclusi: String = "",
    var silenzioDa: Int = -1, var silenzioA: Int = -1,
    var perse: Boolean = false,
    var registro: MutableList<Voce> = mutableListOf(),
    var storie: MutableMap<String, MutableList<String>> = mutableMapOf(),
    var conti: MutableMap<String, MutableList<Long>> = mutableMapOf(),
    var comandi: MutableList<String> = mutableListOf(),
    var persone: MutableMap<String, Persona> = mutableMapOf(),
    var vietate: String = ""                // app in cui "Usa il telefono" non deve mai entrare (oltre a banche e password)
)

object Store {
    private val gson = Gson()
    private lateinit var ctx: Context
    lateinit var d: Dati
    val ver = mutableIntStateOf(0)

    val APPS = linkedMapOf(
        "com.whatsapp" to "WhatsApp", "com.whatsapp.w4b" to "WhatsApp Business", "org.telegram.messenger" to "Telegram",
        "com.google.android.apps.messaging" to "Messaggi (SMS)", "com.samsung.android.messaging" to "Messaggi Samsung",
        "com.google.android.gm" to "Gmail", "com.instagram.android" to "Instagram", "com.facebook.orca" to "Messenger",
        "com.android.shell" to "Prova"
    )
    val DIALER = setOf("com.google.android.dialer", "com.android.dialer", "com.samsung.android.dialer", "com.android.server.telecom", "com.android.phone", "com.samsung.android.incallui")

    @Synchronized fun init(c: Context) {
        if (::d.isInitialized) return
        ctx = c.applicationContext
        val s = ctx.getSharedPreferences("agente", 0).getString("dati", null)
        d = try { s?.let { gson.fromJson(it, Dati::class.java) } ?: Dati() } catch (_: Exception) { Dati() }
        @Suppress("SENSELESS_COMPARISON") if (d == null) d = Dati()
        // dati salvati da una versione vecchia: i campi nuovi arrivano null da Gson
        if (d.profili == null) d.profili = mutableListOf()
        if (d.appOn == null) d.appOn = mutableMapOf()
        if (d.appProfilo == null) d.appProfilo = mutableMapOf()
        if (d.registro == null) d.registro = mutableListOf()
        if (d.storie == null) d.storie = mutableMapOf()
        if (d.conti == null) d.conti = mutableMapOf()
        if (d.comandi == null) d.comandi = mutableListOf()
        if (d.persone == null) d.persone = mutableMapOf()
        @Suppress("SENSELESS_COMPARISON") if (d.vietate == null) d.vietate = ""
        @Suppress("SENSELESS_COMPARISON") if (d.chiave == null) d.chiave = ""
        @Suppress("SENSELESS_COMPARISON") if (d.chiaveGroq == null) d.chiaveGroq = ""
        @Suppress("SENSELESS_COMPARISON") if (d.esclusi == null) d.esclusi = ""
        @Suppress("SENSELESS_COMPARISON") if (d.modo == null) d.modo = "chiedi"
        @Suppress("SENSELESS_COMPARISON") if (d.attivo == null) d.attivo = BuildConfig.PROFILO
        if (d.profili.isEmpty()) { d.profili = base().filter { it.id == BuildConfig.PROFILO }.toMutableList(); d.attivo = BuildConfig.PROFILO }
        APPS.keys.forEach { if (it !in d.appOn) d.appOn[it] = it !in listOf("com.instagram.android", "com.facebook.orca") && (it != "com.android.shell" || android.os.Build.HARDWARE == "ranchu") }
        salva()
    }

    @Synchronized fun salva() {
        if (d.registro.size > 300) d.registro = d.registro.takeLast(300).toMutableList()
        if (d.persone.size > 400) d.persone.entries.filter { !it.value.deciso }.take(d.persone.size - 400).map { it.key }.forEach { d.persone.remove(it) }
        ctx.getSharedPreferences("agente", 0).edit().putString("dati", gson.toJson(d)).apply()
        ver.intValue++
    }

    fun profilo(id: String? = null): Profilo = d.profili.firstOrNull { it.id == (id ?: d.attivo) }
        ?: d.profili.firstOrNull { it.id == d.attivo } ?: d.profili.first()
    fun profiloPer(pkg: String): Profilo = profilo(d.appProfilo[pkg]?.takeIf { it.isNotBlank() } ?: d.attivo)

    @Synchronized fun aggiungi(v: Voce): Voce { v.id = System.nanoTime(); v.t = System.currentTimeMillis(); d.registro.add(v); salva(); return v }
    fun voce(id: Long) = d.registro.firstOrNull { it.id == id }

    @Synchronized fun storia(k: String, riga: String) {
        val l = d.storie.getOrPut(k) { mutableListOf() }; l.add(riga.take(400)); while (l.size > 14) l.removeAt(0)
        if (d.storie.size > 200) d.storie.keys.take(d.storie.size - 200).forEach { d.storie.remove(it) }
    }

    /** max 6 risposte automatiche all'ora per la stessa chat (niente botta e risposta infiniti) */
    @Synchronized fun puoRispondere(k: String): Boolean {
        val ora = System.currentTimeMillis()
        val l = d.conti.getOrPut(k) { mutableListOf() }; l.removeAll { ora - it > 3600_000 }
        return l.size < 6
    }
    @Synchronized fun contaRisposta(k: String) {
        val ora = System.currentTimeMillis()
        d.conti.entries.removeAll { e -> e.value.removeAll { ora - it > 3600_000 }; e.value.isEmpty() && e.key != k }
        d.conti.getOrPut(k) { mutableListOf() }.add(ora)
    }

    fun inSilenzio(): Boolean {
        val a = d.silenzioDa; val b = d.silenzioA; if (a < 0 || b < 0 || a == b) return false
        val h = java.time.LocalTime.now().hour
        return if (a < b) h in a until b else h >= a || h < b
    }

    val TIPI = linkedMapOf("famiglia" to "👪 Famiglia", "amico" to "🤝 Amico", "cliente" to "💼 Cliente", "collega" to "🚛 Collega", "sconosciuto" to "❔ Sconosciuto")
    val INVII = linkedMapOf("" to "🧠 Decide l'agente", "auto" to "⚡ Da solo", "chiedi" to "🔔 Chiede a me", "mai" to "🚫 Mai")

    @Synchronized fun persona(chi: String): Persona {
        if (d.persone == null) d.persone = mutableMapOf()
        return d.persone.getOrPut(chi.trim().lowercase()) { Persona(nome = chi.trim()) }
    }

    fun escluso(chi: String): Boolean {
        val c = " " + chi.trim().lowercase().replace(Regex("\\s+"), " ") + " "
        return d.esclusi.split(",", "\n").map { it.trim().lowercase().replace(Regex("\\s+"), " ") }.filter { it.isNotBlank() }.any { " $it " in c }
    }

    fun base() = mutableListOf(
        Profilo("massi", "Massi",
            "Sei l'assistente personale di Massi (Massimo), di Casteggio. Massi fa l'operatore ecologico (turni che iniziano verso le 4 del mattino) e crea app, siti e video con l'intelligenza artificiale (Massi AI). Ha due gatti, Pandoro e Ultimo.",
            "Rispondi breve e cordiale, in italiano parlato, dando del tu ad amici e conoscenti. Quando inizi una conversazione presentati come l'assistente di Massi: non fingere mai di essere lui. Se è mattina presto o orario di lavoro, di' che Massi è in turno e risponde appena può. Non prendere impegni, appuntamenti, prestiti o pagamenti a nome suo: di' che glielo riferisci. Non dare informazioni private (indirizzo, soldi, salute).",
            "Emergenze, familiari, salute, soldi, lavoro in ASM (capoturno, colleghi, turni), decisioni importanti, o se la persona chiede di parlare proprio con Massi.",
            "— 🤖 assistente di Massi"),
        Profilo("francy", "The Francy",
            "Sei l'assistente di The Francy (Francesco), fotografo e videomaker professionista di Voghera, Instagram @thefrancyb73. Servizi: foto e video professionali, eventi, matrimoni, battesimi, cresime, comunioni, teatro, ritratti. Massi è il suo rappresentante.",
            "Rispondi con gentilezza e professionalità; dai del lei ai nuovi clienti, del tu se lo usano loro. Raccogli con calma: tipo di evento, data, luogo, durata, se vogliono foto, video o entrambi, nome e numero di telefono. I prezzi esatti li conferma Francesco: non inventare mai cifre, di' che prepara un preventivo su misura. Proponi una chiamata o un incontro conoscitivo senza impegno. Invita a vedere i lavori su Instagram @thefrancyb73.",
            "Quando il cliente ha dato data e dettagli e vuole il preventivo, quando bisogna bloccare una data, reclami, pagamenti, richieste fuori dai servizi.",
            "— assistente di The Francy 📸"),
        Profilo("massiai", "Massi AI",
            "Sei l'assistente di Massi AI: Massi crea app Android, siti web, chatbot, assistenti AI, foto e video con l'intelligenza artificiale per persone e piccole attività, e collabora con un fotografo professionista (The Francy). Sito: https://massimoganz-commits.github.io/massi-ai/",
            "Spiega in modo semplice cosa si può fare, senza paroloni tecnici. Raccogli l'idea: che attività ha la persona, cosa le serve (app, sito, chatbot, video, foto), esempi che le piacciono, tempi e budget indicativo. Non promettere prezzi né date: li decide Massi. Puoi mandare il link del sito.",
            "Richieste di preventivo concrete, clienti pronti a partire, problemi tecnici con un'app già consegnata, proposte di collaborazione.",
            "— assistente di Massi AI 🤖")
    )
}
