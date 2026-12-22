package com.massi.agente

/** I comandi semplici si capiscono qui, subito e senza internet: chiama, apri, scatta, registra, torcia, manda un messaggio. Tutto il resto va all'AI. */
object Veloce {
    class Ordine(val azione: String, val chi: String = "", val testo: String = "", val app: String = "", val dire: String = "")
    private val GARBO = Regex("^(ehi |ok |senti |allora |dai )*(agente massi |agente |massi )?(per favore |per piacere |puoi |potresti |mi |vorrei che |devi )*", RegexOption.IGNORE_CASE)
    private fun norma(t: String) = t.lowercase().replace('’', '\'').replace(Regex("\\s+"), " ").trim().trimEnd('.', '!', '?')

    /** Le persone in rubrica che corrispondono all'inizio della frase, con quello che resta dopo il nome. */
    private fun persone(resto: String, rubrica: List<String>): Pair<List<String>, String> {
        val r = norma(resto)
        fun inizia(n: String) = r == n || r.startsWith("$n ") || r.startsWith("$n:") || r.startsWith("$n,")
        val intero = rubrica.filter { it.isNotBlank() && inizia(norma(it)) }.maxByOrNull { it.length }
        if (intero != null) return listOf(intero) to resto.trim().drop(intero.length)
        val primo = r.substringBefore(' ').trimEnd(':', ','); if (primo.length < 3) return emptyList<String>() to resto
        return rubrica.filter { n -> norma(n).split(' ').firstOrNull() == primo }.distinct() to resto.trim().drop(primo.length)
    }

    /** "Apri la calcolatrice e fai 6 per 8": aprire un'app installata E farci qualcosa. Si fa nell'app, non si risponde a voce. Foto, messaggi e chiamate hanno già la loro azione. */
    private val ALTRE = Regex("\\b(messagg\\w*|whatsapp|sms|telegram|chiama|telefona|foto|fotografia|selfie|video|registra\\w*|torcia)\\b")
    private val FAI = Regex("^(,|e |ed |poi |per |fai |fammi |calcola |cerca |scrivi |leggi |metti |trova |vai |guarda |dimmi |crea |aggiungi |attiva |disattiva |accendi |spegni |\\d).*")
    private val ALIAS = mapOf("calcolatrice" to listOf("calculator"), "fotocamera" to listOf("camera"), "impostazioni" to listOf("settings"),
        "messaggi" to listOf("messages"), "orologio" to listOf("clock"), "rubrica" to listOf("contacts"), "contatti" to listOf("contacts"),
        "telefono" to listOf("phone", "dialer"), "galleria" to listOf("gallery", "photos", "foto"), "mappe" to listOf("maps"))
    fun dentroApp(frase: String, app: List<String>): Boolean {
        val f = norma(frase.trim().replace(GARBO, "")); if (ALTRE.containsMatchIn(f)) return false
        val r = (Regex("^(apri|avvia|lancia|aprimi)( l'app| l'applicazione| app)?( di)? (.+)$").find(f) ?: return false).groupValues[4].replace(Regex("^(la |il |lo |le |i |gli |l')"), "").trim()
        val nomi = app.map { norma(it) }.filter { it.isNotBlank() }.toMutableSet()
        // se l'app si chiama Calculator ma Massi dice "calcolatrice", deve funzionare lo stesso
        ALIAS.forEach { (it, en) -> if (en.any { e -> nomi.any { n -> n == e || n.startsWith("$e ") } }) nomi += it }
        val n = nomi.filter { r.startsWith(it) && r.length > it.length && r[it.length] in " ,:" }.maxByOrNull { it.length } ?: return false
        return FAI.matches(r.drop(n.length).trimStart(' ', ':'))
    }

    /** Un conto semplice detto a voce ("6 per 8", "12,5 + 3", "100 diviso 4"): i tasti da premere, in ordine. Null se non è un conto semplice. */
    private val PAROLE_NUM = mapOf("zero" to "0", "uno" to "1", "una" to "1", "due" to "2", "tre" to "3", "quattro" to "4", "cinque" to "5",
        "sei" to "6", "sette" to "7", "otto" to "8", "nove" to "9", "dieci" to "10", "undici" to "11", "dodici" to "12", "tredici" to "13",
        "quattordici" to "14", "quindici" to "15", "sedici" to "16", "diciassette" to "17", "diciotto" to "18", "diciannove" to "19", "venti" to "20")
    fun conto(frase: String): List<String>? {
        var f0 = norma(frase)
        // "sei per otto": i numeri detti a parole diventano cifre, ma solo se c'è un'operazione
        if (Regex("(?<![\\p{L}])(per|più|piu|meno|diviso|moltiplicato)(?![\\p{L}])|[+×÷*/]").containsMatchIn(f0))
            PAROLE_NUM.forEach { (parola, cifra) -> f0 = f0.replace(Regex("\\b$parola\\b"), cifra) }
        val f = f0.replace(Regex("moltiplicato per|moltiplicato| per | x | × |×|\\*"), " * ").replace(Regex("diviso per|diviso|÷|/"), " / ").replace(Regex("(?<![\\p{L}])pi[uù](?![\\p{L}])|\\+"), " + ").replace(Regex("\\bmeno\\b|−|–|(?<=\\d) ?- ?(?=\\d)"), " - ")
        val m = Regex("\\d+([.,]\\d+)?( +[-+*/] +\\d+([.,]\\d+)?)+").findAll(f).toList().singleOrNull() ?: return null
        val resto = f.removeRange(m.range); if (resto.any { it.isDigit() } || "%" in resto || "radice" in resto || "perc" in resto || Regex("[-+*/]").containsMatchIn(resto)) return null
        return m.value.filter { it != ' ' }.map { if (it == '.') "," else it.toString() }
    }
    private val NOMI = mapOf(
        "*" to listOf("×", "x", "*", "✕", "per", "moltiplica", "moltiplicare", "moltiplicazione", "moltiplicato", "multiply", "multiplication", "times"),
        "/" to listOf("÷", "/", ":", "∕", "diviso", "dividi", "dividere", "divisione", "divide", "division"),
        "+" to listOf("+", "＋", "più", "piu", "addizione", "somma", "aggiungi", "aggiungere", "plus", "add", "addition"),
        "-" to listOf("−", "-", "–", "meno", "sottrazione", "sottrai", "sottrarre", "togli", "minus", "subtract", "subtraction"),
        "=" to listOf("=", "＝", "uguale", "uguale a", "eguale", "risultato", "calcola", "fa", "equals", "equal"),
        "," to listOf(",", ".", "virgola", "punto", "decimale", "virgola decimale", "comma", "point", "decimal"))
    private val CIFRE = "zero uno due tre quattro cinque sei sette otto nove".split(" ")
    private val CIFRE_EN = "zero one two three four five six seven eight nine".split(" ")
    private val ID_TASTI = mapOf("*" to listOf("op_mul", "mul", "multiply", "btn_mul", "key_mul"),
        "/" to listOf("op_div", "div", "divide", "btn_div", "key_div"),
        "+" to listOf("op_add", "add", "plus", "btn_add", "key_add"),
        "-" to listOf("op_sub", "sub", "minus", "btn_sub", "key_sub"),
        "=" to listOf("eq", "equals", "equal", "btn_eq", "key_eq"),
        "," to listOf("dec_point", "decimal", "comma", "point", "btn_dot", "dot"))
    private fun pulisciNome(n: String) = n.trim().lowercase()
        .replace(Regex("^(tasto|pulsante|button|key)\\s+"), "").replace(Regex("\\s+(tasto|pulsante|button|key)$"), "")
        .replace(Regex("[·•|]"), " ").replace(Regex("\\s+"), " ").trim().trim('.', ':', ';')
    fun tastoId(t: String, id: String): Boolean { val i = id.trim().lowercase()
        return i.isNotBlank() && (t.length == 1 && t[0].isDigit() && i in listOf("digit_${t}", "digit${t}", "btn_${t}", "key_${t}", "num_${t}", "number_${t}") || i in (ID_TASTI[t] ?: emptyList())) }
    /**
     * Il tasto della calcolatrice con questo nome/id è quello che cerco?
     * Le calcolatrici Vivo e Google in italiano descrivono i tasti in modi diversi
     * ("moltiplicazione", "uguale", "sei", "6") e a volte il nome è composto
     * ("6 · tasto"): qui si riconoscono tutti, più l'id tecnico (digit_6, op_mul, eq),
     * che non dipende dalla lingua.
     */
    fun tasto(t: String, nome: String, id: String = ""): Boolean {
        if (tastoId(t, id)) return true
        val grezzo = nome.trim().lowercase(); if (grezzo == t || grezzo in (NOMI[t] ?: emptyList())) return true   // "." e ":" da soli: la pulizia qui sotto li toglierebbe
        val n = pulisciNome(nome); if (n.isBlank()) return false
        if (n.contains("memoria") || n.contains("memory") || n.contains("cento") || n.contains("percent") || n in listOf("più o meno", "piu o meno", "+/-", "±")) return false
        if (n == t) return true
        if (t.length == 1 && t[0].isDigit()) {
            val d = t[0] - '0'
            if (n == CIFRE[d] || n == CIFRE_EN[d]) return true
            // nome composto: la cifra deve essere una parola intera, "10" non è il tasto "1"
            return n.split(' ', ',', ';').any { it == t }
        }
        val sinonimi = NOMI[t] ?: return false
        if (n in sinonimi) return true
        return n.split(' ', ',', ';').any { it in sinonimi && it.length > 1 }
    }
    /** Il tasto che azzera la calcolatrice (AC, C, cancella tutto, clr…). */
    fun tastoCancella(nome: String, id: String = ""): Boolean {
        val i = id.trim().lowercase()
        if (i in listOf("clr", "ac", "clear", "all_clear", "btn_clear", "key_clear", "cancel")) return true
        return pulisciNome(nome) in listOf("ac", "c", "cancella tutto", "azzera", "elimina tutto", "clear", "all clear", "annulla tutto")
    }
    /** Il risultato si legge in questo testo? Vanno bene anche i punti delle migliaia: 1.234 = 1234. */
    fun siVede(atteso: String, testo: String): Boolean {
        fun num(x: String): Double? = x.replace(',', '.').toDoubleOrNull()
        val a = num(atteso.removePrefix("-")) ?: return false; val negativo = atteso.startsWith("-")
        fun uguale(x: String): Boolean = num(x)?.let { kotlin.math.abs(it - a) < 0.0000001 } == true
        val t = testo.replace('\u00a0', ' ').replace('\u202f', ' ').replace('−', '-')
        val migliaia = Regex("\\d{1,3}([.,' ]\\d{3})+([.,]\\d+)?")
        return Regex("\\d+(?:[.,' ]\\d+)*").findAll(t).any { m ->
            val meno = m.range.first > 0 && t[m.range.first - 1] == '-'; val v = m.value
            meno == negativo && (uguale(v) || migliaia.matches(v) && listOf(".", ",", " ", "'").any { uguale(v.replace(it, "")) })
        }
    }
    /** Il risultato atteso del conto, per controllare sullo schermo che i tocchi siano andati a segno. */
    fun risultato(conto: List<String>): String? {
        val numeri = ArrayList<Double>(); val ops = ArrayList<String>(); var cur = ""
        for (t in conto) {
            if (t[0].isDigit() || t == ",") cur += if (t == ",") "." else t
            else { numeri += cur.toDoubleOrNull() ?: return null; cur = ""; ops += t }
        }
        numeri += cur.toDoubleOrNull() ?: return null
        if (numeri.size != ops.size + 1) return null
        // prima moltiplicazioni e divisioni, poi addizioni e sottrazioni, come la calcolatrice
        var i = 0
        while (i < ops.size) {
            if (ops[i] == "*" || ops[i] == "/") {
                if (ops[i] == "/" && numeri[i + 1] == 0.0) return null
                numeri[i] = if (ops[i] == "*") numeri[i] * numeri[i + 1] else numeri[i] / numeri[i + 1]
                numeri.removeAt(i + 1); ops.removeAt(i)
            } else i++
        }
        var r = numeri[0]
        for (j in ops.indices) r = if (ops[j] == "+") r + numeri[j + 1] else r - numeri[j + 1]
        if (!r.isFinite()) return null
        return if (r == r.toLong().toDouble() && kotlin.math.abs(r) < 1e15) r.toLong().toString()
            else String.format(java.util.Locale.ITALIAN, "%.8f", r).trimEnd('0').trimEnd(',')
    }
    fun capisci(frase: String, rubrica: List<String>, app: List<String>): Ordine? {
        val pulita = frase.trim().trimEnd('.', '!', '?').replace(GARBO, ""); val f = norma(pulita); if (f.isBlank()) return null
        fun quale(l: List<String>) = Ordine("rispondi", dire = "Ne ho più di uno: ${l.take(4).joinToString(", ")}. Dimmi nome e cognome.")
        Regex("^(chiama|telefona a|fai una chiamata a|fai una telefonata a) (.+)$").find(f)?.let { m ->
            val chi = pulita.trim().takeLast(m.groupValues[2].length); if (Regex("^[+\\d][\\d\\s]{5,}$").matches(chi)) return Ordine("chiama", chi, dire = "Chiamo $chi.")
            val (l, dopo) = persone(chi, rubrica); if (dopo.isNotBlank()) return null
            return when (l.size) { 0 -> null; 1 -> Ordine("chiama", l[0], dire = "Chiamo ${l[0]}."); else -> quale(l) }
        }
        if (Regex("^(scatta|scattami|fai|fammi|fare|fotografa) (una |un |uno )?(foto|fotografia|selfie|video)( con la fotocamera| adesso| ora| subito)?$").matches(f) || Regex("^scatta (foto|selfie|video)$").matches(f)) return Ordine("foto", testo = if ("selfie" in f) "selfie" else if ("video" in f) "video" else "foto")
        if (Regex("^(ferma|fermati|stop|basta|smetti|termina|interrompi|salva).*registra").containsMatchIn(f)) return Ordine("registra", testo = "ferma")
        if (Regex("^(registra|registrami|inizia a registrare|comincia a registrare|avvia la registrazione|fai una registrazione|(apri|accendi|avvia) (il |la )?(registratore|registratore vocale|microfono|registrazione))$").matches(f)) return Ordine("registra", testo = "parti")
        Regex("^(accendi|spegni) (la )?(torcia|luce del telefono|pila)$").find(f)?.let { return Ordine("torcia", testo = if (it.groupValues[1] == "spegni") "spenta" else "accesa") }
        Regex("^(apri|avvia|lancia|aprimi|vai su)( l'app| l'applicazione| app)?( di)? (.+)$").find(f)?.let { m ->
            val n = m.groupValues[4].replace(Regex("^(la |il |lo |le |i |gli |l')"), "").trim()
            if (n == "fotocamera" || n == "camera") return Ordine("apri", app = "fotocamera", dire = "Apro la fotocamera.")
            val a = app.firstOrNull { norma(it) == n } ?: app.filter { norma(it).startsWith("$n ") || norma(it).endsWith(" $n") }.singleOrNull() ?: return null
            return Ordine("apri", app = a, dire = "Apro $a.")
        }
        Regex("^(manda|mandami|invia|scrivi)( un| una)?( messaggio| messaggino)?( su| con| di| un)?( whatsapp| sms)?( un)?( messaggio)? (a|ad) (.+)$").find(f)?.let { m ->
            if ("messag" !in f && "whatsapp" !in f && "sms" !in f) return null
            val (l, dopo) = persone(pulita.trim().takeLast(m.groupValues[9].length), rubrica); if (l.isEmpty()) return null; if (l.size > 1) return quale(l)
            val sms = "sms" in f
            val t = dopo.trim().trimStart(':', ',').trim().replace(Regex("^(su whatsapp|con whatsapp|per sms)[:,]? ?", RegexOption.IGNORE_CASE), "").replace(Regex("^(e )?(che|dicendo che|dicendo|scrivendo|digli che|dille che|digli|dille|scrivigli|scrivile|con scritto|scrivi)[:,]? ", RegexOption.IGNORE_CASE), "").trim()
            if (t.isBlank()) return null
            return Ordine(if (sms) "sms" else "whatsapp", l[0], t.replaceFirstChar { it.uppercase() }, dire = "Mando a ${l[0]}: $t.")
        }
        return null
    }

    // ---------- controllare un dato letto sullo schermo ----------
    /** Le righe dello schermo senza i numeri degli elementi: servono a ricordare cosa si è già letto. */
    fun righe(testo: String): List<String> = testo.lines().map { it.replace(Regex("^\\[\\d+] (tasto|campo|interruttore|lista) ?"), "").replace("\"", "").trim() }
        .filter { it.length > 1 && it != "(si scorre)" && !it.startsWith("senza nome") }.map { it.take(200) }
    private val ALTRE_VOCI = Regex("kernel|\\bbuild\\b|patch|banda base|baseband|bootloader", RegexOption.IGNORE_CASE)
    private fun parole(t: String) = Regex("[\\p{L}\\p{N}]+").findAll(t.lowercase()).map { it.value }.toList()
    private val CONTORNO = ("apri aprimi guarda vai controlla cerca leggi leggimi dimmi dimmela dimmelo dirmi sai puoi poi e ed o che quale qual quanta quanto è ha ho hai c c'è di del della dello il la lo le i un una " +
        "in nel nella nelle su sul per mi ti questo questa mio mia tuo tua telefono cellulare telefonino impostazioni info informazioni adesso ora qui attuale").split(' ').toSet()
    private val CERTI = listOf(
        Triple("Versione Android: ", setOf("versione", "android", "sistema", "operativo", "numero"), "Hai Android %s."),
        Triple("Batteria: ", setOf("batteria", "carica", "percentuale", "livello", "rimasta", "resta", "rimane"), "Batteria: %s."),
        Triple("Marca e modello: ", setOf("marca", "modello"), "Il telefono è un %s."),
        Triple("Memoria interna libera: ", setOf("memoria", "spazio", "libera", "libero", "interna", "disponibile", "rimasta", "rimasto"), "Hai %s liberi nella memoria interna."))
    private val CHIAVE = mapOf("Versione Android: " to setOf("android"), "Batteria: " to setOf("batteria"), "Marca e modello: " to setOf("marca", "modello"), "Memoria interna libera: " to setOf("libera", "libero", "disponibile"))
    /** Se la frase chiede SOLO un dato che il telefono sa di sé: riga e risposta pronte. Una parola in più (manda, kernel, orologio…) e decide l'AI. */
    fun certo(obiettivo: String, dati: List<String>): Pair<String, String>? {
        val p = parole(obiettivo.replace('’', '\'')).filter { it !in CONTORNO }.toSet(); if (p.isEmpty()) return null
        val (voce, ammesse, frase) = CERTI.singleOrNull { (v, a, _) -> a.containsAll(p) && p.any { it in CHIAVE.getValue(v) } } ?: return null
        if (voce.startsWith("Versione") && "versione" !in p && "quale" !in parole(obiettivo) && "che" !in parole(obiettivo)) return null
        val riga = dati.firstOrNull { it.startsWith(voce) } ?: return null
        return riga to frase.format(riga.removePrefix(voce))
    }
    /** Perché il dato non è sicuro, o null se va bene. Guarda solo le risposte che contengono un numero. */
    fun dubbio(obiettivo: String, riga: String, dire: String, letto: Collection<String>): String? {
        if (dire.none { it.isDigit() }) return null
        ALTRE_VOCI.find("$riga $dire")?.let { if (!obiettivo.contains(it.value, true)) return "il numero viene dalla riga «${it.value}», che è un'altra cosa" }
        if (riga.isBlank()) return "non hai scritto in riga da dove viene il dato"
        val viste = letto.flatMapTo(HashSet()) { parole(it) }; val p = parole(riga)
        if (p.isNotEmpty() && p.count { it in viste } < p.size * 0.7) return "quella riga sullo schermo non c'è"
        return null
    }
}
